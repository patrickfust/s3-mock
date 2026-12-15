package dk.fust.s3mock.exception;

public class BucketAlreadyExistsException extends S3Exception {

  public BucketAlreadyExistsException(String bucketName) {
    super("BucketAlreadyOwnedByYou", "The requested bucket name is not available", 409);
  }

}
