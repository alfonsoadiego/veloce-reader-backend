# Backend Architecture

> Veloce Reader — RSVP EPUB Reader Backend

## Table of Contents

- [Overview](#overview)
- [Tech Stack](#tech-stack)
- [Package Structure](#package-structure)
- [Layer Architecture](#layer-architecture)
- [Database](#database)
- [Design Patterns](#design-patterns)
- [External Integrations](#external-integrations)
- [Storage](#storage)
- [Text Processing Pipeline](#text-processing-pipeline)

---

## Overview

The Veloce Reader backend is a Spring Boot REST API that manages EPUB books, reading progress, notes, user settings, and OPDS catalog integration. It processes EPUB files into tokenized content optimized for RSVP (Rapid Serial Visual Presentation) reading.

| Property       | Value                          |
|----------------|--------------------------------|
| Framework      | Spring Boot 3.5.5              |
| Language       | Java 24                        |
| Build tool     | Maven                          |
| Artifact       | `com.veloce:veloce-reader`     |
| Packaging      | JAR (executable)               |
| Entry point    | `VeloceReaderApplication.java` |

---

## Tech Stack

| Category          | Technology                                            |
|-------------------|-------------------------------------------------------|
| Web               | Spring Web MVC                                        |
| Persistence       | Spring Data JPA + Hibernate ORM                       |
| Validation        | Spring Validation (Jakarta Bean Validation)           |
| HTTP client       | Spring WebFlux (`WebClient`) — for OPDS integration   |
| Security          | Spring Security OAuth2 Resource Server (JWT/Keycloak) |
| Monitoring        | Spring Boot Actuator                                  |
| Database (dev)    | H2 (file-based)                                       |
| Database (prod)   | PostgreSQL 16                                         |
| EPUB parsing      | epublib-core 3.1 + jsoup 1.17.2                       |
| Code generation   | Lombok 1.18.40 + MapStruct 1.5.5                      |
| Testing           | JUnit 5, Mockito, Testcontainers 2.x, Pact 4.6.5     |

---

## Package Structure

```
com.veloce.reader
├── VeloceReaderApplication.java     # Spring Boot entry point
├── config/
│   └── SecurityConfig.java          # OAuth2 Resource Server + CORS config
├── controller/
│   ├── BookController.java          # Book CRUD + content/cover endpoints
│   ├── ReaderController.java        # Reading progress management
│   ├── NoteController.java          # Notes CRUD per book/chapter
│   ├── SettingsController.java      # RSVP settings management
│   └── OPDSController.java          # OPDS catalog browsing + import
├── service/
│   ├── LibraryService.java          # Book lifecycle (upload, parse, store, delete)
│   ├── EpubParserService.java       # EPUB file → ParsedEpub extraction
│   ├── TextProcessorService.java    # Chapter text → tokenized RSVP content
│   ├── StorageService.java          # File I/O for books and covers
│   ├── ReadingProgressService.java  # Progress CRUD scoped to user
│   ├── NoteService.java             # Notes CRUD scoped to user/book
│   ├── SettingsService.java         # User settings CRUD
│   └── OPDSClientService.java       # OPDS feed fetching + book import
├── domain/
│   ├── entity/
│   │   ├── Book.java                # JPA entity — library book
│   │   ├── ReadingProgress.java     # JPA entity — reading position
│   │   ├── Note.java                # JPA entity — chapter note
│   │   └── UserSettings.java        # JPA entity — RSVP + OPDS settings
│   └── model/
│       ├── ParsedEpub.java          # In-memory model: parsed EPUB content
│       ├── Chapter.java             # In-memory model: chapter with tokens
│       ├── EpubMetadata.java        # In-memory model: book metadata
│       └── OPDSFeed.java            # In-memory model: parsed OPDS feed
├── dto/
│   ├── request/
│   │   ├── OPDSConfigRequest.java
│   │   ├── CreateNoteRequest.java
│   │   ├── UpdateNoteRequest.java
│   │   ├── UpdateProgressRequest.java
│   │   └── RSVPSettingsRequest.java
│   └── response/
│       ├── BookResponse.java
│       ├── BookContentResponse.java
│       ├── ReadingProgressResponse.java
│       ├── NoteResponse.java
│       ├── RSVPSettingsResponse.java
│       ├── OPDSCatalogResponse.java
│       ├── OPDSEntryResponse.java
│       ├── OPDSConfigResponse.java
│       └── ErrorResponse.java
├── repository/
│   ├── BookRepository.java
│   ├── ReadingProgressRepository.java
│   ├── NoteRepository.java
│   └── UserSettingsRepository.java
├── exception/
│   ├── GlobalExceptionHandler.java  # @RestControllerAdvice — maps exceptions → HTTP responses
│   ├── BookNotFoundException.java
│   ├── BookDuplicateException.java
│   ├── InvalidEpubException.java
│   ├── ProgressNotFoundException.java
│   ├── NoteNotFoundException.java
│   ├── OPDSException.java           # Base OPDS exception
│   ├── OPDSNotConfiguredException.java
│   ├── OPDSConnectionException.java
│   ├── OPDSParseException.java
│   └── OPDSEntryNotFoundException.java
└── util/
    ├── SecurityUtils.java           # JWT subject extraction
    └── ORPCalculator.java           # Optimal Recognition Point calculation
```

---

## Layer Architecture

```mermaid
graph TD
    Client[Client / Frontend]
    
    subgraph "Spring Boot Application"
        Controller["Controller Layer<br/>(REST endpoints)"]
        Service["Service Layer<br/>(Business logic)"]
        Repository["Repository Layer<br/>(Spring Data JPA)"]
        Storage["StorageService<br/>(File I/O)"]
        External["OPDSClientService<br/>(WebClient)"]
    end

    DB[(Database<br/>H2 / PostgreSQL)]
    FS[(File System<br/>/data/books, /data/covers)]
    OPDS[(OPDS Server<br/>e.g. Calibre)]

    Client -->|HTTP/JSON| Controller
    Controller --> Service
    Service --> Repository
    Service --> Storage
    Service --> External
    Repository --> DB
    Storage --> FS
    External -->|HTTP/XML| OPDS
```

**Request flow:**

1. **Controller** — receives HTTP request, extracts JWT user ID via `SecurityUtils.getCurrentUserId()`, delegates to service
2. **Service** — business logic, calls repository for persistence and storage for file I/O
3. **Repository** — Spring Data JPA interface, auto-generated queries with user scoping
4. **Database** — H2 (dev) or PostgreSQL (prod/staging)

All `/api/**` requests pass through Spring Security's OAuth2 Resource Server filter, which validates the JWT before the controller is invoked.

---

## Database

| Profile   | Database   | DDL strategy | Connection                                  |
|-----------|------------|--------------|----------------------------------------------|
| `dev`     | H2 (file)  | `update`     | `jdbc:h2:file:./data/veloce-reader`          |
| `staging` | PostgreSQL | `update`     | `${SPRING_DATASOURCE_URL}` (env var)         |
| `prod`    | PostgreSQL | `validate`   | `${SPRING_DATASOURCE_URL}` (env var)         |

- **ORM:** Hibernate via Spring Data JPA
- **Migrations:** Flyway SQL scripts in `src/main/resources/db/migration/`
- **H2 Console:** available at `/h2-console` in dev profile (permitAll)

---

## Design Patterns

### Builder Pattern (Lombok)

All entities and DTOs use `@Builder` from Lombok, enabling fluent object construction:

```java
Book book = Book.builder()
    .userId(userId)
    .title(metadata.getTitle())
    .authors(metadata.getAuthors())
    .fileHash(hash)
    .build();
```

### Repository Pattern (Spring Data JPA)

Repositories extend `JpaRepository` with custom query methods scoped to `userId`:

```java
public interface BookRepository extends JpaRepository<Book, String> {
    List<Book> findByUserId(String userId);
    Optional<Book> findByIdAndUserId(String id, String userId);
    boolean existsByUserIdAndFileHash(String userId, String fileHash);
}
```

### DTO Pattern (Request/Response Separation)

- **Request DTOs** (`dto/request/`) — inbound payloads with Jakarta validation annotations
- **Response DTOs** (`dto/response/`) — outbound payloads, decoupled from entities
- Entities are never exposed directly in the API

### Global Exception Handling

`GlobalExceptionHandler` (`@RestControllerAdvice`) maps domain exceptions to standardized `ErrorResponse` objects with HTTP status codes. See [API.md](./API.md) for error codes.

---

## External Integrations

### OPDS Catalog (WebClient/WebFlux)

The `OPDSClientService` uses Spring WebFlux's `WebClient` to communicate with OPDS (Open Publication Distribution System) servers like Calibre:

- **Configure:** save OPDS server URL + optional credentials to `UserSettings`
- **Browse:** fetch and parse Atom/XML feeds into `OPDSFeed` model
- **Search:** query the OPDS search endpoint
- **Import:** download EPUB from OPDS, process it through the standard upload pipeline
- **Cover proxy:** fetch cover images through the backend (avoids CORS + authenticates)

### EPUB Parsing (epublib + jsoup)

`EpubParserService` extracts content from EPUB files:

1. **epublib** — reads the EPUB container, extracts metadata (title, authors, language, publisher, description, ISBN) and cover image
2. **jsoup** — parses XHTML chapter content into clean text, stripping HTML tags while preserving paragraph structure

---

## Storage

`StorageService` manages file-based storage for two asset types:

| Asset   | Config property             | Default path    | Description                        |
|---------|-----------------------------|-----------------|------------------------------------|
| Books   | `veloce.storage.books-path` | `./data/books`  | Raw EPUB files, keyed by file hash |
| Covers  | `veloce.storage.covers-path`| `./data/covers` | Cover images extracted from EPUBs  |

- Files are stored using the book's `fileHash` as the filename (content-addressable)
- In production, these paths should point to persistent volumes (`/data/books`, `/data/covers`)

---

## Text Processing Pipeline

The core of Veloce Reader is the RSVP text processing pipeline that converts raw EPUB content into tokenized, display-ready data:

```mermaid
graph LR
    EPUB[EPUB File] --> Parser[EpubParserService]
    Parser --> PE[ParsedEpub<br/>metadata + chapters]
    PE --> TP[TextProcessorService]
    TP --> TC[TokenizedChapters<br/>words + ORP positions]
    TC --> API[BookContentResponse<br/>sent to frontend]
```

### Pipeline stages:

1. **EPUB → ParsedEpub** (`EpubParserService`)
   - Reads EPUB container via epublib
   - Extracts `EpubMetadata` (title, authors, language, etc.)
   - Extracts cover image bytes
   - Parses each XHTML spine item via jsoup into `Chapter` objects (id, title, text content)

2. **ParsedEpub → TokenizedChapters** (`TextProcessorService`)
   - Splits chapter text into words (tokens)
   - For each token, calculates:
     - **ORP index** (Optimal Recognition Point) via `ORPCalculator`
     - **Delay hints** (punctuation-based: comma, semicolon, sentence end, paragraph end)
   - Counts total words across all chapters

3. **ORP Calculation** (`ORPCalculator`)
   - Strips punctuation, determines character length
   - Maps length ranges to ORP positions:
     - 1–3 chars → index 0
     - 4–5 chars → index 1
     - 6–9 chars → index 2
     - 10–13 chars → index 3
     - 14+ chars → index 4
   - Can split words into `[before, orp, after]` segments for rendering

4. **Caching**
   - Book content and covers use ETag-based HTTP caching
   - Content: `Cache-Control: max-age=7d` + ETag (file hash)
   - Covers: `Cache-Control: max-age=30d` + ETag (file hash)
