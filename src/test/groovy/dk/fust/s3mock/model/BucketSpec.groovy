package dk.fust.s3mock.model

import spock.lang.Specification

class BucketSpec extends Specification {

  private static String region = 'eu-central-1'

  def "Bucket constructor should initialize with name"() {
    when:
      Bucket bucket = new Bucket("test-bucket", region)

    then:
      bucket.name == "test-bucket"
      bucket.region == region
      bucket.createdAt != null
  }

  def "Bucket constructor should initialize with name and region"() {
    when:
      Bucket bucket = new Bucket("test-bucket", "eu-west-1")

    then:
      bucket.name == "test-bucket"
      bucket.region == "eu-west-1"
      bucket.createdAt != null
  }

  def "Bucket equality should be based on name"() {
    given:
      Bucket bucket1 = new Bucket("test-bucket", region)
      Bucket bucket2 = new Bucket("test-bucket", region)
      Bucket bucket3 = new Bucket("other-bucket", region)

    expect:
      bucket1 == bucket2
      bucket1 != bucket3
  }

  def "Bucket hashCode should be consistent with equality"() {
    given:
      Bucket bucket1 = new Bucket("test-bucket", region)
      Bucket bucket2 = new Bucket("test-bucket", region)

    expect:
      bucket1.hashCode() == bucket2.hashCode()
  }

  def "Bucket should be serializable"() {
    given:
      Bucket bucket = new Bucket("test-bucket", "us-west-2")

    when:
      ByteArrayOutputStream baos = new ByteArrayOutputStream()
      ObjectOutputStream oos = new ObjectOutputStream(baos)
      oos.writeObject(bucket)
      oos.close()

      ByteArrayInputStream bais = new ByteArrayInputStream(baos.toByteArray())
      ObjectInputStream ois = new ObjectInputStream(bais)
      Bucket restored = (Bucket) ois.readObject()
      ois.close()

    then:
      restored.name == "test-bucket"
      restored.region == "us-west-2"
  }

  def "Bucket toString should contain name and region"() {
    given:
      Bucket bucket = new Bucket("test-bucket", "ap-south-1")

    when:
      String str = bucket.toString()

    then:
      str.contains("test-bucket")
      str.contains("ap-south-1")
  }

}
