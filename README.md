# S3 Mock

![S3-mock-logo](images/S3-mock-logo-100.png)

**S3 Mock** is a lightweight mock implementation of Amazon S3, designed for local development, testing, and educational purposes. It provides S3-compatible APIs without requiring cloud infrastructure or credentials, allowing developers to test S3-dependent applications offline.

* For authentication details, see [AUTHENTICATION.md](AUTHENTICATION.md).
* For deployment instructions and configuration options, see [DEPLOYMENT.md](DEPLOYMENT.md).

## Quick Start

### Prerequisites
- JDK 27+ (or use SDKMan)
- Maven 3.10.0+
- Docker (optional)

### Setup with SDKMan (Recommended)
```bash
sdk env install  # Installs Java 21 and Maven 3.10.0
```

### Build & Run as JAR

```bash
# Build the project
./build.sh

# Run the application
java -jar target/s3-mock-1.0.0-SNAPSHOT.jar

# Application runs on http://localhost:9000
curl http://localhost:9000/health  # Should return OK
```

### Build & Run with Docker

```bash
# Build Docker image
docker build -t s3-mock:latest .

# Run container with volume mount and create a bucket at startup
docker run -p 9000:9000 -e S3MOCK_BUCKET=my-bucket \
  -v ~/s3-data:/data s3-mock:latest

# Or use Docker Compose (rebuilds the image and defaults to creating my-bucket)
docker compose up --build
```

Set `S3MOCK_BUCKET=other-bucket` before `docker-compose up` to choose a
different bucket. The Docker image itself creates a bucket only when
`S3MOCK_BUCKET` is set. In either case, an existing bucket is left unchanged.

### Test with AWS CLI

S3 Mock uses **AWS Signature Version 4 (SigV4)** authentication, the same as real AWS S3.

```bash
# Configure AWS CLI with default credentials
aws configure --profile s3-mock
# AWS Access Key ID: AKIAIOSFODNN7EXAMPLE
# AWS Secret Access Key: wJalrXUtnFEMI/K7MDENG/bPxRfiCYEXAMPLEKEY
# Default region: us-east-1

# List buckets
aws s3 ls --endpoint-url http://localhost:9000 --profile s3-mock

# Create a bucket
aws s3 mb s3://test-bucket --endpoint-url http://localhost:9000 --profile s3-mock

# Upload a file
aws s3 cp file.txt s3://test-bucket/ --endpoint-url http://localhost:9000 --profile s3-mock

# List objects
aws s3 ls s3://test-bucket/ --endpoint-url http://localhost:9000 --profile s3-mock
```

---

## Deployment Options

### Option 1: Standalone JAR

**Build:**
```bash
mvn clean package
```

**Run:**
```bash
java -jar target/s3-mock-1.0.0.jar
```

**Configuration:**
```bash
java -jar target/s3-mock-1.0.0.jar \
  --server.port=9000 \
  --s3mock.storage.path=/var/s3-data
```

**Default Storage:** `${user.home}/.s3-mock/storage/`

---

### Option 2: Docker Container

**Build:**
```bash
docker build -t s3-mock:latest .
```

**Run (local):**
```bash
docker run -p 9000:9000 \
  -v ~/s3-data:/data \
  s3-mock:latest
```

**Docker Compose:**
```yaml
services:
  s3-mock:
    build: .
    # alternatively from Docker Hub
    # image: patrickfust/s3-mock:1.0.0
    ports:
      - "9000:9000"
    volumes:
      - s3-data:/data
    environment:
      - S3MOCK_BUCKET=my-bucket # If you want to create a default bucket
      - S3MOCK_ACCESS_KEY=AKIAIOSFODNN7EXAMPLE
      - S3MOCK_SECRET_KEY=wJalrXUtnFEMI/K7MDENG/bPxRfiCYEXAMPLEKEY
      - S3_REGION=eu-central-1

volumes:
  s3-data:
    driver: local
```

---

## Project Overview

Enable developers to build and test S3-integrated applications locally with minimal setup overhead, using a self-contained, containerizable application.

## Technology Stack

| Component        | Technology  | Version        |
|------------------|-------------|----------------|
| Framework        | Spring Boot | 4.1.1          |
| Language         | Java        | 27             |
| Groovy           | Groovy      | 5.0.0          |
| Build Tool       | Maven       | 3.10.0         |
| Testing          | Spock       | 2.4-groovy-5.0 |
| Containerization | Docker      | Latest         |

**Rationale:**
- **Spring Boot**: Rapid development, embedded server, cloud-native ready
- **Latest Java**: Performance improvements, pattern matching, records support
- **Maven**: Industry standard, excellent dependency management
- **Spock**: BDD-style testing, excellent readability, strong assertion DSL
- **Docker**: Platform-agnostic deployment, easy integration with orchestration tools (K8s, Docker Compose)

## Architecture

### Core Components

