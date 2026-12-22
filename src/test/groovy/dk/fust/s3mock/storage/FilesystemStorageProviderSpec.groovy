package dk.fust.s3mock.storage

import dk.fust.s3mock.model.Bucket
import dk.fust.s3mock.model.BucketObject
import dk.fust.s3mock.model.ObjectMetadata
import spock.lang.Specification
import spock.lang.TempDir

import java.nio.file.Files
import java.nio.file.Path

class FilesystemStorageProviderSpec extends Specification {

  @TempDir
  Path tempDir

  StorageProvider storageProvider

  String region

  def setup() {
    region = 'eu-central-1'
    storageProvider = new FilesystemStorageProvider(tempDir.toString(), region)
    storageProvider.initialize()
  }

  def "initialize should create buckets directory"() {
    expect:
      Files.exists(tempDir.resolve("buckets"))
  }

  def "createBucket should create a new bucket"() {
    given:
      Bucket bucket = new Bucket("test-bucket", region)

    when:
      storageProvider.createBucket(bucket)

    then:
      Files.isDirectory(tempDir.resolve("buckets").resolve("test-bucket"))
  }

  def "createBucket should fail if bucket already exists"() {
    given:
      Bucket bucket = new Bucket("test-bucket", region)
      storageProvider.createBucket(bucket)

    when:
      storageProvider.createBucket(bucket)

    then:
      thrown(RuntimeException)
  }

  def "getBucket should return bucket if it exists"() {
    given:
      Bucket bucket = new Bucket("test-bucket", region)
      storageProvider.createBucket(bucket)

    when:
      Optional<Bucket> result = storageProvider.getBucket("test-bucket")

    then:
      result.isPresent()
      result.get().getName() == "test-bucket"
  }

  def "getBucket should restore creation timestamp from metadata"() {
    given:
      Bucket bucket = new Bucket("test-bucket", region)
      storageProvider.createBucket(bucket)

    when:
      Optional<Bucket> result = storageProvider.getBucket("test-bucket")

    then:
      result.isPresent()
      result.get().createdAt == bucket.createdAt
  }

  def "getBucket should return empty if bucket does not exist"() {
    when:
      Optional<Bucket> result = storageProvider.getBucket("non-existent")

    then:
      !result.isPresent()
  }

  def "listBuckets should return all buckets"() {
    given:
      Bucket bucket1 = new Bucket("bucket-1", region)
      Bucket bucket2 = new Bucket("bucket-2", region)
      storageProvider.createBucket(bucket1)
      storageProvider.createBucket(bucket2)

    when:
      List<Bucket> buckets = storageProvider.listBuckets()

    then:
      buckets.size() == 2
      buckets.any { it.name == "bucket-1" }
      buckets.any { it.name == "bucket-2" }
  }

  def "listBuckets should return empty list if no buckets"() {
    when:
      List<Bucket> buckets = storageProvider.listBuckets()

    then:
      buckets.isEmpty()
  }

  def "bucketExists should return true for existing bucket"() {
    given:
      Bucket bucket = new Bucket("test-bucket", region)
      storageProvider.createBucket(bucket)

    when:
      boolean exists = storageProvider.bucketExists("test-bucket")

    then:
      exists
  }

  def "bucketExists should return false for non-existent bucket"() {
    when:
      boolean exists = storageProvider.bucketExists("non-existent")

    then:
      !exists
  }

  def "deleteBucket should delete an empty bucket"() {
    given:
      Bucket bucket = new Bucket("test-bucket", region)
      storageProvider.createBucket(bucket)

    when:
      storageProvider.deleteBucket("test-bucket")

    then:
      !Files.isDirectory(tempDir.resolve("buckets").resolve("test-bucket"))
  }

  def "deleteBucket should fail if bucket is not empty"() {
    given:
      Bucket bucket = new Bucket("test-bucket", region)
      storageProvider.createBucket(bucket)
      ObjectMetadata metadata = new ObjectMetadata("test-key", 100, "text/plain")
      InputStream data = new ByteArrayInputStream("test data".getBytes())
      storageProvider.putObject("test-bucket", "test-key", data, metadata)

    when:
      storageProvider.deleteBucket("test-bucket")

    then:
      thrown(RuntimeException)
  }

