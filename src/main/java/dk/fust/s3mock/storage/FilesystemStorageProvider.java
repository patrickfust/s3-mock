package dk.fust.s3mock.storage;

import dk.fust.s3mock.model.Bucket;
import dk.fust.s3mock.model.BucketObject;
import dk.fust.s3mock.model.ObjectMetadata;
import org.apache.commons.io.IOUtils;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;

import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

@Slf4j
public class FilesystemStorageProvider implements StorageProvider {

  private static final String METADATA_SUFFIX = ".metadata";
  private static final String BUCKETS_DIR = "buckets";

  private final Path basePath;

  private final String region;

  public FilesystemStorageProvider(String basePathStr, String region) {
    this.basePath = Paths.get(basePathStr).toAbsolutePath();
    this.region = region;
  }

  @Override
  public void initialize() {
    try {
      Path bucketsPath = basePath.resolve(BUCKETS_DIR);
      if (!Files.exists(bucketsPath)) {
        Files.createDirectories(bucketsPath);
        log.info("Storage directory created: {}", bucketsPath);
      }
      log.info("Storage initialized at: {}", basePath);
    } catch (IOException e) {
      log.error("Failed to initialize storage", e);
      throw new RuntimeException("Failed to initialize storage", e);
    }
  }

  @Override
  public void createBucket(Bucket bucket) {
    try {
      Path bucketPath = basePath.resolve(BUCKETS_DIR).resolve(bucket.getName());
      if (Files.exists(bucketPath)) {
        throw new RuntimeException("Bucket already exists: " + bucket.getName());
      }
      Files.createDirectories(bucketPath);
      saveBucketMetadata(bucket);
      log.info("Bucket created: {}", bucket.getName());
    } catch (IOException e) {
      log.error("Failed to create bucket: {}", bucket.getName(), e);
      throw new RuntimeException("Failed to create bucket", e);
    }
  }

  @Override
  public void deleteBucket(String bucketName) {
    try {
      Path bucketPath = basePath.resolve(BUCKETS_DIR).resolve(bucketName);
      if (!Files.exists(bucketPath)) {
        throw new RuntimeException("Bucket not found: " + bucketName);
      }

      List<Path> files =
          Files.list(bucketPath)
              .filter(p -> !p.getFileName().toString().equals(".bucket.json"))
              .collect(Collectors.toList());
      if (!files.isEmpty()) {
        throw new RuntimeException("Bucket is not empty: " + bucketName);
      }

      Path bucketMetadataPath = bucketPath.resolve(".bucket.json");
      if (Files.exists(bucketMetadataPath)) {
        Files.delete(bucketMetadataPath);
      }

      Files.delete(bucketPath);
      log.info("Bucket deleted: {}", bucketName);
    } catch (IOException e) {
      log.error("Failed to delete bucket: {}", bucketName, e);
      throw new RuntimeException("Failed to delete bucket", e);
    }
  }

  @Override
  public Optional<Bucket> getBucket(String bucketName) {
    try {
      Path bucketPath = basePath.resolve(BUCKETS_DIR).resolve(bucketName);
      if (!Files.exists(bucketPath)) {
        return Optional.empty();
      }
      return loadBucketMetadata(bucketName);
    } catch (IOException e) {
      log.error("Failed to get bucket: {}", bucketName, e);
      return Optional.empty();
    }
  }

  @Override
  public List<Bucket> listBuckets() {
    try {
      Path bucketsPath = basePath.resolve(BUCKETS_DIR);
      if (!Files.exists(bucketsPath)) {
        return List.of();
      }
      return Files.list(bucketsPath)
          .filter(Files::isDirectory)
          .map(Path::getFileName)
          .map(Path::toString)
          .flatMap(
              bucketName -> {
                try {
                  return loadBucketMetadata(bucketName).stream();
                } catch (IOException e) {
                  return java.util.stream.Stream.empty();
                }
              })
          .collect(Collectors.toList());
    } catch (IOException e) {
      log.error("Failed to list buckets", e);
      return List.of();
    }
  }

