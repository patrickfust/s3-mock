package dk.fust.s3mock.config;

import dk.fust.s3mock.service.BucketService;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.NonNull;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

@Component
@Slf4j
public class BucketInitializationRunner implements ApplicationRunner {

  private final BucketService bucketService;
  private final String bucketName;

  public BucketInitializationRunner(
      BucketService bucketService,
      @Value("${s3mock.bucket:}") String bucketName) {
    this.bucketService = bucketService;
    this.bucketName = bucketName;
  }

  @Override
  public void run(@NonNull ApplicationArguments args) {
    if (bucketName.isBlank()) {
      log.info("No startup bucket configured; skipping bucket initialization");
      return;
    }

    log.info("Checking startup bucket '{}'", bucketName);
    if (bucketService.bucketExists(bucketName)) {
      log.info("Startup bucket '{}' already exists", bucketName);
      return;
    }

    log.info("Creating bucket '{}' at startup", bucketName);
    bucketService.createBucket(bucketName);
  }

}
