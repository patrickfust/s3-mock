package dk.fust.s3mock.exception;

public class NoSuchBucketException extends S3Exception {

  public NoSuchBucketException(String bucketName) {
    super("NoSuchBucket", "The specified bucket does not exist", 404);
  }

}
