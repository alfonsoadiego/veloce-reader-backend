# Veloce Reader Backend

[English](README.md)

Backend del lector RSVP (Rapid Serial Visual Presentation) para EPUBs, self-hosted.

## Stack

- **Java 24** + **Spring Boot 3.5.5**
- **Maven** para gestión de dependencias
- **PostgreSQL** (producción) / **H2** (desarrollo)
- **Testcontainers** + **WireMock** para tests de integración

## Arquitectura

```
┌─────────────────────────────────────────────────────────────┐
│                      Controllers                            │
│  BookController │ ReaderController │ OPDSController         │
└────────┬────────────────┬────────────────┬──────────────────┘
         │                │                │
         ▼                ▼                ▼
┌─────────────────────────────────────────────────────────────┐
│                       Services                              │
│  LibraryService │ ReadingProgressService │ OPDSClientService│
│  EpubParserService │ TextProcessorService │ StorageService  │
└────────┬────────────────┬────────────────┬──────────────────┘
         │                │                │
         ▼                ▼                ▼
┌─────────────────────────────────────────────────────────────┐
│                     Repositories                            │
│     BookRepository │ ReadingProgressRepository              │
│                  UserSettingsRepository                     │
└─────────────────────────────────────────────────────────────┘
```

## Módulos principales

| Módulo | Descripción |
|--------|-------------|
| **EpubParserService** | Parsea archivos EPUB, extrae metadata y capítulos |
| **TextProcessorService** | Convierte texto en tokens RSVP con ORP y delays |
| **ORPCalculator** | Calcula el Optimal Recognition Point de cada palabra |
| **LibraryService** | Gestión de biblioteca (upload, listado, eliminación) |
| **ReadingProgressService** | Tracking de progreso de lectura |
| **OPDSClientService** | Cliente OPDS para integración con Calibre |

## API REST

### Books

| Método | Endpoint | Descripción |
|--------|----------|-------------|
| `GET` | `/api/books` | Listar todos los libros |
| `POST` | `/api/books/upload` | Subir un EPUB (multipart) |
| `GET` | `/api/books/{id}` | Obtener metadata de un libro |
| `DELETE` | `/api/books/{id}` | Eliminar un libro |
| `GET` | `/api/books/{id}/content` | Obtener contenido tokenizado |
| `GET` | `/api/books/{id}/cover` | Obtener portada |

### Reading Progress

| Método | Endpoint | Descripción |
|--------|----------|-------------|
| `GET` | `/api/reader/{bookId}/progress` | Obtener progreso |
| `PUT` | `/api/reader/{bookId}/progress` | Actualizar progreso |
| `DELETE` | `/api/reader/{bookId}/progress` | Resetear progreso |

### OPDS (Calibre Integration)

| Método | Endpoint | Descripción |
|--------|----------|-------------|
| `POST` | `/api/opds/configure` | Configurar servidor OPDS |
| `GET` | `/api/opds/configuration` | Obtener configuración actual |
| `DELETE` | `/api/opds/configuration` | Eliminar configuración |
| `GET` | `/api/opds/catalog` | Obtener catálogo |
| `GET` | `/api/opds/search?q={query}` | Buscar en catálogo |
| `POST` | `/api/opds/import/{entryId}` | Importar libro desde OPDS |

## ORP (Optimal Recognition Point)

El algoritmo ORP determina el punto óptimo de fijación visual en cada palabra:

| Longitud palabra | Índice ORP |
|------------------|------------|
| 1-3 caracteres | 0 |
| 4-5 caracteres | 1 |
| 6-9 caracteres | 2 |
| 10-13 caracteres | 3 |
| 14+ caracteres | 4 |

## Desarrollo

### Requisitos

- Java 24+
- Maven 3.9+
- Docker (para tests de integración)

### Ejecutar en desarrollo

```bash
# Compilar
mvn compile

# Ejecutar
mvn spring-boot:run

# O con perfil específico
mvn spring-boot:run -Dspring-boot.run.profiles=dev
```

### Tests

```bash
# Solo tests unitarios
mvn test

# Solo tests de integración (requiere Docker)
mvn verify -DskipUnitTests

# Todos los tests
mvn verify

# Test específico
mvn test -Dtest=EpubParserServiceTest
```

### Estructura de tests

```
src/test/java/
├── controller/          # Tests de controladores (@WebMvcTest)
├── service/             # Tests de servicios (unitarios)
├── integration/         # Tests de integración (*IT.java)
│   ├── BookFlowIT.java
│   ├── ProgressIT.java
│   └── OPDSIT.java
└── pact/                # Contract tests (Pact)
```

## Build

### JAR

```bash
mvn clean package -DskipTests
java -jar target/veloce-reader-1.0.0-SNAPSHOT.jar
```

### Docker

```bash
docker build -t veloce-reader-backend .
docker run -p 8080:8080 veloce-reader-backend
```

## Actuator Endpoints

| Endpoint | Descripción |
|----------|-------------|
| `GET /actuator` | Lista todos los endpoints disponibles |
| `GET /actuator/health` | Estado de salud de la aplicación |
| `GET /actuator/info` | Información de la aplicación |
| `GET /actuator/metrics` | Métricas de la aplicación |
| `GET /actuator/mappings` | Todos los endpoints REST mapeados |
| `GET /actuator/configprops` | Propiedades de configuración |
| `GET /actuator/env` | Variables de entorno |
| `GET /actuator/beans` | Beans de Spring cargados |
| `GET /actuator/conditions` | Condiciones de auto-configuración |
| `GET /actuator/loggers` | Configuración de loggers |