  @Override
  public boolean bucketExists(String bucketName) {
    return Files.isDirectory(basePath.resolve(BUCKETS_DIR).resolve(bucketName));
  }

  @Override
  public void putObject(String bucketName, String key, InputStream data, ObjectMetadata metadata)
      throws RuntimeException {
    try {
      Path bucketPath = basePath.resolve(BUCKETS_DIR).resolve(bucketName);
      if (!Files.exists(bucketPath)) {
        throw new RuntimeException("Bucket not found: " + bucketName);
      }

      metadata.setKey(key);

      // Check if this is a folder object (key ends with /)
      if (key.endsWith("/")) {
        // Create as actual directory
        Path folderPath = bucketPath.resolve(key.substring(0, key.length() - 1));
        if (!Files.exists(folderPath)) {
          Files.createDirectories(folderPath);
        }
        metadata.setSize(0);
      } else {
        // Create as file
        Path objectPath = bucketPath.resolve(key);
        Path objectDir = objectPath.getParent();
        if (!Files.exists(objectDir)) {
          Files.createDirectories(objectDir);
        }

        byte[] fileData = IOUtils.toByteArray(data);
        metadata.setSize(fileData.length);

        try (FileOutputStream fos = new FileOutputStream(objectPath.toFile())) {
          fos.write(fileData);
        }
      }

      saveObjectMetadata(bucketName, key, metadata);
      log.info("Object stored: {}/{}", bucketName, key);
    } catch (IOException e) {
      log.error("Failed to put object: {}/{}", bucketName, key, e);
      throw new RuntimeException("Failed to put object", e);
    }
  }

  @Override
  public Optional<BucketObject> getObject(String bucketName, String key) {
    try {
      Path objectPath = basePath.resolve(BUCKETS_DIR).resolve(bucketName).resolve(key);
      if (!Files.exists(objectPath)) {
        return Optional.empty();
      }

      Optional<ObjectMetadata> metadata = loadObjectMetadata(bucketName, key);
      if (metadata.isPresent()) {
        BucketObject obj =
            new BucketObject(bucketName, key, metadata.get(), objectPath.toString());
        return Optional.of(obj);
      }
      return Optional.empty();
    } catch (IOException e) {
      log.error("Failed to get object: {}/{}", bucketName, key, e);
      return Optional.empty();
    }
  }

  @Override
  public InputStream getObjectData(String bucketName, String key) throws RuntimeException {
    try {
      Path objectPath = basePath.resolve(BUCKETS_DIR).resolve(bucketName).resolve(key);
      if (!Files.exists(objectPath)) {
        throw new RuntimeException("Object not found: " + key);
      }
      return new FileInputStream(objectPath.toFile());
    } catch (IOException e) {
      log.error("Failed to get object data: {}/{}", bucketName, key, e);
      throw new RuntimeException("Failed to get object data", e);
    }
  }

  @Override
  public void deleteObject(String bucketName, String key) throws RuntimeException {
    try {
      Path objectPath = basePath.resolve(BUCKETS_DIR).resolve(bucketName).resolve(key);
      if (!Files.exists(objectPath)) {
        throw new RuntimeException("Object not found: " + key);
      }

      // Handle folder deletion - recursively delete directory contents
      if (Files.isDirectory(objectPath)) {
        Files.walk(objectPath)
            .sorted((p1, p2) -> p2.compareTo(p1)) // Delete deepest first
            .forEach(p -> {
              try {
                Files.delete(p);
              } catch (IOException e) {
                log.error("Failed to delete path: {}", p, e);
              }
            });
      } else {
        Files.delete(objectPath);
      }

      deleteObjectMetadata(bucketName, key);
      log.info("Object deleted: {}/{}", bucketName, key);
    } catch (IOException e) {
      log.error("Failed to delete object: {}/{}", bucketName, key, e);
      throw new RuntimeException("Failed to delete object", e);
    }
  }

  @Override
  public List<BucketObject> listObjects(String bucketName) {
    return listObjects(bucketName, "");
  }

  @Override
  public List<BucketObject> listObjects(String bucketName, String prefix) {
    return listObjects(bucketName, prefix, null);
  }

