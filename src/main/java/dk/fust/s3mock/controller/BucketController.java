package dk.fust.s3mock.controller;

import dk.fust.s3mock.model.Bucket;
import dk.fust.s3mock.model.BucketObject;
import dk.fust.s3mock.service.BucketService;
import dk.fust.s3mock.service.ObjectService;
import dk.fust.s3mock.util.S3Timestamp;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
public class BucketController {

  private final BucketService bucketService;
  private final ObjectService objectService;

  public BucketController(BucketService bucketService, ObjectService objectService) {
    this.bucketService = bucketService;
    this.objectService = objectService;
  }

  @GetMapping("/")
  public ResponseEntity<String> listBuckets() {
    List<Bucket> buckets = bucketService.listBuckets();
    String xml = buildListBucketsXml(buckets);
    return ResponseEntity.ok()
        .header("Content-Type", "application/xml")
        .body(xml);
  }

  @GetMapping({"{bucket:[a-z0-9.-]+}", "{bucket:[a-z0-9.-]+}/"})
  public ResponseEntity<String> listObjects(
      @PathVariable String bucket,
      @RequestParam(required = false) String prefix,
      @RequestParam(required = false) String delimiter,
      HttpServletRequest request) {
    String path = request.getRequestURI();
    if (!path.equals("/" + bucket) && !path.equals("/" + bucket + "/")) {
      return ResponseEntity.notFound().build();
    }

    Bucket bucketDetails = bucketService.getBucket(bucket);
    if (request.getParameterMap().containsKey("location")) {
      return ResponseEntity.ok()
          .header("Content-Type", "application/xml")
          .body(buildBucketLocationXml(bucketDetails.getRegion()));
    }

    String objectPrefix = prefix == null ? "" : prefix;
    List<BucketObject> objects = objectService.listObjects(bucket, objectPrefix, delimiter);
    return ResponseEntity.ok()
        .header("Content-Type", "application/xml")
        .body(buildListObjectsXml(bucket, objects, objectPrefix));
  }

  private String buildBucketLocationXml(String region) {
    return "<?xml version=\"1.0\" encoding=\"UTF-8\"?>"
        + "<LocationConstraint xmlns=\"http://s3.amazonaws.com/doc/2006-03-01/\">"
        + region
        + "</LocationConstraint>";
  }

  @PutMapping({"{bucket:[a-z0-9.-]+}", "{bucket:[a-z0-9.-]+}/"})
  public ResponseEntity<Void> createBucket(@PathVariable String bucket) {
    bucketService.createBucket(bucket);
    return ResponseEntity.ok().build();
  }

  @RequestMapping(method = RequestMethod.HEAD, path = {"{bucket:[a-z0-9.-]+}", "{bucket:[a-z0-9.-]+}/"})
  public ResponseEntity<Void> headBucket(@PathVariable String bucket) {
    bucketService.getBucket(bucket);
    return ResponseEntity.ok().build();
  }

  @DeleteMapping({"{bucket:[a-z0-9.-]+}", "{bucket:[a-z0-9.-]+}/"})
  public ResponseEntity<Void> deleteBucket(@PathVariable String bucket) {
    bucketService.deleteBucket(bucket);
    return ResponseEntity.noContent().build();
  }

  private String buildListBucketsXml(List<Bucket> buckets) {
    StringBuilder xml = new StringBuilder();
    xml.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
    xml.append("<ListAllMyBucketsResult xmlns=\"http://s3.amazonaws.com/doc/2006-03-01/\">\n");
    xml.append("  <Owner>\n");
    xml.append("    <ID>mock-owner</ID>\n");
    xml.append("    <DisplayName>Mock S3 Owner</DisplayName>\n");
    xml.append("  </Owner>\n");
    xml.append("  <Buckets>\n");

    for (Bucket bucket : buckets) {
      xml.append("    <Bucket>\n");
      xml.append("      <Name>").append(bucket.getName()).append("</Name>\n");
      xml.append("      <CreationDate>")
          .append(S3Timestamp.format(bucket.getCreatedAt()))
          .append("</CreationDate>\n");
      xml.append("    </Bucket>\n");
    }

    xml.append("  </Buckets>\n");
    xml.append("</ListAllMyBucketsResult>");

    return xml.toString();
  }

  private String buildListObjectsXml(String bucketName, List<BucketObject> objects, String prefix) {
    StringBuilder xml = new StringBuilder();
    xml.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
    xml.append("<ListBucketResult xmlns=\"http://s3.amazonaws.com/doc/2006-03-01/\">\n");
    xml.append("  <Name>").append(bucketName).append("</Name>\n");
    xml.append("  <Prefix>").append(prefix != null ? prefix : "").append("</Prefix>\n");
    xml.append("  <Marker></Marker>\n");
    xml.append("  <MaxKeys>1000</MaxKeys>\n");
    xml.append("  <IsTruncated>false</IsTruncated>\n");

    for (BucketObject obj : objects) {
      xml.append("  <Contents>\n");
      xml.append("    <Key>").append(obj.getKey()).append("</Key>\n");
      xml.append("    <LastModified>")
          .append(S3Timestamp.format(obj.getMetadata().getLastModified()))
          .append("</LastModified>\n");
      xml.append("    <ETag>").append(obj.getMetadata().getETag()).append("</ETag>\n");
      xml.append("    <Size>").append(obj.getMetadata().getSize()).append("</Size>\n");
      xml.append("    <StorageClass>STANDARD</StorageClass>\n");
      xml.append("  </Contents>\n");
    }

    xml.append("</ListBucketResult>");

    return xml.toString();
  }

}
