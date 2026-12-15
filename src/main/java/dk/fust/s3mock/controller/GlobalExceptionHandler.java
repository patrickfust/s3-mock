package dk.fust.s3mock.controller;

import dk.fust.s3mock.exception.S3Exception;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
@Slf4j
public class GlobalExceptionHandler {

  @ExceptionHandler(S3Exception.class)
  public ResponseEntity<String> handleS3Exception(S3Exception ex) {
    log.warn("S3 Exception: {} - {}", ex.getErrorCode(), ex.getMessage());
    return ResponseEntity.status(ex.getHttpStatus())
        .header("Content-Type", "application/xml")
        .body(ex.toXml());
  }

  @ExceptionHandler(Exception.class)
  public ResponseEntity<String> handleGenericException(Exception ex) {
    log.error("Unexpected exception", ex);
    return ResponseEntity.status(500)
        .header("Content-Type", "application/xml")
        .body(
            "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
                + "<Error>\n"
                + "  <Code>InternalError</Code>\n"
                + "  <Message>We encountered an internal error</Message>\n"
                + "</Error>");
  }

}