  @Override
  public List<BucketObject> listObjects(String bucketName, String prefix, String delimiter) {
    try {
      String effectiveDelimiter = delimiter == null || delimiter.isEmpty() ? null : delimiter;

      Path bucketPath = basePath.resolve(BUCKETS_DIR).resolve(bucketName);
      if (!Files.exists(bucketPath)) {
        return List.of();
      }

      List<BucketObject> objects = new java.util.ArrayList<>();

      // Walk the directory structure
      Files.walk(bucketPath)
          .filter(p -> !p.getFileName().toString().startsWith("."))
          .forEach(p -> {
            String relativePath = bucketPath.relativize(p).toString();

            // Skip bucket metadata files
            if (relativePath.equals(".bucket.json")
                || relativePath.endsWith(METADATA_SUFFIX)
                || relativePath.isEmpty()) {
              return;
            }

            if (Files.isRegularFile(p)) {
              // Regular file
              if (prefix.isEmpty()) {
                // No prefix
                if (effectiveDelimiter != null) {
                  // With delimiter: only include files at root level (no "/" in path)
                  if (relativePath.contains("/")) {
                    return;
                  }
                } else {
                  // No delimiter: only include files at root level (backward compatibility)
                  if (relativePath.contains("/")) {
                    return;
                  }
                }
              } else if (!relativePath.startsWith(prefix)) {
                // With prefix: only include files matching prefix
                return;
              } else if (effectiveDelimiter != null) {
                // With both prefix and delimiter: only include direct children
                String suffix = relativePath.substring(prefix.length());
                if (suffix.contains("/")) {
                  return;
                }
              }
              getObject(bucketName, relativePath).ifPresent(objects::add);
            } else if (Files.isDirectory(p)) {
              // Directory (folder object) - check if it has metadata
              String folderKey = relativePath + "/";
              if (prefix.isEmpty()) {
                // No prefix
                if (effectiveDelimiter != null) {
                  // With delimiter: only include folders at root level (no "/" in relativePath)
                  if (relativePath.contains("/")) {
                    return;
                  }
                } else {
                  // No delimiter: only include folders at root level (backward compatibility)
                  if (relativePath.contains("/")) {
                    return;
                  }
                }
              } else if (!folderKey.startsWith(prefix)) {
                // With prefix: only include folders matching prefix
                return;
              } else if (effectiveDelimiter != null && !folderKey.equals(prefix)) {
                // With both prefix and delimiter: filter nested folders
                // But include the prefix folder itself if it matches
                String suffix = folderKey.substring(prefix.length());
                // suffix has trailing "/" for folders, so remove it before checking
                String withoutTrailingSlash = suffix.substring(0, suffix.length() - 1);
                if (withoutTrailingSlash.contains("/")) {
                  return;
                }
              }
              Optional<BucketObject> folderObject = getObject(bucketName, folderKey);
              if (folderObject.isPresent()) {
                objects.add(folderObject.get());
              } else if (effectiveDelimiter != null) {
                ObjectMetadata metadata =
                    new ObjectMetadata(folderKey, 0, "application/x-directory");
                objects.add(new BucketObject(bucketName, folderKey, metadata, p.toString()));
              }
            }
          });

      return objects;
    } catch (IOException e) {
      log.error("Failed to list objects in bucket: {}", bucketName, e);
      return List.of();
    }
  }

  @Override
  public boolean objectExists(String bucketName, String key) {
    return Files.isRegularFile(basePath.resolve(BUCKETS_DIR).resolve(bucketName).resolve(key));
  }

  private void saveBucketMetadata(Bucket bucket) throws IOException {
    Path bucketMetadataPath =
        basePath.resolve(BUCKETS_DIR).resolve(bucket.getName()).resolve(".bucket.json");
    String json = serializeBucket(bucket);
    Files.write(bucketMetadataPath, json.getBytes());
  }

  private Optional<Bucket> loadBucketMetadata(String bucketName) throws IOException {
    Path bucketMetadataPath =
        basePath.resolve(BUCKETS_DIR).resolve(bucketName).resolve(".bucket.json");
    if (!Files.exists(bucketMetadataPath)) {
      Bucket bucket = new Bucket(bucketName, region);
      return Optional.of(bucket);
    }
    String json = Files.readString(bucketMetadataPath);
    return Optional.of(deserializeBucket(json));
  }

