package dk.fust.s3mock.filter;

import dk.fust.s3mock.config.CredentialsConfig.CredentialsProvider;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;

@Component
@Slf4j
public class SigV4AuthenticationFilter extends OncePerRequestFilter {

    private static final String ALGORITHM = "AWS4-HMAC-SHA256";
    private static final String TERMINATOR = "aws4_request";

    private final CredentialsProvider credentialsProvider;

    public SigV4AuthenticationFilter(CredentialsProvider credentialsProvider) {
        this.credentialsProvider = credentialsProvider;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String path = request.getRequestURI();
        String method = request.getMethod();

        try {
            if (!isHealthOrActuatorPath(path)) {
                String authorization = request.getHeader("Authorization");
                if (authorization == null || !authorization.startsWith(ALGORITHM)) {
                    sendError(response, HttpServletResponse.SC_UNAUTHORIZED,
                            "InvalidAccessKeyId", "Missing or invalid Authorization header.");
                    return;
                }

                try {
                    if (!verifySignature(request, authorization)) {
                        sendError(response, HttpServletResponse.SC_UNAUTHORIZED,
                                "InvalidAccessKeyId",
                                "The Access Key Id you provided does not exist in our records.");
                        return;
                    }
                } catch (Exception e) {
                    log.warn("Failed to verify SigV4 request {} {}: {}", method, path, e.getMessage());
                    sendError(response, HttpServletResponse.SC_BAD_REQUEST,
                            "InvalidRequest", "Invalid authorization header format.");
                    return;
                }
            }

            filterChain.doFilter(request, response);
        } finally {
            log.info("Completed request: {} {} - HTTP {}", method, path, response.getStatus());
        }
    }

    private boolean verifySignature(HttpServletRequest request, String authorization) throws Exception {
        AuthorizationHeader auth = parseAuthorizationHeader(authorization);
        String amzDate = request.getHeader("x-amz-date");
        String secretKey = credentialsProvider.getSecretKeyForAccessKey(auth.accessKey);
        if (amzDate == null || secretKey == null) {
            return false;
        }

        String payloadHash = request.getHeader("x-amz-content-sha256");
        if (payloadHash == null) {
            payloadHash = sha256Hex(new byte[0]);
        }
        String canonicalRequest = canonicalRequest(request, auth.signedHeaders, payloadHash);
        String stringToSign = stringToSign(canonicalRequest, amzDate, auth);
        String actualSignature = bytesToHex(hmacSha256(
                signingKey(secretKey, auth), stringToSign));

        return MessageDigest.isEqual(
                auth.signature.getBytes(StandardCharsets.US_ASCII),
                actualSignature.getBytes(StandardCharsets.US_ASCII));
    }

    private AuthorizationHeader parseAuthorizationHeader(String authorization) {
        Map<String, String> fields = new java.util.HashMap<>();
        for (String field : authorization.substring(ALGORITHM.length()).trim().split(",")) {
            String[] keyValue = field.trim().split("=", 2);
            if (keyValue.length == 2) {
                fields.put(keyValue[0], keyValue[1]);
            }
        }

        String[] scope = fields.getOrDefault("Credential", "").split("/", -1);
        String[] signedHeaders = fields.getOrDefault("SignedHeaders", "").split(";");
        String signature = fields.get("Signature");
        if (scope.length != 5
                || scope[0].isBlank()
                || scope[1].isBlank()
                || scope[2].isBlank()
                || scope[3].isBlank()
                || !TERMINATOR.equals(scope[4])
                || signedHeaders.length == 0
                || signedHeaders[0].isBlank()
                || signature == null
                || !signature.matches("[0-9a-fA-F]{64}")) {
            throw new IllegalArgumentException("Malformed SigV4 authorization header");
        }

        return new AuthorizationHeader(
                scope[0], scope[1], scope[2], scope[3], signedHeaders, signature);
    }

    private String canonicalRequest(
            HttpServletRequest request, String[] signedHeaders, String payloadHash) {
        return request.getMethod() + "\n"
                + canonicalUri(request.getRequestURI()) + "\n"
                + canonicalQueryString(request.getQueryString()) + "\n"
                + canonicalHeaders(request, signedHeaders) + "\n"
                + String.join(";", signedHeaders) + "\n"
                + payloadHash;
    }

    private String canonicalUri(String uri) {
        return uri == null || uri.isEmpty() ? "/" : uri.replaceAll("/{2,}", "/");
    }

    private String canonicalQueryString(String queryString) {
        if (queryString == null || queryString.isEmpty()) {
            return "";
        }

        List<Map.Entry<String, String>> parameters = new ArrayList<>();
        for (String parameter : queryString.split("&", -1)) {
            int equalsIndex = parameter.indexOf('=');
            String name = equalsIndex < 0 ? parameter : parameter.substring(0, equalsIndex);
            String value = equalsIndex < 0 ? "" : parameter.substring(equalsIndex + 1);
            parameters.add(Map.entry(uriEncode(name), uriEncode(value)));
        }

        parameters.sort(Comparator.comparing(Map.Entry<String, String>::getKey)
                .thenComparing(Map.Entry::getValue));
        return parameters.stream()
                .map(parameter -> parameter.getKey() + "=" + parameter.getValue())
                .collect(java.util.stream.Collectors.joining("&"));
    }

