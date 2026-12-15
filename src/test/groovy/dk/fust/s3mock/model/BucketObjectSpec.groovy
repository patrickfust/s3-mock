package dk.fust.s3mock.model

import spock.lang.Specification

class BucketObjectSpec extends Specification {

  def "BucketObject constructor should initialize fields"() {
    given:
      ObjectMetadata metadata = new ObjectMetadata("test-key", 1024, "text/plain")

    when:
      BucketObject obj = new BucketObject("test-bucket", "test-key", metadata, "/path/to/file")

    then:
      obj.bucketName == "test-bucket"
      obj.key == "test-key"
      obj.metadata == metadata
      obj.storagePath == "/path/to/file"
  }

  def "BucketObject should return metadata size"() {
    given:
      ObjectMetadata metadata = new ObjectMetadata("test-key", 2048, "text/plain")
      BucketObject obj = new BucketObject("test-bucket", "test-key", metadata, "/path")

    when:
      long size = obj.size

    then:
      size == 2048
  }

  def "BucketObject should return 0 size if metadata is null"() {
    given:
      BucketObject obj = new BucketObject("test-bucket", "test-key", null, "/path")

    when:
      long size = obj.size

    then:
      size == 0
  }

  def "BucketObject should allow setting and getting fields"() {
    given:
      BucketObject obj = new BucketObject()

    when:
      obj.bucketName = "new-bucket"
      obj.key = "new-key"
      obj.storagePath = "/new/path"

    then:
      obj.bucketName == "new-bucket"
      obj.key == "new-key"
      obj.storagePath == "/new/path"
  }

  def "BucketObject should be serializable"() {
    given:
      ObjectMetadata metadata = new ObjectMetadata("test-key", 1024, "text/plain")
      BucketObject obj = new BucketObject("test-bucket", "test-key", metadata, "/path/to/file")

    when:
      ByteArrayOutputStream baos = new ByteArrayOutputStream()
      ObjectOutputStream oos = new ObjectOutputStream(baos)
      oos.writeObject(obj)
      oos.close()

      ByteArrayInputStream bais = new ByteArrayInputStream(baos.toByteArray())
      ObjectInputStream ois = new ObjectInputStream(bais)
      BucketObject restored = (BucketObject) ois.readObject()
      ois.close()

    then:
      restored.bucketName == "test-bucket"
      restored.key == "test-key"
      restored.storagePath == "/path/to/file"
      restored.size == 1024
  }

  def "BucketObject toString should contain bucket name and key"() {
    given:
      ObjectMetadata metadata = new ObjectMetadata("test-key", 1024, "text/plain")
      BucketObject obj = new BucketObject("test-bucket", "test-key", metadata, "/path")

    when:
      String str = obj.toString()

    then:
      str.contains("test-bucket")
      str.contains("test-key")
  }

}
