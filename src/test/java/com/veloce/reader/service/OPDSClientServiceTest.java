package com.veloce.reader.service;

import com.veloce.reader.domain.entity.UserSettings;
import com.veloce.reader.dto.request.OPDSConfigRequest;
import com.veloce.reader.dto.response.OPDSCatalogResponse;
import com.veloce.reader.dto.response.OPDSConfigResponse;
import com.veloce.reader.exception.OPDSConnectionException;
import com.veloce.reader.exception.OPDSNotConfiguredException;
import com.veloce.reader.exception.OPDSParseException;
import com.veloce.reader.repository.BookRepository;
import com.veloce.reader.repository.UserSettingsRepository;

import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.client.WebClient;

import java.io.IOException;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests for OPDSClientService.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("OPDSClientService")
class OPDSClientServiceTest {

    private static final String TEST_USER = "test-user";

    private MockWebServer mockWebServer;

    @Mock
    private UserSettingsRepository userSettingsRepository;

    @Mock
    private LibraryService libraryService;

    @Mock
    private EbookConversionService ebookConversionService;

    @Mock
    private BookRepository bookRepository;

    private OPDSClientService opdsClientService;

    private static final String SAMPLE_OPDS_FEED = """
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
                <link rel="next" href="/opds?page=2" type="application/atom+xml;profile=opds-catalog"/>
                <entry>
                    <id>urn:calibre:book:1</id>
                    <title>Test Book One</title>
                    <updated>2024-01-10T08:00:00Z</updated>
                    <author><name>John Author</name></author>
                    <author><name>Jane Writer</name></author>
                    <summary>A great test book about testing.</summary>
                    <dc:language>en</dc:language>
                    <dc:publisher>Test Publisher</dc:publisher>
                    <category term="Fiction" label="Fiction"/>
                    <category term="Science Fiction" label="Sci-Fi"/>
                    <link rel="http://opds-spec.org/image" href="/covers/1.jpg" type="image/jpeg"/>
                    <link rel="http://opds-spec.org/image/thumbnail" href="/covers/1_thumb.jpg" type="image/jpeg"/>
                    <link rel="http://opds-spec.org/acquisition" href="/download/1.epub" type="application/epub+zip" title="EPUB"/>
                    <link rel="http://opds-spec.org/acquisition" href="/download/1.mobi" type="application/x-mobipocket-ebook" title="MOBI"/>
                </entry>
                <entry>
                    <id>urn:calibre:book:2</id>
                    <title>Another Test Book</title>
                    <updated>2024-01-12T12:00:00Z</updated>
                    <author><name>Alice Reader</name></author>
                    <summary>Another interesting book for testing.</summary>
                    <dc:language>es</dc:language>
                    <link rel="http://opds-spec.org/acquisition" href="/download/2.epub" type="application/epub+zip"/>
                </entry>
            </feed>
            """;

    private static final String NAVIGATION_FEED = """
            <?xml version="1.0" encoding="UTF-8"?>
            <feed xmlns="http://www.w3.org/2005/Atom">
                <id>urn:calibre:nav</id>
                <title>Browse Categories</title>
                <updated>2024-01-15T10:30:00Z</updated>
                <entry>
                    <id>urn:calibre:nav:authors</id>
                    <title>By Author</title>
                    <link rel="subsection" href="/opds/authors" type="application/atom+xml;profile=opds-catalog;kind=navigation"/>
                </entry>
                <entry>
                    <id>urn:calibre:nav:tags</id>
                    <title>By Tag</title>
                    <link rel="subsection" href="/opds/tags" type="application/atom+xml;profile=opds-catalog;kind=navigation"/>
                </entry>
            </feed>
            """;

    private static final String EMPTY_FEED = """
            <?xml version="1.0" encoding="UTF-8"?>
            <feed xmlns="http://www.w3.org/2005/Atom">
                <id>urn:calibre:empty</id>
                <title>Empty Feed</title>
                <updated>2024-01-15T10:30:00Z</updated>
            </feed>
            """;

    @BeforeEach
    void setUp() throws IOException {
        mockWebServer = new MockWebServer();
        mockWebServer.start();
        opdsClientService = new OPDSClientService(libraryService, ebookConversionService, bookRepository, userSettingsRepository, WebClient.builder());
    }

    @AfterEach
    void tearDown() throws IOException {
        mockWebServer.shutdown();
    }

    // ============ Helper Methods ============

    private UserSettings createConfiguredSettings(String serverUrl) {
        return UserSettings.builder()
                .opdsUrl(serverUrl)
                .opdsEnabled(true)
                .userId(TEST_USER)
                .build();
    }