  def "deleteBucket should fail if bucket does not exist"() {
    when:
      storageProvider.deleteBucket("non-existent")

    then:
      thrown(RuntimeException)
  }

  def "putObject should store an object"() {
    given:
      Bucket bucket = new Bucket("test-bucket", region)
      storageProvider.createBucket(bucket)
      ObjectMetadata metadata = new ObjectMetadata("test-key", 0, "text/plain")
      byte[] data = "test data".getBytes()
      InputStream is = new ByteArrayInputStream(data)

    when:
      storageProvider.putObject("test-bucket", "test-key", is, metadata)

    then:
      Files.isRegularFile(tempDir.resolve("buckets").resolve("test-bucket").resolve("test-key"))
  }

  def "putObject should fail if bucket does not exist"() {
    given:
      ObjectMetadata metadata = new ObjectMetadata("test-key", 0, "text/plain")
      InputStream data = new ByteArrayInputStream("test data".getBytes())

    when:
      storageProvider.putObject("non-existent", "test-key", data, metadata)

    then:
      thrown(RuntimeException)
  }

  def "getObject should return object metadata if it exists"() {
    given:
      Bucket bucket = new Bucket("test-bucket", region)
      storageProvider.createBucket(bucket)
      ObjectMetadata metadata = new ObjectMetadata("test-key", 0, "text/plain")
      InputStream data = new ByteArrayInputStream("test data".getBytes())
      storageProvider.putObject("test-bucket", "test-key", data, metadata)

    when:
      Optional<BucketObject> result = storageProvider.getObject("test-bucket", "test-key")

    then:
      result.isPresent()
      result.get().getKey() == "test-key"
      result.get().getSize() == "test data".length()
  }

  def "getObject should return empty if object does not exist"() {
    given:
      Bucket bucket = new Bucket("test-bucket", region)
      storageProvider.createBucket(bucket)

    when:
      Optional<BucketObject> result = storageProvider.getObject("test-bucket", "non-existent")

    then:
      !result.isPresent()
  }

  def "getObjectData should return input stream with correct data"() {
    given:
      Bucket bucket = new Bucket("test-bucket", region)
      storageProvider.createBucket(bucket)
      String testData = "test data content"
      ObjectMetadata metadata = new ObjectMetadata("test-key", 0, "text/plain")
      InputStream data = new ByteArrayInputStream(testData.getBytes())
      storageProvider.putObject("test-bucket", "test-key", data, metadata)

    when:
      InputStream result = storageProvider.getObjectData("test-bucket", "test-key")
      String content = new String(result.getBytes())
      result.close()

    then:
      content == testData
  }

  def "getObjectData should fail if object does not exist"() {
    given:
      Bucket bucket = new Bucket("test-bucket", region)
      storageProvider.createBucket(bucket)

    when:
      storageProvider.getObjectData("test-bucket", "non-existent")

    then:
      thrown(RuntimeException)
  }

  def "deleteObject should delete an object"() {
    given:
      Bucket bucket = new Bucket("test-bucket", region)
      storageProvider.createBucket(bucket)
      ObjectMetadata metadata = new ObjectMetadata("test-key", 0, "text/plain")
      InputStream data = new ByteArrayInputStream("test data".getBytes())
      storageProvider.putObject("test-bucket", "test-key", data, metadata)

    when:
      storageProvider.deleteObject("test-bucket", "test-key")

    then:
      !Files.isRegularFile(tempDir.resolve("buckets").resolve("test-bucket").resolve("test-key"))
  }

  def "deleteObject should fail if object does not exist"() {
    given:
      Bucket bucket = new Bucket("test-bucket", region)
      storageProvider.createBucket(bucket)

    when:
      storageProvider.deleteObject("test-bucket", "non-existent")

    then:
      thrown(RuntimeException)
  }

