# Stage 1: Build
FROM maven:3.10-eclipse-temurin-27 AS builder

WORKDIR /build

# Copy pom.xml first for better layer caching
COPY pom.xml .

# Copy source code
COPY src ./src

# Build the application
RUN mvn clean package -DskipTests

# Stage 2: Runtime
FROM eclipse-temurin:27-jre-resolute

LABEL maintainer="patrick.fust@gmail.com"
LABEL description="S3 Mock - Lightweight S3-compatible mock for local development"

WORKDIR /app

# Install the health check utility and create a non-root user for security
RUN apt-get update && apt-get install -y --no-install-recommends curl && \
    rm -rf /var/lib/apt/lists/* && \
    usermod --login s3mock --home /home/s3mock --move-home ubuntu && \
    groupmod --new-name s3mock ubuntu && \
    mkdir -p /data && \
    chown -R s3mock:s3mock /app /data

# Copy JAR from builder stage
COPY --from=builder /build/target/s3-mock-*.jar ./s3-mock.jar

# Change ownership
RUN chown s3mock:s3mock /app/s3-mock.jar

# Switch to non-root user
USER s3mock

# Expose port
EXPOSE 9000

# Health check
HEALTHCHECK --interval=30s --timeout=5s --start-period=10s --retries=3 \
  CMD curl -f http://localhost:9000/health || exit 1

# Set JVM options
ENV JAVA_OPTS="-XX:+UseG1GC -XX:MaxRAMPercentage=75.0 -XX:+UnlockDiagnosticVMOptions -XX:G1SummarizeRSetStatsPeriod=1"

# Run the application
CMD ["java", "-jar", "s3-mock.jar", "--server.port=9000"]
