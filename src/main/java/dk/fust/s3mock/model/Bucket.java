package dk.fust.s3mock.model;

import java.io.Serial;
import java.io.Serializable;
import java.time.Instant;

public class Bucket implements Serializable {

  @Serial
  private static final long serialVersionUID = 1L;

  private String name;
  private Instant createdAt;
  private String region;

  public Bucket() {}

  public Bucket(String name) {
    this.name = name;
    this.createdAt = Instant.now();
    this.region = "us-east-1";
  }

  public Bucket(String name, String region) {
    this.name = name;
    this.createdAt = Instant.now();
    this.region = region;
  }

  public String getName() {
    return name;
  }

  public void setName(String name) {
    this.name = name;
  }

  public Instant getCreatedAt() {
    return createdAt;
  }

  public void setCreatedAt(Instant createdAt) {
    this.createdAt = createdAt;
  }

  public String getRegion() {
    return region;
  }

  public void setRegion(String region) {
    this.region = region;
  }

  @Override
  public String toString() {
    return "Bucket{"
        + "name='"
        + name
        + '\''
        + ", createdAt="
        + createdAt
        + ", region='"
        + region
        + '\''
        + '}';
  }

  @Override
  public boolean equals(Object o) {
    if (this == o) return true;
    if (o == null || getClass() != o.getClass()) return false;
    Bucket bucket = (Bucket) o;
    return name != null ? name.equals(bucket.name) : bucket.name == null;
  }

  @Override
  public int hashCode() {
    return name != null ? name.hashCode() : 0;
  }

}
