package dk.fust.s3mock.stage6

import dk.fust.s3mock.service.BucketService
import dk.fust.s3mock.service.ObjectService
import dk.fust.s3mock.storage.FilesystemStorageProvider
import spock.lang.Specification
import spock.lang.TempDir

import java.nio.file.Path

class ComprehensiveIntegrationSpec extends Specification {

  @TempDir
  Path tempDir

  private FilesystemStorageProvider storageProvider
  private BucketService bucketService
  private ObjectService objectService

  private static String region = 'eu-central-1'

  def setup() {
    storageProvider = new FilesystemStorageProvider(tempDir.toString(), region)
    storageProvider.initialize()
    bucketService = new BucketService(storageProvider, region)
    objectService = new ObjectService(storageProvider, bucketService)
  }

  def "complete workflow: create bucket, upload file, copy file, list objects, delete"() {
    when:
      // Create bucket
      def bucket = bucketService.createBucket("test-bucket")

      // Upload file
      def eTag1 = objectService.putObject("test-bucket", "source.txt", new ByteArrayInputStream("source data".getBytes()), "text/plain")

      // Verify file exists
      def obj1 = objectService.getObject("test-bucket", "source.txt")

      // Copy file
      def eTag2 = objectService.copyObject("test-bucket/source.txt", "test-bucket", "copy.txt")

      // List all objects
      def allObjects = objectService.listObjects("test-bucket")

      // List with prefix
      def noPrefix = objectService.listObjects("test-bucket", "")

      // Delete files
      objectService.deleteObject("test-bucket", "source.txt")
      objectService.deleteObject("test-bucket", "copy.txt")

      // Verify empty
      def remainingObjects = objectService.listObjects("test-bucket")

    then:
      bucket.name == "test-bucket"
      eTag1 != null
      obj1.key == "source.txt"
      eTag2 != null
      allObjects.size() == 2
      noPrefix.size() == 2
      remainingObjects.isEmpty()
  }

  def "folder operations: create folder, add nested files, list by prefix"() {
    when:
      bucketService.createBucket("folders-bucket")

      // Create folder structure
      objectService.putObject("folders-bucket", "mydir/", new ByteArrayInputStream(new byte[0]), "application/x-directory")
      objectService.putObject("folders-bucket", "mydir/file1.txt", new ByteArrayInputStream("content1".getBytes()), "text/plain")
      objectService.putObject("folders-bucket", "mydir/file2.txt", new ByteArrayInputStream("content2".getBytes()), "text/plain")

      // Create other folder
      objectService.putObject("folders-bucket", "other/", new ByteArrayInputStream(new byte[0]), "application/x-directory")
      objectService.putObject("folders-bucket", "other/file3.txt", new ByteArrayInputStream("content3".getBytes()), "text/plain")

      // List root
      def rootObjects = objectService.listObjects("folders-bucket")

      // List by prefix
      def dirObjects = objectService.listObjects("folders-bucket", "mydir/")

    then:
      rootObjects.size() == 2  // Two folders
      dirObjects.size() == 3   // Folder + 2 files
      dirObjects.any { it.key == "mydir/" }
      dirObjects.any { it.key == "mydir/file1.txt" }
      dirObjects.any { it.key == "mydir/file2.txt" }
  }

  def "batch operations: multiple copies and deletes"() {
    when:
      bucketService.createBucket("batch-bucket")

      // Create multiple files
      (1..5).each { i ->
        objectService.putObject("batch-bucket", "file${i}.txt", new ByteArrayInputStream("content${i}".getBytes()), "text/plain")
      }

      // Copy first 3 files
      objectService.copyObject("batch-bucket/file1.txt", "batch-bucket", "copy1.txt")
      objectService.copyObject("batch-bucket/file2.txt", "batch-bucket", "copy2.txt")
      objectService.copyObject("batch-bucket/file3.txt", "batch-bucket", "copy3.txt")

      // Check total
      def allObjects = objectService.listObjects("batch-bucket")

      // Delete original files
      (1..5).each { i ->
        objectService.deleteObject("batch-bucket", "file${i}.txt")
      }

      // Check remaining
      def remaining = objectService.listObjects("batch-bucket")

    then:
      allObjects.size() == 8  // 5 originals + 3 copies
      remaining.size() == 3   // 3 copies left
  }

  def "cross-bucket operations"() {
    when:
      bucketService.createBucket("bucket1")
      bucketService.createBucket("bucket2")

      // Add file to bucket1
      objectService.putObject("bucket1", "original.txt", new ByteArrayInputStream("data".getBytes()), "text/plain")

      // Copy to bucket2
      def eTag = objectService.copyObject("bucket1/original.txt", "bucket2", "copied.txt")

      // Verify in both buckets
      def bucket1Objects = objectService.listObjects("bucket1")
      def bucket2Objects = objectService.listObjects("bucket2")

    then:
      eTag != null
      bucket1Objects.size() == 1
      bucket2Objects.size() == 1
      bucket1Objects[0].key == "original.txt"
      bucket2Objects[0].key == "copied.txt"
  }

