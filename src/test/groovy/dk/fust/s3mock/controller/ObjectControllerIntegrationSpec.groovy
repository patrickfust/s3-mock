package dk.fust.s3mock.controller

import dk.fust.s3mock.util.SigV4Signer
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.test.web.servlet.MockMvc
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder
import org.springframework.test.web.servlet.setup.MockMvcBuilders
import org.springframework.web.context.WebApplicationContext
import spock.lang.Specification

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status

@SpringBootTest(properties = "s3mock.storage.path=\${java.io.tmpdir}/s3-mock-spock-\${random.uuid}")
class ObjectControllerIntegrationSpec extends Specification {

  private static final String ACCESS_KEY = "AKIAIOSFODNN7EXAMPLE"
  private static final String SECRET_KEY = "wJalrXUtnFEMI/K7MDENG/bPxRfiCYEXAMPLEKEY"
  private static final String HOST = "localhost:9000"

  @Autowired
  private WebApplicationContext webApplicationContext

  private MockMvc mvc
  private String bucket

  def setup() {
    mvc = MockMvcBuilders.webAppContextSetup(webApplicationContext).build()
    bucket = "integration-${UUID.randomUUID().toString().replace('-', '').take(12)}"
    putObject("/${bucket}/", "")
    putObject("/${bucket}/root-file1.txt", "root content 1")
    putObject("/${bucket}/root-file2.txt", "root content 2")
    putObject("/${bucket}/myfolder/", "")
    putObject("/${bucket}/myfolder/file1.txt", "folder file 1")
    putObject("/${bucket}/myfolder/file2.txt", "folder file 2")
    putObject("/${bucket}/otherfolder/file.txt", "other")
  }

  def "listing a folder excludes objects outside its prefix"() {
    when:
    def response = perform(get("/${bucket}/myfolder/"), "GET", "/${bucket}/myfolder/")
        .andExpect(status().isOk())
        .andReturn().response
    def xml = response.contentAsString

    then:
    response.contentType == "application/xml"
    xml.contains("<Prefix>myfolder/</Prefix>")
    xml.contains("<Key>myfolder/</Key>")
    xml.contains("<Key>myfolder/file1.txt</Key>")
    xml.contains("<Key>myfolder/file2.txt</Key>")
    !xml.contains("root-file1.txt")
    !xml.contains("root-file2.txt")
    !xml.contains("otherfolder/")
    !xml.contains("otherfolder/file.txt")
  }

  def "listing the bucket root includes only root-level objects"() {
    when:
    def response = perform(get("/${bucket}/"), "GET", "/${bucket}/")
        .andExpect(status().isOk())
        .andReturn().response
    def xml = response.contentAsString

    then:
    response.contentType == "application/xml"
    xml.contains("<Key>root-file1.txt</Key>")
    xml.contains("<Key>root-file2.txt</Key>")
    !xml.contains("myfolder/file1.txt")
    !xml.contains("myfolder/file2.txt")
  }

  def "listing a nested folder returns its objects"() {
    given:
    putObject("/${bucket}/parent/subfolder/", "")
    putObject("/${bucket}/parent/subfolder/nested.txt", "nested")

    when:
    def response = perform(
        get("/${bucket}/parent/subfolder/"), "GET", "/${bucket}/parent/subfolder/")
        .andExpect(status().isOk())
        .andReturn().response
    def xml = response.contentAsString

    then:
    response.contentType == "application/xml"
    xml.contains("<Prefix>parent/subfolder/</Prefix>")
    xml.contains("<Key>parent/subfolder/nested.txt</Key>")
    !xml.contains("myfolder/")
  }

  def "listing parent and child folders keeps nested results scoped correctly"() {
    given:
    putObject("/${bucket}/myfolder/file-in-parent.txt", "parent level file")
    putObject("/${bucket}/myfolder/sub/", "")
    putObject("/${bucket}/myfolder/sub/file-in-sub.txt", "sub level file")

    when:
    def parentResponse = perform(
        get("/${bucket}/myfolder/"), "GET", "/${bucket}/myfolder/")
        .andExpect(status().isOk())
        .andReturn().response
    def childResponse = perform(
        get("/${bucket}/myfolder/sub/"), "GET", "/${bucket}/myfolder/sub/")
        .andExpect(status().isOk())
        .andReturn().response

    then:
    parentResponse.contentType == "application/xml"
    parentResponse.contentAsString.contains("<Key>myfolder/file-in-parent.txt</Key>")
    parentResponse.contentAsString.contains("<Key>myfolder/sub/</Key>")
    parentResponse.contentAsString.contains("<Key>myfolder/sub/file-in-sub.txt</Key>")
    childResponse.contentAsString.contains("<Prefix>myfolder/sub/</Prefix>")
    childResponse.contentAsString.contains("<Key>myfolder/sub/file-in-sub.txt</Key>")
    !childResponse.contentAsString.contains("file-in-parent.txt")
  }

  def "delimiter listings return the immediate child folder or file"() {
    given:
    putObject("/${bucket}/level1/level2/", "")
    putObject("/${bucket}/level1/level2/level3/", "")
    putObject("/${bucket}/level1/level2/level3/file.txt", "deep file")

    when:
    def level1 = perform(
        get("/${bucket}/level1/?delimiter=/"), "GET", "/${bucket}/level1/?delimiter=/")
        .andExpect(status().isOk()).andReturn().response.contentAsString
    def level2 = perform(
        get("/${bucket}/level1/level2/?delimiter=/"),
        "GET", "/${bucket}/level1/level2/?delimiter=/")
        .andExpect(status().isOk()).andReturn().response.contentAsString
    def level3 = perform(
        get("/${bucket}/level1/level2/level3/?delimiter=/"),
        "GET", "/${bucket}/level1/level2/level3/?delimiter=/")
        .andExpect(status().isOk()).andReturn().response.contentAsString

    then:
    level1.contains("<Key>level1/level2/</Key>")
    !level1.contains("level3")
    level2.contains("<Key>level1/level2/level3/</Key>")
    !level2.contains("file.txt")
    level3.contains("<Key>level1/level2/level3/file.txt</Key>")
  }

  private void putObject(String path, String content) {
    byte[] body = content.getBytes("UTF-8")
    perform(put(path).content(body), "PUT", path, body)
        .andExpect(status().isOk())
  }

  private def perform(
      MockHttpServletRequestBuilder request, String method, String path, byte[] body = new byte[0]) {
    String pathOnly = path
    String queryString = null
    int queryIndex = path.indexOf('?')
    if (queryIndex >= 0) {
      pathOnly = path.substring(0, queryIndex)
      queryString = path.substring(queryIndex + 1)
    }

    String amzDate = SigV4Signer.getAmzDate()
    request
        .header("Host", HOST)
        .header("Authorization", SigV4Signer.sign(
            method, pathOnly, queryString, HOST, ACCESS_KEY, SECRET_KEY, body, amzDate))
        .header("x-amz-date", amzDate)
        .header("x-amz-content-sha256", SigV4Signer.getAmzContentSha256(body))
    mvc.perform(request)
  }
}