  def "listObjects should return all objects in a bucket"() {
    given:
      Bucket bucket = new Bucket("test-bucket", region)
      storageProvider.createBucket(bucket)
      ObjectMetadata meta1 = new ObjectMetadata("key1", 0, "text/plain")
      ObjectMetadata meta2 = new ObjectMetadata("key2", 0, "text/plain")
      storageProvider.putObject("test-bucket", "key1", new ByteArrayInputStream("data1".getBytes()), meta1)
      storageProvider.putObject("test-bucket", "key2", new ByteArrayInputStream("data2".getBytes()), meta2)

    when:
      List<BucketObject> objects = storageProvider.listObjects("test-bucket")

    then:
      objects.size() == 2
      objects.any { it.key == "key1" }
      objects.any { it.key == "key2" }
  }

  def "listObjects should return empty list if bucket is empty"() {
    given:
      Bucket bucket = new Bucket("test-bucket", region)
      storageProvider.createBucket(bucket)

    when:
      List<BucketObject> objects = storageProvider.listObjects("test-bucket")

    then:
      objects.isEmpty()
  }

  def "listObjects with prefix should filter objects"() {
    given:
      Bucket bucket = new Bucket("test-bucket", region)
      storageProvider.createBucket(bucket)
      ObjectMetadata meta1 = new ObjectMetadata("prefix/key1", 0, "text/plain")
      ObjectMetadata meta2 = new ObjectMetadata("other/key2", 0, "text/plain")
      storageProvider.putObject("test-bucket", "prefix/key1", new ByteArrayInputStream("data1".getBytes()), meta1)
      storageProvider.putObject("test-bucket", "other/key2", new ByteArrayInputStream("data2".getBytes()), meta2)

    when:
      List<BucketObject> objects = storageProvider.listObjects("test-bucket", "prefix")

    then:
      objects.size() == 1
      objects[0].key == "prefix/key1"
  }

  def "objectExists should return true for existing object"() {
    given:
      Bucket bucket = new Bucket("test-bucket", region)
      storageProvider.createBucket(bucket)
      ObjectMetadata metadata = new ObjectMetadata("test-key", 0, "text/plain")
      InputStream data = new ByteArrayInputStream("test data".getBytes())
      storageProvider.putObject("test-bucket", "test-key", data, metadata)

    when:
      boolean exists = storageProvider.objectExists("test-bucket", "test-key")

    then:
      exists
  }

  def "objectExists should return false for non-existent object"() {
    given:
      Bucket bucket = new Bucket("test-bucket", region)
      storageProvider.createBucket(bucket)

    when:
      boolean exists = storageProvider.objectExists("test-bucket", "non-existent")

    then:
      !exists
  }

  def "listObjects performance: 1000 objects should list in reasonable time"() {
    given:
      Bucket bucket = new Bucket("test-bucket", region)
      storageProvider.createBucket(bucket)
      for (int i = 0; i < 1000; i++) {
        ObjectMetadata meta = new ObjectMetadata("key-${i}", 100, "text/plain")
        storageProvider.putObject("test-bucket", "key-${i}", new ByteArrayInputStream("data".getBytes()), meta)
      }

    when:
      long start = System.currentTimeMillis()
      List<BucketObject> objects = storageProvider.listObjects("test-bucket")
      long duration = System.currentTimeMillis() - start

    then:
      objects.size() == 1000
      duration < 1000  // Should complete in less than 1 second
  }

  def "listObjects without prefix should only show root-level files"() {
    given:
      Bucket bucket = new Bucket("test-bucket", region)
      storageProvider.createBucket(bucket)
      // Root-level files
      ObjectMetadata rootFile1 = new ObjectMetadata("root-file1.txt", 0, "text/plain")
      ObjectMetadata rootFile2 = new ObjectMetadata("root-file2.txt", 0, "text/plain")
      // Nested file
      ObjectMetadata nestedFile = new ObjectMetadata("folder/nested-file.txt", 0, "text/plain")
      storageProvider.putObject("test-bucket", "root-file1.txt", new ByteArrayInputStream("data1".getBytes()), rootFile1)
      storageProvider.putObject("test-bucket", "root-file2.txt", new ByteArrayInputStream("data2".getBytes()), rootFile2)
      storageProvider.putObject("test-bucket", "folder/nested-file.txt", new ByteArrayInputStream("data3".getBytes()), nestedFile)

    when:
      List<BucketObject> objects = storageProvider.listObjects("test-bucket")

    then:
      objects.size() == 2
      objects.any { it.key == "root-file1.txt" }
      objects.any { it.key == "root-file2.txt" }
      !objects.any { it.key == "folder/nested-file.txt" }
  }