```
s3-mock/
├── src/main/java/dk/fust/s3mock/
│   ├── controller/        # S3 API endpoints
│   ├── service/           # Business logic (upload, download, delete)
│   ├── storage/           # File system abstraction
│   ├── model/             # Domain objects (Bucket, Object metadata)
│   ├── exception/         # Custom exceptions
│   ├── config/            # Spring configuration
│   └── S3MockApplication.java
├── src/main/resources/
│   └── application.properties     # Spring Boot configuration
├── src/test/groovy/dk/fust/s3mock/
│   ├── controller/        # Controller tests
│   ├── service/           # Service tests
│   ├── storage/           # Storage layer tests
│   ├── config/            # Configuration tests
│   ├── BaseSpec.groovy    # Base test class
│   └── S3MockApplicationSpec.groovy
├── pom.xml                # Maven configuration
├── Dockerfile             # Multi-stage Docker build
├── docker-compose.yml     # Local development setup
├── build.sh               # Build script
├── .github/workflows/     # CI/CD pipeline
└── .sdkmanrc              # SDK versions (Java 27, Maven 3.10.0)
```

### Storage Layer

Files are stored in a configurable directory on the host machine:

**Standalone (JAR):**

```
~/.s3-mock/storage/
├── bucket-1/
│   ├── object-1.txt
│   └── object-2.bin
└── bucket-2/
    └── object-3.pdf
```

**Docker Container:**
- Mount a host directory or Persistent Volume (PVC) at `/data`
- Application stores all files in `/data/buckets/`

## Supported S3 Operations

### Core Operations
- **CreateBucket**: Create new bucket
- **DeleteBucket**: Remove empty bucket
- **ListBuckets**: List all buckets
- **PutObject**: Upload file (single-part)
- **GetObject**: Download file
- **DeleteObject**: Remove object
- **ListObjects**: List objects in bucket
- **HeadBucket**: Check bucket existence
- **HeadObject**: Get object metadata

### Metadata Support
- Last-Modified timestamp
- Content-Type
- Content-Length
- ETag (MD5)
- Custom metadata (x-amz-meta-* headers)

## Configuration

**application.properties:**
```properties
# Server
server.port=9000
server.servlet.context-path=/

# Storage
s3mock.storage.path=${user.home}/.s3-mock/storage
s3mock.storage.max-object-size=5GB

# S3 Compatibility
s3mock.region=us-east-1
s3mock.signature-version=4

# Logging
logging.level.dk.fust.s3mock=INFO
logging.level.org.springframework=WARN

# Actuator
management.endpoints.web.exposure.include=health,ready,info
management.health.probes.enabled=true
```

## Development

### Prerequisites
- JDK 27+ (Temurin recommended)
- Maven 3.10.0+
- Docker (for container builds)

### Local Setup
```bash
git clone <repo>
cd s3-mock

# Install SDK versions (optional, requires SDKMan)
sdk env install

# Build the project
./build.sh

# Or manually
mvn clean install

# Run the application
mvn spring-boot:run
```

### Testing
```bash
# Run all tests (Spock specs)
mvn test

# Run specific test
mvn test -Dtest=S3MockApplicationSpec

# Run with code coverage
mvn clean test jacoco:report
# Coverage report at: target/site/jacoco/index.html

# Run only integration tests
mvn verify

# Watch mode (requires shell integration)
mvn spring-boot:run -Dspring-boot.run.fork=false
```

### Testing with AWS SDK
```java
S3Client s3 = S3Client.builder()
    .endpointOverride(URI.create("http://localhost:9000"))
    .region(Region.US_EAST_1)
    .credentialsProvider(StaticCredentialsProvider.create(
        AwsBasicCredentials.create("test", "test")))
    .build();

s3.createBucket(r -> r.bucket("my-bucket"));
```

## API Endpoints

| Method | Endpoint | Purpose |
|--------|----------|---------|
| GET | `/` | List buckets |
| PUT | `/{bucket}` | Create bucket |
| DELETE | `/{bucket}` | Delete bucket |
| GET | `/{bucket}` | List objects |
| PUT | `/{bucket}/{key}` | Upload object |
| GET | `/{bucket}/{key}` | Download object |
| DELETE | `/{bucket}/{key}` | Delete object |
| HEAD | `/{bucket}` | Check bucket |
| HEAD | `/{bucket}/{key}` | Get object metadata |

## Storage Guarantees

- **Durability**: Files persist across restarts (stored on host filesystem)
- **Concurrency**: Thread-safe object access via Spring's managed services
- **Quota**: Limited only by available disk space

## API Documentation

### Response Headers

All responses include standard S3 headers:

| Header | Description |
|--------|-------------|
| `x-amz-request-id` | Unique request identifier (UUID) |
| `x-amz-version-id` | Version ID for versioned objects (future feature) |
| `ETag` | MD5 hash of object content (for objects) |
| `Content-Type` | MIME type of object |
| `Content-Length` | Size in bytes |
| `Last-Modified` | Timestamp of last modification |

---

### CORS Support

The S3 mock server supports CORS (Cross-Origin Resource Sharing) for browser-based requests.

