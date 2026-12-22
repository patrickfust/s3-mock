package dk.fust.s3mock.service;

import dk.fust.s3mock.exception.BucketAlreadyExistsException;
import dk.fust.s3mock.exception.BucketNotEmptyException;
import dk.fust.s3mock.exception.NoSuchBucketException;
import dk.fust.s3mock.model.Bucket;
import dk.fust.s3mock.storage.StorageProvider;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@Slf4j
public class BucketService {

  private final StorageProvider storageProvider;
  private final String region;

  public BucketService(StorageProvider storageProvider, @Value("${s3mock.region}") String region) {
    this.storageProvider = storageProvider;
    this.region = region;
  }

  public Bucket createBucket(String bucketName) {
    if (bucketName == null || bucketName.trim().isEmpty()) {
      throw new IllegalArgumentException("Bucket name cannot be empty");
    }

    if (storageProvider.bucketExists(bucketName)) {
      throw new BucketAlreadyExistsException(bucketName);
    }

    Bucket bucket = new Bucket(bucketName, region);
    storageProvider.createBucket(bucket);
    log.info("Bucket created: {}", bucketName);
    return bucket;
  }

  public Bucket getBucket(String bucketName) {
    if (!storageProvider.bucketExists(bucketName)) {
      throw new NoSuchBucketException(bucketName);
    }

    return storageProvider.getBucket(bucketName).orElseThrow(() ->
        new NoSuchBucketException(bucketName));
  }

  public List<Bucket> listBuckets() {
    return storageProvider.listBuckets();
  }

  public void deleteBucket(String bucketName) {
    if (!storageProvider.bucketExists(bucketName)) {
      throw new NoSuchBucketException(bucketName);
    }

    try {
      storageProvider.deleteBucket(bucketName);
      log.info("Bucket deleted: {}", bucketName);
    } catch (RuntimeException e) {
      if (e.getMessage().contains("not empty")) {
        throw new BucketNotEmptyException(bucketName);
      }
      throw e;
    }
  }

  public boolean bucketExists(String bucketName) {
    return storageProvider.bucketExists(bucketName);
  }

}
