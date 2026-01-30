# Testing Strategy

> Unit, integration, contract, and security testing for Veloce Reader Backend

## Table of Contents

- [Overview](#overview)
- [Test Structure](#test-structure)
- [Unit Tests](#unit-tests)
- [Integration Tests](#integration-tests)
- [Contract Tests (Pact)](#contract-tests-pact)
- [Security Testing](#security-testing)
- [Running Tests](#running-tests)
- [CI Pipeline](#ci-pipeline)

---

## Overview

| Layer            | Framework                  | Scope                                  | Runner        |
|------------------|---------------------------|----------------------------------------|---------------|
| Unit tests       | JUnit 5 + Mockito          | Services, utilities, controllers (mock) | Surefire      |
| Integration tests| Testcontainers + Spring Boot | Full stack with real database          | Failsafe      |
| Contract tests   | Pact (provider verification) | API contract compliance               | Surefire/Pact |
| Security tests   | spring-security-test        | JWT-authenticated controller tests     | Surefire      |

---

## Test Structure

```
src/test/java/com/veloce/reader/
├── controller/
│   ├── BookControllerTest.java        # @WebMvcTest — mock service, real security
│   ├── ReaderControllerTest.java
│   ├── SettingsControllerTest.java
│   └── OPDSControllerTest.java
├── service/
│   ├── LibraryServiceTest.java        # @ExtendWith(MockitoExtension) — mock repos
│   ├── EpubParserServiceTest.java
│   ├── TextProcessorServiceTest.java
│   ├── StorageServiceTest.java
│   ├── ReadingProgressServiceTest.java
│   ├── SettingsServiceTest.java
│   └── OPDSClientServiceTest.java
├── exception/
│   └── GlobalExceptionHandlerTest.java
├── util/
│   └── ORPCalculatorTest.java
├── integration/
│   ├── BaseIntegrationTest.java       # Base class with Testcontainers setup
│   ├── BookFlowIT.java                # End-to-end book lifecycle
│   ├── ProgressIT.java                # Progress CRUD integration
│   └── OPDSIT.java                    # OPDS flow integration
└── pact/
    └── PactProviderVerificationTest.java  # Pact contract verification
```

---

## Unit Tests

### Controller Tests (`@WebMvcTest`)

Controller tests use Spring's `@WebMvcTest` to load only the web layer with mock services:

```java
@WebMvcTest(BookController.class)
class BookControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private LibraryService libraryService;

    @Test
    @WithMockUser  // Or use jwt() post-processor
    void getAllBooks_returnsBookList() throws Exception {
        when(libraryService.getAllBooks(anyString()))
            .thenReturn(List.of(/* test data */));

        mockMvc.perform(get("/api/books")
                .with(jwt().jwt(builder -> builder.subject("user-123"))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$").isArray());
    }

    @Test
    void getAllBooks_withoutAuth_returns401() throws Exception {
        mockMvc.perform(get("/api/books"))
            .andExpect(status().isUnauthorized());
    }
}
```

**Key patterns:**
- `@WebMvcTest` loads only the controller + security config
- `@MockBean` replaces service beans with Mockito mocks
- `jwt()` post-processor from `spring-security-test` simulates authenticated requests
- Tests verify HTTP status, response body, and security enforcement

### Service Tests (`@ExtendWith(MockitoExtension)`)

Service tests are pure unit tests with mocked dependencies:

```java
@ExtendWith(MockitoExtension.class)
class LibraryServiceTest {

    @Mock
    private BookRepository bookRepository;

    @Mock
    private StorageService storageService;

    @Mock
    private EpubParserService epubParserService;

    @InjectMocks
    private LibraryService libraryService;

    @Test
    void getAllBooks_returnsUserBooks() {
        String userId = "user-123";
        when(bookRepository.findByUserId(userId))
            .thenReturn(List.of(/* test entities */));

        List<BookResponse> result = libraryService.getAllBooks(userId);

        assertThat(result).hasSize(1);
        verify(bookRepository).findByUserId(userId);
    }
}
```

### Utility Tests

Pure unit tests for utility classes like `ORPCalculator`:

```java
class ORPCalculatorTest {

    private final ORPCalculator calculator = new ORPCalculator();

    @Test
    void calculateORP_shortWord_returnsZero() {
        assertEquals(0, calculator.calculateORP("Hi"));
    }

    @Test
    void calculateORP_mediumWord_returnsOne() {
        assertEquals(1, calculator.calculateORP("Hello"));
    }
}
```

---

## Integration Tests

Integration tests run the full Spring Boot application with a real PostgreSQL database via **Testcontainers**.

### Base class

```java
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
@ActiveProfiles("integration")
public abstract class BaseIntegrationTest {

    @Container
    @ServiceConnection
    static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:16-alpine")
            .withDatabaseName("veloce_reader_test")
            .withUsername("test")
            .withPassword("test");

    @LocalServerPort
    protected int port;

    @Autowired
    protected TestRestTemplate restTemplate;

    protected String getBaseUrl() {
        return "http://localhost:" + port;
    }

    protected String url(String path) {
        return getBaseUrl() + path;
    }
}
```

**Key features:**
- `@SpringBootTest(RANDOM_PORT)` — starts the full application on a random port
- `@ServiceConnection` — auto-configures the datasource from the Testcontainers PostgreSQL instance
- `@ActiveProfiles("integration")` — uses `application-integration.yml` (disables OAuth2 auto-config)
- `PostgreSQLContainer("postgres:16-alpine")` — uses the same PostgreSQL version as production

### Integration test profile

```yaml
# src/test/resources/application-integration.yml
spring:
  autoconfigure:
    exclude:
      - org.springframework.boot.autoconfigure.security.oauth2.resource.servlet.OAuth2ResourceServerAutoConfiguration
  jpa:
    hibernate:
      ddl-auto: create-drop
```

This profile **excludes OAuth2 auto-configuration** so integration tests can run without a Keycloak server. Security is tested separately in controller unit tests.

### Example integration test

```java
class BookFlowIT extends BaseIntegrationTest {

    @Test
    void fullBookLifecycle() {
        // Upload
        HttpEntity<MultiValueMap<String, Object>> uploadRequest = createUploadRequest("test.epub");
        ResponseEntity<BookResponse> uploadResponse = restTemplate.postForEntity(
            url("/api/books/upload"), uploadRequest, BookResponse.class);
        assertThat(uploadResponse.getStatusCode()).isEqualTo(HttpStatus.CREATED);

        String bookId = uploadResponse.getBody().getId();

        // Read
        ResponseEntity<BookResponse> getResponse = restTemplate.getForEntity(
            url("/api/books/" + bookId), BookResponse.class);
        assertThat(getResponse.getStatusCode()).isEqualTo(HttpStatus.OK);

        // Delete
        restTemplate.delete(url("/api/books/" + bookId));
    }
}
```

---

## Contract Tests (Pact)

Veloce Reader uses [Pact](https://docs.pact.io/) for consumer-driven contract testing. The **frontend generates pacts** (consumer contracts), and the **backend verifies** them.

### Flow

```mermaid
graph LR
    FE[Frontend<br/>Pact Consumer] -->|generates| Pacts[Pact JSON files<br/>in /pacts/]
    Pacts -->|verified by| BE[Backend<br/>Pact Provider]
```

### Provider verification

```java
// PactProviderVerificationTest.java
@Provider("veloce-reader-backend")
@PactFolder("../pacts")
class PactProviderVerificationTest {
    // Verifies all pacts in the pacts/ directory
    // against the running backend
}
```

### Pact Maven plugin

```xml
<plugin>
    <groupId>au.com.dius.pact.provider</groupId>
    <artifactId>maven</artifactId>
    <version>4.6.5</version>
    <configuration>
        <pactDirectory>../pacts</pactDirectory>
    </configuration>
</plugin>
```

The `../pacts` directory is shared between the frontend and backend repos (or the frontend publishes pacts to a broker).

---

## Security Testing

### Controller tests with JWT

The `spring-security-test` library provides JWT simulation for controller tests:

```java
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

@Test
void getBooks_withValidJwt_returns200() throws Exception {
    mockMvc.perform(get("/api/books")
            .with(jwt().jwt(builder -> builder
                .subject("user-123")
                .claim("preferred_username", "testuser")
            )))
        .andExpect(status().isOk());
}

@Test
void getBooks_withoutJwt_returns401() throws Exception {
    mockMvc.perform(get("/api/books"))
        .andExpect(status().isUnauthorized());
}
```

### What's tested

| Aspect                      | Test type     | Location                    |
|-----------------------------|---------------|-----------------------------|
| JWT validation required     | Controller    | `*ControllerTest.java`       |
| User ID extraction from JWT | Controller    | `*ControllerTest.java`       |
| Data isolation (userId)     | Service       | `*ServiceTest.java`          |
| Endpoint protection rules   | Controller    | `SecurityConfig` tested via `@WebMvcTest` |
| Actuator endpoints public   | Integration   | `*IT.java`                   |

---

## Running Tests

### Commands

```bash
# Unit tests only (Surefire)
mvn test

# Unit + integration tests (Surefire + Failsafe)
mvn verify

# Skip unit tests
mvn verify -DskipUnitTests

# Skip integration tests
mvn test -DskipIntegrationTests

# Skip all tests
mvn package -DskipTests
```

### Maven plugin configuration

| Plugin    | Purpose              | Includes        | Skip flag               |
|-----------|----------------------|-----------------|--------------------------|
| Surefire  | Unit tests           | `**/*Test.java` | `-DskipUnitTests`        |
| Failsafe  | Integration tests    | `**/*IT.java`   | `-DskipIntegrationTests` |

**Naming convention:**
- `*Test.java` → unit test (Surefire)
- `*IT.java` → integration test (Failsafe)

### Memory limits

| Test type    | JVM arg     | Purpose                         |
|--------------|-------------|---------------------------------|
| Unit tests   | `-Xmx512m`  | Standard tests, low memory      |
| Integration  | `-Xmx1024m` | Testcontainers + full app stack |

### Prerequisites for integration tests

- **Docker** must be running (Testcontainers needs it to start PostgreSQL)
- No external services required (OAuth2 is disabled in integration profile)

---

## CI Pipeline

The GitLab CI pipeline (`.gitlab-ci.yml`) runs tests in stages:

```
build → test (unit) → test (integration) → test (pact) → deploy
```

Key CI considerations:
- Docker-in-Docker (DinD) or Docker socket needed for Testcontainers
- Pact files are generated by the frontend CI and consumed by the backend CI
- Test reports are generated in JUnit XML format for CI dashboards
