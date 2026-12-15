package dk.fust.s3mock.controller

import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import spock.lang.Specification

class HealthControllerSpec extends Specification {

  private HealthController healthController
  private MockMvc mvc

  def setup() {
    healthController = new HealthController()
    mvc = MockMvcBuilders.standaloneSetup(healthController).build()
  }

  def "health should return 200 OK status"() {
    when:
      def result = mvc.perform(MockMvcRequestBuilders.get("/health"))
          .andReturn()

    then:
      result.response.status == 200
      result.response.contentAsString.contains("\"status\":\"UP\"")
  }

  def "ready should return 200 OK status"() {
    when:
      def result = mvc.perform(MockMvcRequestBuilders.get("/ready"))
          .andReturn()

    then:
      result.response.status == 200
      result.response.contentAsString.contains("\"status\":\"UP\"")
      result.response.contentAsString.contains("ready to accept requests")
  }
}
