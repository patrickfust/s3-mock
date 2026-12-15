package dk.fust.s3mock.config

import dk.fust.s3mock.service.BucketService
import org.springframework.boot.DefaultApplicationArguments
import spock.lang.Specification

class BucketInitializationRunnerSpec extends Specification {

  def bucketService = Mock(BucketService)
  def applicationArguments = new DefaultApplicationArguments()

  def "creates the configured bucket if it does not exist"() {
    given:
      def runner = new BucketInitializationRunner(bucketService, "test-bucket")

    when:
      runner.run(applicationArguments)

    then:
      1 * bucketService.bucketExists("test-bucket") >> false
      1 * bucketService.createBucket("test-bucket")
  }

  def "does not recreate the configured bucket if it already exists"() {
    given:
      def runner = new BucketInitializationRunner(bucketService, "test-bucket")

    when:
      runner.run(applicationArguments)

    then:
      1 * bucketService.bucketExists("test-bucket") >> true
      0 * bucketService.createBucket(_)
  }

  def "does not create a bucket when no bucket is configured"() {
    given:
      def runner = new BucketInitializationRunner(bucketService, "")

    when:
      runner.run(applicationArguments)

    then:
      0 * bucketService._
  }

}
