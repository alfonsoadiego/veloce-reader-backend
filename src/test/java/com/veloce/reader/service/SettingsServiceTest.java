package com.veloce.reader.service;

import com.veloce.reader.domain.entity.UserSettings;
import com.veloce.reader.dto.request.RSVPSettingsRequest;
import com.veloce.reader.dto.response.RSVPSettingsResponse;
import com.veloce.reader.repository.UserSettingsRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests for SettingsService.
 * Tests RSVP settings retrieval and update operations.
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("SettingsService Tests")
class SettingsServiceTest {

    private static final String TEST_USER = "test-user";

    @Mock
    private UserSettingsRepository userSettingsRepository;

    @InjectMocks
    private SettingsService settingsService;

    private UserSettings defaultSettings;

    @BeforeEach
    void setUp() {
        defaultSettings = createDefaultSettings();
    }

    private UserSettings createDefaultSettings() {
        return UserSettings.builder()
                .id(1L)
                .userId(TEST_USER)
                .delayLongWord(100)
                .delayVeryLongWord(100)
                .delayComma(100)
                .delaySemicolonColon(100)
                .delaySentenceEnd(100)
                .delayParagraphEnd(100)
                .fadeAnimationEnabled(true)
                .fadeDurationMs(30)
                .defaultWpm(300)
                .build();
    }

    @Nested
    @DisplayName("getRSVPSettings Tests")
    class GetRSVPSettingsTests {

        @Test
        @DisplayName("given existing settings when getRSVPSettings then returns all fields correctly")
        void givenExistingSettings_whenGetRSVPSettings_thenReturnsAllFieldsCorrectly() {
            // Given
            when(userSettingsRepository.getOrCreateSettings(TEST_USER)).thenReturn(defaultSettings);

            // When
            RSVPSettingsResponse response = settingsService.getRSVPSettings(TEST_USER);

            // Then
            assertThat(response).isNotNull();
            assertThat(response.getDelayLongWord()).isEqualTo(100);
            assertThat(response.getDelayVeryLongWord()).isEqualTo(100);
            assertThat(response.getDelayComma()).isEqualTo(100);
            assertThat(response.getDelaySemicolonColon()).isEqualTo(100);
            assertThat(response.getDelaySentenceEnd()).isEqualTo(100);
            assertThat(response.getDelayParagraphEnd()).isEqualTo(100);
            assertThat(response.getFadeAnimationEnabled()).isTrue();
            assertThat(response.getFadeDurationMs()).isEqualTo(30);
            assertThat(response.getDefaultWpm()).isEqualTo(300);
            verify(userSettingsRepository).getOrCreateSettings(TEST_USER);
        }

        @Test
        @DisplayName("given existing settings when getRSVPSettings then returns base delays")
        void givenExistingSettings_whenGetRSVPSettings_thenReturnsBaseDelays() {
            // Given
            when(userSettingsRepository.getOrCreateSettings(TEST_USER)).thenReturn(defaultSettings);

            // When
            RSVPSettingsResponse response = settingsService.getRSVPSettings(TEST_USER);

            // Then
            assertThat(response.getBaseDelays()).isNotNull();
            assertThat(response.getBaseDelays().getLongWordMs()).isEqualTo(50);
            assertThat(response.getBaseDelays().getVeryLongWordMs()).isEqualTo(100);
            assertThat(response.getBaseDelays().getCommaMs()).isEqualTo(80);
            assertThat(response.getBaseDelays().getSemicolonColonMs()).isEqualTo(100);
            assertThat(response.getBaseDelays().getSentenceEndMs()).isEqualTo(150);
            assertThat(response.getBaseDelays().getParagraphEndMs()).isEqualTo(200);
        }

        @Test
        @DisplayName("given custom settings when getRSVPSettings then returns custom values")
        void givenCustomSettings_whenGetRSVPSettings_thenReturnsCustomValues() {
            // Given
            UserSettings customSettings = UserSettings.builder()
                    .id(1L)
                    .userId(TEST_USER)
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
            when(userSettingsRepository.getOrCreateSettings(TEST_USER)).thenReturn(customSettings);

            // When
            RSVPSettingsResponse response = settingsService.getRSVPSettings(TEST_USER);

            // Then
            assertThat(response.getDelayLongWord()).isEqualTo(150);
            assertThat(response.getDelayVeryLongWord()).isEqualTo(200);
            assertThat(response.getDelayComma()).isEqualTo(50);
            assertThat(response.getDelaySemicolonColon()).isEqualTo(75);
            assertThat(response.getDelaySentenceEnd()).isEqualTo(120);
            assertThat(response.getDelayParagraphEnd()).isEqualTo(180);
            assertThat(response.getFadeAnimationEnabled()).isFalse();
            assertThat(response.getFadeDurationMs()).isEqualTo(50);
            assertThat(response.getDefaultWpm()).isEqualTo(450);
        }
    }

