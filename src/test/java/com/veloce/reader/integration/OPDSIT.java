package com.veloce.reader.integration;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.client.WireMock;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import com.veloce.reader.dto.request.OPDSConfigRequest;
import com.veloce.reader.dto.response.OPDSCatalogResponse;
import com.veloce.reader.dto.response.OPDSConfigResponse;
import com.veloce.reader.repository.UserSettingsRepository;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.*;
import org.springframework.test.annotation.DirtiesContext;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for OPDS client functionality.
 * Uses WireMock to simulate an OPDS server (Calibre-web style).
 */
@DisplayName("OPDS Integration Tests")
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class OPDSIT extends BaseIntegrationTest {

    private static WireMockServer wireMockServer;

    @Autowired
    private UserSettingsRepository userSettingsRepository;

    private static final String SAMPLE_OPDS_CATALOG = """
            <?xml version="1.0" encoding="UTF-8"?>
            <feed xmlns="http://www.w3.org/2005/Atom"
                  xmlns:dc="http://purl.org/dc/terms/"
                  xmlns:opds="http://opds-spec.org/2010/catalog">
                <id>urn:calibre:main</id>
                <title>Calibre Library</title>
                <updated>2024-01-15T10:30:00Z</updated>
                <author><name>Calibre</name></author>
                <link rel="self" href="/opds" type="application/atom+xml;profile=opds-catalog"/>
                <link rel="search" href="/opds/search?query={searchTerms}" type="application/atom+xml"/>
                <entry>
                    <id>urn:calibre:book:1</id>
                    <title>Test Book One</title>
                    <updated>2024-01-10T08:00:00Z</updated>
                    <author><name>John Author</name></author>
                    <summary>A great test book about testing.</summary>
                    <dc:language>en</dc:language>
                    <dc:publisher>Test Publisher</dc:publisher>
                    <link rel="http://opds-spec.org/image" href="/covers/1.jpg" type="image/jpeg"/>
                    <link rel="http://opds-spec.org/acquisition" href="/download/1.epub" type="application/epub+zip" title="EPUB"/>
                </entry>
                <entry>
                    <id>urn:calibre:book:2</id>
                    <title>Another Test Book</title>
                    <updated>2024-01-12T12:00:00Z</updated>
                    <author><name>Jane Writer</name></author>
                    <summary>Another interesting book for testing.</summary>
                    <dc:language>es</dc:language>
                    <link rel="http://opds-spec.org/acquisition" href="/download/2.epub" type="application/epub+zip"/>
                </entry>
            </feed>
            """;

    private static final String SEARCH_RESULTS_FEED = """
            <?xml version="1.0" encoding="UTF-8"?>
            <feed xmlns="http://www.w3.org/2005/Atom"
                  xmlns:dc="http://purl.org/dc/terms/"
                  xmlns:opds="http://opds-spec.org/2010/catalog">
                <id>urn:calibre:search</id>
                <title>Search Results for "test"</title>
                <updated>2024-01-15T10:30:00Z</updated>
                <entry>
                    <id>urn:calibre:book:1</id>
                    <title>Test Book One</title>
                    <updated>2024-01-10T08:00:00Z</updated>
                    <author><name>John Author</name></author>
                    <summary>A great test book about testing.</summary>
                    <link rel="http://opds-spec.org/acquisition" href="/download/1.epub" type="application/epub+zip"/>
                </entry>
            </feed>
            """;

    @BeforeAll
    static void startWireMock() {
        wireMockServer = new WireMockServer(WireMockConfiguration.wireMockConfig().dynamicPort());
        wireMockServer.start();
        WireMock.configureFor("localhost", wireMockServer.port());
    }

    @AfterAll
    static void stopWireMock() {
        if (wireMockServer != null) {
            wireMockServer.stop();
        }
    }

    @BeforeEach
    void setUp() {
        wireMockServer.resetAll();
        // Clear any existing OPDS configuration
        userSettingsRepository.deleteAll();
    }

    @Nested
    @DisplayName("Configure OPDS Server")
    class ConfigureOPDS {

        @Test
        @DisplayName("given valid OPDS server when configure then settings are saved")
        void givenValidOPDSServer_whenConfigure_thenSettingsAreSaved() {
            // Given - Mock OPDS server responding successfully
            stubFor(get(urlEqualTo("/opds"))
                    .willReturn(aResponse()
                            .withStatus(200)
                            .withHeader("Content-Type", "application/atom+xml")
                            .withBody(SAMPLE_OPDS_CATALOG)));

            OPDSConfigRequest configRequest = OPDSConfigRequest.builder()
                    .url(getWireMockUrl("/opds"))
                    .serverName("My Test Calibre Server")
                    .build();

            HttpEntity<OPDSConfigRequest> request = new HttpEntity<>(configRequest, getJsonHeaders());

            // When
            ResponseEntity<OPDSConfigResponse> response = restTemplate.exchange(
                    url("/api/opds/configure"),
                    HttpMethod.POST,
                    request,
                    OPDSConfigResponse.class
            );

            // Then
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody()).isNotNull();
            OPDSConfigResponse configResponse = response.getBody();
            assertThat(configResponse.isConfigured()).isTrue();
            assertThat(configResponse.getConnectionSuccessful()).isTrue();
            assertThat(configResponse.getServerName()).isEqualTo("My Test Calibre Server");
            assertThat(configResponse.getUrl()).contains("/opds");
        }

        @Test
        @DisplayName("given OPDS server with authentication when configure then auth is configured")
        void givenOPDSServerWithAuth_whenConfigure_thenAuthIsConfigured() {
            // Given - Mock OPDS server requiring authentication
            // Lower priority stub returns 401 for unauthenticated requests
            stubFor(get(urlEqualTo("/opds"))
                    .atPriority(10)
                    .willReturn(aResponse()
                            .withStatus(401)));

            // Higher priority stub returns 200 for authenticated requests
            stubFor(get(urlEqualTo("/opds"))
                    .atPriority(1)
                    .withBasicAuth("testuser", "testpass")
                    .willReturn(aResponse()
                            .withStatus(200)
                            .withHeader("Content-Type", "application/atom+xml")
                            .withBody(SAMPLE_OPDS_CATALOG)));

            OPDSConfigRequest configRequest = OPDSConfigRequest.builder()
                    .url(getWireMockUrl("/opds"))
                    .serverName("Authenticated Server")
                    .username("testuser")
                    .password("testpass")
                    .build();

            HttpEntity<OPDSConfigRequest> request = new HttpEntity<>(configRequest, getJsonHeaders());

            // When
            ResponseEntity<OPDSConfigResponse> response = restTemplate.exchange(
                    url("/api/opds/configure"),
                    HttpMethod.POST,
                    request,
                    OPDSConfigResponse.class
            );

            // Then
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody()).isNotNull();
            OPDSConfigResponse configResponse = response.getBody();
            assertThat(configResponse.isConfigured()).isTrue();
            assertThat(configResponse.isAuthConfigured()).isTrue();
            assertThat(configResponse.getUsername()).isEqualTo("testuser");
        }

        @Test
        @DisplayName("given unavailable OPDS server when configure then returns error")
        void givenUnavailableOPDSServer_whenConfigure_thenReturnsError() {
            // Given - Mock OPDS server that is down
            stubFor(get(urlEqualTo("/opds"))
                    .willReturn(aResponse()
                            .withStatus(500)
                            .withBody("Internal Server Error")));

            OPDSConfigRequest configRequest = OPDSConfigRequest.builder()
                    .url(getWireMockUrl("/opds"))
                    .serverName("Broken Server")
                    .build();

            HttpEntity<OPDSConfigRequest> request = new HttpEntity<>(configRequest, getJsonHeaders());

            // When
            ResponseEntity<OPDSConfigResponse> response = restTemplate.exchange(
                    url("/api/opds/configure"),
                    HttpMethod.POST,
                    request,
                    OPDSConfigResponse.class
            );

            // Then
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody()).isNotNull();
            OPDSConfigResponse configResponse = response.getBody();
            assertThat(configResponse.isConfigured()).isFalse();
            assertThat(configResponse.getConnectionSuccessful()).isFalse();
            assertThat(configResponse.getConnectionError()).isNotNull();
        }
    }

    @Nested
    @DisplayName("Get OPDS Catalog")
    class GetCatalog {

        @Test
        @DisplayName("given configured OPDS when get catalog then returns feed")
        void givenConfiguredOPDS_whenGetCatalog_thenReturnsFeed() {
            // Given - Configure OPDS first
            stubFor(get(urlEqualTo("/opds"))
                    .willReturn(aResponse()
                            .withStatus(200)
                            .withHeader("Content-Type", "application/atom+xml")
                            .withBody(SAMPLE_OPDS_CATALOG)));

            configureOPDSServer();

            // When
            ResponseEntity<OPDSCatalogResponse> response = restTemplate.getForEntity(
                    url("/api/opds/catalog"),
                    OPDSCatalogResponse.class
            );

            // Then
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody()).isNotNull();
            OPDSCatalogResponse catalog = response.getBody();
            assertThat(catalog.getTitle()).isEqualTo("Calibre Library");
            assertThat(catalog.getTotalEntries()).isEqualTo(2);
            assertThat(catalog.getEntries()).hasSize(2);
            assertThat(catalog.getEntries().get(0).getTitle()).isEqualTo("Test Book One");
        }

        @Test
        @DisplayName("given unconfigured OPDS when get catalog then returns error")
        void givenUnconfiguredOPDS_whenGetCatalog_thenReturnsError() {
            // Given - No OPDS configuration

            // When
            ResponseEntity<Object> response = restTemplate.getForEntity(
                    url("/api/opds/catalog"),
                    Object.class
            );

            // Then
            assertThat(response.getStatusCode()).isIn(HttpStatus.BAD_REQUEST, HttpStatus.NOT_FOUND);
        }
    }

    @Nested
    @DisplayName("Search OPDS Catalog")
    class SearchCatalog {

        @Test
        @DisplayName("given configured OPDS when search then returns results")
        void givenConfiguredOPDS_whenSearch_thenReturnsResults() {
            // Given - Configure OPDS first and mock search endpoint
            stubFor(get(urlEqualTo("/opds"))
                    .willReturn(aResponse()
                            .withStatus(200)
                            .withHeader("Content-Type", "application/atom+xml")
                            .withBody(SAMPLE_OPDS_CATALOG)));

            stubFor(get(urlPathMatching("/opds/search.*"))
                    .willReturn(aResponse()
                            .withStatus(200)
                            .withHeader("Content-Type", "application/atom+xml")
                            .withBody(SEARCH_RESULTS_FEED)));

            configureOPDSServer();

            // When
            ResponseEntity<OPDSCatalogResponse> response = restTemplate.getForEntity(
                    url("/api/opds/search?q=test"),
                    OPDSCatalogResponse.class
            );

            // Then
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody()).isNotNull();
            OPDSCatalogResponse searchResults = response.getBody();
            assertThat(searchResults.getTitle()).contains("Search Results");
            assertThat(searchResults.getEntries()).isNotEmpty();
        }
    }

    @Nested
    @DisplayName("Get OPDS Configuration")
    class GetConfiguration {

        @Test
        @DisplayName("given configured OPDS when get configuration then returns settings")
        void givenConfiguredOPDS_whenGetConfiguration_thenReturnsSettings() {
            // Given - Configure OPDS first
            stubFor(get(urlEqualTo("/opds"))
                    .willReturn(aResponse()
                            .withStatus(200)
                            .withHeader("Content-Type", "application/atom+xml")
                            .withBody(SAMPLE_OPDS_CATALOG)));

            configureOPDSServer();

            // When
            ResponseEntity<OPDSConfigResponse> response = restTemplate.getForEntity(
                    url("/api/opds/configuration"),
                    OPDSConfigResponse.class
            );

            // Then
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody()).isNotNull();
            OPDSConfigResponse config = response.getBody();
            assertThat(config.isConfigured()).isTrue();
            assertThat(config.getServerName()).isEqualTo("Integration Test Server");
        }

        @Test
        @DisplayName("given no configuration when get configuration then returns unconfigured")
        void givenNoConfiguration_whenGetConfiguration_thenReturnsUnconfigured() {
            // Given - No OPDS configuration

            // When
            ResponseEntity<OPDSConfigResponse> response = restTemplate.getForEntity(
                    url("/api/opds/configuration"),
                    OPDSConfigResponse.class
            );

            // Then
            assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
            assertThat(response.getBody()).isNotNull();
            OPDSConfigResponse config = response.getBody();
            assertThat(config.isConfigured()).isFalse();
        }
    }

    @Nested
    @DisplayName("Clear OPDS Configuration")
    class ClearConfiguration {

        @Test
        @DisplayName("given configured OPDS when clear configuration then settings are removed")
        void givenConfiguredOPDS_whenClearConfiguration_thenSettingsAreRemoved() {
            // Given - Configure OPDS first
            stubFor(get(urlEqualTo("/opds"))
                    .willReturn(aResponse()
                            .withStatus(200)
                            .withHeader("Content-Type", "application/atom+xml")
                            .withBody(SAMPLE_OPDS_CATALOG)));

            configureOPDSServer();

            // Verify configuration exists
            ResponseEntity<OPDSConfigResponse> beforeClear = restTemplate.getForEntity(
                    url("/api/opds/configuration"),
                    OPDSConfigResponse.class
            );
            assertThat(beforeClear.getBody().isConfigured()).isTrue();

            // When
            ResponseEntity<Void> clearResponse = restTemplate.exchange(
                    url("/api/opds/configuration"),
                    HttpMethod.DELETE,
                    null,
                    Void.class
            );

            // Then
            assertThat(clearResponse.getStatusCode()).isEqualTo(HttpStatus.NO_CONTENT);

            // Verify configuration is cleared
            ResponseEntity<OPDSConfigResponse> afterClear = restTemplate.getForEntity(
                    url("/api/opds/configuration"),
                    OPDSConfigResponse.class
            );
            assertThat(afterClear.getBody().isConfigured()).isFalse();
        }
    }

    // ============ Helper Methods ============

    private HttpHeaders getJsonHeaders() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        return headers;
    }

    private String getWireMockUrl(String path) {
        return "http://localhost:" + wireMockServer.port() + path;
    }

    private void configureOPDSServer() {
        OPDSConfigRequest configRequest = OPDSConfigRequest.builder()
                .url(getWireMockUrl("/opds"))
                .serverName("Integration Test Server")
                .build();

        HttpEntity<OPDSConfigRequest> request = new HttpEntity<>(configRequest, getJsonHeaders());
        ResponseEntity<OPDSConfigResponse> response = restTemplate.exchange(
                url("/api/opds/configure"),
                HttpMethod.POST,
                request,
                OPDSConfigResponse.class
        );

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    }
}
