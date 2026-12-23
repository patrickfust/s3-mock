# S3 Mock Deployment Guide

This guide covers deployment options for the S3 Mock application across different environments.

## Table of Contents

- [JAR Deployment](#jar-deployment)
- [Docker Deployment](#docker-deployment)
- [Kubernetes Deployment](#kubernetes-deployment)
- [Configuration](#configuration)
- [Health Checks](#health-checks)
- [Performance Tuning](#performance-tuning)
- [Troubleshooting](#troubleshooting)

---

## JAR Deployment

### Prerequisites

- Java 21 or higher
- 256 MB minimum RAM (512 MB recommended)

### Installation

1. Build the application:
```bash
mvn clean package
```

2. Run the JAR:
```bash
java -jar target/s3-mock-*.jar
```

The application will start on `http://localhost:9000`

### Environment Variables

The application reads configuration from Spring properties and supports these
environment-variable overrides:

| Variable | Default | Description |
|----------|---------|-------------|
| `S3MOCK_STORAGE_PATH` | `${user.home}/.s3-mock/storage` | Directory where buckets and objects are stored. Set this to a persistent, writable path. |
| `S3MOCK_BUCKET` | Empty | Create this bucket at startup if it does not already exist. |
| `S3_REGION` | `eu-central-1` | Default region used for newly created buckets and bucket-location responses. |
| `S3MOCK_ACCESS_KEY` and `S3MOCK_SECRET_KEY` | Credentials in `application.properties` | Override all configured credentials. Set both variables together. |
| `SERVER_PORT` | `9000` | HTTP port when running the JAR. |

For example:

```bash
S3MOCK_STORAGE_PATH=/var/s3-mock/storage \
S3MOCK_BUCKET=my-bucket \
S3_REGION=eu-central-1 \
java -jar target/s3-mock-*.jar
```

JVM options such as memory limits can be passed directly to `java`:

```bash
java -XX:+UseG1GC -XX:MaxRAMPercentage=75.0 \
  -jar target/s3-mock-*.jar
```

---

## Docker Deployment

### Build Docker Image

```bash
docker build -t s3-mock:latest .
```

### Run Docker Container

```bash
docker run -d \
  --name s3-mock \
  -p 9000:9000 \
  -e S3MOCK_STORAGE_PATH=/data/storage \
  -e S3MOCK_BUCKET=my-bucket \
  -v s3-data:/data \
  s3-mock:latest
```

Set `S3MOCK_BUCKET` to have the container create that bucket at startup if it
does not already exist. Leave it unset to start without creating a bucket.

### Docker Compose

By default, Compose creates the `my-bucket` bucket at startup if it does not
already exist. Set `S3MOCK_BUCKET` in the environment (or change the value in
`docker-compose.yml`) to use a different bucket:

```bash
S3MOCK_BUCKET=other-bucket docker-compose up -d
```

An existing bucket is left unchanged. To start without creating a bucket, run
the Docker image directly without setting `S3MOCK_BUCKET`.

Use `docker compose up --build` after changing the application or Dockerfile;
plain `docker compose up` can reuse an existing image and therefore run stale
application code.

Verify the container is running:
```bash
docker-compose ps
docker-compose logs -f s3-mock
```

### Environment Variables

In Docker, `S3MOCK_STORAGE_PATH` must point inside the mounted volume.
Without a volume mount, stored data is lost when the container is removed.

The following options are specific to the Docker image or Compose setup:

| Variable | Default | Description |
|----------|---------|-------------|
| `JAVA_OPTS` | `-XX:+UseG1GC -XX:MaxRAMPercentage=75.0` | JVM options |
| `S3MOCK_STORAGE_PATH` | `${user.home}/.s3-mock/storage` | Storage directory path. Docker Compose overrides this with `/data/storage`. |
| `S3MOCK_BUCKET` | `my-bucket` (Compose); empty (Docker image) | Bucket to create at startup if it does not exist |
| `S3MOCK_ACCESS_KEY` and `S3MOCK_SECRET_KEY` | Built-in credentials | Optional credential override. Configure both variables together; they replace all built-in credentials. |
| `SPRING_PROFILES_ACTIVE` | - | Spring profiles (e.g., docker, prod) |

---

## Configuration

### application.properties

Key configuration options:

```properties
# Server
server.port=9000
server.shutdown=graceful
spring.lifecycle.timeout-per-shutdown-phase=30s

# Storage
s3mock.storage.path=/data/storage
s3mock.storage.max-object-size=5GB
s3mock.region=us-east-1

# Logging
logging.level.root=WARN
logging.level.dk.fust.s3mock=INFO

# Health checks
management.endpoints.web.exposure.include=health,ready,info
management.endpoint.health.show-details=always
```

### Environment-Specific Profiles

```bash
# Development
java -Dspring.profiles.active=dev -jar s3-mock.jar

# Docker
java -Dspring.profiles.active=docker -jar s3-mock.jar

# Production
java -Dspring.profiles.active=prod -jar s3-mock.jar
```

---

## Health Checks

The application provides two health check endpoints:

### Liveness Probe (`/health`)

Indicates if the application is alive and responsive.

```bash
curl http://localhost:9000/health
```

Response:
```json
{
  "status": "UP"
}
```

### Readiness Probe (`/ready`)

Indicates if the application is ready to accept requests.

```bash
curl http://localhost:9000/ready
```

Response:
```json
{
  "status": "UP",
  "details": {
    "status": "Application is ready to accept requests"
  }
}
```

### Docker Health Check

The Dockerfile includes a health check:

```dockerfile
HEALTHCHECK --interval=30s --timeout=5s --start-period=10s --retries=3 \
  CMD curl -f http://localhost:9000/health || exit 1
```

---

## Performance Tuning

### JVM Garbage Collection

The default configuration uses G1GC:

```bash
java -XX:+UseG1GC \
     -XX:MaxRAMPercentage=75.0 \
     -XX:+UnlockDiagnosticVMOptions \
     -XX:G1SummarizeRSetStatsPeriod=1 \
     -jar s3-mock.jar
```

### Memory Configuration

| Deployment | Minimum | Recommended | Maximum |
|-----------|---------|-------------|---------|
| JAR | 256 MB | 512 MB | 2 GB |
| Docker | 256 MB | 512 MB | 2 GB |
| Kubernetes | 256 MB | 512 MB | 2 GB (per pod) |

### Thread Pool Tuning

For high-concurrency workloads, increase Tomcat thread pools:

```properties
server.tomcat.threads.max=400
server.tomcat.threads.min-spare=20
```

### Storage Performance

- Use fast storage backends (SSD recommended)
- For Kubernetes, consider using `volumeClaimTemplates` for StatefulSet
- Monitor disk I/O for performance bottlenecks

---

## Troubleshooting

### Application Won't Start

```bash
# Check logs
docker logs s3-mock

# Verify port availability
lsof -i :9000  # Linux/Mac
netstat -ano | findstr :9000  # Windows
```

### Health Check Failing

```bash
# Test manually
curl -v http://localhost:9000/health

# Check application logs
docker logs s3-mock | grep -i health

# Verify network connectivity
docker exec s3-mock curl -f http://localhost:9000/health
```

### High Memory Usage

1. Reduce JVM heap percentage:
   ```bash
   java -XX:MaxRAMPercentage=50.0 -jar s3-mock.jar
   ```

2. Adjust Kubernetes resource limits:
   ```yaml
   resources:
     limits:
       memory: "256Mi"
   ```

### Slow Performance

1. Check disk space:
   ```bash
   df -h /data/storage
   ```

2. Increase thread pools:
   ```properties
   server.tomcat.threads.max=400
   ```

3. Monitor with Prometheus (optional):
   - Enable metrics: `management.endpoints.web.exposure.include=metrics`
   - Scrape endpoint: `http://localhost:9000/actuator/prometheus`

---

## Security Best Practices

1. **Network Policies**: Restrict traffic to S3 Mock using Kubernetes NetworkPolicy
2. **RBAC**: Use provided RBAC configuration to limit service account permissions
3. **Storage**: Ensure PVC uses encrypted storage backend
4. **Image**: Build from latest base image and regularly scan for vulnerabilities
5. **Resource Limits**: Always set resource limits to prevent DoS

---

## Monitoring

### Docker

```bash
# Check resource usage
docker stats s3-mock

# View logs
docker logs -f s3-mock --tail 100
```

### Custom Metrics

The application exposes health metrics at:
- `/actuator/health` - Full health status
- `/actuator/health/liveness` - Liveness probe
- `/actuator/health/readiness` - Readiness probe

---

## Support & Feedback

For issues or feature requests, visit:
https://github.com/patrickfust/s3-mock
