# Veloce Reader Backend

Backend del lector RSVP (Rapid Serial Visual Presentation) para EPUBs, self-hosted.

## Stack

- **Java 25** + **Spring Boot 3.5.5**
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

- Java 25+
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

## Licencia

MIT
