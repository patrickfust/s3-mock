package dk.fust.s3mock.model;

import java.io.Serial;
import java.io.Serializable;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

public class ObjectMetadata implements Serializable {

  @Serial
  private static final long serialVersionUID = 1L;

  private String key;
  private long size;
  private String contentType;
  private String eTag;
  private Instant lastModified;
  private Map<String, String> customMetadata;

  public ObjectMetadata() {
    this.customMetadata = new HashMap<>();
    this.lastModified = Instant.now();
  }

  public ObjectMetadata(String key, long size, String contentType) {
    this();
    this.key = key;
    this.size = size;
    this.contentType = contentType;
  }

  public String getKey() {
    return key;
  }

  public void setKey(String key) {
    this.key = key;
  }

  public long getSize() {
    return size;
  }

  public void setSize(long size) {
    this.size = size;
  }

  public String getContentType() {
    return contentType;
  }

  public void setContentType(String contentType) {
    this.contentType = contentType;
  }

  public String getETag() {
    return eTag;
  }

  public void setETag(String eTag) {
    this.eTag = eTag;
  }

  public Instant getLastModified() {
    return lastModified;
  }

  public void setLastModified(Instant lastModified) {
    this.lastModified = lastModified;
  }

  public Map<String, String> getCustomMetadata() {
    return customMetadata;
  }

  public void setCustomMetadata(Map<String, String> customMetadata) {
    this.customMetadata = customMetadata != null ? customMetadata : new HashMap<>();
  }

  public void addCustomMetadata(String key, String value) {
    this.customMetadata.put(key, value);
  }

  @Override
  public String toString() {
    return "ObjectMetadata{"
        + "key='"
        + key
        + '\''
        + ", size="
        + size
        + ", contentType='"
        + contentType
        + '\''
        + ", eTag='"
        + eTag
        + '\''
        + ", lastModified="
        + lastModified
        + '}';
  }

}
