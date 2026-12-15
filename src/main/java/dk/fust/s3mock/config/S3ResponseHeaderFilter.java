package dk.fust.s3mock.config;

import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.UUID;

@Component
public class S3ResponseHeaderFilter implements Filter {

  @Override
  public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
      throws IOException, ServletException {
    HttpServletResponse httpResponse = (HttpServletResponse) response;

    // Add x-amz-request-id header to all responses
    String requestId = UUID.randomUUID().toString();
    httpResponse.setHeader("x-amz-request-id", requestId);

    chain.doFilter(request, response);
  }
}
