package com.veloce.reader.integration;

import com.veloce.reader.integration.config.TestSecurityConfig;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;

/**
 * Base class for integration tests.
 * Provides common setup including PostgreSQL container, TestRestTemplate,
 * and mock JWT security (TestSecurityConfig injects a fixed user for all requests).
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Testcontainers
@ActiveProfiles("integration")
@Import(TestSecurityConfig.class)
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

    /**
     * Returns the base URL for the test server.
     *
     * @return Base URL string
     */
    protected String getBaseUrl() {
        return "http://localhost:" + port;
    }

    /**
     * Returns the full URL for a given API path.
     *
     * @param path API path (e.g., "/api/books")
     * @return Full URL string
     */
    protected String url(String path) {
        return getBaseUrl() + path;
    }
}
