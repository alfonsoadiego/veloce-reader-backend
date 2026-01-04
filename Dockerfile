# Stage 1: Build with Maven
FROM maven:3.9-eclipse-temurin-24 AS builder

WORKDIR /app

# Copy pom.xml first to leverage Docker cache for dependencies
COPY pom.xml .

# Download dependencies offline (cached layer)
RUN mvn dependency:go-offline -B

# Copy source code
COPY src ./src

# Build the application (skip tests - they run in CI)
RUN mvn package -DskipTests -B

# Stage 2: Runtime with minimal JRE
FROM eclipse-temurin:24-jre-alpine

WORKDIR /app

# Create non-root user for security
RUN addgroup -g 1001 veloce && \
    adduser -u 1001 -G veloce -D veloce

# Create data directories (ephemeral by default, can mount PV if needed)
RUN mkdir -p /data/books /data/covers && \
    chown -R veloce:veloce /data

# Copy the built JAR from builder stage
COPY --from=builder /app/target/*.jar app.jar

# Change ownership of app files
RUN chown veloce:veloce app.jar

# Switch to non-root user
USER veloce

# Expose Spring Boot default port
EXPOSE 8080

# Health check using actuator
HEALTHCHECK --interval=30s --timeout=10s --start-period=40s --retries=3 \
    CMD wget -q --spider http://localhost:8080/actuator/health || exit 1

# JVM tuning for containers
ENV JAVA_OPTS="-XX:+UseContainerSupport \
    -XX:MaxRAMPercentage=75.0 \
    -XX:InitialRAMPercentage=50.0 \
    -Djava.security.egd=file:/dev/./urandom"

# Run the application with production profile
ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]
