package dk.fust.s3mock.controller

import dk.fust.s3mock.model.Bucket
import dk.fust.s3mock.model.BucketObject
import dk.fust.s3mock.model.ObjectMetadata
import dk.fust.s3mock.service.BucketService
import dk.fust.s3mock.service.ObjectService
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders
import org.springframework.test.web.servlet.result.MockMvcResultMatchers
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import spock.lang.Specification

class BucketControllerSpec extends Specification {

  private BucketService bucketService
  private ObjectService objectService
  private BucketController bucketController
  private MockMvc mvc
  private String region

  def setup() {
    region = 'eu-central-1'
    bucketService = Mock(BucketService)
    objectService = Mock(ObjectService)
    bucketController = new BucketController(bucketService, objectService)
    mvc = MockMvcBuilders.standaloneSetup(bucketController).build()
  }

  def "listBuckets should return all buckets"() {
    given:
      Bucket bucket1 = new Bucket("bucket-1", region)
      Bucket bucket2 = new Bucket("bucket-2", region)
      bucketService.listBuckets() >> [bucket1, bucket2]

    when:
      def result = mvc.perform(MockMvcRequestBuilders.get("/"))
        .andExpect(MockMvcResultMatchers.status().isOk())
        .andReturn()

    then:
      result.response.contentAsString.contains("bucket-1")
      result.response.contentAsString.contains("bucket-2")
      result.response.contentAsString.contains("ListAllMyBucketsResult")
  }

  def "listBuckets should return empty list if no buckets"() {
    given:
      bucketService.listBuckets() >> []

    when:
      def result = mvc.perform(MockMvcRequestBuilders.get("/"))
        .andExpect(MockMvcResultMatchers.status().isOk())
        .andReturn()

    then:
      result.response.contentAsString.contains("ListAllMyBucketsResult")
  }

  def "listObjects should list objects in bucket"() {
    given:
      Bucket bucket = new Bucket("test-bucket", region)
      BucketObject obj1 = new BucketObject("test-bucket", "file1.txt", new ObjectMetadata("file1.txt", 100, "text/plain"), "/path")
      BucketObject obj2 = new BucketObject("test-bucket", "file2.txt", new ObjectMetadata("file2.txt", 200, "text/plain"), "/path")
      bucketService.getBucket("test-bucket") >> bucket
      objectService.listObjects("test-bucket", _, _) >> [obj1, obj2]

    when:
      def result = mvc.perform(MockMvcRequestBuilders.get("/test-bucket"))
        .andExpect(MockMvcResultMatchers.status().isOk())
        .andReturn()

    then:
      result.response.contentAsString.contains("file1.txt")
      result.response.contentAsString.contains("file2.txt")
      result.response.contentAsString.contains("ListBucketResult")
  }

  def "listObjects with trailing slash should list objects in bucket"() {
    given:
      Bucket bucket = new Bucket("test-bucket", region)
      BucketObject obj1 = new BucketObject("test-bucket", "file1.txt", new ObjectMetadata("file1.txt", 100, "text/plain"), "/path")
      bucketService.getBucket("test-bucket") >> bucket
      objectService.listObjects("test-bucket", _, _) >> [obj1]

    when:
      def result = mvc.perform(MockMvcRequestBuilders.get("/test-bucket/"))
        .andExpect(MockMvcResultMatchers.status().isOk())
        .andReturn()

    then:
      result.response.contentAsString.contains("file1.txt")
  }

  def "listObjects should return empty list if bucket has no objects"() {
    given:
      Bucket bucket = new Bucket("test-bucket", region)
      bucketService.getBucket("test-bucket") >> bucket
      objectService.listObjects("test-bucket", _, _) >> []

    when:
      def result = mvc.perform(MockMvcRequestBuilders.get("/test-bucket"))
        .andExpect(MockMvcResultMatchers.status().isOk())
        .andReturn()

    then:
      result.response.contentAsString.contains("ListBucketResult")
  }

  def "getBucketLocation should return configured region without whitespace"() {
    given:
      bucketService.getBucket("test-bucket") >> new Bucket("test-bucket", region)

    when:
      def result = mvc.perform(MockMvcRequestBuilders.get("/test-bucket?location"))
        .andExpect(MockMvcResultMatchers.status().isOk())
        .andReturn()

    then:
      result.response.contentAsString ==
          '<?xml version="1.0" encoding="UTF-8"?><LocationConstraint xmlns="http://s3.amazonaws.com/doc/2006-03-01/">eu-central-1</LocationConstraint>'
      0 * objectService.listObjects(_, _, _)
  }

  def "createBucket should create a new bucket"() {
    when:
      mvc.perform(MockMvcRequestBuilders.put("/new-bucket"))
        .andExpect(MockMvcResultMatchers.status().isOk())

    then:
      1 * bucketService.createBucket("new-bucket")
  }

  def "createBucket with trailing slash should create a new bucket"() {
    when:
      mvc.perform(MockMvcRequestBuilders.put("/new-bucket/"))
        .andExpect(MockMvcResultMatchers.status().isOk())

    then:
      1 * bucketService.createBucket("new-bucket")
  }


