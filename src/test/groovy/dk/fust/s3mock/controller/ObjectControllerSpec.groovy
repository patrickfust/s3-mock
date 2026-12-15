package dk.fust.s3mock.controller

import dk.fust.s3mock.model.BucketObject
import dk.fust.s3mock.model.ObjectMetadata
import dk.fust.s3mock.service.ObjectService
import jakarta.servlet.ServletInputStream
import jakarta.servlet.http.HttpServletRequest
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import spock.lang.Specification

class ObjectControllerSpec extends Specification {

  private ObjectService objectService
  private ObjectController objectController
  private MockMvc mvc

  def setup() {
    objectService = Mock(ObjectService)
    objectController = new ObjectController(objectService)
    mvc = MockMvcBuilders.standaloneSetup(objectController).build()
  }

  def "getObject should return file content"() {
    given:
      ObjectMetadata metadata = new ObjectMetadata("file.txt", 11, "text/plain")
      BucketObject obj = new BucketObject("test-bucket", "file.txt", metadata, "/path")
      byte[] fileData = "test data".getBytes()
      objectService.getObject("test-bucket", "file.txt") >> obj
      objectService.getObjectData("test-bucket", "file.txt") >> fileData

    when:
      def request = Mock(HttpServletRequest)
      request.getRequestURI() >> "/test-bucket/file.txt"
      def result = objectController.getObject("test-bucket", null, request)

    then:
      result.statusCode.value() == 200
      result.body == fileData
      result.headers.getFirst("Content-Type") == "text/plain"
  }

  def "getObject with folder path should list folder contents"() {
    given:
      BucketObject bucket = new BucketObject("test-bucket", "myfolder/", new ObjectMetadata("myfolder/", 0, "application/x-directory"), "/path")
      BucketObject file1 = new BucketObject("test-bucket", "myfolder/file1.txt", new ObjectMetadata("myfolder/file1.txt", 50, "text/plain"), "/path")
      BucketObject file2 = new BucketObject("test-bucket", "myfolder/file2.txt", new ObjectMetadata("myfolder/file2.txt", 60, "text/plain"), "/path")
      objectService.listObjects("test-bucket", "myfolder/", _) >> [bucket, file1, file2]

    when:
      def request = Mock(HttpServletRequest)
      request.getRequestURI() >> "/test-bucket/myfolder/"
      def result = objectController.getObject("test-bucket", null, request)

    then:
      result.statusCode.value() == 200
      result.headers.getFirst("Content-Type") == "application/xml"
      result.body.contains("myfolder/")
      result.body.contains("myfolder/file1.txt")
      result.body.contains("myfolder/file2.txt")
      result.body.contains("ListBucketResult")
  }

  def "listFolder should not include root files in folder listing"() {
    given:
      // Root level files (should NOT appear in myfolder/ listing)
      BucketObject rootFile1 = new BucketObject("test-bucket", "root-file1.txt", new ObjectMetadata("root-file1.txt", 20, "text/plain"), "/path")
      BucketObject rootFile2 = new BucketObject("test-bucket", "root-file2.txt", new ObjectMetadata("root-file2.txt", 20, "text/plain"), "/path")
      // Folder and its files (SHOULD appear)
      BucketObject folderObj = new BucketObject("test-bucket", "myfolder/", new ObjectMetadata("myfolder/", 0, "application/x-directory"), "/path")
      BucketObject folderFile1 = new BucketObject("test-bucket", "myfolder/file1.txt", new ObjectMetadata("myfolder/file1.txt", 50, "text/plain"), "/path")
      BucketObject folderFile2 = new BucketObject("test-bucket", "myfolder/file2.txt", new ObjectMetadata("myfolder/file2.txt", 60, "text/plain"), "/path")
      // Different folder (should NOT appear)
      BucketObject otherFolder = new BucketObject("test-bucket", "otherfolder/", new ObjectMetadata("otherfolder/", 0, "application/x-directory"), "/path")
      BucketObject otherFile = new BucketObject("test-bucket", "otherfolder/other.txt", new ObjectMetadata("otherfolder/other.txt", 70, "text/plain"), "/path")

      // When listing myfolder/, only return its contents
      objectService.listObjects("test-bucket", "myfolder/", _) >> [folderObj, folderFile1, folderFile2]

    when:
      def request = Mock(HttpServletRequest)
      request.getRequestURI() >> "/test-bucket/myfolder/"
      def result = objectController.getObject("test-bucket", null, request)

    then:
      result.statusCode.value() == 200
      result.body.contains("<Prefix>myfolder/</Prefix>")
      // Folder contents SHOULD be there
      result.body.contains("<Key>myfolder/</Key>")
      result.body.contains("<Key>myfolder/file1.txt</Key>")
      result.body.contains("<Key>myfolder/file2.txt</Key>")
      // Root files should NOT be there
      !result.body.contains("root-file1.txt")
      !result.body.contains("root-file2.txt")
      // Other folder should NOT be there
      !result.body.contains("otherfolder/")
      !result.body.contains("otherfolder/other.txt")
  }

