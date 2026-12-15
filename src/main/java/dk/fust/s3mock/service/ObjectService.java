package dk.fust.s3mock.service;

import dk.fust.s3mock.exception.NoSuchBucketException;
import dk.fust.s3mock.model.BucketObject;
import dk.fust.s3mock.model.ObjectMetadata;
import dk.fust.s3mock.storage.StorageProvider;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.security.MessageDigest;
import java.util.List;

@Service
@Slf4j
public class ObjectService {

  private final StorageProvider storageProvider;
  private final BucketService bucketService;

  public ObjectService(StorageProvider storageProvider, BucketService bucketService) {
    this.storageProvider = storageProvider;
    this.bucketService = bucketService;
  }

  public String putObject(String bucketName, String key, InputStream data,
      String contentType) {
    if (!bucketService.bucketExists(bucketName)) {
      throw new NoSuchBucketException(bucketName);
    }

    if (key == null || key.trim().isEmpty()) {
      throw new IllegalArgumentException("Object key cannot be empty");
    }

    try {
      ByteArrayOutputStream buffer = new ByteArrayOutputStream();
      byte[] temp = new byte[8192];
      int bytesRead;

      if (data != null) {
        while ((bytesRead = data.read(temp)) != -1) {
          buffer.write(temp, 0, bytesRead);
        }
      }

      byte[] fileData = buffer.toByteArray();
      String eTag = calculateETag(fileData);

      ObjectMetadata metadata = new ObjectMetadata(key, fileData.length, contentType);
      metadata.setETag(eTag);

      InputStream fileStream = new ByteArrayInputStream(fileData);
      storageProvider.putObject(bucketName, key, fileStream, metadata);

      String objectType = key.endsWith("/") ? "folder" : "file";
      log.info("Object uploaded: {}/{} ({}bytes, {})", bucketName, key, fileData.length, objectType);
      return eTag;
    } catch (Exception e) {
      log.error("Failed to put object", e);
      throw new RuntimeException("Failed to upload object", e);
    }
  }

  public BucketObject getObject(String bucketName, String key) {
    if (!bucketService.bucketExists(bucketName)) {
      throw new NoSuchBucketException(bucketName);
    }

    return storageProvider.getObject(bucketName, key)
        .orElseThrow(() -> new RuntimeException("Object not found: " + key));
  }

  public byte[] getObjectData(String bucketName, String key) {
    if (!bucketService.bucketExists(bucketName)) {
      throw new NoSuchBucketException(bucketName);
    }

    try {
      InputStream input = storageProvider.getObjectData(bucketName, key);
      ByteArrayOutputStream buffer = new ByteArrayOutputStream();
      byte[] temp = new byte[8192];
      int bytesRead;
      while ((bytesRead = input.read(temp)) != -1) {
        buffer.write(temp, 0, bytesRead);
      }
      input.close();
      return buffer.toByteArray();
    } catch (Exception e) {
      log.error("Failed to get object data", e);
      throw new RuntimeException("Failed to download object", e);
    }
  }

  public void deleteObject(String bucketName, String key) {
    if (!bucketService.bucketExists(bucketName)) {
      throw new NoSuchBucketException(bucketName);
    }

    storageProvider.deleteObject(bucketName, key);
    log.info("Object deleted: {}/{}", bucketName, key);
  }

  public List<BucketObject> listObjects(String bucketName) {
    if (!bucketService.bucketExists(bucketName)) {
      throw new NoSuchBucketException(bucketName);
    }

    return storageProvider.listObjects(bucketName);
  }

  public List<BucketObject> listObjects(String bucketName, String prefix) {
    if (!bucketService.bucketExists(bucketName)) {
      throw new NoSuchBucketException(bucketName);
    }

    return storageProvider.listObjects(bucketName, prefix);
  }

  public List<BucketObject> listObjects(String bucketName, String prefix, String delimiter) {
    if (!bucketService.bucketExists(bucketName)) {
      throw new NoSuchBucketException(bucketName);
    }

    return storageProvider.listObjects(bucketName, prefix, delimiter);
  }

  public boolean objectExists(String bucketName, String key) {
    return bucketService.bucketExists(bucketName)
        && storageProvider.objectExists(bucketName, key);
  }

  public String copyObject(String copySource, String destinationBucket, String destinationKey) {
    // Parse copy source: format is "bucket/key" or "/bucket/key"
    String source = copySource.startsWith("/") ? copySource.substring(1) : copySource;
    String[] parts = source.split("/", 2);
    if (parts.length < 2) {
      throw new IllegalArgumentException("Invalid copy source format: " + copySource);
    }

    String sourceBucket = parts[0];
    String sourceKey = parts[1];

    if (!bucketService.bucketExists(sourceBucket)) {
      throw new NoSuchBucketException(sourceBucket);
    }

    if (!bucketService.bucketExists(destinationBucket)) {
      throw new NoSuchBucketException(destinationBucket);
    }

    try {
      // Get source object metadata and data
      BucketObject sourceObject = getObject(sourceBucket, sourceKey);
      byte[] sourceData = getObjectData(sourceBucket, sourceKey);

      // Calculate ETag for copied object
      String eTag = calculateETag(sourceData);

      // Copy metadata from source
      ObjectMetadata destMetadata = new ObjectMetadata(
          destinationKey,
          sourceData.length,
          sourceObject.getMetadata().getContentType()
      );
      destMetadata.setETag(eTag);

      // Write to destination
      InputStream dataStream = new ByteArrayInputStream(sourceData);
      storageProvider.putObject(destinationBucket, destinationKey, dataStream, destMetadata);

      log.info("Object copied: {}/{} to {}/{}", sourceBucket, sourceKey, destinationBucket, destinationKey);
      return eTag;
    } catch (Exception e) {
      log.error("Failed to copy object", e);
      throw new RuntimeException("Failed to copy object", e);
    }
  }

  private String calculateETag(byte[] data) {
    try {
      MessageDigest md = MessageDigest.getInstance("MD5");
      md.update(data);
      byte[] digest = md.digest();
      StringBuilder sb = new StringBuilder();
      for (byte b : digest) {
        sb.append(String.format("%02x", b));
      }
      return sb.toString();
    } catch (Exception e) {
      log.warn("Failed to calculate ETag", e);
      return "unknown";
    }
  }

}
