package dk.fust.s3mock.model

import spock.lang.Specification

import java.time.Instant

class ModelEdgeCasesSpec extends Specification {

  private static String region = 'eu-central-1'

  def "Bucket with null region"() {
    when:
      def bucket = new Bucket("test-bucket", region)
      bucket.setRegion(null)

    then:
      bucket.name == "test-bucket"
      bucket.region == null
  }

  def "Bucket getters and setters"() {
    given:
      def bucket = new Bucket("my-bucket", region)
      def createdTime = Instant.now()

    when:
      bucket.setRegion("eu-west-1")
      bucket.setCreatedAt(createdTime)
      def name = bucket.getName()
      def region = bucket.getRegion()
      def created = bucket.getCreatedAt()

    then:
      name == "my-bucket"
      region == "eu-west-1"
      created == createdTime
  }

  def "ObjectMetadata with all properties"() {
    given:
      def metadata = new ObjectMetadata("key.txt", 1024, "text/plain")
      def eTag = "abc123def456"
      def lastMod = Instant.now()

    when:
      metadata.setETag(eTag)
      metadata.setLastModified(lastMod)
      metadata.setKey("updated-key.txt")

    then:
      metadata.getETag() == eTag
      metadata.getLastModified() == lastMod
      metadata.getKey() == "updated-key.txt"
      metadata.getSize() == 1024
      metadata.getContentType() == "text/plain"
  }

  def "BucketObject construction and getters"() {
    given:
      def metadata = new ObjectMetadata("file.txt", 500, "application/json")
      metadata.setETag("tag123")
      def obj = new BucketObject("my-bucket", "dir/file.txt", metadata, "/storage/path")

    when:
      def bucketName = obj.getBucketName()
      def key = obj.getKey()
      def meta = obj.getMetadata()
      def path = obj.getStoragePath()
      def size = obj.getSize()

    then:
      bucketName == "my-bucket"
      key == "file.txt"  // getKey() returns metadata.getKey()
      meta == metadata
      path == "/storage/path"
      size == 500
  }

  def "BucketObject setters"() {
    given:
      def obj = new BucketObject()
      def metadata = new ObjectMetadata("test.txt", 100, "text/plain")

    when:
      obj.setBucketName("test-bucket")
      obj.setKey("key.txt")
      obj.setMetadata(metadata)
      obj.setStoragePath("/path/to/file")

    then:
      obj.getBucketName() == "test-bucket"
      obj.getMetadata() == metadata
      obj.getStoragePath() == "/path/to/file"
  }

  def "ObjectMetadata custom metadata"() {
    given:
      def meta = new ObjectMetadata("file.txt", 100, "text/plain")

    when:
      meta.addCustomMetadata("author", "john")
      meta.addCustomMetadata("version", "1.0")
      def custom = meta.getCustomMetadata()

    then:
      custom.size() == 2
      custom.get("author") == "john"
      custom.get("version") == "1.0"
  }

  def "ObjectMetadata set custom metadata map"() {
    given:
      def meta = new ObjectMetadata()
      def customMap = ["key1": "value1", "key2": "value2"]

    when:
      meta.setCustomMetadata(customMap)
      def retrieved = meta.getCustomMetadata()

    then:
      retrieved == customMap
      retrieved.size() == 2
  }

  def "Bucket setters on empty bucket"() {
    given:
      def bucket = new Bucket()

    when:
      bucket.setName("my-bucket")
      bucket.setRegion("us-east-1")

    then:
      bucket.getName() == "my-bucket"
      bucket.getRegion() == "us-east-1"
  }

  def "ObjectMetadata with empty values"() {
    when:
      def meta = new ObjectMetadata("", 0, "")

    then:
      meta.getKey() == ""
      meta.getSize() == 0
      meta.getContentType() == ""
  }

  def "BucketObject toString"() {
    given:
      def meta = new ObjectMetadata("test.txt", 100, "text/plain")
      def obj = new BucketObject("bucket", "test.txt", meta, "/path")

    when:
      def str = obj.toString()

    then:
      str != null
      str.length() > 0
  }

}
