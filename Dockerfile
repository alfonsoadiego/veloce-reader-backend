# Runtime only - JAR pre-built by CI
FROM eclipse-temurin:24-jre-alpine

WORKDIR /app

# Create non-root user
RUN addgroup -g 1001 veloce && \
    adduser -u 1001 -G veloce -D veloce

# Create data directories
RUN mkdir -p /data/books /data/covers && \
    chown -R veloce:veloce /data

# Copy pre-built JAR from CI
COPY target/*.jar app.jar

RUN chown veloce:veloce app.jar

USER veloce

EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=10s --start-period=40s --retries=3 \
    CMD wget -q --spider http://localhost:8080/actuator/health || exit 1

ENV JAVA_OPTS="-XX:+UseContainerSupport \
    -XX:MaxRAMPercentage=75.0 \
    -XX:InitialRAMPercentage=50.0 \
    -Djava.security.egd=file:/dev/./urandom"

ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar app.jar"]
