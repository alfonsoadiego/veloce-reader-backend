# Veloce Reader · backend

[Español](README.es.md)

Backend of a self-hosted speed reader for EPUB books. It uses RSVP (Rapid Serial
Visual Presentation): words appear one at a time in the same spot, aligned on the
letter where the eye recognises them best.

## Stack

- Java 24 and Spring Boot 3.5
- PostgreSQL in production, H2 in development
- JUnit, Testcontainers, WireMock and Pact

## What it does

| Service | Purpose |
|---|---|
| `EpubParserService` | Parses EPUB files and extracts metadata and chapters |
| `TextProcessorService` | Turns text into RSVP tokens, each with its focus letter and delay |
| `ORPCalculator` | Finds the Optimal Recognition Point of each word |
| `LibraryService` | Upload, list and delete books |
| `ReadingProgressService` | Remembers where you left off |
| `OPDSClientService` | Browses, searches and imports books from an OPDS catalogue such as Calibre |

## API

| Method | Endpoint | |
|---|---|---|
| `GET` | `/api/books` | List books |
| `POST` | `/api/books/upload` | Upload an EPUB |
| `GET` | `/api/books/{id}/content` | Tokenised content |
| `GET` / `PUT` / `DELETE` | `/api/reader/{bookId}/progress` | Reading progress |
| `GET` | `/api/opds/search?q=` | Search the OPDS catalogue |
| `POST` | `/api/opds/import/{entryId}` | Import a book from it |

The full list is in the [Spanish README](README.es.md).

## Run it

```bash
mvn spring-boot:run
```

## Tests

```bash
mvn test                      # unit
mvn verify -DskipUnitTests    # integration, needs Docker
```

This repository is a mirror of my self-hosted GitLab.
