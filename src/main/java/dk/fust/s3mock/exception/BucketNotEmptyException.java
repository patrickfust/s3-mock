package dk.fust.s3mock.exception;

public class BucketNotEmptyException extends S3Exception {

  public BucketNotEmptyException(String bucketName) {
    super("BucketNotEmpty", "The bucket you tried to delete is not empty", 409);
  }

}
