package dk.fust.s3mock.config;

import dk.fust.s3mock.storage.FilesystemStorageProvider;
import dk.fust.s3mock.storage.StorageProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class StorageConfig {

  @Value("${s3mock.storage.path:${user.home}/.s3-mock/storage}")
  private String storagePath;

  @Bean
  public StorageProvider storageProvider() {
    StorageProvider provider = new FilesystemStorageProvider(storagePath);
    provider.initialize();
    return provider;
  }

}
