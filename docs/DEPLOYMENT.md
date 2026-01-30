# Deployment

> Build, configuration, and deployment guide for Veloce Reader Backend

## Table of Contents

- [Profiles](#profiles)
- [Environment Variables](#environment-variables)
- [Building](#building)
- [Docker](#docker)
- [Kubernetes](#kubernetes)
- [Database Migration](#database-migration)
- [Deploy Order](#deploy-order)
- [Health Probes](#health-probes)
- [Storage Volumes](#storage-volumes)

---

## Profiles

The application uses Spring profiles to manage environment-specific configuration:

| Profile    | Database   | DDL Strategy | H2 Console | Actuator Exposure                  |
|------------|------------|--------------|------------|------------------------------------|
| `dev`      | H2 (file)  | `update`     | Enabled    | Full (health, info, metrics, mappings, env, beans, etc.) |
| `staging`  | PostgreSQL | `update`     | Disabled   | Restricted (health, info, metrics) |
| `prod`     | PostgreSQL | `validate`   | Disabled   | Restricted (health, info, metrics) |

Activate a profile:

```bash
# Via environment variable
SPRING_PROFILES_ACTIVE=prod java -jar app.jar

# Via command line
java -jar app.jar --spring.profiles.active=prod
```

---

## Environment Variables

| Variable                    | Required (prod) | Default                                        | Description                              |
|-----------------------------|-----------------|------------------------------------------------|------------------------------------------|
| `SPRING_PROFILES_ACTIVE`    | Yes             | `dev`                                          | Active Spring profile                    |
| `SPRING_DATASOURCE_URL`     | Yes             | `jdbc:h2:file:./data/veloce-reader`            | JDBC connection URL                      |
| `DB_USERNAME`               | Yes             | `sa` (H2) / `veloce` (PostgreSQL)              | Database username                        |
| `DB_PASSWORD`               | Yes             | *(empty)* (H2) / `veloce` (PostgreSQL)          | Database password                        |
| `KEYCLOAK_ISSUER_URI`       | Yes             | `http://localhost:8180/realms/veloce-reader`    | Keycloak realm issuer URI                |
| `VELOCE_CORS_ORIGINS`       | Yes             | `http://localhost:5173`                         | Comma-separated allowed CORS origins     |
| `VELOCE_STORAGE_BOOKS_PATH` | No              | `./data/books` (dev) / `/data/books` (prod)     | Path for stored EPUB files               |
| `VELOCE_STORAGE_COVERS_PATH`| No              | `./data/covers` (dev) / `/data/covers` (prod)   | Path for stored cover images             |
| `JAVA_OPTS`                 | No              | See Dockerfile                                  | JVM options                              |
| `SERVER_PORT`               | No              | `8080`                                          | HTTP server port                         |

---

## Building

### Local build

```bash
# Compile and run tests
mvn clean verify

# Build JAR (skip tests)
mvn clean package -DskipTests

# The executable JAR is at:
# target/veloce-reader-1.0.0-SNAPSHOT.jar
```

### Run locally

```bash
# Default (dev profile, H2)
java -jar target/veloce-reader-1.0.0-SNAPSHOT.jar

# With staging profile
SPRING_DATASOURCE_URL=jdbc:postgresql://localhost:5432/veloce_reader \
DB_USERNAME=veloce \
DB_PASSWORD=secret \
KEYCLOAK_ISSUER_URI=https://auth.veloce.dev/realms/veloce-reader \
java -jar target/veloce-reader-1.0.0-SNAPSHOT.jar --spring.profiles.active=staging
```

---

## Docker

### Dockerfile

The project uses a runtime-only Dockerfile — the JAR is pre-built by CI:

```dockerfile
FROM eclipse-temurin:24-jre-alpine

WORKDIR /app

RUN addgroup -g 1001 veloce && \
    adduser -u 1001 -G veloce -D veloce

RUN mkdir -p /data/books /data/covers && \
    chown -R veloce:veloce /data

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
```

### Build and run with Docker

```bash
# Build (requires JAR in target/)
mvn clean package -DskipTests
docker build -t veloce-reader-backend:latest .

# Run
docker run -p 8080:8080 \
  -e SPRING_PROFILES_ACTIVE=prod \
  -e SPRING_DATASOURCE_URL=jdbc:postgresql://host.docker.internal:5432/veloce_reader \
  -e DB_USERNAME=veloce \
  -e DB_PASSWORD=secret \
  -e KEYCLOAK_ISSUER_URI=https://auth.veloce.dev/realms/veloce-reader \
  -e VELOCE_CORS_ORIGINS=https://app.veloce.dev \
  -v veloce-books:/data/books \
  -v veloce-covers:/data/covers \
  veloce-reader-backend:latest
```

### JVM container tuning

| Flag                          | Value  | Purpose                                    |
|-------------------------------|--------|--------------------------------------------|
| `-XX:+UseContainerSupport`    | —      | Respect container memory limits            |
| `-XX:MaxRAMPercentage`        | 75.0   | Use up to 75% of container memory for heap |
| `-XX:InitialRAMPercentage`    | 50.0   | Start with 50% of container memory         |
| `-Djava.security.egd`         | file:/dev/./urandom | Faster random number generation |

---

## Kubernetes

### Deployment via ArgoCD

The application is deployed to Kubernetes via **ArgoCD** (GitOps):

- **Infrastructure repo:** `infra-k8s` — contains K8s manifests tracked by ArgoCD
- **Application manifests:** `k8s/` directory in this repo (reference for the infra repo)

### K8s manifests (in `k8s/`)

```
k8s/
├── namespace.yaml       # veloce-reader namespace
├── configmap.yaml       # Non-secret configuration
├── secret.yaml          # Database credentials, Keycloak URI (sealed/external)
├── deployment.yaml      # Pod spec, env vars, probes, volumes
├── service.yaml         # ClusterIP service on port 8080
├── ingress.yaml         # Ingress rules for external access
└── kustomization.yaml   # Kustomize overlay
```

### Key deployment spec highlights

```yaml
# deployment.yaml (simplified)
spec:
  containers:
    - name: veloce-reader-backend
      image: registry.example.com/veloce-reader-backend:latest
      ports:
        - containerPort: 8080
      env:
        - name: SPRING_PROFILES_ACTIVE
          value: "prod"
        - name: SPRING_DATASOURCE_URL
          valueFrom:
            secretKeyRef:
              name: veloce-reader-secret
              key: datasource-url
        # ... other env vars from ConfigMap/Secret
      livenessProbe:
        httpGet:
          path: /actuator/health/liveness
          port: 8080
        initialDelaySeconds: 40
        periodSeconds: 30
      readinessProbe:
        httpGet:
          path: /actuator/health/readiness
          port: 8080
        initialDelaySeconds: 20
        periodSeconds: 10
      volumeMounts:
        - name: book-storage
          mountPath: /data/books
        - name: cover-storage
          mountPath: /data/covers
  volumes:
    - name: book-storage
      persistentVolumeClaim:
        claimName: veloce-books-pvc
    - name: cover-storage
      persistentVolumeClaim:
        claimName: veloce-covers-pvc
```

---

## Database Migration

### Strategy

In production, database migrations must run **before** deploying the new backend version:

1. **Flyway scripts** are in `src/main/resources/db/migration/`
2. The `prod` profile uses `ddl-auto: validate` — the application will **fail to start** if the schema doesn't match
3. Migrations can be run as a Kubernetes Job or manually via `flyway` CLI

### Running migrations

```bash
# Option 1: Flyway CLI
flyway -url=jdbc:postgresql://db:5432/veloce_reader \
       -user=veloce -password=secret \
       -locations=filesystem:src/main/resources/db/migration \
       migrate

# Option 2: Temporary container with ddl-auto=none + Flyway auto-run
# (Spring Boot runs Flyway automatically when on classpath)

# Option 3: K8s Job (before deployment)
kubectl apply -f k8s/migration-job.yaml
```

---

## Deploy Order

When deploying a new version with schema changes:

```
Phase 4: Database migration (Flyway SQL)
    ↓
Phase 1+2: Backend deployment (new JAR)
    ↓
Phase 3: Frontend deployment (new static assets)
```

1. **Phase 4 — Migration:** Run Flyway against the production database
2. **Phase 1+2 — Backend:** Deploy the new backend (validates schema on startup)
3. **Phase 3 — Frontend:** Deploy the new frontend (static files, no downtime)

> **Why this order?** The backend with `ddl-auto: validate` will crash if the schema doesn't match. The frontend should be deployed last because it may depend on new API endpoints.

---

## Health Probes

| Probe      | Endpoint                           | Purpose                    | Timing                      |
|------------|-------------------------------------|----------------------------|-----------------------------|
| Liveness   | `GET /actuator/health/liveness`     | Is the app alive?          | Initial: 40s, Period: 30s   |
| Readiness  | `GET /actuator/health/readiness`    | Can it serve traffic?      | Initial: 20s, Period: 10s   |
| Startup    | `GET /actuator/health`              | Docker HEALTHCHECK         | Initial: 40s, Period: 30s   |

### Health check response

```json
{
  "status": "UP",
  "components": {
    "db": { "status": "UP", "details": { "database": "PostgreSQL" } },
    "diskSpace": { "status": "UP" },
    "livenessState": { "status": "UP" },
    "readinessState": { "status": "UP" }
  }
}
```

---

## Storage Volumes

The application stores two types of files that need persistent storage:

| Volume       | Mount path      | Config property              | Contents                  |
|--------------|-----------------|------------------------------|---------------------------|
| Books        | `/data/books`   | `veloce.storage.books-path`  | Raw EPUB files            |
| Covers       | `/data/covers`  | `veloce.storage.covers-path` | Extracted cover images    |

### Requirements

- Both paths need **read/write** access for the `veloce` user (UID 1001)
- In Kubernetes, use **PersistentVolumeClaims** (PVC)
- Files are content-addressable (keyed by file hash), so they can be safely shared if running multiple replicas with ReadWriteMany (RWX) access mode
- **Backup:** These directories contain the actual book files. Include them in your backup strategy.

### Recommended PVC sizes

| Volume  | Suggested size | Rationale                           |
|---------|---------------|-------------------------------------|
| Books   | 10–50 Gi      | EPUBs typically 1–5MB each          |
| Covers  | 1–5 Gi        | Cover images typically 50–200KB each |
