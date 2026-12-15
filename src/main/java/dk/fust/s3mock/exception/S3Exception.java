package dk.fust.s3mock.exception;

public class S3Exception extends RuntimeException {

  private final String errorCode;
  private final int httpStatus;

  public S3Exception(String errorCode, String message, int httpStatus) {
    super(message);
    this.errorCode = errorCode;
    this.httpStatus = httpStatus;
  }

  public String getErrorCode() {
    return errorCode;
  }

  public int getHttpStatus() {
    return httpStatus;
  }

  public String toXml() {
    return String.format(
        "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
            + "<Error>\n"
            + "  <Code>%s</Code>\n"
            + "  <Message>%s</Message>\n"
            + "</Error>",
        errorCode, getMessage());
  }

}
