package dk.fust.s3mock.filter

import dk.fust.s3mock.config.CredentialsConfig.Credential
import dk.fust.s3mock.config.CredentialsConfig.CredentialsList
import dk.fust.s3mock.config.CredentialsConfig.CredentialsProvider
import org.springframework.mock.web.MockFilterChain
import org.springframework.mock.web.MockHttpServletRequest
import org.springframework.mock.web.MockHttpServletResponse
import spock.lang.Specification

import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import java.nio.charset.StandardCharsets
import java.security.MessageDigest

class SigV4AuthenticationFilterSpec extends Specification {

  private static final String ACCESS_KEY = "test-access"
  private static final String SECRET_KEY = "test-secret"
  private static final String AMZ_DATE = "20261202T071623Z"
  private static final String DATE = "20261202"
  private static final String PAYLOAD_HASH =
      "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855"

  def "verifies CloudBerry object listing query signature"() {
    given:
    def credentials = new CredentialsList(credentials: [new Credential(ACCESS_KEY, SECRET_KEY)])
    def filter = new SigV4AuthenticationFilter(new CredentialsProvider(credentials, [:]))
    def request = new MockHttpServletRequest(
        method: "GET",
        requestURI: "/test-bucket/",
        queryString: "delimiter=/&max-keys=1000&prefix")
    request.addHeader("Host", "localhost")
    request.addHeader("User-Agent", "CloudBerry Explorer (1.4) (http://www.cloudberrylab.com/)")
    request.addHeader("x-amz-content-sha256", PAYLOAD_HASH)
    request.addHeader("x-amz-date", AMZ_DATE)
    request.addHeader("Authorization", authorizationHeader(signRequest()))
    def response = new MockHttpServletResponse()
    def chain = new MockFilterChain()

    when:
    filter.doFilter(request, response, chain)

    then:
    response.status == 200
    chain.request != null
  }

  private String signRequest() {
    String canonicalRequest =
        "GET\n" +
            "/test-bucket/\n" +
            "delimiter=%2F&max-keys=1000&prefix=\n" +
            "host:localhost\n" +
        "user-agent:CloudBerry Explorer (1.4) (http://www.cloudberrylab.com/)\n" +
        "x-amz-content-sha256:${PAYLOAD_HASH}\n" +
        "x-amz-date:${AMZ_DATE}\n" +
        "\n" +
        "host;user-agent;x-amz-content-sha256;x-amz-date\n" +
        PAYLOAD_HASH
    String scope = "${DATE}/us-east-1/s3/aws4_request"
    String stringToSign =
        "AWS4-HMAC-SHA256\n${AMZ_DATE}\n${scope}\n" +
            sha256Hex(canonicalRequest.getBytes(StandardCharsets.UTF_8))

    byte[] dateKey = hmac(("AWS4" + SECRET_KEY).getBytes(StandardCharsets.UTF_8), DATE)
    byte[] regionKey = hmac(dateKey, "us-east-1")
    byte[] serviceKey = hmac(regionKey, "s3")
    byte[] signingKey = hmac(serviceKey, "aws4_request")
    bytesToHex(hmac(signingKey, stringToSign))
  }

  private String authorizationHeader(String signature) {
    "AWS4-HMAC-SHA256 Credential=${ACCESS_KEY}/${DATE}/us-east-1/s3/aws4_request, " +
        "SignedHeaders=host;user-agent;x-amz-content-sha256;x-amz-date, Signature=${signature}"
  }

  private byte[] hmac(byte[] key, String data) {
    Mac mac = Mac.getInstance("HmacSHA256")
    mac.init(new SecretKeySpec(key, "HmacSHA256"))
    mac.doFinal(data.getBytes(StandardCharsets.UTF_8))
  }

  private String sha256Hex(byte[] data) {
    bytesToHex(MessageDigest.getInstance("SHA-256").digest(data))
  }

  private String bytesToHex(byte[] bytes) {
    bytes.collect { String.format("%02x", it) }.join()
  }
}
