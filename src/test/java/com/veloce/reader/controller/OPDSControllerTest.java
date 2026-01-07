package com.veloce.reader.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.veloce.reader.dto.request.OPDSConfigRequest;
import com.veloce.reader.dto.response.OPDSCatalogResponse;
import com.veloce.reader.dto.response.OPDSConfigResponse;
import com.veloce.reader.dto.response.OPDSEntryResponse;
import com.veloce.reader.exception.GlobalExceptionHandler;
import com.veloce.reader.service.OPDSClientService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Unit tests for OPDSController - Happy Path scenarios.
 * Error handling is tested in GlobalExceptionHandlerTest.
 */
@WebMvcTest(OPDSController.class)
@Import(GlobalExceptionHandler.class)
@DisplayName("OPDSController")
class OPDSControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private OPDSClientService opdsClientService;

    // ============ POST /api/opds/configure ============

    @Nested
    @DisplayName("POST /api/opds/configure")
    class Configure {

        @Test
        @DisplayName("given valid config when configuring then returns config response")
        void givenValidConfig_whenConfiguring_thenReturnsConfigResponse() throws Exception {
            // Given
            OPDSConfigRequest request = OPDSConfigRequest.builder()
                    .url("https://calibre.example.com/opds")
                    .username("user")
                    .password("pass")
                    .serverName("My Calibre")
                    .build();

            OPDSConfigResponse response = OPDSConfigResponse.builder()
                    .configured(true)
                    .url("https://calibre.example.com/opds")
                    .serverName("My Calibre")
                    .authConfigured(true)
                    .username("user")
                    .connectionSuccessful(true)
                    .lastSync(Instant.now())
                    .build();

            when(opdsClientService.configure(any(OPDSConfigRequest.class))).thenReturn(response);

            // When & Then
            mockMvc.perform(post("/api/opds/configure")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.configured").value(true))
                    .andExpect(jsonPath("$.url").value("https://calibre.example.com/opds"))
                    .andExpect(jsonPath("$.serverName").value("My Calibre"))
                    .andExpect(jsonPath("$.authConfigured").value(true))
                    .andExpect(jsonPath("$.connectionSuccessful").value(true));
        }

        @Test
        @DisplayName("given config without auth when configuring then returns config without auth")
        void givenConfigWithoutAuth_whenConfiguring_thenReturnsConfigWithoutAuth() throws Exception {
            // Given
            OPDSConfigRequest request = OPDSConfigRequest.builder()
                    .url("https://public.example.com/opds")
                    .serverName("Public Library")
                    .build();

            OPDSConfigResponse response = OPDSConfigResponse.builder()
                    .configured(true)
                    .url("https://public.example.com/opds")
                    .serverName("Public Library")
                    .authConfigured(false)
                    .connectionSuccessful(true)
                    .build();

            when(opdsClientService.configure(any(OPDSConfigRequest.class))).thenReturn(response);

            // When & Then
            mockMvc.perform(post("/api/opds/configure")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.configured").value(true))
                    .andExpect(jsonPath("$.authConfigured").value(false));
        }
    }

    // ============ GET /api/opds/configuration ============

    @Nested
    @DisplayName("GET /api/opds/configuration")
    class GetConfiguration {

        @Test
        @DisplayName("given configured server when getting config then returns config")
        void givenConfiguredServer_whenGettingConfig_thenReturnsConfig() throws Exception {
            // Given
            OPDSConfigResponse response = OPDSConfigResponse.builder()
                    .configured(true)
                    .url("https://calibre.example.com/opds")
                    .serverName("My Calibre")
                    .authConfigured(true)
                    .username("user")
                    .lastSync(Instant.parse("2024-01-15T10:30:00Z"))
                    .build();

            when(opdsClientService.getConfiguration()).thenReturn(response);

            // When & Then
            mockMvc.perform(get("/api/opds/configuration"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.configured").value(true))
                    .andExpect(jsonPath("$.url").value("https://calibre.example.com/opds"))
                    .andExpect(jsonPath("$.serverName").value("My Calibre"));
        }

        @Test
        @DisplayName("given no configuration when getting config then returns unconfigured")
        void givenNoConfiguration_whenGettingConfig_thenReturnsUnconfigured() throws Exception {
            // Given
            OPDSConfigResponse response = OPDSConfigResponse.builder()
                    .configured(false)
                    .build();

            when(opdsClientService.getConfiguration()).thenReturn(response);

            // When & Then
            mockMvc.perform(get("/api/opds/configuration"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.configured").value(false));
        }
    }

    // ============ DELETE /api/opds/configuration ============

    @Nested
    @DisplayName("DELETE /api/opds/configuration")
    class ClearConfiguration {

        @Test
        @DisplayName("given existing config when clearing then returns no content")
        void givenExistingConfig_whenClearing_thenReturnsNoContent() throws Exception {
            // Given
            doNothing().when(opdsClientService).clearConfiguration();

            // When & Then
            mockMvc.perform(delete("/api/opds/configuration"))
                    .andExpect(status().isNoContent());
        }
    }

    // ============ GET /api/opds/catalog ============

    @Nested
    @DisplayName("GET /api/opds/catalog")
    class GetCatalog {

        @Test
        @DisplayName("given configured server when getting catalog then returns catalog")
        void givenConfiguredServer_whenGettingCatalog_thenReturnsCatalog() throws Exception {
            // Given
            OPDSCatalogResponse response = OPDSCatalogResponse.builder()
                    .title("Calibre Library")
                    .id("urn:calibre:main")
                    .serverName("My Calibre")
                    .totalEntries(2)
                    .entries(List.of(
                            OPDSEntryResponse.builder()
                                    .id("urn:calibre:book:1")
                                    .title("Test Book")
                                    .authors(List.of("John Author"))
                                    .summary("A test book")
                                    .build()
                    ))
                    .navigation(OPDSCatalogResponse.OPDSNavigationLinks.builder()
                            .next("/opds?page=2")
                            .build())
                    .subCatalogs(List.of())
                    .build();

            when(opdsClientService.getCatalog(isNull())).thenReturn(response);

            // When & Then
            mockMvc.perform(get("/api/opds/catalog"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.title").value("Calibre Library"))
                    .andExpect(jsonPath("$.totalEntries").value(2))
                    .andExpect(jsonPath("$.entries[0].title").value("Test Book"));
        }

        @Test
        @DisplayName("given path parameter when getting catalog then returns subcatalog")
        void givenPathParameter_whenGettingCatalog_thenReturnsSubcatalog() throws Exception {
            // Given
            OPDSCatalogResponse response = OPDSCatalogResponse.builder()
                    .title("Authors")
                    .entries(List.of())
                    .subCatalogs(List.of())
                    .build();

            when(opdsClientService.getCatalog("/authors")).thenReturn(response);

            // When & Then
            mockMvc.perform(get("/api/opds/catalog")
                            .param("path", "/authors"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.title").value("Authors"));
        }
    }

    // ============ GET /api/opds/search ============

    @Nested
    @DisplayName("GET /api/opds/search")
    class Search {

        @Test
        @DisplayName("given search query when searching then returns results")
        void givenSearchQuery_whenSearching_thenReturnsResults() throws Exception {
            // Given
            OPDSCatalogResponse response = OPDSCatalogResponse.builder()
                    .title("Search Results")
                    .totalEntries(1)
                    .entries(List.of(
                            OPDSEntryResponse.builder()
                                    .id("urn:calibre:book:1")
                                    .title("Matching Book")
                                    .build()
                    ))
                    .subCatalogs(List.of())
                    .build();

            when(opdsClientService.search("test")).thenReturn(response);

            // When & Then
            mockMvc.perform(get("/api/opds/search")
                            .param("q", "test"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.title").value("Search Results"))
                    .andExpect(jsonPath("$.totalEntries").value(1));
        }

        @Test
        @DisplayName("given no results query when searching then returns empty results")
        void givenNoResultsQuery_whenSearching_thenReturnsEmptyResults() throws Exception {
            // Given
            OPDSCatalogResponse response = OPDSCatalogResponse.builder()
                    .title("Search Results")
                    .totalEntries(0)
                    .entries(List.of())
                    .subCatalogs(List.of())
                    .build();

            when(opdsClientService.search("nonexistent")).thenReturn(response);

            // When & Then
            mockMvc.perform(get("/api/opds/search")
                            .param("q", "nonexistent"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.totalEntries").value(0));
        }
    }

    // ============ GET /api/opds/entry/{id} ============

    @Nested
    @DisplayName("GET /api/opds/entry/{id}")
    class GetEntry {

        @Test
        @DisplayName("given existing entry when getting then returns entry details")
        void givenExistingEntry_whenGetting_thenReturnsEntryDetails() throws Exception {
            // Given
            OPDSEntryResponse response = OPDSEntryResponse.builder()
                    .id("urn:calibre:book:1")
                    .title("Test Book")
                    .authors(List.of("John Author"))
                    .summary("A test book description")
                    .language("en")
                    .downloadLinks(List.of(
                            OPDSEntryResponse.OPDSLink.builder()
                                    .href("/download/1.epub")
                                    .type("application/epub+zip")
                                    .build()
                    ))
                    .build();

            when(opdsClientService.getEntry("urn:calibre:book:1")).thenReturn(response);

            // When & Then
            mockMvc.perform(get("/api/opds/entry/urn:calibre:book:1"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value("urn:calibre:book:1"))
                    .andExpect(jsonPath("$.title").value("Test Book"))
                    .andExpect(jsonPath("$.authors[0]").value("John Author"))
                    .andExpect(jsonPath("$.downloadLinks[0].type").value("application/epub+zip"));
        }
    }

    // ============ POST /api/opds/import/{id} ============

    @Nested
    @DisplayName("POST /api/opds/import/{id}")
    class ImportBook {

        @Test
        @DisplayName("given existing entry when importing then returns book id")
        void givenExistingEntry_whenImporting_thenReturnsBookId() throws Exception {
            // Given
            when(opdsClientService.importBook("urn:calibre:book:1")).thenReturn("42");

            // When & Then
            mockMvc.perform(post("/api/opds/import/urn:calibre:book:1"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.bookId").value("42"));
        }
    }

    // ============ POST /api/opds/test-connection ============

    @Nested
    @DisplayName("POST /api/opds/test-connection")
    class TestConnection {

        @Test
        @DisplayName("given valid server when testing connection then returns success")
        void givenValidServer_whenTestingConnection_thenReturnsSuccess() throws Exception {
            // Given
            OPDSConfigRequest request = OPDSConfigRequest.builder()
                    .url("https://calibre.example.com/opds")
                    .build();

            when(opdsClientService.testConnection(anyString(), isNull(), isNull()))
                    .thenReturn(true);

            // When & Then
            mockMvc.perform(post("/api/opds/test-connection")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true))
                    .andExpect(jsonPath("$.message").value("Connection successful"));
        }

        @Test
        @DisplayName("given server with auth when testing connection then returns success")
        void givenServerWithAuth_whenTestingConnection_thenReturnsSuccess() throws Exception {
            // Given
            OPDSConfigRequest request = OPDSConfigRequest.builder()
                    .url("https://calibre.example.com/opds")
                    .username("user")
                    .password("pass")
                    .build();

            when(opdsClientService.testConnection(anyString(), eq("user"), eq("pass")))
                    .thenReturn(true);

            // When & Then
            mockMvc.perform(post("/api/opds/test-connection")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.success").value(true));
        }
    }
}