    @Nested
    @DisplayName("updateRSVPSettings Tests")
    class UpdateRSVPSettingsTests {

        @Test
        @DisplayName("given full update request when updateRSVPSettings then updates all fields")
        void givenFullUpdateRequest_whenUpdateRSVPSettings_thenUpdatesAllFields() {
            // Given
            when(userSettingsRepository.getOrCreateSettings(TEST_USER)).thenReturn(defaultSettings);
            when(userSettingsRepository.save(any(UserSettings.class))).thenAnswer(i -> i.getArgument(0));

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

            // When
            RSVPSettingsResponse response = settingsService.updateRSVPSettings(request, TEST_USER);

            // Then
            assertThat(response.getDelayLongWord()).isEqualTo(150);
            assertThat(response.getDelayVeryLongWord()).isEqualTo(200);
            assertThat(response.getDelayComma()).isEqualTo(50);
            assertThat(response.getDelaySemicolonColon()).isEqualTo(75);
            assertThat(response.getDelaySentenceEnd()).isEqualTo(120);
            assertThat(response.getDelayParagraphEnd()).isEqualTo(180);
            assertThat(response.getFadeAnimationEnabled()).isFalse();
            assertThat(response.getFadeDurationMs()).isEqualTo(50);
            assertThat(response.getDefaultWpm()).isEqualTo(450);

            verify(userSettingsRepository).save(any(UserSettings.class));
        }

        @Test
        @DisplayName("given partial update request when updateRSVPSettings then updates only provided fields")
        void givenPartialUpdateRequest_whenUpdateRSVPSettings_thenUpdatesOnlyProvidedFields() {
            // Given
            when(userSettingsRepository.getOrCreateSettings(TEST_USER)).thenReturn(defaultSettings);
            when(userSettingsRepository.save(any(UserSettings.class))).thenAnswer(i -> i.getArgument(0));

            RSVPSettingsRequest request = RSVPSettingsRequest.builder()
                    .delayComma(200)
                    .fadeAnimationEnabled(false)
                    .build();

            // When
            RSVPSettingsResponse response = settingsService.updateRSVPSettings(request, TEST_USER);

            // Then
            assertThat(response.getDelayComma()).isEqualTo(200);
            assertThat(response.getFadeAnimationEnabled()).isFalse();
            // Other fields should remain at default values
            assertThat(response.getDelayLongWord()).isEqualTo(100);
            assertThat(response.getDelayVeryLongWord()).isEqualTo(100);
            assertThat(response.getDelaySemicolonColon()).isEqualTo(100);
            assertThat(response.getDelaySentenceEnd()).isEqualTo(100);
            assertThat(response.getDelayParagraphEnd()).isEqualTo(100);
            assertThat(response.getFadeDurationMs()).isEqualTo(30);
            assertThat(response.getDefaultWpm()).isEqualTo(300);
        }

        @Test
        @DisplayName("given empty request when updateRSVPSettings then no changes are made")
        void givenEmptyRequest_whenUpdateRSVPSettings_thenNoChangesAreMade() {
            // Given
            when(userSettingsRepository.getOrCreateSettings(TEST_USER)).thenReturn(defaultSettings);
            when(userSettingsRepository.save(any(UserSettings.class))).thenAnswer(i -> i.getArgument(0));

            RSVPSettingsRequest request = RSVPSettingsRequest.builder().build();

            // When
            RSVPSettingsResponse response = settingsService.updateRSVPSettings(request, TEST_USER);

            // Then - all values should remain at defaults
            assertThat(response.getDelayLongWord()).isEqualTo(100);
            assertThat(response.getDelayVeryLongWord()).isEqualTo(100);
            assertThat(response.getDelayComma()).isEqualTo(100);
            assertThat(response.getDelaySemicolonColon()).isEqualTo(100);
            assertThat(response.getDelaySentenceEnd()).isEqualTo(100);
            assertThat(response.getDelayParagraphEnd()).isEqualTo(100);
            assertThat(response.getFadeAnimationEnabled()).isTrue();
            assertThat(response.getFadeDurationMs()).isEqualTo(30);
            assertThat(response.getDefaultWpm()).isEqualTo(300);
        }

