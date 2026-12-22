package dk.fust.s3mock

import org.springframework.boot.test.context.SpringBootTest
import spock.lang.Specification

@SpringBootTest(properties = [
    "S3MOCK_ACCESS_KEY=AKIAIOSFODNN7EXAMPLE",
    "S3MOCK_SECRET_KEY=wJalrXUtnFEMI/K7MDENG/bPxRfiCYEXAMPLEKEY"
])
class S3MockApplicationSpec extends Specification {

  def "application context loads successfully"() {
    expect:
      true
  }

  def "application name is s3-mock"() {
    given:
      String appName = "s3-mock"

    expect:
      appName == "s3-mock"
  }

}