  def "headBucket should return 200 if bucket exists"() {
    given:
      Bucket bucket = new Bucket("test-bucket", region)
      bucketService.getBucket("test-bucket") >> bucket

    when:
      mvc.perform(MockMvcRequestBuilders.head("/test-bucket"))
        .andExpect(MockMvcResultMatchers.status().isOk())

    then:
      1 * bucketService.getBucket("test-bucket")
  }

  def "headBucket with trailing slash should return 200 if bucket exists"() {
    given:
      Bucket bucket = new Bucket("test-bucket", region)
      bucketService.getBucket("test-bucket") >> bucket

    when:
      mvc.perform(MockMvcRequestBuilders.head("/test-bucket/"))
        .andExpect(MockMvcResultMatchers.status().isOk())

    then:
      1 * bucketService.getBucket("test-bucket")
  }

  def "deleteBucket should delete the bucket"() {
    when:
      mvc.perform(MockMvcRequestBuilders.delete("/test-bucket"))
        .andExpect(MockMvcResultMatchers.status().isNoContent())

    then:
      1 * bucketService.deleteBucket("test-bucket")
  }

  def "deleteBucket with trailing slash should delete the bucket"() {
    when:
      mvc.perform(MockMvcRequestBuilders.delete("/test-bucket/"))
        .andExpect(MockMvcResultMatchers.status().isNoContent())

    then:
      1 * bucketService.deleteBucket("test-bucket")
  }

  def "listBuckets XML should contain proper structure"() {
    given:
      Bucket bucket = new Bucket("my-bucket", region)
      bucketService.listBuckets() >> [bucket]

    when:
      def result = mvc.perform(MockMvcRequestBuilders.get("/"))
        .andExpect(MockMvcResultMatchers.status().isOk())
        .andReturn()

    then:
      result.response.contentAsString.contains("<?xml version=\"1.0\" encoding=\"UTF-8\"?>")
      result.response.contentAsString.contains("ListAllMyBucketsResult")
      result.response.contentAsString.contains("<Name>my-bucket</Name>")
  }

  def "listObjects XML should contain proper structure"() {
    given:
      Bucket bucket = new Bucket("test-bucket", region)
      ObjectMetadata metadata = new ObjectMetadata("file.txt", 100, "text/plain")
      BucketObject obj = new BucketObject("test-bucket", "file.txt", metadata, "/path")
      bucketService.getBucket("test-bucket") >> bucket
      objectService.listObjects("test-bucket", _, _) >> [obj]

    when:
      def result = mvc.perform(MockMvcRequestBuilders.get("/test-bucket"))
        .andExpect(MockMvcResultMatchers.status().isOk())
        .andReturn()

    then:
      result.response.contentAsString.contains("<?xml version=\"1.0\" encoding=\"UTF-8\"?>")
      result.response.contentAsString.contains("ListBucketResult")
      result.response.contentAsString.contains("<Prefix></Prefix>")
      result.response.contentAsString.contains("<Key>file.txt</Key>")
  }

  def "bucket names with hyphens should work"() {
    given:
      Bucket bucket = new Bucket("my-test-bucket", region)
      bucketService.getBucket("my-test-bucket") >> bucket
      objectService.listObjects("my-test-bucket", _, _) >> []

    when:
      def result = mvc.perform(MockMvcRequestBuilders.get("/my-test-bucket"))
        .andExpect(MockMvcResultMatchers.status().isOk())
        .andReturn()

    then:
      1 * bucketService.getBucket("my-test-bucket")
  }

  def "listObjects with prefix query parameter should filter"() {
    given:
      Bucket bucket = new Bucket("test-bucket", region)
      BucketObject obj = new BucketObject("test-bucket", "prefix/file.txt", new ObjectMetadata("prefix/file.txt", 100, "text/plain"), "/path")
      bucketService.getBucket("test-bucket") >> bucket
      objectService.listObjects("test-bucket", "prefix/", _) >> [obj]

    when:
      def result = mvc.perform(MockMvcRequestBuilders.get("/test-bucket?prefix=prefix/"))
        .andExpect(MockMvcResultMatchers.status().isOk())
        .andReturn()

    then:
      result.response.contentAsString.contains("<Prefix>prefix/</Prefix>")
      result.response.contentAsString.contains("prefix/file.txt")
  }

  def "listObjects with max-keys should work"() {
    given:
      Bucket bucket = new Bucket("test-bucket", region)
      BucketObject obj = new BucketObject("test-bucket", "file.txt", new ObjectMetadata("file.txt", 100, "text/plain"), "/path")
      bucketService.getBucket("test-bucket") >> bucket
      objectService.listObjects("test-bucket", _, _) >> [obj]

    when:
      def result = mvc.perform(MockMvcRequestBuilders.get("/test-bucket?max-keys=10"))
        .andExpect(MockMvcResultMatchers.status().isOk())
        .andReturn()

    then:
      result.response.contentAsString.contains("file.txt")
  }

  def "listObjects with delimiter should work"() {
    given:
      Bucket bucket = new Bucket("test-bucket", region)
      bucketService.getBucket("test-bucket") >> bucket
      objectService.listObjects("test-bucket", _, _) >> []

    when:
      def result = mvc.perform(MockMvcRequestBuilders.get("/test-bucket?delimiter=/"))
        .andExpect(MockMvcResultMatchers.status().isOk())
        .andReturn()

    then:
      result.response.contentAsString.contains("ListBucketResult")
  }

}
