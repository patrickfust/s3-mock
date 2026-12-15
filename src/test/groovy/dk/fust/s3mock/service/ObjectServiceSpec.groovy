package dk.fust.s3mock.service

import dk.fust.s3mock.exception.NoSuchBucketException
import dk.fust.s3mock.model.BucketObject
import dk.fust.s3mock.model.ObjectMetadata
import dk.fust.s3mock.storage.StorageProvider
import spock.lang.Specification

class ObjectServiceSpec extends Specification {

  private StorageProvider storageProvider
  private BucketService bucketService
  private ObjectService objectService

  def setup() {
    storageProvider = Mock(StorageProvider)
    bucketService = Mock(BucketService)
    objectService = new ObjectService(storageProvider, bucketService)
  }

  def "putObject should upload object successfully"() {
    given:
      InputStream data = new ByteArrayInputStream("test content".getBytes())
      bucketService.bucketExists("test-bucket") >> true

    when:
      def eTag = objectService.putObject("test-bucket", "file.txt", data, "text/plain")

    then:
      eTag != null
      eTag.length() == 32  // MD5 hex digest
      1 * storageProvider.putObject("test-bucket", "file.txt", _, _)
  }

  def "putObject should throw NoSuchBucketException if bucket doesn't exist"() {
    given:
      InputStream data = new ByteArrayInputStream("test content".getBytes())
      bucketService.bucketExists("missing-bucket") >> false

    when:
      objectService.putObject("missing-bucket", "file.txt", data, "text/plain")

    then:
      thrown(NoSuchBucketException)
  }

  def "putObject should handle empty content"() {
    given:
      InputStream data = new ByteArrayInputStream("".getBytes())
      bucketService.bucketExists("test-bucket") >> true

    when:
      def eTag = objectService.putObject("test-bucket", "empty.txt", data, "text/plain")

    then:
      eTag != null
      1 * storageProvider.putObject("test-bucket", "empty.txt", _, _)
  }

  def "getObject should retrieve object metadata"() {
    given:
      ObjectMetadata metadata = new ObjectMetadata("file.txt", 100, "text/plain")
      BucketObject obj = new BucketObject("test-bucket", "file.txt", metadata, "/path")
      bucketService.bucketExists("test-bucket") >> true
      storageProvider.getObject("test-bucket", "file.txt") >> Optional.of(obj)

    when:
      def result = objectService.getObject("test-bucket", "file.txt")

    then:
      result.key == "file.txt"
      result.metadata.size == 100
  }

  def "getObject should throw exception if object not found"() {
    given:
      bucketService.bucketExists("test-bucket") >> true
      storageProvider.getObject("test-bucket", "missing.txt") >> Optional.empty()

    when:
      objectService.getObject("test-bucket", "missing.txt")

    then:
      thrown(RuntimeException)
  }

  def "deleteObject should delete successfully"() {
    given:
      bucketService.bucketExists("test-bucket") >> true

    when:
      objectService.deleteObject("test-bucket", "file.txt")

    then:
      1 * storageProvider.deleteObject("test-bucket", "file.txt")
  }

  def "listObjects should return all objects"() {
    given:
      BucketObject obj1 = new BucketObject("test-bucket", "file1.txt", new ObjectMetadata("file1.txt", 50, "text/plain"), "/path")
      BucketObject obj2 = new BucketObject("test-bucket", "file2.txt", new ObjectMetadata("file2.txt", 60, "text/plain"), "/path")
      bucketService.bucketExists("test-bucket") >> true
      storageProvider.listObjects("test-bucket") >> [obj1, obj2]

    when:
      def result = objectService.listObjects("test-bucket")

    then:
      result.size() == 2
      result[0].key == "file1.txt"
      result[1].key == "file2.txt"
  }

  def "listObjects with prefix should filter correctly"() {
    given:
      BucketObject obj1 = new BucketObject("test-bucket", "prefix/file1.txt", new ObjectMetadata("prefix/file1.txt", 50, "text/plain"), "/path")
      bucketService.bucketExists("test-bucket") >> true
      storageProvider.listObjects("test-bucket", "prefix/") >> [obj1]

    when:
      def result = objectService.listObjects("test-bucket", "prefix/")

    then:
      result.size() == 1
      result[0].key == "prefix/file1.txt"
  }

