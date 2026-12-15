package dk.fust.s3mock.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class AppConfig implements WebMvcConfigurer {

  @Override
  public void addCorsMappings(CorsRegistry registry) {
    registry
        .addMapping("/**")
        .allowedOriginPatterns("*")
        .allowedMethods("GET", "PUT", "DELETE", "POST", "HEAD", "OPTIONS")
        .allowedHeaders("*")
        .exposedHeaders(
            "Content-Type",
            "Content-Length",
            "ETag",
            "x-amz-request-id",
            "x-amz-version-id")
        .allowCredentials(true)
        .maxAge(3600);
  }

}
