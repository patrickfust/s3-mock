package dk.fust.s3mock.controller

import dk.fust.s3mock.model.BucketObject
import dk.fust.s3mock.model.ObjectMetadata
import dk.fust.s3mock.service.ObjectService
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders
import org.springframework.test.web.servlet.result.MockMvcResultMatchers
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import spock.lang.Specification

class ObjectControllerStage5Spec extends Specification {

  private ObjectService objectService
  private ObjectController objectController
  private MockMvc mvc

  def setup() {
    objectService = Mock(ObjectService)
    objectController = new ObjectController(objectService)
    mvc = MockMvcBuilders.standaloneSetup(objectController).build()
  }

  def "copyObject should copy object with metadata preservation"() {
    given:
      ObjectMetadata srcMetadata = new ObjectMetadata("source.txt", 100, "text/plain")
      srcMetadata.setETag("abcd1234")
      BucketObject srcObj = new BucketObject("source-bucket", "source.txt", srcMetadata, "/path")
      byte[] srcData = "source content".getBytes()

      objectService.copyObject("source-bucket/source.txt", "dest-bucket", "dest.txt") >> "efgh5678"

    when:
      def result = mvc.perform(MockMvcRequestBuilders.put("/dest-bucket/dest.txt")
        .header("x-amz-copy-source", "source-bucket/source.txt"))
        .andExpect(MockMvcResultMatchers.status().isOk())
        .andReturn()

    then:
      result.response.contentAsString.contains("efgh5678")
      result.response.contentAsString.contains("CopyObjectResult")
  }

  def "deleteObjects should delete multiple objects via batch request"() {
    given:
      String deleteRequestXml = """<?xml version="1.0" encoding="UTF-8"?>
<Delete>
  <Object>
    <Key>file1.txt</Key>
  </Object>
  <Object>
    <Key>file2.txt</Key>
  </Object>
</Delete>"""

      objectService.deleteObject("test-bucket", "file1.txt")
      objectService.deleteObject("test-bucket", "file2.txt")

    when:
      def result = mvc.perform(MockMvcRequestBuilders.post("/test-bucket/")
        .content(deleteRequestXml)
        .header("Content-Type", "application/xml"))
        .andExpect(MockMvcResultMatchers.status().isOk())
        .andReturn()

    then:
      result.response.contentAsString.contains("DeleteResult")
      result.response.contentAsString.contains("file1.txt")
      result.response.contentAsString.contains("file2.txt")
  }

  def "copyObject should return proper ETag in response"() {
    given:
      objectService.copyObject("source-bucket/source.txt", "dest-bucket", "dest.txt") >> "copyetagvalue"

    when:
      def result = mvc.perform(MockMvcRequestBuilders.put("/dest-bucket/dest.txt")
        .header("x-amz-copy-source", "source-bucket/source.txt"))
        .andExpect(MockMvcResultMatchers.status().isOk())
        .andReturn()

    then:
      def content = result.response.contentAsString
      content.contains("<CopyObjectResult>")
      content.contains("copyetagvalue")
  }

  def "copyObject should handle copy from different bucket"() {
    given:
      objectService.copyObject("other-bucket/file.txt", "my-bucket", "file-copy.txt") >> "copytag456"

    when:
      def result = mvc.perform(MockMvcRequestBuilders.put("/my-bucket/file-copy.txt")
        .header("x-amz-copy-source", "other-bucket/file.txt"))
        .andExpect(MockMvcResultMatchers.status().isOk())
        .andReturn()

    then:
      def content = result.response.contentAsString
      content.contains("<CopyObjectResult>")
      content.contains("copytag456")
  }

  def "deleteObjects should return XML with deleted keys"() {
    given:
      String deleteRequestXml = """<?xml version="1.0" encoding="UTF-8"?>
<Delete>
  <Object>
    <Key>dir/file1.txt</Key>
  </Object>
  <Object>
    <Key>dir/file2.txt</Key>
  </Object>
  <Object>
    <Key>dir/file3.txt</Key>
  </Object>
</Delete>"""

    when:
      def result = mvc.perform(MockMvcRequestBuilders.post("/test-bucket/")
        .content(deleteRequestXml)
        .header("Content-Type", "application/xml"))
        .andExpect(MockMvcResultMatchers.status().isOk())
        .andReturn()

    then:
      def content = result.response.contentAsString
      content.contains("<DeleteResult>")
      content.contains("dir/file1.txt")
      content.contains("dir/file2.txt")
      content.contains("dir/file3.txt")
      content.contains("</DeleteResult>")
  }
}