  def "large batch operations stress test"() {
    when:
      bucketService.createBucket("stress-bucket")

      // Create many files
      (1..50).each { i ->
        objectService.putObject("stress-bucket", "file${i}.txt", new ByteArrayInputStream("data${i}".getBytes()), "text/plain")
      }

      // List all
      def allObjects = objectService.listObjects("stress-bucket")

      // Verify count
      def exists1 = objectService.objectExists("stress-bucket", "file1.txt")
      def exists50 = objectService.objectExists("stress-bucket", "file50.txt")
      def notExists = objectService.objectExists("stress-bucket", "file99.txt")

    then:
      allObjects.size() == 50
      exists1
      exists50
      !notExists
  }

  def "files with special characters in names"() {
    when:
      bucketService.createBucket("special-chars-bucket")

      // Create files with special names
      objectService.putObject("special-chars-bucket", "file with spaces.txt", new ByteArrayInputStream("content".getBytes()), "text/plain")
      objectService.putObject("special-chars-bucket", "file-with-dashes.txt", new ByteArrayInputStream("content".getBytes()), "text/plain")
      objectService.putObject("special-chars-bucket", "file_with_underscores.txt", new ByteArrayInputStream("content".getBytes()), "text/plain")

      // List and verify
      def objects = objectService.listObjects("special-chars-bucket")
      def exists1 = objectService.objectExists("special-chars-bucket", "file with spaces.txt")
      def exists2 = objectService.objectExists("special-chars-bucket", "file-with-dashes.txt")

    then:
      objects.size() == 3
      exists1
      exists2
  }

  def "deeply nested folder structure"() {
    when:
      bucketService.createBucket("deep-bucket")

      // Create deeply nested structure
      objectService.putObject("deep-bucket", "a/b/c/d/e/f/file.txt", new ByteArrayInputStream("deep".getBytes()), "text/plain")

      // List prefix to get the nested file
      def prefixed = objectService.listObjects("deep-bucket", "a/")

      // Check existence
      def exists = objectService.objectExists("deep-bucket", "a/b/c/d/e/f/file.txt")
      def notExists = objectService.objectExists("deep-bucket", "a/b/c/d/e/f/nonexistent.txt")

    then:
      prefixed.size() == 1
      exists
      !notExists
  }

  def "object overwrite preserves new content"() {
    when:
      bucketService.createBucket("overwrite-bucket")

      // Create initial file
      def eTag1 = objectService.putObject("overwrite-bucket", "document.txt", new ByteArrayInputStream("original content".getBytes()), "text/plain")

      // Overwrite file
      def eTag2 = objectService.putObject("overwrite-bucket", "document.txt", new ByteArrayInputStream("updated content".getBytes()), "text/plain")

      // Get the file
      def obj = objectService.getObject("overwrite-bucket", "document.txt")
      def data = objectService.getObjectData("overwrite-bucket", "document.txt")

    then:
      eTag1 != null
      eTag2 != null
      new String(data) == "updated content"
      obj.key == "document.txt"
  }

  def "complete folder hierarchy with deep nesting"() {
    when:
      bucketService.createBucket("hierarchy-bucket")

      // Create deeply nested structure
      objectService.putObject("hierarchy-bucket", "level1/", new ByteArrayInputStream(new byte[0]), "application/x-directory")
      objectService.putObject("hierarchy-bucket", "level1/level2/", new ByteArrayInputStream(new byte[0]), "application/x-directory")
      objectService.putObject("hierarchy-bucket", "level1/level2/level3/", new ByteArrayInputStream(new byte[0]), "application/x-directory")
      objectService.putObject("hierarchy-bucket", "level1/level2/level3/file.txt", new ByteArrayInputStream("deep content".getBytes()), "text/plain")

      // List at root
      def root = objectService.listObjects("hierarchy-bucket")

      // List with prefix to get nested items
      def level1Items = objectService.listObjects("hierarchy-bucket", "level1/")
      def deepFile = objectService.listObjects("hierarchy-bucket", "level1/level2/level3/")

    then:
      root.size() == 1  // Just level1/
      level1Items.size() == 4  // All items under level1/
      deepFile.size() == 2  // level3/ and file.txt
      deepFile.any { it.getKey() == "level1/level2/level3/file.txt" }
  }

  def "copy object between buckets multiple times"() {
    when:
      bucketService.createBucket("source-bucket")
      bucketService.createBucket("dest-bucket")

      // Add files to source
      objectService.putObject("source-bucket", "original.txt", new ByteArrayInputStream("content".getBytes()), "text/plain")

      // Copy multiple times
      (1..3).each { i ->
        objectService.copyObject("source-bucket/original.txt", "dest-bucket", "copy${i}.txt")
      }

      // Verify all copies exist
      def allInDest = objectService.listObjects("dest-bucket")

    then:
      allInDest.size() == 3
      allInDest.every { it.getMetadata().getContentType() == "text/plain" }
  }

}
