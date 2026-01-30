# API Reference

> Veloce Reader REST API — all endpoints, payloads, and error handling

## Table of Contents

- [Authentication](#authentication)
- [Books API](#books-api)
- [Reader API](#reader-api)
- [Notes API](#notes-api)
- [Settings API](#settings-api)
- [OPDS API](#opds-api)
- [Actuator](#actuator)
- [Error Handling](#error-handling)
- [Caching](#caching)

---

## Authentication

All `/api/**` endpoints require a valid JWT in the `Authorization` header:

```
Authorization: Bearer {access_token}
```

The JWT is issued by Keycloak and validated by the backend. The `sub` claim identifies the user.

Unauthenticated requests receive:

```json
HTTP 401 Unauthorized
{
  "message": "Authentication required",
  "code": "UNAUTHORIZED",
  "timestamp": "2025-01-30T12:00:00Z"
}
```

---

## Books API

Base path: `/api/books`

### List all books

```
GET /api/books
```

**Response:** `200 OK`

```json
[
  {
    "id": "550e8400-e29b-41d4-a716-446655440000",
    "title": "Don Quijote de la Mancha",
    "authors": ["Miguel de Cervantes"],
    "language": "es",
    "publisher": "Editorial Planeta",
    "description": "La historia del ingenioso hidalgo...",
    "isbn": "978-84-08-12345-6",
    "coverUrl": "/api/books/550e.../cover",
    "fileHash": "a1b2c3d4e5f6...",
    "opdsEntryId": null,
    "totalWords": 381104,
    "createdAt": "2025-01-15T10:30:00Z",
    "updatedAt": "2025-01-15T10:30:00Z"
  }
]
```

### Get a book

```
GET /api/books/{id}
```

**Response:** `200 OK` — same shape as list item

**Error:** `404 Not Found` — `BOOK_NOT_FOUND`

### Get book content (tokenized for RSVP)

```
GET /api/books/{id}/content
```

Returns the full book content tokenized for RSVP reading. Supports **ETag caching** — the response includes an `ETag` header (the book's file hash). Subsequent requests with `If-None-Match` may return `304 Not Modified`.

**Response:** `200 OK`

```json
{
  "bookId": "550e8400-...",
  "chapters": [
    {
      "id": "chapter-1",
      "title": "Capítulo I",
      "tokens": [
        {
          "word": "En",
          "orpIndex": 0,
          "flags": []
        },
        {
          "word": "lugar",
          "orpIndex": 1,
          "flags": []
        },
        {
          "word": "Mancha,",
          "orpIndex": 2,
          "flags": ["COMMA"]
        }
      ]
    }
  ],
  "totalWords": 381104
}
```

**Cache headers:**
- `ETag: "a1b2c3d4..."`
- `Cache-Control: max-age=604800` (7 days)

**Error:** `404 Not Found` — `BOOK_NOT_FOUND`

### Get book cover

```
GET /api/books/{id}/cover
```

Returns the cover image as `image/jpeg`.

**Response:** `200 OK` — binary JPEG data

**Cache headers:**
- `ETag: "a1b2c3d4..."`
- `Cache-Control: max-age=2592000` (30 days)

**Error:** `404 Not Found` — `BOOK_NOT_FOUND`

### Upload a book

```
POST /api/books/upload
Content-Type: multipart/form-data
```

| Field  | Type          | Required | Description                |
|--------|---------------|----------|----------------------------|
| `file` | `MultipartFile` | Yes    | EPUB file (max 50MB)       |

**Response:** `201 Created`

```json
{
  "id": "550e8400-...",
  "title": "Extracted from EPUB metadata",
  "authors": ["Author Name"],
  ...
}
```

**Errors:**
- `400 Bad Request` — `INVALID_EPUB` (malformed or unreadable EPUB)
- `409 Conflict` — `BOOK_DUPLICATE` (same file hash already exists for this user)
- `413 Payload Too Large` — `FILE_TOO_LARGE` (exceeds 50MB limit)

### Delete a book

```
DELETE /api/books/{id}
```

**Response:** `204 No Content`

**Error:** `404 Not Found` — `BOOK_NOT_FOUND`

---

## Reader API

Base path: `/api/reader`

### Get reading progress

```
GET /api/reader/{bookId}/progress
```

**Response:** `200 OK`

```json
{
  "id": "660e8400-...",
  "bookId": "550e8400-...",
  "position": 1234,
  "chapterId": "chapter-3",
  "percentage": 45.2,
  "wpm": 350,
  "estimatedMinutesRemaining": 42,
  "lastReadAt": "2025-01-30T14:00:00Z"
}
```

**Error:** `404 Not Found` — `PROGRESS_NOT_FOUND`

### Update reading progress

```
PUT /api/reader/{bookId}/progress
Content-Type: application/json
```

```json
{
  "position": 1234,
  "chapterId": "chapter-3",
  "percentage": 45.2,
  "wpm": 350,
  "estimatedMinutesRemaining": 42
}
```

**Response:** `200 OK` — updated progress object

Creates new progress if none exists (upsert behavior).

### Delete reading progress

```
DELETE /api/reader/{bookId}/progress
```

**Response:** `204 No Content`

---

## Notes API

Base path: `/api/books/{bookId}/notes`

### List notes for a book

```
GET /api/books/{bookId}/notes
```

**Response:** `200 OK`

```json
[
  {
    "id": "770e8400-...",
    "bookId": "550e8400-...",
    "chapterId": "chapter-3",
    "content": "Important passage about windmills",
    "createdAt": "2025-01-30T15:00:00Z",
    "updatedAt": "2025-01-30T15:00:00Z"
  }
]
```

### List notes for a specific chapter

```
GET /api/books/{bookId}/chapters/{chapterId}/notes
```

**Response:** `200 OK` — same shape as book notes, filtered by chapter

### Create a note

```
POST /api/books/{bookId}/notes
Content-Type: application/json
```

```json
{
  "chapterId": "chapter-3",
  "content": "Important passage about windmills"
}
```

**Response:** `201 Created` — created note object

### Update a note

```
PUT /api/books/{bookId}/notes/{noteId}
Content-Type: application/json
```

```json
{
  "content": "Updated note content"
}
```

**Response:** `200 OK` — updated note object

**Error:** `404 Not Found` — `NOTE_NOT_FOUND`

### Delete a note

```
DELETE /api/books/{bookId}/notes/{noteId}
```

**Response:** `204 No Content`

**Error:** `404 Not Found` — `NOTE_NOT_FOUND`

---

## Settings API

Base path: `/api/settings`

### Get RSVP settings

```
GET /api/settings/rsvp
```

**Response:** `200 OK`

```json
{
  "defaultWpm": 300,
  "delayLongWord": 100,
  "delayVeryLongWord": 100,
  "delayComma": 100,
  "delaySemicolonColon": 100,
  "delaySentenceEnd": 100,
  "delayParagraphEnd": 100,
  "fadeAnimationEnabled": true,
  "fadeDurationMs": 30,
  "chapterEndModalEnabled": true,
  "chapterEndAutoContinue": false,
  "chapterEndTimeoutSeconds": 3
}
```

Returns defaults if no settings exist for the user.

### Update RSVP settings

```
PUT /api/settings/rsvp
Content-Type: application/json
```

Partial updates supported — only non-null fields are applied.

```json
{
  "defaultWpm": 350,
  "delayComma": 150,
  "fadeAnimationEnabled": false
}
```

**Response:** `200 OK` — full updated settings object

All delay values are percentages (0–300). For example, `delayComma: 150` means 1.5× the base comma delay (80ms × 1.5 = 120ms).

---

## OPDS API

Base path: `/api/opds`

### Configure OPDS server

```
POST /api/opds/configure
Content-Type: application/json
```

```json
{
  "url": "https://calibre.example.com/opds",
  "username": "user",
  "password": "pass",
  "serverName": "My Calibre Server"
}
```

Tests the connection before saving. `username` and `password` are optional.

**Response:** `200 OK`

```json
{
  "configured": true,
  "enabled": true,
  "serverName": "My Calibre Server",
  "lastSync": "2025-01-30T16:00:00Z"
}
```

### Get OPDS configuration

```
GET /api/opds/configuration
```

**Response:** `200 OK` — configuration status (never exposes password)

### Delete OPDS configuration

```
DELETE /api/opds/configuration
```

**Response:** `204 No Content`

### Browse OPDS catalog

```
GET /api/opds/catalog
GET /api/opds/catalog?path=/subcatalog/fiction
```

**Response:** `200 OK`

```json
{
  "title": "Calibre Library",
  "entries": [
    {
      "id": "urn:uuid:abc-123",
      "title": "El Quijote",
      "authors": ["Cervantes"],
      "summary": "...",
      "coverUrl": "/api/opds/cover?url=...",
      "hasEpub": true,
      "alreadyImported": false
    }
  ],
  "navigation": [
    { "title": "By Author", "href": "/by-author" },
    { "title": "By Tag", "href": "/by-tag" }
  ]
}
```

**Error:** `400 Bad Request` — `OPDS_NOT_CONFIGURED`

### Search OPDS catalog

```
GET /api/opds/search?q=cervantes
```

**Response:** `200 OK` — same shape as catalog

### Get OPDS entry details

```
GET /api/opds/entry/{id}
```

**Response:** `200 OK`

```json
{
  "id": "urn:uuid:abc-123",
  "title": "El Quijote",
  "authors": ["Miguel de Cervantes"],
  "summary": "La historia...",
  "language": "es",
  "publisher": "...",
  "coverUrl": "/api/opds/cover?url=...",
  "downloadLinks": [
    { "type": "application/epub+zip", "href": "/get/epub/123" }
  ]
}
```

**Error:** `404 Not Found` — `OPDS_ENTRY_NOT_FOUND`

### Import book from OPDS

```
POST /api/opds/import/{id}
```

Downloads the EPUB from the OPDS server and processes it through the standard upload pipeline.

**Response:** `200 OK`

```json
{
  "bookId": "550e8400-..."
}
```

**Errors:**
- `400 Bad Request` — `OPDS_NOT_CONFIGURED`
- `404 Not Found` — `OPDS_ENTRY_NOT_FOUND`
- `502 Bad Gateway` — `OPDS_CONNECTION_ERROR`, `OPDS_PARSE_ERROR`

### Test OPDS connection

```
POST /api/opds/test-connection
Content-Type: application/json
```

```json
{
  "url": "https://calibre.example.com/opds",
  "username": "user",
  "password": "pass"
}
```

**Response:** `200 OK`

```json
{
  "success": true,
  "message": "Connection successful"
}
```

### Proxy OPDS cover image

```
GET /api/opds/cover?url=/covers/abc123.jpg
```

Proxies cover images from the OPDS server (handles authentication and CORS).

**Response:** `200 OK` — binary image data with auto-detected content type

**Cache:** `Cache-Control: public, max-age=86400` (24 hours)

---

## Actuator

Health and monitoring endpoints (public, no authentication required):

| Endpoint                            | Purpose                        |
|-------------------------------------|--------------------------------|
| `GET /actuator/health`              | Overall health status          |
| `GET /actuator/health/liveness`     | Kubernetes liveness probe      |
| `GET /actuator/health/readiness`    | Kubernetes readiness probe     |
| `GET /actuator/info`                | Application info               |
| `GET /actuator/metrics`             | Metrics (prod: restricted)     |

### Health response

```json
{
  "status": "UP",
  "components": {
    "db": { "status": "UP" },
    "diskSpace": { "status": "UP" },
    "livenessState": { "status": "UP" },
    "readinessState": { "status": "UP" }
  }
}
```

> **Note:** In `prod` profile, only `health`, `info`, and `metrics` are exposed. In `dev`, additional endpoints like `mappings`, `configprops`, `env`, `beans`, `conditions`, and `loggers` are available.

---

## Error Handling

All errors follow a consistent format:

```json
{
  "message": "Human-readable error description",
  "code": "ERROR_CODE",
  "timestamp": "2025-01-30T12:00:00Z"
}
```

### Error Codes

| Code                     | HTTP Status  | Description                                  |
|--------------------------|-------------|----------------------------------------------|
| `BOOK_NOT_FOUND`         | 404         | Book with given ID not found (or not owned)   |
| `BOOK_DUPLICATE`         | 409         | Book with same file hash already exists       |
| `INVALID_EPUB`           | 400         | Uploaded file is not a valid EPUB             |
| `PROGRESS_NOT_FOUND`     | 404         | No reading progress for this book             |
| `NOTE_NOT_FOUND`         | 404         | Note with given ID not found                  |
| `VALIDATION_ERROR`       | 400         | Request body failed validation                |
| `FILE_TOO_LARGE`         | 413         | Upload exceeds 50MB limit                     |
| `OPDS_NOT_CONFIGURED`    | 400         | OPDS server not configured                    |
| `OPDS_CONNECTION_ERROR`  | 502 / 401   | Cannot connect to OPDS server                 |
| `OPDS_PARSE_ERROR`       | 502         | Failed to parse OPDS feed                     |
| `OPDS_ENTRY_NOT_FOUND`   | 404         | OPDS entry not found                          |
| `ACCESS_DENIED`          | 403         | Forbidden — insufficient permissions          |
| `UNAUTHORIZED`           | 401         | Missing or invalid JWT token                  |
| `INTERNAL_ERROR`         | 500         | Unexpected server error                       |

### Validation Errors

When request validation fails, the message contains field-level details:

```json
{
  "message": "content: must not be blank, chapterId: must not be blank",
  "code": "VALIDATION_ERROR",
  "timestamp": "2025-01-30T12:00:00Z"
}
```

---

## Caching

The API uses HTTP caching for large, content-addressable resources:

| Endpoint                  | ETag Source | Cache-Control        | Purpose                |
|---------------------------|-------------|----------------------|------------------------|
| `GET /api/books/{id}/content` | file hash | `max-age=604800` (7d) | Tokenized book content |
| `GET /api/books/{id}/cover`   | file hash | `max-age=2592000` (30d) | Cover images          |
| `GET /api/opds/cover`         | —         | `max-age=86400` (24h) | OPDS cover proxy       |

The client should send `If-None-Match: "{etag}"` on subsequent requests to receive `304 Not Modified` when content hasn't changed.