  def "deleteObject should delete a file"() {
    when:
      def request = Mock(HttpServletRequest)
      request.getRequestURI() >> "/test-bucket/file.txt"
      def result = objectController.deleteObject("test-bucket", request)

    then:
      result.statusCode.value() == 204
      1 * objectService.deleteObject("test-bucket", "file.txt")
  }

  def "headObject should return metadata for existing object"() {
    given:
      ObjectMetadata metadata = new ObjectMetadata("file.txt", 100, "text/plain")
      BucketObject obj = new BucketObject("test-bucket", "file.txt", metadata, "/path")
      objectService.getObject("test-bucket", "file.txt") >> obj

    when:
      def request = Mock(HttpServletRequest)
      request.getRequestURI() >> "/test-bucket/file.txt"
      def result = objectController.headObject("test-bucket", request)

    then:
      result.statusCode.value() == 200
      result.headers.getFirst("Content-Type") == "text/plain"
      result.headers.getFirst("Content-Length") == "100"
  }

  def "getObject with URL-encoded folder name should work correctly"() {
    given:
      BucketObject folderObj = new BucketObject("test-bucket", "Ny mappe/", new ObjectMetadata("Ny mappe/", 0, "application/x-directory"), "/path")
      BucketObject file1 = new BucketObject("test-bucket", "Ny mappe/file1.txt", new ObjectMetadata("Ny mappe/file1.txt", 50, "text/plain"), "/path")
      objectService.listObjects("test-bucket", "Ny mappe/", _) >> [folderObj, file1]

    when:
      def request = Mock(HttpServletRequest)
      request.getRequestURI() >> "/test-bucket/Ny%20mappe/"
      def result = objectController.getObject("test-bucket", null, request)

    then:
      result.statusCode.value() == 200
      result.body.contains("Ny mappe/")
      result.body.contains("Ny mappe/file1.txt")
      result.body.contains("<Prefix>Ny mappe/</Prefix>")
  }

  def "getObject should handle nested folder paths correctly"() {
    given:
      BucketObject subfolder = new BucketObject("test-bucket", "parent/subfolder/", new ObjectMetadata("parent/subfolder/", 0, "application/x-directory"), "/path")
      BucketObject nestedFile = new BucketObject("test-bucket", "parent/subfolder/nested.txt", new ObjectMetadata("parent/subfolder/nested.txt", 100, "text/plain"), "/path")
      objectService.listObjects("test-bucket", "parent/subfolder/", _) >> [subfolder, nestedFile]

    when:
      def request = Mock(HttpServletRequest)
      request.getRequestURI() >> "/test-bucket/parent/subfolder/"
      def result = objectController.getObject("test-bucket", null, request)

    then:
      result.statusCode.value() == 200
      result.body.contains("parent/subfolder/")
      result.body.contains("parent/subfolder/nested.txt")
      result.body.contains("<Prefix>parent/subfolder/</Prefix>")
  }

