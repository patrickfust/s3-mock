package dk.fust.s3mock.model

import spock.lang.Specification

class ObjectMetadataSpec extends Specification {

  def "ObjectMetadata constructor should initialize fields"() {
    when:
      ObjectMetadata metadata = new ObjectMetadata("test-key", 1024, "text/plain")

    then:
      metadata.key == "test-key"
      metadata.size == 1024
      metadata.contentType == "text/plain"
      metadata.lastModified != null
      metadata.customMetadata.isEmpty()
  }

  def "ObjectMetadata should allow setting and getting fields"() {
    given:
      ObjectMetadata metadata = new ObjectMetadata()

    when:
      metadata.key = "new-key"
      metadata.size = 2048
      metadata.contentType = "application/json"
      metadata.eTag = "abc123"

    then:
      metadata.key == "new-key"
      metadata.size == 2048
      metadata.contentType == "application/json"
      metadata.eTag == "abc123"
  }

  def "ObjectMetadata should support custom metadata"() {
    given:
      ObjectMetadata metadata = new ObjectMetadata()

    when:
      metadata.addCustomMetadata("x-custom-key", "custom-value")
      metadata.addCustomMetadata("x-another-key", "another-value")

    then:
      metadata.customMetadata.size() == 2
      metadata.customMetadata["x-custom-key"] == "custom-value"
      metadata.customMetadata["x-another-key"] == "another-value"
  }

  def "ObjectMetadata should allow setting custom metadata map"() {
    given:
      ObjectMetadata metadata = new ObjectMetadata()
      Map<String, String> customMeta = new HashMap<>()
      customMeta.put("key1", "value1")
      customMeta.put("key2", "value2")

    when:
      metadata.customMetadata = customMeta

    then:
      metadata.customMetadata.size() == 2
      metadata.customMetadata["key1"] == "value1"
  }

  def "ObjectMetadata should handle null custom metadata"() {
    given:
      ObjectMetadata metadata = new ObjectMetadata()

    when:
      metadata.customMetadata = null

    then:
      metadata.customMetadata != null
      metadata.customMetadata.isEmpty()
  }

  def "ObjectMetadata should be serializable"() {
    given:
      ObjectMetadata metadata = new ObjectMetadata("test-key", 1024, "text/plain")
      metadata.eTag = "abc123"

    when:
      ByteArrayOutputStream baos = new ByteArrayOutputStream()
      ObjectOutputStream oos = new ObjectOutputStream(baos)
      oos.writeObject(metadata)
      oos.close()

      ByteArrayInputStream bais = new ByteArrayInputStream(baos.toByteArray())
      ObjectInputStream ois = new ObjectInputStream(bais)
      ObjectMetadata restored = (ObjectMetadata) ois.readObject()
      ois.close()

    then:
      restored.key == "test-key"
      restored.size == 1024
      restored.contentType == "text/plain"
      restored.eTag == "abc123"
  }

  def "ObjectMetadata toString should contain key and size"() {
    given:
      ObjectMetadata metadata = new ObjectMetadata("test-key", 2048, "application/pdf")

    when:
      String str = metadata.toString()

    then:
      str.contains("test-key")
      str.contains("2048")
  }

}