        @Test
        @DisplayName("given zero delay values when updateRSVPSettings then disables those delays")
        void givenZeroDelayValues_whenUpdateRSVPSettings_thenDisablesThoseDelays() {
            // Given
            when(userSettingsRepository.getOrCreateSettings(TEST_USER)).thenReturn(defaultSettings);
            when(userSettingsRepository.save(any(UserSettings.class))).thenAnswer(i -> i.getArgument(0));

            RSVPSettingsRequest request = RSVPSettingsRequest.builder()
                    .delayComma(0)
                    .delaySentenceEnd(0)
                    .build();

            // When
            RSVPSettingsResponse response = settingsService.updateRSVPSettings(request, TEST_USER);

            // Then
            assertThat(response.getDelayComma()).isEqualTo(0);
            assertThat(response.getDelaySentenceEnd()).isEqualTo(0);
        }

        @Test
        @DisplayName("given maximum delay values when updateRSVPSettings then accepts them")
        void givenMaximumDelayValues_whenUpdateRSVPSettings_thenAcceptsThem() {
            // Given
            when(userSettingsRepository.getOrCreateSettings(TEST_USER)).thenReturn(defaultSettings);
            when(userSettingsRepository.save(any(UserSettings.class))).thenAnswer(i -> i.getArgument(0));

            RSVPSettingsRequest request = RSVPSettingsRequest.builder()
                    .delayLongWord(300)
                    .delayVeryLongWord(300)
                    .delayComma(300)
                    .delaySemicolonColon(300)
                    .delaySentenceEnd(300)
                    .delayParagraphEnd(300)
                    .build();

            // When
            RSVPSettingsResponse response = settingsService.updateRSVPSettings(request, TEST_USER);

            // Then
            assertThat(response.getDelayLongWord()).isEqualTo(300);
            assertThat(response.getDelayVeryLongWord()).isEqualTo(300);
            assertThat(response.getDelayComma()).isEqualTo(300);
            assertThat(response.getDelaySemicolonColon()).isEqualTo(300);
            assertThat(response.getDelaySentenceEnd()).isEqualTo(300);
            assertThat(response.getDelayParagraphEnd()).isEqualTo(300);
        }

        @Test
        @DisplayName("given update request when updateRSVPSettings then saves to repository")
        void givenUpdateRequest_whenUpdateRSVPSettings_thenSavesToRepository() {
            // Given
            when(userSettingsRepository.getOrCreateSettings(TEST_USER)).thenReturn(defaultSettings);
            when(userSettingsRepository.save(any(UserSettings.class))).thenAnswer(i -> i.getArgument(0));

            RSVPSettingsRequest request = RSVPSettingsRequest.builder()
                    .defaultWpm(500)
                    .build();

            // When
            settingsService.updateRSVPSettings(request, TEST_USER);

            // Then
            ArgumentCaptor<UserSettings> captor = ArgumentCaptor.forClass(UserSettings.class);
            verify(userSettingsRepository).save(captor.capture());
            assertThat(captor.getValue().getDefaultWpm()).isEqualTo(500);
        }

        @Test
        @DisplayName("given update request when updateRSVPSettings then returns base delays")
        void givenUpdateRequest_whenUpdateRSVPSettings_thenReturnsBaseDelays() {
            // Given
            when(userSettingsRepository.getOrCreateSettings(TEST_USER)).thenReturn(defaultSettings);
            when(userSettingsRepository.save(any(UserSettings.class))).thenAnswer(i -> i.getArgument(0));

            RSVPSettingsRequest request = RSVPSettingsRequest.builder()
                    .delayComma(150)
                    .build();

            // When
            RSVPSettingsResponse response = settingsService.updateRSVPSettings(request, TEST_USER);

            // Then
            assertThat(response.getBaseDelays()).isNotNull();
            assertThat(response.getBaseDelays().getCommaMs()).isEqualTo(80);
        }
    }
}
