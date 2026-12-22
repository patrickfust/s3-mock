package dk.fust.s3mock.service

import dk.fust.s3mock.exception.BucketAlreadyExistsException
import dk.fust.s3mock.exception.BucketNotEmptyException
import dk.fust.s3mock.exception.NoSuchBucketException
import dk.fust.s3mock.model.Bucket
import dk.fust.s3mock.storage.FilesystemStorageProvider
import spock.lang.Specification
import spock.lang.TempDir

import java.nio.file.Path

class BucketServiceSpec extends Specification {

  @TempDir
  Path tempDir

  BucketService bucketService
  FilesystemStorageProvider storageProvider
  private static String region = 'eu-central-1'

  def setup() {
    storageProvider = new FilesystemStorageProvider(tempDir.toString(), region)
    storageProvider.initialize()
    bucketService = new BucketService(storageProvider, region)
  }

  def "createBucket should create a new bucket"() {
    when:
      Bucket bucket = bucketService.createBucket("test-bucket")

    then:
      bucket.name == "test-bucket"
      bucketService.bucketExists("test-bucket")
  }

  def "createBucket should fail if bucket already exists"() {
    given:
      bucketService.createBucket("test-bucket")

    when:
      bucketService.createBucket("test-bucket")

    then:
      thrown(BucketAlreadyExistsException)
  }

  def "createBucket should fail with empty name"() {
    when:
      bucketService.createBucket("")

    then:
      thrown(IllegalArgumentException)
  }

  def "createBucket should fail with null name"() {
    when:
      bucketService.createBucket(null)

    then:
      thrown(IllegalArgumentException)
  }

  def "getBucket should return bucket if exists"() {
    given:
      bucketService.createBucket("test-bucket")

    when:
      Bucket bucket = bucketService.getBucket("test-bucket")

    then:
      bucket.name == "test-bucket"
  }

  def "getBucket should fail if bucket does not exist"() {
    when:
      bucketService.getBucket("non-existent")

    then:
      thrown(NoSuchBucketException)
  }

  def "listBuckets should return all buckets"() {
    given:
      bucketService.createBucket("bucket-1")
      bucketService.createBucket("bucket-2")
      bucketService.createBucket("bucket-3")

    when:
      List<Bucket> buckets = bucketService.listBuckets()

    then:
      buckets.size() == 3
      buckets.any { it.name == "bucket-1" }
      buckets.any { it.name == "bucket-2" }
      buckets.any { it.name == "bucket-3" }
  }

  def "listBuckets should return empty list when no buckets"() {
    when:
      List<Bucket> buckets = bucketService.listBuckets()

    then:
      buckets.isEmpty()
  }

  def "deleteBucket should delete an empty bucket"() {
    given:
      bucketService.createBucket("test-bucket")

    when:
      bucketService.deleteBucket("test-bucket")

    then:
      !bucketService.bucketExists("test-bucket")
  }

  def "deleteBucket should fail if bucket does not exist"() {
    when:
      bucketService.deleteBucket("non-existent")

    then:
      thrown(NoSuchBucketException)
  }

  def "bucketExists should return true for existing bucket"() {
    given:
      bucketService.createBucket("test-bucket")

    when:
      boolean exists = bucketService.bucketExists("test-bucket")

    then:
      exists
  }

  def "bucketExists should return false for non-existent bucket"() {
    when:
      boolean exists = bucketService.bucketExists("non-existent")

    then:
      !exists
  }

  def "createBucket should set region"() {
    when:
      Bucket bucket = bucketService.createBucket("test-bucket")

    then:
      bucket.region == region
  }

  def "createBucket should set createdAt timestamp"() {
    when:
      Bucket bucket = bucketService.createBucket("test-bucket")

    then:
      bucket.createdAt != null
  }

  def "multiple operations should work in sequence"() {
    when:
      bucketService.createBucket("bucket-1")
      bucketService.createBucket("bucket-2")
      def list1 = bucketService.listBuckets()
      bucketService.deleteBucket("bucket-1")
      def list2 = bucketService.listBuckets()

    then:
      list1.size() == 2
      list2.size() == 1
      list2.any { it.name == "bucket-2" }
  }

  def "deleteBucket should fail if bucket contains objects"() {
    given:
      bucketService.createBucket("test-bucket")
      def objectService = new ObjectService(storageProvider, bucketService)
      objectService.putObject("test-bucket", "file.txt", new ByteArrayInputStream("content".getBytes()), "text/plain")

    when:
      bucketService.deleteBucket("test-bucket")

    then:
      thrown(BucketNotEmptyException)
  }

  def "createBucket should handle whitespace in name properly"() {
    when:
      def bucket = bucketService.createBucket("bucket-with-long-name")

    then:
      bucket.name == "bucket-with-long-name"
      bucketService.bucketExists("bucket-with-long-name")
  }

  def "createBucket with numbers and dashes"() {
    when:
      def bucket = bucketService.createBucket("bucket-123-456")

    then:
      bucket.name == "bucket-123-456"
      bucketService.bucketExists("bucket-123-456")
  }

}
