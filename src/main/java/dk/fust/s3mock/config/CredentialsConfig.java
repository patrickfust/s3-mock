package dk.fust.s3mock.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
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

    @Autowired
    public CredentialsProvider(
        CredentialsList credentialsList,
        @Value("${S3MOCK_ACCESS_KEY:#{null}}") String envAccessKey,
        @Value("${S3MOCK_SECRET_KEY:#{null}}") String envSecretKey) {
      this(credentialsList, environment(envAccessKey, envSecretKey));
    }

    public CredentialsProvider(CredentialsList credentialsList) {
      this(credentialsList, java.util.Collections.emptyMap());
    }

    CredentialsProvider(CredentialsList credentialsList, java.util.Map<String, String> environment) {
      this.credentialsList = credentialsList;
      applyEnvironmentVariableOverrides(environment);
      validateCredentials();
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

    private static java.util.Map<String, String> environment(String accessKey, String secretKey) {
      java.util.Map<String, String> environment = new java.util.HashMap<>();
      if (accessKey != null) {
        environment.put("S3MOCK_ACCESS_KEY", accessKey);
      }
      if (secretKey != null) {
        environment.put("S3MOCK_SECRET_KEY", secretKey);
      }
      return environment;
    }

    private void applyEnvironmentVariableOverrides(java.util.Map<String, String> environment) {
      String envAccessKey = environment.get("S3MOCK_ACCESS_KEY");
      String envSecretKey = environment.get("S3MOCK_SECRET_KEY");
      if ((envAccessKey == null) != (envSecretKey == null)) {
        throw new IllegalStateException(
            "Both S3MOCK_ACCESS_KEY and S3MOCK_SECRET_KEY must be configured together.");
      }

      if (envAccessKey != null && envSecretKey != null) {
        credentialsList.credentials.clear();
        credentialsList.credentials.add(new Credential(envAccessKey, envSecretKey));
      }
    }

    private void validateCredentials() {
      if (credentialsList.getCredentials() == null || credentialsList.getCredentials().isEmpty()) {
        throw new IllegalStateException("At least one S3 credential must be configured.");
      }

      List<String> accessKeys = new ArrayList<>();
      for (Credential credential : credentialsList.getCredentials()) {
        if (credential == null) {
          throw new IllegalStateException("S3 credentials must not contain null entries.");
        }
        validateCredentialValue("access key", credential.getAccessKey());
        validateCredentialValue("secret key", credential.getSecretKey());
        if (accessKeys.contains(credential.getAccessKey())) {
          throw new IllegalStateException("S3 access keys must be unique.");
        }
        accessKeys.add(credential.getAccessKey());
      }
    }

    private void validateCredentialValue(String name, String value) {
      if (value == null || value.isBlank()) {
        throw new IllegalStateException("S3 " + name + " must not be blank.");
      }
      if (value.chars().anyMatch(Character::isISOControl)) {
        throw new IllegalStateException(
            "S3 " + name + " must not contain control characters (for example, newlines).");
      }
    }
  }
}
