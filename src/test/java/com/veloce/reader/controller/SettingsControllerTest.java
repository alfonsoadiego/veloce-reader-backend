package com.veloce.reader.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.veloce.reader.dto.request.RSVPSettingsRequest;
import com.veloce.reader.dto.response.RSVPSettingsResponse;
import com.veloce.reader.exception.GlobalExceptionHandler;
import com.veloce.reader.service.SettingsService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Integration tests for SettingsController.
 * Tests REST endpoints for RSVP settings management.
 */
@WebMvcTest(SettingsController.class)
@Import(GlobalExceptionHandler.class)
@DisplayName("SettingsController Tests")
class SettingsControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private SettingsService settingsService;

    private RSVPSettingsResponse defaultResponse;

    @BeforeEach
    void setUp() {
        defaultResponse = createDefaultResponse();
    }

    private RSVPSettingsResponse createDefaultResponse() {
        return RSVPSettingsResponse.builder()
                .delayLongWord(100)
                .delayVeryLongWord(100)
                .delayComma(100)
                .delaySemicolonColon(100)
                .delaySentenceEnd(100)
                .delayParagraphEnd(100)
                .fadeAnimationEnabled(true)
                .fadeDurationMs(30)
                .defaultWpm(300)
                .baseDelays(RSVPSettingsResponse.defaultBaseDelays())
                .build();
    }

    @Nested
    @DisplayName("GET /api/settings/rsvp Tests")
    class GetRSVPSettingsTests {

        @Test
        @DisplayName("given default settings when GET then returns 200 with all fields")
        void givenDefaultSettings_whenGet_thenReturns200WithAllFields() throws Exception {
            // Given
            when(settingsService.getRSVPSettings()).thenReturn(defaultResponse);

            // When/Then
            mockMvc.perform(get("/api/settings/rsvp"))
                    .andExpect(status().isOk())
                    .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                    .andExpect(jsonPath("$.delayLongWord").value(100))
                    .andExpect(jsonPath("$.delayVeryLongWord").value(100))
                    .andExpect(jsonPath("$.delayComma").value(100))
                    .andExpect(jsonPath("$.delaySemicolonColon").value(100))
                    .andExpect(jsonPath("$.delaySentenceEnd").value(100))
                    .andExpect(jsonPath("$.delayParagraphEnd").value(100))
                    .andExpect(jsonPath("$.fadeAnimationEnabled").value(true))
                    .andExpect(jsonPath("$.fadeDurationMs").value(30))
                    .andExpect(jsonPath("$.defaultWpm").value(300));

            verify(settingsService).getRSVPSettings();
        }

        @Test
        @DisplayName("given default settings when GET then returns base delays")
        void givenDefaultSettings_whenGet_thenReturnsBaseDelays() throws Exception {
            // Given
            when(settingsService.getRSVPSettings()).thenReturn(defaultResponse);

            // When/Then
            mockMvc.perform(get("/api/settings/rsvp"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.baseDelays.longWordMs").value(50))
                    .andExpect(jsonPath("$.baseDelays.veryLongWordMs").value(100))
                    .andExpect(jsonPath("$.baseDelays.commaMs").value(80))
                    .andExpect(jsonPath("$.baseDelays.semicolonColonMs").value(100))
                    .andExpect(jsonPath("$.baseDelays.sentenceEndMs").value(150))
                    .andExpect(jsonPath("$.baseDelays.paragraphEndMs").value(200));
        }

        @Test
        @DisplayName("given custom settings when GET then returns custom values")
        void givenCustomSettings_whenGet_thenReturnsCustomValues() throws Exception {
            // Given
            RSVPSettingsResponse customResponse = RSVPSettingsResponse.builder()
                    .delayLongWord(150)
                    .delayVeryLongWord(200)
                    .delayComma(50)
                    .delaySemicolonColon(75)
                    .delaySentenceEnd(120)
                    .delayParagraphEnd(180)
                    .fadeAnimationEnabled(false)
                    .fadeDurationMs(50)
                    .defaultWpm(450)
                    .baseDelays(RSVPSettingsResponse.defaultBaseDelays())
                    .build();
            when(settingsService.getRSVPSettings()).thenReturn(customResponse);

            // When/Then
            mockMvc.perform(get("/api/settings/rsvp"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.delayLongWord").value(150))
                    .andExpect(jsonPath("$.delayVeryLongWord").value(200))
                    .andExpect(jsonPath("$.delayComma").value(50))
                    .andExpect(jsonPath("$.delaySemicolonColon").value(75))
                    .andExpect(jsonPath("$.delaySentenceEnd").value(120))
                    .andExpect(jsonPath("$.delayParagraphEnd").value(180))
                    .andExpect(jsonPath("$.fadeAnimationEnabled").value(false))
                    .andExpect(jsonPath("$.fadeDurationMs").value(50))
                    .andExpect(jsonPath("$.defaultWpm").value(450));
        }
    }

    @Nested
    @DisplayName("PUT /api/settings/rsvp Tests")
    class UpdateRSVPSettingsTests {

        @Test
        @DisplayName("given valid full request when PUT then returns 200 with updated values")
        void givenValidFullRequest_whenPut_thenReturns200WithUpdatedValues() throws Exception {
            // Given
            RSVPSettingsRequest request = RSVPSettingsRequest.builder()
                    .delayLongWord(150)
                    .delayVeryLongWord(200)
                    .delayComma(50)
                    .delaySemicolonColon(75)
                    .delaySentenceEnd(120)
                    .delayParagraphEnd(180)
                    .fadeAnimationEnabled(false)
                    .fadeDurationMs(50)
                    .defaultWpm(450)
                    .build();

            RSVPSettingsResponse updatedResponse = RSVPSettingsResponse.builder()
                    .delayLongWord(150)
                    .delayVeryLongWord(200)
                    .delayComma(50)
                    .delaySemicolonColon(75)
                    .delaySentenceEnd(120)
                    .delayParagraphEnd(180)
                    .fadeAnimationEnabled(false)
                    .fadeDurationMs(50)
                    .defaultWpm(450)
                    .baseDelays(RSVPSettingsResponse.defaultBaseDelays())
                    .build();

            when(settingsService.updateRSVPSettings(any(RSVPSettingsRequest.class)))
                    .thenReturn(updatedResponse);

            // When/Then
            mockMvc.perform(put("/api/settings/rsvp")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.delayLongWord").value(150))
                    .andExpect(jsonPath("$.delayVeryLongWord").value(200))
                    .andExpect(jsonPath("$.delayComma").value(50))
                    .andExpect(jsonPath("$.delaySemicolonColon").value(75))
                    .andExpect(jsonPath("$.delaySentenceEnd").value(120))
                    .andExpect(jsonPath("$.delayParagraphEnd").value(180))
                    .andExpect(jsonPath("$.fadeAnimationEnabled").value(false))
                    .andExpect(jsonPath("$.fadeDurationMs").value(50))
                    .andExpect(jsonPath("$.defaultWpm").value(450));

            verify(settingsService).updateRSVPSettings(any(RSVPSettingsRequest.class));
        }

        @Test
        @DisplayName("given partial request when PUT then returns 200")
        void givenPartialRequest_whenPut_thenReturns200() throws Exception {
            // Given
            RSVPSettingsRequest request = RSVPSettingsRequest.builder()
                    .delayComma(150)
                    .build();

            RSVPSettingsResponse updatedResponse = RSVPSettingsResponse.builder()
                    .delayLongWord(100)
                    .delayVeryLongWord(100)
                    .delayComma(150)
                    .delaySemicolonColon(100)
                    .delaySentenceEnd(100)
                    .delayParagraphEnd(100)
                    .fadeAnimationEnabled(true)
                    .fadeDurationMs(30)
                    .defaultWpm(300)
                    .baseDelays(RSVPSettingsResponse.defaultBaseDelays())
                    .build();

            when(settingsService.updateRSVPSettings(any(RSVPSettingsRequest.class)))
                    .thenReturn(updatedResponse);

            // When/Then
            mockMvc.perform(put("/api/settings/rsvp")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.delayComma").value(150))
                    .andExpect(jsonPath("$.delayLongWord").value(100));
        }

        @Test
        @DisplayName("given delay value above maximum when PUT then returns 400")
        void givenDelayValueAboveMaximum_whenPut_thenReturns400() throws Exception {
            // Given
            RSVPSettingsRequest request = RSVPSettingsRequest.builder()
                    .delayComma(350) // Max is 300
                    .build();

            // When/Then
            mockMvc.perform(put("/api/settings/rsvp")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("given delay value below minimum when PUT then returns 400")
        void givenDelayValueBelowMinimum_whenPut_thenReturns400() throws Exception {
            // Given
            RSVPSettingsRequest request = RSVPSettingsRequest.builder()
                    .delayComma(-10)
                    .build();

            // When/Then
            mockMvc.perform(put("/api/settings/rsvp")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("given fade duration below minimum when PUT then returns 400")
        void givenFadeDurationBelowMinimum_whenPut_thenReturns400() throws Exception {
            // Given
            RSVPSettingsRequest request = RSVPSettingsRequest.builder()
                    .fadeDurationMs(5) // Min is 10
                    .build();

            // When/Then
            mockMvc.perform(put("/api/settings/rsvp")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("given fade duration above maximum when PUT then returns 400")
        void givenFadeDurationAboveMaximum_whenPut_thenReturns400() throws Exception {
            // Given
            RSVPSettingsRequest request = RSVPSettingsRequest.builder()
                    .fadeDurationMs(150) // Max is 100
                    .build();

            // When/Then
            mockMvc.perform(put("/api/settings/rsvp")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("given WPM below minimum when PUT then returns 400")
        void givenWpmBelowMinimum_whenPut_thenReturns400() throws Exception {
            // Given
            RSVPSettingsRequest request = RSVPSettingsRequest.builder()
                    .defaultWpm(25) // Min is 50
                    .build();

            // When/Then
            mockMvc.perform(put("/api/settings/rsvp")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("given WPM above maximum when PUT then returns 400")
        void givenWpmAboveMaximum_whenPut_thenReturns400() throws Exception {
            // Given
            RSVPSettingsRequest request = RSVPSettingsRequest.builder()
                    .defaultWpm(1500) // Max is 1000
                    .build();

            // When/Then
            mockMvc.perform(put("/api/settings/rsvp")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isBadRequest());
        }

        @Test
        @DisplayName("given zero delay value when PUT then returns 200")
        void givenZeroDelayValue_whenPut_thenReturns200() throws Exception {
            // Given - 0 is valid (disables the delay)
            RSVPSettingsRequest request = RSVPSettingsRequest.builder()
                    .delayComma(0)
                    .build();

            RSVPSettingsResponse updatedResponse = RSVPSettingsResponse.builder()
                    .delayLongWord(100)
                    .delayVeryLongWord(100)
                    .delayComma(0)
                    .delaySemicolonColon(100)
                    .delaySentenceEnd(100)
                    .delayParagraphEnd(100)
                    .fadeAnimationEnabled(true)
                    .fadeDurationMs(30)
                    .defaultWpm(300)
                    .baseDelays(RSVPSettingsResponse.defaultBaseDelays())
                    .build();

            when(settingsService.updateRSVPSettings(any(RSVPSettingsRequest.class)))
                    .thenReturn(updatedResponse);

            // When/Then
            mockMvc.perform(put("/api/settings/rsvp")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(objectMapper.writeValueAsString(request)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.delayComma").value(0));
        }

        @Test
        @DisplayName("given empty request body when PUT then returns 200")
        void givenEmptyRequestBody_whenPut_thenReturns200() throws Exception {
            // Given
            when(settingsService.updateRSVPSettings(any(RSVPSettingsRequest.class)))
                    .thenReturn(defaultResponse);

            // When/Then
            mockMvc.perform(put("/api/settings/rsvp")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{}"))
                    .andExpect(status().isOk());
        }
    }
}
