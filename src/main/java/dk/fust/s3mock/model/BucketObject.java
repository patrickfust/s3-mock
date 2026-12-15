package dk.fust.s3mock.model;

import java.io.Serial;
import java.io.Serializable;

public class BucketObject implements Serializable {

  @Serial
  private static final long serialVersionUID = 1L;

  private String bucketName;
  private String key;
  private ObjectMetadata metadata;
  private String storagePath;

  public BucketObject() {}

  public BucketObject(String bucketName, String key, ObjectMetadata metadata, String storagePath) {
    this.bucketName = bucketName;
    this.key = key;
    this.metadata = metadata;
    this.storagePath = storagePath;
  }

  public String getBucketName() {
    return bucketName;
  }

  public void setBucketName(String bucketName) {
    this.bucketName = bucketName;
  }

  public String getKey() {
    return metadata != null ? metadata.getKey() : key;
  }

  public void setKey(String key) {
    this.key = key;
  }

  public ObjectMetadata getMetadata() {
    return metadata;
  }

  public void setMetadata(ObjectMetadata metadata) {
    this.metadata = metadata;
  }

  public String getStoragePath() {
    return storagePath;
  }

  public void setStoragePath(String storagePath) {
    this.storagePath = storagePath;
  }

  public long getSize() {
    return metadata != null ? metadata.getSize() : 0;
  }

  @Override
  public String toString() {
    return "BucketObject{"
        + "bucketName='"
        + bucketName
        + '\''
        + ", key='"
        + key
        + '\''
        + ", metadata="
        + metadata
        + ", storagePath='"
        + storagePath
        + '\''
        + '}';
  }

}
