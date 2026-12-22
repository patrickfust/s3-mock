# S3 Mock AWS Signature Version 4 (SigV4) Authentication

S3 Mock implements proper **AWS Signature Version 4 (SigV4)** authentication, the same mechanism used by real AWS S3. This ensures full compatibility with AWS SDKs, AWS CLI, and other S3-compatible tools.

## Default Credentials

By default, three sets of credentials are available:

| Access Key | Secret Key | Use Case |
|------------|-----------|----------|
| `AKIAIOSFODNN7EXAMPLE` | `wJalrXUtnFEMI/K7MDENG/bPxRfiCYEXAMPLEKEY` | Development/Testing (AWS example format) |
| `dev` | `devSecret123` | Development environment |
| `admin` | `adminSecret456` | Admin operations |

## Configuration

### File-Based Configuration (Default)

Credentials are configured in `src/main/resources/application.properties`:

```properties
s3mock.credentials[0].accessKey=AKIAIOSFODNN7EXAMPLE
s3mock.credentials[0].secretKey=wJalrXUtnFEMI/K7MDENG/bPxRfiCYEXAMPLEKEY
s3mock.credentials[1].accessKey=dev
s3mock.credentials[1].secretKey=devSecret123
s3mock.credentials[2].accessKey=admin
s3mock.credentials[2].secretKey=adminSecret456
```

To add or modify credentials, edit these properties before starting the application.

### Environment Variable Override

You can override ALL credentials with environment variables. When set, environment variables replace the file-based credentials entirely:

```bash
# Using environment variables (overrides file config)
export S3MOCK_ACCESS_KEY=AKIAIOSFODNN7EXAMPLE
export S3MOCK_SECRET_KEY=wJalrXUtnFEMI/K7MDENG/bPxRfiCYEXAMPLEKEY
java -jar target/s3-mock-1.0.0-SNAPSHOT.jar
```

The application checks credentials at startup. Access and secret keys must be non-empty, contain no control characters (including newlines), and access keys must be unique. Both environment variables must be set together. Invalid configuration stops startup with an error that does not print the credential values.

## SigV4 Authentication

S3 Mock uses AWS Signature Version 4 for all S3 operations. The Authorization header format is:

```
Authorization: AWS4-HMAC-SHA256 Credential=AKIAIOSFODNN7EXAMPLE/20261127/us-east-1/s3/aws4_request, SignedHeaders=host;x-amz-content-sha256;x-amz-date, Signature=xxxxx
```

Required headers for all S3 requests:
- `Authorization`: SigV4 signature
- `x-amz-date`: Request date/time (format: `YYYYMMDDTHHmmssZ`)
- `x-amz-content-sha256`: SHA256 hash of request body (or empty hash for GET/DELETE)
- `Host`: Server hostname

### How SigV4 Works

1. **Create Canonical Request**: Format the request (method, path, headers, body)
2. **Create String to Sign**: Hash the canonical request with date/region scope
3. **Calculate Signature**: HMAC-SHA256 sign the string using derived key
4. **Create Authorization Header**: Include credential scope and signature

## Docker Usage

### Using Default Credentials

```bash
docker-compose up
```

The service will use the default credentials defined in `application.properties`.

### Using Custom Credentials

```bash
# Option 1: Edit docker-compose.yml directly
# Uncomment and set:
# - S3MOCK_ACCESS_KEY=AKIAIOSFODNN7EXAMPLE
# - S3MOCK_SECRET_KEY=wJalrXUtnFEMI/K7MDENG/bPxRfiCYEXAMPLEKEY

# Option 2: Pass via command line
docker run \
  -e S3MOCK_ACCESS_KEY=AKIAIOSFODNN7EXAMPLE \
  -e S3MOCK_SECRET_KEY=wJalrXUtnFEMI/K7MDENG/bPxRfiCYEXAMPLEKEY \
  -p 9000:9000 \
  s3-mock:latest
```

## Using with AWS CLI

Configure AWS CLI with the credentials:

```bash
aws configure --profile s3-mock
# AWS Access Key ID: AKIAIOSFODNN7EXAMPLE
# AWS Secret Access Key: wJalrXUtnFEMI/K7MDENG/bPxRfiCYEXAMPLEKEY
# Default region: us-east-1
# Default output format: json

# Use with S3 Mock
aws s3 ls s3://my-bucket --endpoint-url http://localhost:9000 --profile s3-mock
aws s3 cp file.txt s3://my-bucket/file.txt --endpoint-url http://localhost:9000 --profile s3-mock
```