  def "listObjects without prefix should only show root-level folders"() {
    given:
      Bucket bucket = new Bucket("test-bucket", region)
      storageProvider.createBucket(bucket)
      // Root-level folders
      ObjectMetadata folder1 = new ObjectMetadata("folder1/", 0, "application/x-directory")
      ObjectMetadata folder2 = new ObjectMetadata("folder2/", 0, "application/x-directory")
      // Nested folder
      ObjectMetadata nestedFolder = new ObjectMetadata("folder1/subfolder/", 0, "application/x-directory")
      storageProvider.putObject("test-bucket", "folder1/", new ByteArrayInputStream(new byte[0]), folder1)
      storageProvider.putObject("test-bucket", "folder2/", new ByteArrayInputStream(new byte[0]), folder2)
      storageProvider.putObject("test-bucket", "folder1/subfolder/", new ByteArrayInputStream(new byte[0]), nestedFolder)

    when:
      List<BucketObject> objects = storageProvider.listObjects("test-bucket")

    then:
      objects.size() == 2
      objects.any { it.key == "folder1/" }
      objects.any { it.key == "folder2/" }
      !objects.any { it.key == "folder1/subfolder/" }
  }

  def "listObjects with prefix should only show items matching prefix"() {
    given:
      Bucket bucket = new Bucket("test-bucket", region)
      storageProvider.createBucket(bucket)
      // Root-level files
      ObjectMetadata root = new ObjectMetadata("root.txt", 0, "text/plain")
      // Folder and its contents
      ObjectMetadata folder = new ObjectMetadata("myFolder/", 0, "application/x-directory")
      ObjectMetadata file1 = new ObjectMetadata("myFolder/file1.txt", 0, "text/plain")
      ObjectMetadata file2 = new ObjectMetadata("myFolder/file2.txt", 0, "text/plain")
      // Different folder
      ObjectMetadata otherFolder = new ObjectMetadata("otherFolder/", 0, "application/x-directory")
      ObjectMetadata file3 = new ObjectMetadata("otherFolder/file3.txt", 0, "text/plain")

      storageProvider.putObject("test-bucket", "root.txt", new ByteArrayInputStream("root".getBytes()), root)
      storageProvider.putObject("test-bucket", "myFolder/", new ByteArrayInputStream(new byte[0]), folder)
      storageProvider.putObject("test-bucket", "myFolder/file1.txt", new ByteArrayInputStream("file1".getBytes()), file1)
      storageProvider.putObject("test-bucket", "myFolder/file2.txt", new ByteArrayInputStream("file2".getBytes()), file2)
      storageProvider.putObject("test-bucket", "otherFolder/", new ByteArrayInputStream(new byte[0]), otherFolder)
      storageProvider.putObject("test-bucket", "otherFolder/file3.txt", new ByteArrayInputStream("file3".getBytes()), file3)

    when:
      List<BucketObject> objects = storageProvider.listObjects("test-bucket", "myFolder/")

    then:
      objects.size() == 3
      objects.any { it.key == "myFolder/" }
      objects.any { it.key == "myFolder/file1.txt" }
      objects.any { it.key == "myFolder/file2.txt" }
      !objects.any { it.key == "root.txt" }
      !objects.any { it.key == "otherFolder/" }
      !objects.any { it.key == "otherFolder/file3.txt" }
  }