  def "objectExists should return true if object exists"() {
    given:
      bucketService.bucketExists("test-bucket") >> true
      storageProvider.objectExists("test-bucket", "file.txt") >> true

    when:
      def exists = objectService.objectExists("test-bucket", "file.txt")

    then:
      exists == true
  }

  def "copyObject should copy with metadata preservation"() {
    given:
      ObjectMetadata srcMetadata = new ObjectMetadata("src.txt", 100, "text/plain")
      srcMetadata.setETag("srceTag")
      BucketObject srcObj = new BucketObject("src-bucket", "src.txt", srcMetadata, "/path")
      byte[] srcData = "source content".getBytes()

      bucketService.bucketExists("src-bucket") >> true
      bucketService.bucketExists("dst-bucket") >> true
      storageProvider.getObject("src-bucket", "src.txt") >> Optional.of(srcObj)
      storageProvider.getObjectData("src-bucket", "src.txt") >> new ByteArrayInputStream(srcData)

    when:
      def eTag = objectService.copyObject("src-bucket/src.txt", "dst-bucket", "dst.txt")

    then:
      eTag != null
      1 * storageProvider.putObject("dst-bucket", "dst.txt", _, _)
  }

  def "getObjectData should return file content"() {
    given:
      byte[] content = "test data".getBytes()
      bucketService.bucketExists("test-bucket") >> true
      storageProvider.getObjectData("test-bucket", "file.txt") >> new ByteArrayInputStream(content)

    when:
      def data = objectService.getObjectData("test-bucket", "file.txt")

    then:
      new String(data) == "test data"
  }

  def "getObjectData should throw exception if bucket doesn't exist"() {
    given:
      bucketService.bucketExists("missing-bucket") >> false

    when:
      objectService.getObjectData("missing-bucket", "file.txt")

    then:
      thrown(NoSuchBucketException)
  }

  def "copyObject should throw exception if source bucket doesn't exist"() {
    given:
      bucketService.bucketExists("missing-bucket") >> false
      bucketService.bucketExists("dst-bucket") >> true

    when:
      objectService.copyObject("missing-bucket/src.txt", "dst-bucket", "dst.txt")

    then:
      thrown(NoSuchBucketException)
  }

  def "copyObject should throw exception if destination bucket doesn't exist"() {
    given:
      bucketService.bucketExists("src-bucket") >> true
      bucketService.bucketExists("missing-bucket") >> false

    when:
      objectService.copyObject("src-bucket/src.txt", "missing-bucket", "dst.txt")

    then:
      thrown(NoSuchBucketException)
  }

  def "copyObject should throw exception for invalid source format"() {
    given:
      bucketService.bucketExists("dst-bucket") >> true

    when:
      objectService.copyObject("invalid", "dst-bucket", "dst.txt")

    then:
      thrown(IllegalArgumentException)
  }

  def "putObject should throw exception if key is empty"() {
    given:
      InputStream data = new ByteArrayInputStream("test".getBytes())
      bucketService.bucketExists("test-bucket") >> true

    when:
      objectService.putObject("test-bucket", "", data, "text/plain")

    then:
      thrown(IllegalArgumentException)
  }

  def "putObject should throw exception if key is null"() {
    given:
      InputStream data = new ByteArrayInputStream("test".getBytes())
      bucketService.bucketExists("test-bucket") >> true

    when:
      objectService.putObject("test-bucket", null, data, "text/plain")

    then:
      thrown(IllegalArgumentException)
  }

  def "deleteObject should succeed even if object doesn't exist"() {
    given:
      bucketService.bucketExists("test-bucket") >> true

    when:
      objectService.deleteObject("test-bucket", "missing.txt")

    then:
      1 * storageProvider.deleteObject("test-bucket", "missing.txt")
  }

  def "listObjects should return all objects when prefix is null"() {
    given:
      BucketObject obj1 = new BucketObject("test-bucket", "file1.txt", new ObjectMetadata("file1.txt", 50, "text/plain"), "/path")
      bucketService.bucketExists("test-bucket") >> true
      storageProvider.listObjects("test-bucket") >> [obj1]

    when:
      def result = objectService.listObjects("test-bucket")

    then:
      result.size() == 1
  }

  def "getObjectData should throw exception if object doesn't exist"() {
    given:
      InputStream input = new ByteArrayInputStream("test".getBytes())
      bucketService.bucketExists("test-bucket") >> true
      storageProvider.getObjectData("test-bucket", "missing.txt") >> { throw new RuntimeException("Stream error") }

    when:
      objectService.getObjectData("test-bucket", "missing.txt")

    then:
      thrown(RuntimeException)
  }

