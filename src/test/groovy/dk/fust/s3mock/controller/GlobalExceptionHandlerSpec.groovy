package dk.fust.s3mock.controller

import dk.fust.s3mock.exception.BucketAlreadyExistsException
import dk.fust.s3mock.exception.BucketNotEmptyException
import dk.fust.s3mock.exception.NoSuchBucketException
import org.springframework.http.ResponseEntity
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController
import spock.lang.Specification

class GlobalExceptionHandlerSpec extends Specification {

  private GlobalExceptionHandler exceptionHandler
  private TestExceptionThrowingController controller
  private MockMvc mvc

  def setup() {
    exceptionHandler = new GlobalExceptionHandler()
    controller = new TestExceptionThrowingController()
    mvc = MockMvcBuilders.standaloneSetup(controller).
        setControllerAdvice(exceptionHandler).build()
  }

  def "handleNoSuchBucketException should return 404"() {
    when:
      def result = mvc.perform(MockMvcRequestBuilders.get("/test/nosuchbucket"))
          .andReturn()

    then:
      result.response.status == 404
      result.response.contentAsString.contains("NoSuchBucket")
  }

  def "handleBucketAlreadyExistsException should return 409"() {
    when:
      def result = mvc.perform(MockMvcRequestBuilders.get("/test/bucketexists"))
          .andReturn()

    then:
      result.response.status == 409
      result.response.contentAsString.contains("BucketAlreadyOwnedByYou")
  }

  def "handleBucketNotEmptyException should return 409"() {
    when:
      def result = mvc.perform(MockMvcRequestBuilders.get("/test/bucketnotempty"))
          .andReturn()

    then:
      result.response.status == 409
      result.response.contentAsString.contains("BucketNotEmpty")
  }

  def "handleGenericException should return 500"() {
    when:
      def result = mvc.perform(MockMvcRequestBuilders.get("/test/generic"))
          .andReturn()

    then:
      result.response.status == 500
      result.response.contentAsString.contains("InternalError")
  }

  @RestController
  static class TestExceptionThrowingController {
    @GetMapping("/test/nosuchbucket")
    ResponseEntity<String> throwNoSuchBucket() {
      throw new NoSuchBucketException("test-bucket")
    }

    @GetMapping("/test/bucketexists")
    ResponseEntity<String> throwBucketExists() {
      throw new BucketAlreadyExistsException("test-bucket")
    }

    @GetMapping("/test/bucketnotempty")
    ResponseEntity<String> throwBucketNotEmpty() {
      throw new BucketNotEmptyException("test-bucket")
    }

    @GetMapping("/test/generic")
    ResponseEntity<String> throwGeneric() {
      throw new RuntimeException("Test error")
    }
  }
}