    private String uriEncode(String value) {
        byte[] rawBytes = value.getBytes(StandardCharsets.UTF_8);
        ByteArrayOutputStream decodedBytes = new ByteArrayOutputStream(rawBytes.length);
        for (int i = 0; i < rawBytes.length; i++) {
            if (rawBytes[i] == '%' && i + 2 < rawBytes.length) {
                int high = Character.digit((char) rawBytes[i + 1], 16);
                int low = Character.digit((char) rawBytes[i + 2], 16);
                if (high >= 0 && low >= 0) {
                    decodedBytes.write((high << 4) + low);
                    i += 2;
                    continue;
                }
            }
            decodedBytes.write(rawBytes[i]);
        }

        StringBuilder encoded = new StringBuilder(decodedBytes.size());
        for (byte valueByte : decodedBytes.toByteArray()) {
            int valueInt = valueByte & 0xff;
            if (isUnreserved(valueInt)) {
                encoded.append((char) valueInt);
            } else {
                encoded.append('%')
                        .append(Character.toUpperCase(Character.forDigit(valueInt >>> 4, 16)))
                        .append(Character.toUpperCase(Character.forDigit(valueInt & 0x0f, 16)));
            }
        }
        return encoded.toString();
    }

    private boolean isUnreserved(int value) {
        return (value >= 'A' && value <= 'Z')
                || (value >= 'a' && value <= 'z')
                || (value >= '0' && value <= '9')
                || value == '-' || value == '.' || value == '_' || value == '~';
    }

    private String canonicalHeaders(HttpServletRequest request, String[] signedHeaders) {
        StringBuilder headers = new StringBuilder();
        for (String header : signedHeaders) {
            String name = header.toLowerCase(Locale.ROOT);
            String value = request.getHeader(header);
            if (value == null) {
                throw new IllegalArgumentException("Signed header is missing: " + name);
            }

            value = value.trim().replaceAll("\\s+", " ");
            if (name.equals("host") && !value.contains(":")) {
                int port = Integer.parseInt(System.getenv().getOrDefault(
                        "S3MOCK_PORT", Integer.toString(request.getServerPort())));
                if ((request.isSecure() && port != 443) || (!request.isSecure() && port != 80)) {
                    value += ":" + port;
                }
            }
            headers.append(name).append(':').append(value).append('\n');
        }
        return headers.toString();
    }

    private String stringToSign(
            String canonicalRequest, String amzDate, AuthorizationHeader auth) throws Exception {
        String scope = auth.date + "/" + auth.region + "/" + auth.service + "/" + TERMINATOR;
        return ALGORITHM + "\n" + amzDate + "\n" + scope + "\n"
                + sha256Hex(canonicalRequest.getBytes(StandardCharsets.UTF_8));
    }

    private byte[] signingKey(String secretKey, AuthorizationHeader auth) throws Exception {
        byte[] dateKey = hmacSha256(("AWS4" + secretKey).getBytes(StandardCharsets.UTF_8), auth.date);
        byte[] regionKey = hmacSha256(dateKey, auth.region);
        byte[] serviceKey = hmacSha256(regionKey, auth.service);
        return hmacSha256(serviceKey, TERMINATOR);
    }

    private byte[] hmacSha256(byte[] key, String value) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(key, "HmacSHA256"));
        return mac.doFinal(value.getBytes(StandardCharsets.UTF_8));
    }

    private String sha256Hex(byte[] value) throws Exception {
        return bytesToHex(MessageDigest.getInstance("SHA-256").digest(value));
    }

    private String bytesToHex(byte[] value) {
        StringBuilder hex = new StringBuilder(value.length * 2);
        for (byte item : value) {
            hex.append(String.format("%02x", item));
        }
        return hex.toString();
    }

    private void sendError(
            HttpServletResponse response, int status, String code, String message) throws IOException {
        response.setStatus(status);
        response.setContentType("application/xml");
        response.getWriter().write(
                "<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n"
                        + "<Error>\n"
                        + "  <Code>" + code + "</Code>\n"
                        + "  <Message>" + message + "</Message>\n"
                        + "</Error>");
    }

    private boolean isHealthOrActuatorPath(String path) {
        return path.startsWith("/health") || path.startsWith("/actuator");
    }

    private static class AuthorizationHeader {
        private final String accessKey;
        private final String date;
        private final String region;
        private final String service;
        private final String[] signedHeaders;
        private final String signature;

        private AuthorizationHeader(
                String accessKey, String date, String region, String service,
                String[] signedHeaders, String signature) {
            this.accessKey = accessKey;
            this.date = date;
            this.region = region;
            this.service = service;
            this.signedHeaders = signedHeaders;
            this.signature = signature;
        }
    }
}