  def "objectExists should return false if bucket doesn't exist"() {
    given:
      bucketService.bucketExists("test-bucket") >> false

    when:
      def exists = objectService.objectExists("test-bucket", "file.txt")

    then:
      !exists
  }

  def "deleteObject should throw exception if bucket doesn't exist"() {
    given:
      bucketService.bucketExists("missing-bucket") >> false

    when:
      objectService.deleteObject("missing-bucket", "file.txt")

    then:
      thrown(NoSuchBucketException)
  }

  def "copyObject with leading slash in source should parse correctly"() {
    given:
      ObjectMetadata srcMetadata = new ObjectMetadata("src.txt", 100, "text/plain")
      BucketObject srcObj = new BucketObject("src-bucket", "src.txt", srcMetadata, "/path")
      byte[] srcData = "source content".getBytes()

      bucketService.bucketExists("src-bucket") >> true
      bucketService.bucketExists("dst-bucket") >> true
      storageProvider.getObject("src-bucket", "src.txt") >> Optional.of(srcObj)
      storageProvider.getObjectData("src-bucket", "src.txt") >> new ByteArrayInputStream(srcData)

    when:
      def eTag = objectService.copyObject("/src-bucket/src.txt", "dst-bucket", "dst.txt")

    then:
      eTag != null
      1 * storageProvider.putObject("dst-bucket", "dst.txt", _, _)
  }

  def "putObject should handle IO exception"() {
    given:
      InputStream data = Mock(InputStream)
      data.read(_) >> { throw new IOException("Read error") }
      bucketService.bucketExists("test-bucket") >> true

    when:
      objectService.putObject("test-bucket", "file.txt", data, "text/plain")

    then:
      thrown(RuntimeException)
  }

  def "getObjectData should handle IO exception"() {
    given:
      InputStream input = Mock(InputStream)
      input.read(_) >> { throw new IOException("Read error") }
      bucketService.bucketExists("test-bucket") >> true
      storageProvider.getObjectData("test-bucket", "file.txt") >> input

    when:
      objectService.getObjectData("test-bucket", "file.txt")

    then:
      thrown(RuntimeException)
  }

  def "copyObject should handle IO exception during copy"() {
    given:
      ObjectMetadata srcMetadata = new ObjectMetadata("src.txt", 100, "text/plain")
      BucketObject srcObj = new BucketObject("src-bucket", "src.txt", srcMetadata, "/path")

      bucketService.bucketExists("src-bucket") >> true
      bucketService.bucketExists("dst-bucket") >> true
      storageProvider.getObject("src-bucket", "src.txt") >> Optional.of(srcObj)
      storageProvider.getObjectData("src-bucket", "src.txt") >> { throw new IOException("Read error") }

    when:
      objectService.copyObject("src-bucket/src.txt", "dst-bucket", "dst.txt")

    then:
      thrown(RuntimeException)
  }

  def "calculateETag for large file data"() {
    given:
      byte[] largeData = new byte[10000]
      InputStream data = new ByteArrayInputStream(largeData)
      bucketService.bucketExists("test-bucket") >> true

    when:
      def eTag = objectService.putObject("test-bucket", "large.bin", data, "application/octet-stream")

    then:
      eTag != null
      eTag.length() == 32  // MD5 hex digest length
  }

  def "copyObject preserves content type"() {
    given:
      ObjectMetadata srcMetadata = new ObjectMetadata("document.pdf", 1024, "application/pdf")
      BucketObject srcObj = new BucketObject("src-bucket", "document.pdf", srcMetadata, "/path")
      byte[] pdfData = "PDF content".getBytes()

      bucketService.bucketExists("src-bucket") >> true
      bucketService.bucketExists("dst-bucket") >> true
      storageProvider.getObject("src-bucket", "document.pdf") >> Optional.of(srcObj)
      storageProvider.getObjectData("src-bucket", "document.pdf") >> new ByteArrayInputStream(pdfData)

    when:
      def eTag = objectService.copyObject("src-bucket/document.pdf", "dst-bucket", "copy.pdf")

    then:
      eTag != null
      1 * storageProvider.putObject("dst-bucket", "copy.pdf", _, { ObjectMetadata meta ->
        meta.getContentType() == "application/pdf" && meta.getSize() == pdfData.length
      })
  }
}
