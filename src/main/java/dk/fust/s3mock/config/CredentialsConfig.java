package dk.fust.s3mock.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

@Configuration
@EnableConfigurationProperties
public class CredentialsConfig {

  @Component
  @ConfigurationProperties(prefix = "s3mock", ignoreUnknownFields = true)
  public static class CredentialsList {
    private List<Credential> credentials = new ArrayList<>();

    public List<Credential> getCredentials() {
      return credentials;
    }

    public void setCredentials(List<Credential> credentials) {
      this.credentials = credentials;
    }
  }

  public static class Credential {
    private String accessKey;
    private String secretKey;

    public Credential() {}

    public Credential(String accessKey, String secretKey) {
      this.accessKey = accessKey;
      this.secretKey = secretKey;
    }

    public String getAccessKey() {
      return accessKey;
    }

    public void setAccessKey(String accessKey) {
      this.accessKey = accessKey;
    }

    public String getSecretKey() {
      return secretKey;
    }

    public void setSecretKey(String secretKey) {
      this.secretKey = secretKey;
    }

    @Override
    public String toString() {
      return "Credential{accessKey='" + accessKey + "'}";
    }
  }

  @Component
  public static class CredentialsProvider {
    private final CredentialsList credentialsList;

    public CredentialsProvider(CredentialsList credentialsList) {
      this.credentialsList = credentialsList;
      applyEnvironmentVariableOverrides();
    }

    public boolean isValidCredential(String accessKey, String secretKey) {
      return credentialsList.getCredentials().stream()
          .anyMatch(
              cred ->
                  cred.getAccessKey().equals(accessKey)
                      && cred.getSecretKey().equals(secretKey));
    }

    public List<String> getAccessKeys() {
      return credentialsList.getCredentials().stream()
          .map(Credential::getAccessKey)
          .collect(java.util.stream.Collectors.toList());
    }

    public String getSecretKeyForAccessKey(String accessKey) {
      return credentialsList.getCredentials().stream()
          .filter(cred -> cred.getAccessKey().equals(accessKey))
          .map(Credential::getSecretKey)
          .findFirst()
          .orElse(null);
    }

    private void applyEnvironmentVariableOverrides() {
      String envAccessKey = System.getenv("S3MOCK_ACCESS_KEY");
      String envSecretKey = System.getenv("S3MOCK_SECRET_KEY");

      if (envAccessKey != null && envSecretKey != null) {
        credentialsList.credentials.clear();
        credentialsList.credentials.add(new Credential(envAccessKey, envSecretKey));
      }
    }
  }
}
