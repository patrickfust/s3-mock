package dk.fust.s3mock.util

import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

class SigV4Signer {

  private static final String ALGORITHM = "AWS4-HMAC-SHA256"
  private static final String TERMINATOR = "aws4_request"
  private static final String REGION = "us-east-1"
  private static final String SERVICE = "s3"
  private static final DateTimeFormatter AMZ_DATE_FORMAT =
      DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'").withZone(ZoneOffset.UTC)

  static String sign(
      String method,
      String path,
      String queryString,
      String host,
      String accessKey,
      String secretKey,
      byte[] body,
      String amzDate) {
    String date = amzDate.substring(0, 8)
    String payloadHash = getAmzContentSha256(body)
    String canonicalRequest =
        "${method}\n${path}\n${canonicalQueryString(queryString)}\n" +
            "host:${host}\n" +
            "x-amz-content-sha256:${payloadHash}\n" +
            "x-amz-date:${amzDate}\n\n" +
            "host;x-amz-content-sha256;x-amz-date\n${payloadHash}"
    String scope = "${date}/${REGION}/${SERVICE}/${TERMINATOR}"
    String stringToSign =
        "${ALGORITHM}\n${amzDate}\n${scope}\n" +
            sha256Hex(canonicalRequest.getBytes(StandardCharsets.UTF_8))
    byte[] dateKey = hmac(("AWS4" + secretKey).getBytes(StandardCharsets.UTF_8), date)
    byte[] regionKey = hmac(dateKey, REGION)
    byte[] serviceKey = hmac(regionKey, SERVICE)
    byte[] signingKey = hmac(serviceKey, TERMINATOR)
    String signature = bytesToHex(hmac(signingKey, stringToSign))

    "${ALGORITHM} Credential=${accessKey}/${scope}, " +
        "SignedHeaders=host;x-amz-content-sha256;x-amz-date, Signature=${signature}"
  }

  static String getAmzDate() {
    AMZ_DATE_FORMAT.format(Instant.now())
  }

  static String getAmzContentSha256(byte[] body) {
    sha256Hex(body)
  }

  private static String canonicalQueryString(String queryString) {
    if (!queryString) {
      return ""
    }

    queryString.split("&", -1).collect { parameter ->
      int equalsIndex = parameter.indexOf('=')
      String name = equalsIndex < 0 ? parameter : parameter.substring(0, equalsIndex)
      String value = equalsIndex < 0 ? "" : parameter.substring(equalsIndex + 1)
      [uriEncode(name), uriEncode(value)]
    }.sort { left, right ->
      int nameOrder = left[0] <=> right[0]
      nameOrder == 0 ? left[1] <=> right[1] : nameOrder
    }.collect { name, value ->
      "${name}=${value}"
    }.join("&")
  }

  private static String uriEncode(String value) {
    byte[] source = value.getBytes(StandardCharsets.UTF_8)
    ByteArrayOutputStream decoded = new ByteArrayOutputStream(source.length)
    for (int i = 0; i < source.length; i++) {
      if (source[i] == (byte) '%' && i + 2 < source.length) {
        int high = Character.digit((char) source[i + 1], 16)
        int low = Character.digit((char) source[i + 2], 16)
        if (high >= 0 && low >= 0) {
          decoded.write((high << 4) + low)
          i += 2
          continue
        }
      }
      decoded.write(source[i])
    }

    StringBuilder encoded = new StringBuilder()
    decoded.toByteArray().each { byte character ->
      int valueByte = character & 0xff
      if (isUnreserved(valueByte)) {
        encoded.append((char) valueByte)
      } else {
        encoded.append('%')
            .append(Character.toUpperCase(Character.forDigit(valueByte >>> 4, 16)))
            .append(Character.toUpperCase(Character.forDigit(valueByte & 0x0f, 16)))
      }
    }
    encoded.toString()
  }

  private static boolean isUnreserved(int value) {
    (value >= 'A' && value <= 'Z') ||
        (value >= 'a' && value <= 'z') ||
        (value >= '0' && value <= '9') ||
        value == '-' || value == '.' || value == '_' || value == '~'
  }

  private static byte[] hmac(byte[] key, String data) {
    Mac mac = Mac.getInstance("HmacSHA256")
    mac.init(new SecretKeySpec(key, "HmacSHA256"))
    mac.doFinal(data.getBytes(StandardCharsets.UTF_8))
  }

  private static String sha256Hex(byte[] data) {
    bytesToHex(MessageDigest.getInstance("SHA-256").digest(data))
  }

  private static String bytesToHex(byte[] bytes) {
    bytes.collect { String.format("%02x", it) }.join()
  }
}