    private void enqueueFeed(String feedXml) {
        mockWebServer.enqueue(new MockResponse()
                .setBody(feedXml)
                .setHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_XML_VALUE));
    }

    // ============ Configure ============

    @Nested
    @DisplayName("configure")
    class Configure {

        @Test
        @DisplayName("given valid config when configuring then saves settings and returns success")
        void givenValidConfig_whenConfiguring_thenSavesSettingsAndReturnsSuccess() {
            // Given
            enqueueFeed(SAMPLE_OPDS_FEED);
            String serverUrl = mockWebServer.url("/opds").toString();
            OPDSConfigRequest request = OPDSConfigRequest.builder()
                    .url(serverUrl)
                    .username("testuser")
                    .password("testpass")
                    .serverName("My Calibre Server")
                    .build();
            when(userSettingsRepository.getOrCreateSettings(TEST_USER)).thenReturn(UserSettings.builder().userId(TEST_USER).build());
            when(userSettingsRepository.save(any(UserSettings.class))).thenAnswer(i -> i.getArgument(0));

            // When
            OPDSConfigResponse response = opdsClientService.configure(request, TEST_USER);

            // Then
            assertThat(response.isConfigured()).isTrue();
            assertThat(response.getConnectionSuccessful()).isTrue();
            assertThat(response.getServerName()).isEqualTo("My Calibre Server");
            assertThat(response.isAuthConfigured()).isTrue();
            assertThat(response.getUsername()).isEqualTo("testuser");
            verify(userSettingsRepository).save(any(UserSettings.class));
        }

        @Test
        @DisplayName("given server error when configuring then saves settings with error")
        void givenServerError_whenConfiguring_thenSavesSettingsWithError() {
            // Given
            mockWebServer.enqueue(new MockResponse().setResponseCode(500));
            String serverUrl = mockWebServer.url("/opds").toString();
            OPDSConfigRequest request = OPDSConfigRequest.builder().url(serverUrl).build();
            when(userSettingsRepository.getOrCreateSettings(TEST_USER)).thenReturn(UserSettings.builder().userId(TEST_USER).build());
            when(userSettingsRepository.save(any(UserSettings.class))).thenAnswer(i -> i.getArgument(0));

            // When
            OPDSConfigResponse response = opdsClientService.configure(request, TEST_USER);

            // Then
            assertThat(response.isConfigured()).isFalse();
            assertThat(response.getConnectionSuccessful()).isFalse();
            assertThat(response.getConnectionError()).isNotNull();
        }
    }

    // ============ GetConfiguration ============

    @Nested
    @DisplayName("getConfiguration")
    class GetConfiguration {

        @Test
        @DisplayName("given no settings when getting configuration then returns unconfigured")
        void givenNoSettings_whenGettingConfiguration_thenReturnsUnconfigured() {
            // Given
            when(userSettingsRepository.findByUserId(TEST_USER)).thenReturn(Optional.empty());

            // When
            OPDSConfigResponse response = opdsClientService.getConfiguration(TEST_USER);

            // Then
            assertThat(response.isConfigured()).isFalse();
            assertThat(response.getUrl()).isNull();
        }

        @Test
        @DisplayName("given configured settings when getting configuration then returns settings")
        void givenConfiguredSettings_whenGettingConfiguration_thenReturnsSettings() {
            // Given
            UserSettings settings = UserSettings.builder()
                    .opdsUrl("https://calibre.example.com/opds")
                    .opdsServerName("My Server")
                    .opdsUsername("user")
                    .opdsEnabled(true)
                    .userId(TEST_USER)
                    .build();
            when(userSettingsRepository.findByUserId(TEST_USER)).thenReturn(Optional.of(settings));

            // When
            OPDSConfigResponse response = opdsClientService.getConfiguration(TEST_USER);

            // Then
            assertThat(response.isConfigured()).isTrue();
            assertThat(response.getUrl()).isEqualTo("https://calibre.example.com/opds");
            assertThat(response.getServerName()).isEqualTo("My Server");
            assertThat(response.isAuthConfigured()).isTrue();
        }
    }

    // ============ GetCatalog ============

    @Nested
    @DisplayName("getCatalog")
    class GetCatalog {

        @Test
        @DisplayName("given valid feed when getting catalog then parses entries correctly")
        void givenValidFeed_whenGettingCatalog_thenParsesEntriesCorrectly() {
            // Given
            enqueueFeed(SAMPLE_OPDS_FEED);
            String serverUrl = mockWebServer.url("/opds").toString();
            UserSettings settings = createConfiguredSettings(serverUrl);
            settings.setOpdsServerName("Test Server");
            when(userSettingsRepository.findByUserId(TEST_USER)).thenReturn(Optional.of(settings));

            // When
            OPDSCatalogResponse response = opdsClientService.getCatalog(TEST_USER);

            // Then
            assertThat(response.getTitle()).isEqualTo("Calibre Library");
            assertThat(response.getServerName()).isEqualTo("Test Server");
            assertThat(response.getTotalEntries()).isEqualTo(2);
            assertThat(response.getEntries()).hasSize(2);

            var firstEntry = response.getEntries().get(0);
            assertThat(firstEntry.getId()).isEqualTo("urn:calibre:book:1");
            assertThat(firstEntry.getTitle()).isEqualTo("Test Book One");
            assertThat(firstEntry.getAuthors()).containsExactly("John Author", "Jane Writer");
            assertThat(firstEntry.getLanguage()).isEqualTo("en");
            assertThat(firstEntry.getDownloadLinks()).hasSize(2);
        }

        @Test
        @DisplayName("given navigation feed when getting catalog then parses subcatalogs")
        void givenNavigationFeed_whenGettingCatalog_thenParsesSubcatalogs() {
            // Given
            enqueueFeed(NAVIGATION_FEED);
            String serverUrl = mockWebServer.url("/opds").toString();
            when(userSettingsRepository.findByUserId(TEST_USER)).thenReturn(Optional.of(createConfiguredSettings(serverUrl)));

            // When
            OPDSCatalogResponse response = opdsClientService.getCatalog(TEST_USER);

            // Then
            assertThat(response.getEntries()).isEmpty();
            assertThat(response.getSubCatalogs()).hasSize(2);
            assertThat(response.getSubCatalogs().get(0).getTitle()).isEqualTo("By Author");
        }

        @Test
        @DisplayName("given empty feed when getting catalog then returns empty entries")
        void givenEmptyFeed_whenGettingCatalog_thenReturnsEmptyEntries() {
            // Given
            enqueueFeed(EMPTY_FEED);
            String serverUrl = mockWebServer.url("/opds").toString();
            when(userSettingsRepository.findByUserId(TEST_USER)).thenReturn(Optional.of(createConfiguredSettings(serverUrl)));

            // When
            OPDSCatalogResponse response = opdsClientService.getCatalog(TEST_USER);

            // Then
            assertThat(response.getTitle()).isEqualTo("Empty Feed");
            assertThat(response.getTotalEntries()).isZero();
            assertThat(response.getEntries()).isEmpty();
        }

        @Test
        @DisplayName("given no configuration when getting catalog then throws exception")
        void givenNoConfiguration_whenGettingCatalog_thenThrowsException() {
            // Given
            when(userSettingsRepository.findByUserId(TEST_USER)).thenReturn(Optional.empty());

            // When & Then
            assertThatThrownBy(() -> opdsClientService.getCatalog(TEST_USER))
                    .isInstanceOf(OPDSNotConfiguredException.class);
        }

        @Test
        @DisplayName("given path parameter when getting catalog then fetches correct url")
        void givenPathParameter_whenGettingCatalog_thenFetchesCorrectUrl() throws InterruptedException {
            // Given
            enqueueFeed(SAMPLE_OPDS_FEED);
            String serverUrl = mockWebServer.url("/opds").toString();
            when(userSettingsRepository.findByUserId(TEST_USER)).thenReturn(Optional.of(createConfiguredSettings(serverUrl)));

            // When
            opdsClientService.getCatalog("/authors", TEST_USER);

            // Then
            var request = mockWebServer.takeRequest();
            assertThat(request.getPath()).isEqualTo("/opds/authors");
        }

        @Test
        @DisplayName("given server error when getting catalog then throws connection exception")
        void givenServerError_whenGettingCatalog_thenThrowsConnectionException() {
            // Given
            mockWebServer.enqueue(new MockResponse().setResponseCode(500));
            String serverUrl = mockWebServer.url("/opds").toString();
            when(userSettingsRepository.findByUserId(TEST_USER)).thenReturn(Optional.of(createConfiguredSettings(serverUrl)));

            // When & Then
            assertThatThrownBy(() -> opdsClientService.getCatalog(TEST_USER))
                    .isInstanceOf(OPDSConnectionException.class)
                    .hasMessageContaining("500");
        }

        @Test
        @DisplayName("given invalid xml when getting catalog then throws parse exception")
        void givenInvalidXml_whenGettingCatalog_thenThrowsParseException() {
            // Given
            mockWebServer.enqueue(new MockResponse()
                    .setBody("not valid xml")
                    .setHeader(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_XML_VALUE));
            String serverUrl = mockWebServer.url("/opds").toString();
            when(userSettingsRepository.findByUserId(TEST_USER)).thenReturn(Optional.of(createConfiguredSettings(serverUrl)));

            // When & Then
            assertThatThrownBy(() -> opdsClientService.getCatalog(TEST_USER))
                    .isInstanceOf(OPDSParseException.class);
        }

        @Test
        @DisplayName("given auth configured when getting catalog then sends authorization header")
        void givenAuthConfigured_whenGettingCatalog_thenSendsAuthorizationHeader() throws InterruptedException {
            // Given
            enqueueFeed(SAMPLE_OPDS_FEED);
            String serverUrl = mockWebServer.url("/opds").toString();
            UserSettings settings = UserSettings.builder()
                    .opdsUrl(serverUrl)
                    .opdsUsername("testuser")
                    .opdsPassword("testpass")
                    .opdsEnabled(true)
                    .userId(TEST_USER)
                    .build();
            when(userSettingsRepository.findByUserId(TEST_USER)).thenReturn(Optional.of(settings));

            // When
            opdsClientService.getCatalog(TEST_USER);

            // Then
            var request = mockWebServer.takeRequest();
            assertThat(request.getHeader(HttpHeaders.AUTHORIZATION)).startsWith("Basic ");
        }
    }

    // ============ Search ============

    @Nested
    @DisplayName("search")
    class Search {

        @Test
        @DisplayName("given valid query when searching then constructs search url correctly")
        void givenValidQuery_whenSearching_thenConstructsSearchUrlCorrectly() throws InterruptedException {
            // Given
            enqueueFeed(SAMPLE_OPDS_FEED); // Root feed to find search link
            enqueueFeed(SAMPLE_OPDS_FEED); // Search results
            String serverUrl = mockWebServer.url("/opds").toString();
            when(userSettingsRepository.findByUserId(TEST_USER)).thenReturn(Optional.of(createConfiguredSettings(serverUrl)));

            // When
            opdsClientService.search("test query", TEST_USER);

            // Then
            mockWebServer.takeRequest(); // Skip root feed request
            var searchRequest = mockWebServer.takeRequest();
            assertThat(searchRequest.getPath()).contains("search");
            assertThat(searchRequest.getPath()).contains("test").contains("query");
        }
    }

    // ============ TestConnection ============

    @Nested
    @DisplayName("testConnection")
    class TestConnection {

        @Test
        @DisplayName("given valid server when testing connection then returns true")
        void givenValidServer_whenTestingConnection_thenReturnsTrue() {
            // Given
            enqueueFeed(SAMPLE_OPDS_FEED);
            String serverUrl = mockWebServer.url("/opds").toString();

            // When
            boolean result = opdsClientService.testConnection(serverUrl, null, null);

            // Then
            assertThat(result).isTrue();
        }

        @Test
        @DisplayName("given unauthorized server when testing connection then throws exception")
        void givenUnauthorizedServer_whenTestingConnection_thenThrowsException() {
            // Given
            mockWebServer.enqueue(new MockResponse().setResponseCode(401));
            String serverUrl = mockWebServer.url("/opds").toString();

            // When & Then
            assertThatThrownBy(() -> opdsClientService.testConnection(serverUrl, null, null))
                    .isInstanceOf(OPDSConnectionException.class);
        }
    }

    // ============ ClearConfiguration ============

    @Nested
    @DisplayName("clearConfiguration")
    class ClearConfiguration {

        @Test
        @DisplayName("given existing config when clearing then resets all opds settings")
        void givenExistingConfig_whenClearing_thenResetsAllOpdsSettings() {
            // Given
            UserSettings settings = UserSettings.builder()
                    .id(1L)
                    .opdsUrl("https://example.com/opds")
                    .opdsUsername("user")
                    .opdsPassword("pass")
                    .opdsServerName("Server")
                    .opdsEnabled(true)
                    .userId(TEST_USER)
                    .build();
            when(userSettingsRepository.findByUserId(TEST_USER)).thenReturn(Optional.of(settings));
            when(userSettingsRepository.save(any(UserSettings.class))).thenAnswer(i -> i.getArgument(0));

            // When
            opdsClientService.clearConfiguration(TEST_USER);

            // Then
            verify(userSettingsRepository).save(argThat(s ->
                    s.getOpdsUrl() == null &&
                    s.getOpdsUsername() == null &&
                    s.getOpdsPassword() == null &&
                    s.getOpdsServerName() == null &&
                    !s.getOpdsEnabled()
            ));
        }
    }
}
