# Data Model

> Entity definitions, relationships, and multi-tenancy strategy

## Table of Contents

- [ER Diagram](#er-diagram)
- [Entities](#entities)
  - [Book](#book)
  - [ReadingProgress](#readingprogress)
  - [Note](#note)
  - [UserSettings](#usersettings)
- [Multi-Tenancy](#multi-tenancy)
- [Migration Strategy](#migration-strategy)

---

## ER Diagram

```mermaid
erDiagram
    BOOK {
        string id PK "UUID"
        string userId "NOT NULL — Keycloak sub"
        string title "NOT NULL"
        string language "NOT NULL"
        string publisher
        text description
        string isbn
        string coverUrl
        string fileHash "NOT NULL"
        string opdsEntryId
        int totalWords "NOT NULL"
        instant createdAt "NOT NULL"
        instant updatedAt "NOT NULL"
    }

    BOOK_AUTHORS {
        string book_id FK
        string author
    }

    READING_PROGRESS {
        string id PK "UUID"
        string userId "NOT NULL — Keycloak sub"
        string bookId "NOT NULL"
        int position "NOT NULL"
        string chapterId "NOT NULL"
        double percentage "NOT NULL"
        int wpm "NOT NULL"
        int estimatedMinutesRemaining "NOT NULL"
        instant lastReadAt "NOT NULL"
    }

    NOTE {
        string id PK "UUID"
        string userId "NOT NULL — Keycloak sub"
        string bookId "NOT NULL"
        string chapterId "NOT NULL"
        text content "NOT NULL"
        instant createdAt "NOT NULL"
        instant updatedAt "NOT NULL"
    }

    USER_SETTINGS {
        long id PK "IDENTITY"
        string userId "NOT NULL, UNIQUE — Keycloak sub"
        string opdsUrl
        string opdsUsername
        string opdsPassword
        boolean opdsEnabled "default false"
        string opdsServerName
        instant opdsLastSync
        int defaultWpm "default 300"
        int delayLongWord "default 100"
        int delayVeryLongWord "default 100"
        int delayComma "default 100"
        int delaySemicolonColon "default 100"
        int delaySentenceEnd "default 100"
        int delayParagraphEnd "default 100"
        boolean fadeAnimationEnabled "default true"
        int fadeDurationMs "default 30"
        boolean chapterEndModalEnabled "default true"
        boolean chapterEndAutoContinue "default false"
        int chapterEndTimeoutSeconds "default 3"
        instant createdAt "NOT NULL"
        instant updatedAt "NOT NULL"
    }

    BOOK ||--o{ BOOK_AUTHORS : "has"
    BOOK ||--o| READING_PROGRESS : "has progress"
    BOOK ||--o{ NOTE : "has notes"
```

> **Note:** Relationships are logical (same `bookId`/`userId`), not enforced via JPA `@ManyToOne`/`@OneToMany`. Entities reference each other by ID strings, not foreign key associations.

---

## Entities

### Book

**Table:** `books`

| Column         | Type      | Constraints                           | Description                              |
|----------------|-----------|---------------------------------------|------------------------------------------|
| `id`           | VARCHAR   | PK, UUID (auto-generated)             | Unique identifier                        |
| `user_id`      | VARCHAR   | NOT NULL                              | Keycloak JWT `sub` claim                 |
| `title`        | VARCHAR   | NOT NULL                              | Book title from EPUB metadata            |
| `language`     | VARCHAR   | NOT NULL                              | Language code (e.g., `es`, `en`)         |
| `publisher`    | VARCHAR   | nullable                              | Publisher name                           |
| `description`  | TEXT      | nullable                              | Book description/summary                 |
| `isbn`         | VARCHAR   | nullable                              | ISBN if present in metadata              |
| `cover_url`    | VARCHAR   | nullable                              | Relative cover URL path                  |
| `file_hash`    | VARCHAR   | NOT NULL                              | SHA-256 hash of the EPUB file            |
| `opds_entry_id`| VARCHAR   | nullable                              | OPDS entry ID if imported from OPDS      |
| `total_words`  | INT       | NOT NULL                              | Total word count across all chapters     |
| `created_at`   | TIMESTAMP | NOT NULL, set via `@PrePersist`       | Creation timestamp                       |
| `updated_at`   | TIMESTAMP | NOT NULL, set via `@PrePersist`/`@PreUpdate` | Last modification timestamp     |

**Related table:** `book_authors`

| Column    | Type    | Constraints | Description             |
|-----------|---------|-------------|-------------------------|
| `book_id` | VARCHAR | FK → books  | Owning book             |
| `author`  | VARCHAR |             | Author name             |

**Unique constraints:**

| Constraint                         | Columns                    | Purpose                              |
|------------------------------------|----------------------------|--------------------------------------|
| `uk_books_user_file_hash`          | `(user_id, file_hash)`     | Prevent duplicate EPUB uploads per user |
| `uk_books_user_opds_entry`         | `(user_id, opds_entry_id)` | Prevent duplicate OPDS imports per user |

**JPA annotations:**

```java
@Entity
@Table(name = "books", uniqueConstraints = {
    @UniqueConstraint(columnNames = {"userId", "fileHash"}),
    @UniqueConstraint(columnNames = {"userId", "opdsEntryId"})
})
public class Book {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @ElementCollection
    @CollectionTable(name = "book_authors", joinColumns = @JoinColumn(name = "book_id"))
    @Column(name = "author")
    private List<String> authors;

    // ... other fields with @Column annotations
}
```

---

### ReadingProgress

**Table:** `reading_progress`

| Column                        | Type      | Constraints                   | Description                              |
|-------------------------------|-----------|-------------------------------|------------------------------------------|
| `id`                          | VARCHAR   | PK, UUID (auto-generated)     | Unique identifier                        |
| `user_id`                     | VARCHAR   | NOT NULL                      | Keycloak JWT `sub` claim                 |
| `book_id`                     | VARCHAR   | NOT NULL                      | Reference to book                        |
| `position`                    | INT       | NOT NULL                      | Token index in the chapter               |
| `chapter_id`                  | VARCHAR   | NOT NULL                      | Current chapter ID                       |
| `percentage`                  | DOUBLE    | NOT NULL                      | Overall book progress (0.0–100.0)        |
| `wpm`                         | INT       | NOT NULL                      | Current words per minute speed           |
| `estimated_minutes_remaining` | INT       | NOT NULL                      | Estimated reading time left              |
| `last_read_at`                | TIMESTAMP | NOT NULL, auto-updated        | Last reading activity timestamp          |

**Lifecycle hooks:**
- `@PrePersist` → sets `lastReadAt` to `Instant.now()`
- `@PreUpdate` → updates `lastReadAt` to `Instant.now()`

---

### Note

**Table:** `notes`

| Column       | Type      | Constraints                   | Description                |
|--------------|-----------|-------------------------------|----------------------------|
| `id`         | VARCHAR   | PK, UUID (auto-generated)     | Unique identifier          |
| `user_id`    | VARCHAR   | NOT NULL                      | Keycloak JWT `sub` claim   |
| `book_id`    | VARCHAR   | NOT NULL                      | Reference to book          |
| `chapter_id` | VARCHAR   | NOT NULL                      | Chapter where note was made |
| `content`    | TEXT      | NOT NULL                      | Note text content          |
| `created_at` | TIMESTAMP | NOT NULL, set via `@PrePersist` | Creation timestamp       |
| `updated_at` | TIMESTAMP | NOT NULL, auto-updated        | Last modification timestamp |

---

### UserSettings

**Table:** `user_settings`

| Column                         | Type      | Constraints              | Default   | Description                                  |
|--------------------------------|-----------|--------------------------|-----------|----------------------------------------------|
| `id`                           | BIGINT    | PK, IDENTITY             |           | Auto-increment ID                            |
| `user_id`                      | VARCHAR   | NOT NULL, UNIQUE         |           | Keycloak JWT `sub` claim (one row per user)  |
| **OPDS Configuration**         |           |                          |           |                                              |
| `opds_url`                     | VARCHAR   | nullable                 | null      | OPDS server base URL                         |
| `opds_username`                | VARCHAR   | nullable                 | null      | OPDS auth username                           |
| `opds_password`                | VARCHAR   | nullable                 | null      | OPDS auth password                           |
| `opds_enabled`                 | BOOLEAN   |                          | `false`   | Whether OPDS is configured and active        |
| `opds_server_name`             | VARCHAR   | nullable                 | null      | Display name for OPDS server                 |
| `opds_last_sync`               | TIMESTAMP | nullable                 | null      | Last successful OPDS catalog sync            |
| **RSVP Speed**                 |           |                          |           |                                              |
| `default_wpm`                  | INT       |                          | `300`     | Base reading speed (words per minute)        |
| **RSVP Delay Multipliers**     |           |                          |           | Percentage: 100 = default, 0 = disabled      |
| `delay_long_word`              | INT       |                          | `100`     | Long words (>8 chars). Base: 50ms            |
| `delay_very_long_word`         | INT       |                          | `100`     | Very long words (>12 chars). Base: 100ms     |
| `delay_comma`                  | INT       |                          | `100`     | After commas. Base: 80ms                     |
| `delay_semicolon_colon`        | INT       |                          | `100`     | After semicolons/colons. Base: 100ms         |
| `delay_sentence_end`           | INT       |                          | `100`     | Sentence endings (. ! ?). Base: 150ms        |
| `delay_paragraph_end`          | INT       |                          | `100`     | Paragraph endings. Base: 200ms               |
| **RSVP Animation**             |           |                          |           |                                              |
| `fade_animation_enabled`       | BOOLEAN   |                          | `true`    | Enable fade transitions between words        |
| `fade_duration_ms`             | INT       |                          | `30`      | Fade duration in milliseconds (10–100)       |
| **Chapter End Behavior**       |           |                          |           |                                              |
| `chapter_end_modal_enabled`    | BOOLEAN   |                          | `true`    | Show modal at end of each chapter            |
| `chapter_end_auto_continue`    | BOOLEAN   |                          | `false`   | Auto-advance to next chapter                 |
| `chapter_end_timeout_seconds`  | INT       |                          | `3`       | Seconds before auto-continue (1–10)          |
| **Timestamps**                 |           |                          |           |                                              |
| `created_at`                   | TIMESTAMP | NOT NULL                 |           | Row creation timestamp                       |
| `updated_at`                   | TIMESTAMP | NOT NULL                 |           | Last modification timestamp                  |

**Delay multiplier explanation:**

The delay values are *percentages* applied to base delay times. For example:
- `delay_comma = 100` → 100% of 80ms = 80ms extra delay after commas
- `delay_comma = 200` → 200% of 80ms = 160ms extra delay
- `delay_comma = 0` → disabled (no extra delay)

| Delay type        | Base delay | At 100% | At 200% |
|-------------------|-----------|---------|---------|
| Long word         | 50ms      | 50ms    | 100ms   |
| Very long word    | 100ms     | 100ms   | 200ms   |
| Comma             | 80ms      | 80ms    | 160ms   |
| Semicolon/colon   | 100ms     | 100ms   | 200ms   |
| Sentence end      | 150ms     | 150ms   | 300ms   |
| Paragraph end     | 200ms     | 200ms   | 400ms   |

---

## Multi-Tenancy

All entities include a `userId` column derived from the JWT `sub` claim. This enables **row-level data isolation** without a dedicated `User` table.

### Design Principles

1. **No User table** — the backend doesn't store user profiles. The Keycloak user UUID (`sub` claim) is stored directly on each entity.
2. **Query scoping** — every repository method includes `userId` in the query:
   ```java
   // BookRepository.java
   List<Book> findByUserId(String userId);
   Optional<Book> findByIdAndUserId(String id, String userId);
   boolean existsByUserIdAndFileHash(String userId, String fileHash);
   ```
3. **Service-layer enforcement** — controllers extract `userId` via `SecurityUtils.getCurrentUserId()` and pass it to services, which pass it to repositories.
4. **No cross-user access** — a user cannot access another user's books, progress, notes, or settings.

### Database Indexes

```sql
CREATE INDEX idx_books_user_id ON books(user_id);
CREATE INDEX idx_reading_progress_user_id ON reading_progress(user_id);
CREATE INDEX idx_notes_user_id ON notes(user_id);
CREATE INDEX idx_reading_progress_book_user ON reading_progress(book_id, user_id);
CREATE INDEX idx_notes_book_user ON notes(book_id, user_id);
```

---

## Migration Strategy

Database migrations are managed via **Flyway** SQL scripts located in:

```
src/main/resources/db/migration/
```

### V1 — Multi-tenancy migration

**File:** `V1__add_user_id_multitenancy.sql`

This migration adds the `user_id` column to all tables, retroactively assigning existing data to a `admin-legacy` placeholder, and creates the composite unique constraints:

```sql
-- 1. Add nullable userId column
ALTER TABLE books ADD COLUMN user_id VARCHAR(255);
ALTER TABLE reading_progress ADD COLUMN user_id VARCHAR(255);
ALTER TABLE notes ADD COLUMN user_id VARCHAR(255);
ALTER TABLE user_settings ADD COLUMN user_id VARCHAR(255);

-- 2. Backfill existing data
UPDATE books SET user_id = 'admin-legacy' WHERE user_id IS NULL;
-- ... (same for all tables)

-- 3. Make NOT NULL
ALTER TABLE books ALTER COLUMN user_id SET NOT NULL;
-- ...

-- 4. Replace old unique constraints with user-scoped ones
ALTER TABLE books ADD CONSTRAINT uk_books_user_file_hash UNIQUE (user_id, file_hash);
ALTER TABLE books ADD CONSTRAINT uk_books_user_opds_entry UNIQUE (user_id, opds_entry_id);
ALTER TABLE user_settings ADD CONSTRAINT uk_user_settings_user_id UNIQUE (user_id);

-- 5. Add indexes
CREATE INDEX idx_books_user_id ON books(user_id);
-- ... (composite indexes for common query patterns)
```

### Migration Execution

| Profile   | Strategy                                                        |
|-----------|-----------------------------------------------------------------|
| `dev`     | Hibernate `ddl-auto: update` — schema auto-managed, Flyway for data |
| `staging` | Hibernate `ddl-auto: update` + Flyway for data and constraints  |
| `prod`    | Hibernate `ddl-auto: validate` — Flyway must run first, schema validated on startup |

> ⚠️ **In production:** Run Flyway migrations *before* deploying the new backend version. The backend with `ddl-auto: validate` will fail to start if the schema doesn't match expectations.