## Configuración

### application.yml

```yaml
veloce:
  storage:
    books-path: /data/books      # Directorio para EPUBs
    covers-path: /data/covers    # Directorio para portadas

spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/veloce_reader
    username: veloce
    password: secret
```

### Variables de entorno

| Variable | Descripción | Default |
|----------|-------------|---------|
| `VELOCE_STORAGE_BOOKS_PATH` | Ruta almacenamiento EPUBs | `/data/books` |
| `VELOCE_STORAGE_COVERS_PATH` | Ruta almacenamiento portadas | `/data/covers` |
| `SPRING_DATASOURCE_URL` | URL base de datos | H2 en memoria |

## CI/CD (GitLab)

### Pipeline

**Push a main:**
```
┌──────────────────────────┐     ┌─────────┐     ┌──────┐
│          test            │ ──► │  build  │ ──► │ push │
│ unit ║ integration (||)  │     │   JAR   │     │:sha  │
└──────────────────────────┘     └─────────┘     └──────┘
```

**Release (RELEASE_TYPE=patch|minor|major):**
```
┌──────────────────────────┐     ┌─────────────────┐
│          test            │ ──► │ create-release  │ ──► (crea tag vX.Y.Z)
│ unit ║ integration (||)  │     │ (espera tests)  │
└──────────────────────────┘     └─────────────────┘
                                          │
                                          ▼ (nueva pipeline)
                               ┌───────────────┐     ┌──────────────┐     ┌──────────────┐
                               │ build-release │ ──► │ push-release │ ──► │ update-infra │
                               │   (sin tests) │     │   :vX.Y.Z    │     │   (GitOps)   │
                               └───────────────┘     └──────────────┘     └──────────────┘
```

### Stages

| Stage | Job | Cuándo corre | Descripción |
|-------|-----|--------------|-------------|
| `test` | `test:unit` | main, MRs, releases | Tests unitarios con Surefire |
| `test` | `test:integration` | main, MRs, releases | Tests de integración con Failsafe + Testcontainers |
| `build` | `build` | main (no tags, no releases) | Empaqueta JAR |
| `build` | `build-release` | solo tags `vX.Y.Z` | Empaqueta JAR para release |
| `release` | `create-release` | manual con RELEASE_TYPE | Crea tag semántico **después de tests** |
| `push` | `push` | main | Construye imagen Docker `:sha`, `:main`, `:latest` |
| `push` | `push-release` | solo tags `vX.Y.Z` | Construye imagen Docker `:vX.Y.Z` |
| `deploy` | `update-infra` | solo tags `vX.Y.Z` | Actualiza `infra-k8s` para GitOps |

**Importante**: `create-release` tiene `needs: [test:unit, test:integration]` - el tag solo se crea si los tests pasan.

### Tests en paralelo

Los tests unit e integration corren en paralelo en jobs separados:

```yaml
test:unit:
  script:
    - mvn test -DskipIntegrationTests=true -B

test:integration:
  script:
    - mvn verify -DskipUnitTests=true -B
```

### Testcontainers en CI

Para que Testcontainers funcione en GitLab CI con Docker nativo (socket montado):

```yaml
test:integration:
  variables:
    TESTCONTAINERS_RYUK_DISABLED: "true"  # Sin Ryuk en CI
  before_script:
    - apt-get update -qq && apt-get install -y -qq iproute2 > /dev/null
  script:
    - |
      # Detectar IP del host Docker dinámicamente
      DOCKER_HOST_IP=$(ip route | grep default | awk '{print $3}')
      TESTCONTAINERS_HOST_OVERRIDE=$DOCKER_HOST_IP mvn verify -DskipUnitTests=true -B
```

**¿Por qué esta configuración?**

1. **`TESTCONTAINERS_RYUK_DISABLED=true`**: Ryuk limpia contenedores huérfanos, pero falla al conectar en CI. Los contenedores se limpian automáticamente al terminar el job.

2. **`TESTCONTAINERS_HOST_OVERRIDE`**: El runner de Maven corre en un contenedor Docker. Testcontainers crea PostgreSQL en el *host* Docker. Sin override, intenta conectar a `localhost` del contenedor del runner (incorrecto). Con el gateway IP del host, la conexión funciona.

3. **`iproute2`**: La imagen Maven no incluye el comando `ip`. Se instala para detectar la IP del gateway.

### Cache de Maven

```yaml
variables:
  MAVEN_OPTS: "-Dmaven.repo.local=$CI_PROJECT_DIR/.m2/repository"

cache:
  key: maven-${CI_COMMIT_REF_SLUG}
  paths:
    - .m2/repository/
```

El caché de dependencias Maven se almacena en S3/MinIO y se reutiliza entre pipelines de la misma rama.

### Crear release

1. Ir a **CI/CD → Pipelines → Run Pipeline**
2. Añadir variable: `RELEASE_TYPE` = `patch` | `minor` | `major`
3. Click en **Run Pipeline**
4. El job `create-release` crea el tag y dispara el pipeline de release

## Licencia

MIT