  def "putObject should upload file successfully"() {
    given:
      objectService.putObject("test-bucket", "file.txt", _, "text/plain") >> "eTag123"
      def request = Mock(HttpServletRequest)
      request.getRequestURI() >> "/test-bucket/file.txt"
      def mockInputStream = Mock(ServletInputStream)
      mockInputStream.readAllBytes() >> "test data".getBytes()
      request.getInputStream() >> mockInputStream

    when:
      def result = objectController.putObject("test-bucket", request, "text/plain")

    then:
      result.statusCode.value() == 200
      result.headers.getFirst("ETag") == "eTag123"
  }

  def "headObject should return 200 with metadata headers"() {
    given:
      ObjectMetadata metadata = new ObjectMetadata("test.txt", 50, "application/pdf")
      metadata.setETag("hashvalue")
      BucketObject obj = new BucketObject("test-bucket", "test.txt", metadata, "/path")
      objectService.getObject("test-bucket", "test.txt") >> obj

    when:
      def request = Mock(HttpServletRequest)
      request.getRequestURI() >> "/test-bucket/test.txt"
      def result = objectController.headObject("test-bucket", request)

    then:
      result.statusCode.value() == 200
      result.headers.getFirst("Content-Type") == "application/pdf"
      result.headers.getFirst("Content-Length") == "50"
      result.headers.getFirst("ETag") == "hashvalue"
  }

  def "deleteObject with nested path should extract correct key"() {
    given:
      def request = Mock(HttpServletRequest)
      request.getRequestURI() >> "/test-bucket/path/to/file.txt"

    when:
      def result = objectController.deleteObject("test-bucket", request)

    then:
      result.statusCode.value() == 204
      1 * objectService.deleteObject("test-bucket", "path/to/file.txt")
  }

  def "getObject with file ending in slash should trigger folder listing"() {
    given:
      BucketObject folder = new BucketObject("test-bucket", "myfolder/", new ObjectMetadata("myfolder/", 0, "application/x-directory"), "/path")
      objectService.listObjects("test-bucket", "myfolder/", _) >> [folder]

    when:
      def request = Mock(HttpServletRequest)
      request.getRequestURI() >> "/test-bucket/myfolder/"
      def result = objectController.getObject("test-bucket", null, request)

    then:
      result.statusCode.value() == 200
      result.headers.getFirst("Content-Type") == "application/xml"
      result.body.contains("myfolder/")
  }

  def "copyObject with correct ETag in XML response"() {
    given:
      objectService.copyObject("src-bucket/file.txt", "dst-bucket", "file-copy.txt") >> "eTagABC123"

    when:
      def request = Mock(HttpServletRequest)
      request.getRequestURI() >> "/dst-bucket/file-copy.txt"
      def result = mvc.perform(MockMvcRequestBuilders.put("/dst-bucket/file-copy.txt")
          .header("x-amz-copy-source", "src-bucket/file.txt"))
          .andReturn()

    then:
      result.response.contentAsString.contains("eTagABC123")
      result.response.contentAsString.contains("CopyObjectResult")
  }

  def "getObject should include ETag header"() {
    given:
      ObjectMetadata metadata = new ObjectMetadata("file.txt", 50, "text/plain")
      metadata.setETag("eTag12345")
      BucketObject obj = new BucketObject("test-bucket", "file.txt", metadata, "/path")
      byte[] content = "file content".getBytes()
      objectService.getObject("test-bucket", "file.txt") >> obj
      objectService.getObjectData("test-bucket", "file.txt") >> content

    when:
      def request = Mock(HttpServletRequest)
      request.getRequestURI() >> "/test-bucket/file.txt"
      def result = objectController.getObject("test-bucket", null, request)

    then:
      result.statusCode.value() == 200
      result.headers.getFirst("ETag") == "eTag12345"
      result.body == content
  }

}