**CORS Configuration:**
- **Allowed Origins:** `*` (all origins)
- **Allowed Methods:** GET, POST, PUT, DELETE, HEAD, OPTIONS
- **Allowed Headers:** All headers
- **Exposed Headers:** 
  - `Content-Type`
  - `Content-Length`
  - `ETag`
  - `x-amz-request-id`
  - `x-amz-version-id`
- **Max Age:** 3600 seconds

**Example Browser Request:**
```javascript
// JavaScript fetch API
fetch('http://localhost:9000/my-bucket/file.txt', {
  method: 'GET',
  mode: 'cors',
  credentials: 'omit'
})
.then(response => response.blob())
.then(blob => console.log('Downloaded:', blob.size, 'bytes'));
```

---

### Custom Metadata

Upload objects with custom metadata using `x-amz-meta-*` headers:

**cURL:**
```bash
curl -X PUT http://localhost:9000/my-bucket/file.txt \
  --data-binary @file.txt \
  -H "x-amz-meta-author: john" \
  -H "x-amz-meta-version: 1.0" \
  -H "x-amz-meta-environment: production"
```

**Java SDK:**
```java
s3.putObject(r -> r
    .bucket("my-bucket")
    .key("file.txt")
    .metadata(Map.of(
        "author", "john",
        "version", "1.0",
        "environment", "production"
    )),
    RequestBody.fromFile(new File("file.txt")));
```

**Python (boto3):**
```python
s3_client.upload_file(
    'file.txt',
    'my-bucket',
    'file.txt',
    ExtraArgs={
        'Metadata': {
            'author': 'john',
            'version': '1.0',
            'environment': 'production'
        }
    }
)
```

---

### Error Responses

All error responses follow S3 error format:

**404 Not Found:**
```xml
<?xml version="1.0" encoding="UTF-8"?>
<Error>
  <Code>NoSuchBucket</Code>
  <Message>The specified bucket does not exist</Message>
</Error>
```

**Common Error Codes:**
- `NoSuchBucket`: Bucket does not exist
- `NoSuchKey`: Object does not exist
- `BucketAlreadyExists`: Bucket name already taken
- `BucketNotEmpty`: Cannot delete bucket with objects

---

### Integration Examples

**AWS CLI Configuration:**
```bash
aws configure --profile s3-mock
# AWS Access Key ID: AKIAIOSFODNN7EXAMPLE
# AWS Secret Access Key: wJalrXUtnFEMI/K7MDENG/bPxRfiCYEXAMPLEKEY
# Default region: us-east-1
# Default output format: json

# Use with endpoint override (SigV4 authentication handled automatically)
aws s3 ls s3://my-bucket --endpoint-url http://localhost:9000 --profile s3-mock
aws s3 cp file.txt s3://my-bucket/file.txt --endpoint-url http://localhost:9000 --profile s3-mock
```

**Java Integration:**
```java
S3Client s3 = S3Client.builder()
    .endpointOverride(URI.create("http://localhost:9000"))
    .region(Region.US_EAST_1)
    .credentialsProvider(StaticCredentialsProvider.create(
        AwsBasicCredentials.create("AKIAIOSFODNN7EXAMPLE", "wJalrXUtnFEMI/K7MDENG/bPxRfiCYEXAMPLEKEY")))
    .forcePathStyle(true)
    .build();
// SigV4 signing is handled automatically by the SDK
```

**Python Integration:**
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
# SigV4 signing is handled automatically by boto3
```

**Node.js (AWS SDK v3):**
```javascript
import { S3Client, GetObjectCommand } from '@aws-sdk/client-s3';

const s3Client = new S3Client({
  region: 'us-east-1',
  endpoint: 'http://localhost:9000',
  credentials: {
    accessKeyId: 'AKIAIOSFODNN7EXAMPLE',
    secretAccessKey: 'wJalrXUtnFEMI/K7MDENG/bPxRfiCYEXAMPLEKEY'
  },
  forcePathStyle: true
});
// SigV4 signing is handled automatically by the SDK
```
- **Cleanup**: Manual deletion via API or filesystem removal

## Security Notes

This is a **mock for development only**:
- **AWS SigV4 authentication** enabled (same cryptographic signing as real S3)
- **No encryption at rest** — credentials stored in plain text in configuration
- **No HTTPS support** — use HTTP only for local development
- **No audit logging**
- **Never use in production or with sensitive data**

For authentication details, see [AUTHENTICATION.md](AUTHENTICATION.md).

## Troubleshooting

| Issue | Solution |
|-------|----------|
| "Address already in use" | Change port: `--server.port=9001` |
| "Permission denied" storage directory | Ensure write permissions: `chmod 755 ~/.s3-mock` |
| Docker container won't start | Check logs: `docker logs <container-id>` |
| Objects not persisting | Verify mount path is writable |

## Contributing

- Tests must be written in Spock
- Follow Spring conventions for bean naming and configuration
- Ensure all public APIs are tested
- Keep dependencies minimal

## References

- [AWS S3 API Reference](https://docs.aws.amazon.com/AmazonS3/latest/API/Welcome.html)
- [Spring Boot Documentation](https://spring.io/projects/spring-boot)
- [Spock Framework](https://spockframework.org/)
