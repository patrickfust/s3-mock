package dk.fust.s3mock.storage;

import dk.fust.s3mock.model.Bucket;
import dk.fust.s3mock.model.BucketObject;
import dk.fust.s3mock.model.ObjectMetadata;
import java.io.InputStream;
import java.util.List;
import java.util.Optional;

public interface StorageProvider {

  void initialize();

  void createBucket(Bucket bucket);

  void deleteBucket(String bucketName);

  Optional<Bucket> getBucket(String bucketName);

  List<Bucket> listBuckets();

  boolean bucketExists(String bucketName);

  void putObject(String bucketName, String key, InputStream data, ObjectMetadata metadata);

  Optional<BucketObject> getObject(String bucketName, String key);

  InputStream getObjectData(String bucketName, String key);

  void deleteObject(String bucketName, String key);

  List<BucketObject> listObjects(String bucketName);

  List<BucketObject> listObjects(String bucketName, String prefix);

  List<BucketObject> listObjects(String bucketName, String prefix, String delimiter);

  boolean objectExists(String bucketName, String key);

}
