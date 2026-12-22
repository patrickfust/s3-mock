package dk.fust.s3mock.controller;

import dk.fust.s3mock.model.BucketObject;
import dk.fust.s3mock.service.ObjectService;
import dk.fust.s3mock.util.S3Timestamp;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@RestController
public class ObjectController {

  private static final Pattern DELETE_KEY_PATTERN = Pattern.compile("<Key>(.*?)</Key>");

  private final ObjectService objectService;

  public ObjectController(ObjectService objectService) {
    this.objectService = objectService;
  }

  @PutMapping("/{bucket}/**")
  public ResponseEntity<String> putObject(
      @PathVariable String bucket,
      HttpServletRequest request,
      @RequestHeader(value = "Content-Type", defaultValue = "application/octet-stream")
          String contentType) {
    String key = extractKeyFromPath(request.getRequestURI(), bucket);
    try {
      String eTag = objectService.putObject(bucket, key, request.getInputStream(), contentType);
      return ResponseEntity.ok().header("ETag", eTag).body("");
    } catch (Exception e) {
      throw new RuntimeException("Failed to upload object", e);
    }
  }

  @GetMapping("/{bucket}/**")
  public ResponseEntity<?> getObject(
      @PathVariable String bucket,
      @RequestParam(required = false) String delimiter,
      HttpServletRequest request) {
    String key = extractKeyFromPath(request.getRequestURI(), bucket);
    try {
      // If key ends with /, it's a folder - list its contents
      if (key.endsWith("/")) {
        return listFolderContents(bucket, key, delimiter);
      }

      // Otherwise, return the file content
      BucketObject obj = objectService.getObject(bucket, key);
      byte[] content = objectService.getObjectData(bucket, key);

      return objectResponse(obj).body(content);
    } catch (Exception e) {
      throw new RuntimeException("Failed to download object", e);
    }
  }

  private ResponseEntity<String> listFolderContents(String bucket, String folderKey, String delimiter) {
    List<BucketObject> folderObjects = objectService.listObjects(bucket, folderKey, delimiter);
    String xml = buildFolderListingXml(bucket, folderKey, folderObjects);
    return ResponseEntity.ok()
        .header("Content-Type", "application/xml")
        .body(xml);
  }

  private String buildFolderListingXml(String bucket, String prefix, List<BucketObject> objects) {
    StringBuilder xml = new StringBuilder();
    xml.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
    xml.append("<ListBucketResult xmlns=\"http://s3.amazonaws.com/doc/2006-03-01/\">\n");
    xml.append("  <Name>").append(bucket).append("</Name>\n");
    xml.append("  <Prefix>").append(prefix).append("</Prefix>\n");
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

  @RequestMapping(method = RequestMethod.HEAD, path = "/{bucket}/**")
  public ResponseEntity<Void> headObject(
      @PathVariable String bucket,
      HttpServletRequest request) {
    String key = extractKeyFromPath(request.getRequestURI(), bucket);
    BucketObject obj = objectService.getObject(bucket, key);
    return objectResponse(obj).build();
  }

  private ResponseEntity.BodyBuilder objectResponse(BucketObject object) {
    return ResponseEntity.ok()
        .header("Content-Type", object.getMetadata().getContentType())
        .header("ETag", object.getMetadata().getETag())
        .header("Content-Length", String.valueOf(object.getMetadata().getSize()));
  }

  @DeleteMapping("/{bucket}/**")
  public ResponseEntity<Void> deleteObject(
      @PathVariable String bucket,
      HttpServletRequest request) {
    String key = extractKeyFromPath(request.getRequestURI(), bucket);
    objectService.deleteObject(bucket, key);
    return ResponseEntity.noContent().build();
  }

  @PutMapping(value = "/{bucket}/**", headers = "x-amz-copy-source")
  public ResponseEntity<String> copyObject(
      @PathVariable String bucket,
      @RequestHeader("x-amz-copy-source") String copySource,
      HttpServletRequest request) {
    String destinationKey = extractKeyFromPath(request.getRequestURI(), bucket);
    try {
      String eTag = objectService.copyObject(copySource, bucket, destinationKey);
      String xml = buildCopyObjectXml(eTag);
      return ResponseEntity.ok()
          .header("Content-Type", "application/xml")
          .body(xml);
    } catch (Exception e) {
      throw new RuntimeException("Failed to copy object", e);
    }
  }

  @PostMapping("/{bucket}/**")
  public ResponseEntity<String> deleteObjects(
      @PathVariable String bucket,
      HttpServletRequest request) {
    try {
      String requestBody = new String(request.getInputStream().readAllBytes());
      if (requestBody.contains("<Delete>")) {
        // This is a batch delete request
        List<String> keys = extractKeysFromDeleteRequest(requestBody);
        List<String> deletedKeys = new ArrayList<>();
        for (String key : keys) {
          try {
            objectService.deleteObject(bucket, key);
            deletedKeys.add(key);
          } catch (Exception ignored) {
            // Batch delete reports only successful deletions.
          }
        }
        String xml = buildDeleteObjectsXml(deletedKeys);
        return ResponseEntity.ok()
            .header("Content-Type", "application/xml")
            .body(xml);
      }
    } catch (Exception e) {
      throw new RuntimeException("Failed to process delete request", e);
    }
    return ResponseEntity.badRequest().build();
  }

  private String buildCopyObjectXml(String eTag) {
    StringBuilder xml = new StringBuilder();
    xml.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
    xml.append("<CopyObjectResult>\n");
    xml.append("  <ETag>").append(eTag).append("</ETag>\n");
    xml.append("  <LastModified>")
        .append(S3Timestamp.format(Instant.now()))
        .append("</LastModified>\n");
    xml.append("</CopyObjectResult>");
    return xml.toString();
  }

  private String buildDeleteObjectsXml(List<String> deletedKeys) {
    StringBuilder xml = new StringBuilder();
    xml.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
    xml.append("<DeleteResult>\n");
    for (String key : deletedKeys) {
      xml.append("  <Deleted>\n");
      xml.append("    <Key>").append(key).append("</Key>\n");
      xml.append("  </Deleted>\n");
    }
    xml.append("</DeleteResult>");
    return xml.toString();
  }

  private List<String> extractKeysFromDeleteRequest(String requestBody) {
    List<String> keys = new ArrayList<>();
    Matcher matcher = DELETE_KEY_PATTERN.matcher(requestBody);
    while (matcher.find()) {
      keys.add(matcher.group(1));
    }
    return keys;
  }

  private String extractKeyFromPath(String requestURI, String bucket) {
    String path = requestURI.startsWith("/") ? requestURI.substring(1) : requestURI;
    String prefix = bucket + "/";
    if (path.startsWith(prefix)) {
      String encodedKey = path.substring(prefix.length());
      return URLDecoder.decode(encodedKey, StandardCharsets.UTF_8);
    }
    return URLDecoder.decode(path, StandardCharsets.UTF_8);
  }

}