## Using with AWS SDK (Java)

```java
S3Client s3 = S3Client.builder()
    .endpointOverride(URI.create("http://localhost:9000"))
    .region(Region.US_EAST_1)
    .credentialsProvider(StaticCredentialsProvider.create(
        AwsBasicCredentials.create("AKIAIOSFODNN7EXAMPLE", "wJalrXUtnFEMI/K7MDENG/bPxRfiCYEXAMPLEKEY")))
    .build();

s3.listBuckets();
```

## Using with AWS SDK (Python - boto3)

```python
import boto3

s3_client = boto3.client(
    's3',
    endpoint_url='http://localhost:9000',
    aws_access_key_id='AKIAIOSFODNN7EXAMPLE',
    aws_secret_access_key='wJalrXUtnFEMI/K7MDENG/bPxRfiCYEXAMPLEKEY',
    region_name='us-east-1',
    use_ssl=False
)

s3_client.list_buckets()
```

## Using with AWS SDK (Node.js)

```javascript
import { S3Client } from '@aws-sdk/client-s3';

const s3Client = new S3Client({
  region: 'us-east-1',
  endpoint: 'http://localhost:9000',
  credentials: {
    accessKeyId: 'AKIAIOSFODNN7EXAMPLE',
    secretAccessKey: 'wJalrXUtnFEMI/K7MDENG/bPxRfiCYEXAMPLEKEY'
  },
  forcePathStyle: true
});
```

## Using with cURL

Since SigV4 requires cryptographic signing, using cURL directly is complex. Instead:

1. **Use AWS CLI** (recommended - handles signing automatically)
2. **Use aws-cli-local** tool
3. **Implement SigV4 signing in your application**

Example with AWS CLI:
```bash
aws s3 ls --endpoint-url http://localhost:9000 --profile s3-mock
```

## Kubernetes Deployment

To use custom credentials in Kubernetes, set environment variables in the Deployment:

```yaml
apiVersion: apps/v1
kind: Deployment
metadata:
  name: s3-mock
spec:
  template:
    spec:
      containers:
      - name: s3-mock
        image: s3-mock:latest
        env:
        - name: S3MOCK_ACCESS_KEY
          value: "AKIAIOSFODNN7EXAMPLE"
        - name: S3MOCK_SECRET_KEY
          value: "wJalrXUtnFEMI/K7MDENG/bPxRfiCYEXAMPLEKEY"
        ports:
        - containerPort: 9000
```

## Security Notes

⚠️ **Important:** This is a mock implementation for development/testing only:

- SigV4 uses HMAC-SHA256 for cryptographic signing (secure)
- Credentials are signed using the same AWS SigV4 algorithm
- Credentials must still be transmitted over HTTPS in production (use HTTP only for local development)
- Credentials are stored in plain text in configuration files
- Use only for local development and testing
- **Never use in production or with sensitive data**

## Error Responses

### Invalid Credentials

```xml
HTTP/1.1 401 Unauthorized
Content-Type: application/xml

<?xml version="1.0" encoding="UTF-8"?>
<Error>
  <Code>InvalidAccessKeyId</Code>
  <Message>The Access Key Id you provided does not exist in our records.</Message>
</Error>
```

### Malformed Authorization Header

```xml
HTTP/1.1 400 Bad Request
Content-Type: application/xml

<?xml version="1.0" encoding="UTF-8"?>
<Error>
  <Code>InvalidRequest</Code>
  <Message>Invalid authorization header format.</Message>
</Error>
```

### No Authorization Header

If no `Authorization` header is provided, the request is rejected with a 401 Unauthorized response. All S3 operations require valid SigV4 authentication.

Health and actuator endpoints (`/health`, `/actuator/*`) are exempt from authentication for monitoring purposes.

## Testing

Run the authentication tests:

```bash
mvn test -Dtest=ObjectControllerIntegrationTest
```

All S3 operations are tested with proper SigV4 authentication.

## Supported AWS Regions

Currently configured for: `us-east-1`

For other regions, modify the region in SigV4Signer and re-sign requests accordingly.