  def "listObjects should not cross-contaminate between different folder prefixes"() {
    given:
      Bucket bucket = new Bucket("test-bucket", region)
      storageProvider.createBucket(bucket)
      // Root-level file (should not appear in folder listings)
      ObjectMetadata rootFile = new ObjectMetadata("root-file.txt", 0, "text/plain")
      // Folder 1 and its file
      ObjectMetadata folder1 = new ObjectMetadata("Ny mappe/", 0, "application/x-directory")
      ObjectMetadata file1 = new ObjectMetadata("Ny mappe/file_ny.txt", 0, "text/plain")
      // Folder 2 and its file
      ObjectMetadata folder2 = new ObjectMetadata("folder2/", 0, "application/x-directory")
      ObjectMetadata file2 = new ObjectMetadata("folder2/file_folder2.txt", 0, "text/plain")

      storageProvider.putObject("test-bucket", "root-file.txt", new ByteArrayInputStream("root".getBytes()), rootFile)
      storageProvider.putObject("test-bucket", "Ny mappe/", new ByteArrayInputStream(new byte[0]), folder1)
      storageProvider.putObject("test-bucket", "Ny mappe/file_ny.txt", new ByteArrayInputStream("content".getBytes()), file1)
      storageProvider.putObject("test-bucket", "folder2/", new ByteArrayInputStream(new byte[0]), folder2)
      storageProvider.putObject("test-bucket", "folder2/file_folder2.txt", new ByteArrayInputStream("content".getBytes()), file2)

    when:
      List<BucketObject> rootContents = storageProvider.listObjects("test-bucket")
      List<BucketObject> nyMappeContents = storageProvider.listObjects("test-bucket", "Ny mappe/")
      List<BucketObject> folder2Contents = storageProvider.listObjects("test-bucket", "folder2/")

    then:
      // Root listing - should only show root-level items
      rootContents.size() == 3
      rootContents.any { it.key == "root-file.txt" }
      rootContents.any { it.key == "Ny mappe/" }
      rootContents.any { it.key == "folder2/" }
      !rootContents.any { it.key == "Ny mappe/file_ny.txt" }
      !rootContents.any { it.key == "folder2/file_folder2.txt" }

      // Ny mappe listing - should only show its contents
      nyMappeContents.size() == 2
      nyMappeContents.any { it.key == "Ny mappe/" }
      nyMappeContents.any { it.key == "Ny mappe/file_ny.txt" }
      !nyMappeContents.any { it.key == "root-file.txt" }
      !nyMappeContents.any { it.key == "folder2/" }
      !nyMappeContents.any { it.key == "folder2/file_folder2.txt" }

      // Folder2 listing - should only show its contents
      folder2Contents.size() == 2
      folder2Contents.any { it.key == "folder2/" }
      folder2Contents.any { it.key == "folder2/file_folder2.txt" }
      !folder2Contents.any { it.key == "root-file.txt" }
      !folder2Contents.any { it.key == "Ny mappe/" }
      !folder2Contents.any { it.key == "Ny mappe/file_ny.txt" }
  }

  def "getObjectData should fail if bucket does not exist"() {
    when:
      storageProvider.getObjectData("non-existent", "file.txt")

    then:
      thrown(RuntimeException)
  }

  def "listObjects should return empty list if bucket does not exist"() {
    when:
      List<BucketObject> objects = storageProvider.listObjects("non-existent")

    then:
      objects.isEmpty()
  }

  def "listObjects with prefix should return empty list if bucket does not exist"() {
    when:
      List<BucketObject> objects = storageProvider.listObjects("non-existent", "prefix/")

    then:
      objects.isEmpty()
  }

  def "objectExists should return false if bucket does not exist"() {
    when:
      boolean exists = storageProvider.objectExists("non-existent", "file.txt")

    then:
      !exists
  }

  def "putObject should overwrite existing object"() {
    given:
      Bucket bucket = new Bucket("test-bucket", region)
      storageProvider.createBucket(bucket)
      ObjectMetadata meta1 = new ObjectMetadata("file.txt", 0, "text/plain")
      storageProvider.putObject("test-bucket", "file.txt", new ByteArrayInputStream("original".getBytes()), meta1)

    when:
      ObjectMetadata meta2 = new ObjectMetadata("file.txt", 0, "text/plain")
      storageProvider.putObject("test-bucket", "file.txt", new ByteArrayInputStream("updated".getBytes()), meta2)
      InputStream result = storageProvider.getObjectData("test-bucket", "file.txt")
      String content = new String(result.getBytes())

    then:
      content == "updated"
  }

}
