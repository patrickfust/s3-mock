package dk.fust.s3mock.config;

import dk.fust.s3mock.storage.FilesystemStorageProvider;
import dk.fust.s3mock.storage.StorageProvider;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@Slf4j
public class StorageConfig {

  @Value("${s3mock.storage.path:${user.home}/.s3-mock/storage}")
  private String storagePath;

  @Value("${s3mock.region}")
  private String region;

  @Bean
  public StorageProvider storageProvider() {
    log.info("Creating StorageProvider for region '{}' and storagePath '{}'", region, storagePath);
    StorageProvider provider = new FilesystemStorageProvider(storagePath, region);
    provider.initialize();
    return provider;
  }

}
