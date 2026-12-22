package dk.fust.s3mock.config

import dk.fust.s3mock.config.CredentialsConfig.Credential
import dk.fust.s3mock.config.CredentialsConfig.CredentialsList
import dk.fust.s3mock.config.CredentialsConfig.CredentialsProvider
import spock.lang.Specification

class CredentialsConfigSpec extends Specification {

  def "accepts non-empty credentials without control characters"() {
    when:
    def provider = provider(new Credential("test-access", "test-secret"))

    then:
    provider.getSecretKeyForAccessKey("test-access") == "test-secret"
  }

  def "rejects credentials containing line breaks"() {
    when:
    provider(new Credential("test-access\n", "test-secret"))

    then:
    def error = thrown(IllegalStateException)
    error.message.contains("control characters")
    !error.message.contains("test-access")
  }

  def "rejects blank credential values"() {
    when:
    provider(new Credential("test-access", "  "))

    then:
    thrown(IllegalStateException)
  }

  def "rejects duplicate access keys"() {
    when:
    new CredentialsProvider(new CredentialsList(credentials: [
        new Credential("test-access", "secret-one"),
        new Credential("test-access", "secret-two")
    ]), [:])

    then:
    thrown(IllegalStateException)
  }

  def "rejects an empty credential list"() {
    when:
    new CredentialsProvider(new CredentialsList(credentials: []), [:])

    then:
    thrown(IllegalStateException)
  }

  def "requires both environment credential overrides"() {
    when:
    new CredentialsProvider(new CredentialsList(), [S3MOCK_ACCESS_KEY: "test-access"])

    then:
    thrown(IllegalStateException)
  }

  def "validates environment credential overrides"() {
    when:
    new CredentialsProvider(new CredentialsList(), [
        S3MOCK_ACCESS_KEY: "test-access\n",
        S3MOCK_SECRET_KEY: "test-secret"
    ])

    then:
    def error = thrown(IllegalStateException)
    error.message.contains("control characters")
  }

  private CredentialsProvider provider(Credential credential) {
    new CredentialsProvider(new CredentialsList(credentials: [credential]), [:])
  }
}