  private void saveObjectMetadata(String bucketName, String key, ObjectMetadata metadata)
      throws IOException {
    Path objectPath = basePath.resolve(BUCKETS_DIR).resolve(bucketName).resolve(key);
    Path metadataPath = Paths.get(objectPath.toString() + METADATA_SUFFIX);
    String json = serializeObjectMetadata(metadata);
    Files.write(metadataPath, json.getBytes());
  }

  private Optional<ObjectMetadata> loadObjectMetadata(String bucketName, String key)
      throws IOException {
    Path objectPath = basePath.resolve(BUCKETS_DIR).resolve(bucketName).resolve(key);
    Path metadataPath = Paths.get(objectPath.toString() + METADATA_SUFFIX);
    if (!Files.exists(metadataPath)) {
      return Optional.empty();
    }
    String json = Files.readString(metadataPath);
    return Optional.of(deserializeObjectMetadata(json));
  }

  private void deleteObjectMetadata(String bucketName, String key) throws IOException {
    Path objectPath = basePath.resolve(BUCKETS_DIR).resolve(bucketName).resolve(key);
    Path metadataPath = Paths.get(objectPath.toString() + METADATA_SUFFIX);
    if (Files.exists(metadataPath)) {
      Files.delete(metadataPath);
    }
  }

  private String serializeBucket(Bucket bucket) {
    return String.format(
        "{\"name\":\"%s\",\"region\":\"%s\",\"createdAt\":\"%s\"}",
        bucket.getName(), bucket.getRegion(), bucket.getCreatedAt());
  }

  private Bucket deserializeBucket(String json) {
    Bucket bucket = new Bucket();
    int nameStart = json.indexOf("\"name\":\"") + 8;
    int nameEnd = json.indexOf("\"", nameStart);
    bucket.setName(json.substring(nameStart, nameEnd));

    int regionStart = json.indexOf("\"region\":\"") + 10;
    int regionEnd = json.indexOf("\"", regionStart);
    bucket.setRegion(json.substring(regionStart, regionEnd));

    int createdAtStart = json.indexOf("\"createdAt\":\"") + 13;
    int createdAtEnd = json.indexOf("\"", createdAtStart);
    bucket.setCreatedAt(Instant.parse(json.substring(createdAtStart, createdAtEnd)));

    return bucket;
  }

  private String serializeObjectMetadata(ObjectMetadata metadata) {
    return String.format(
        "{\"key\":\"%s\",\"size\":%d,\"contentType\":\"%s\",\"eTag\":\"%s\",\"lastModified\":\"%s\"}",
        metadata.getKey(),
        metadata.getSize(),
        metadata.getContentType() != null ? metadata.getContentType() : "application/octet-stream",
        metadata.getETag() != null ? metadata.getETag() : "",
        metadata.getLastModified());
  }

  private ObjectMetadata deserializeObjectMetadata(String json) {
    ObjectMetadata metadata = new ObjectMetadata();

    int keyStart = json.indexOf("\"key\":\"") + 7;
    int keyEnd = json.indexOf("\"", keyStart);
    metadata.setKey(json.substring(keyStart, keyEnd));

    int sizeStart = json.indexOf("\"size\":") + 7;
    int sizeEnd = json.indexOf(",", sizeStart);
    metadata.setSize(Long.parseLong(json.substring(sizeStart, sizeEnd)));

    int ctStart = json.indexOf("\"contentType\":\"") + 15;
    int ctEnd = json.indexOf("\"", ctStart);
    String ct = json.substring(ctStart, ctEnd);
    if (!ct.isEmpty()) {
      metadata.setContentType(ct);
    }

    int etagStart = json.indexOf("\"eTag\":\"") + 8;
    int etagEnd = json.indexOf("\"", etagStart);
    String etag = json.substring(etagStart, etagEnd);
    if (!etag.isEmpty()) {
      metadata.setETag(etag);
    }

    return metadata;
  }

}
