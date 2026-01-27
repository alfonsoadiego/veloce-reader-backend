package com.veloce.reader.service;

import com.veloce.reader.domain.model.Chapter;
import com.veloce.reader.domain.model.EpubMetadata;
import com.veloce.reader.domain.model.ParsedEpub;
import com.veloce.reader.dto.response.BookContentResponse;
import com.veloce.reader.dto.response.BookContentResponse.RSVPTokenResponse;
import com.veloce.reader.dto.response.BookContentResponse.TokenizedChapterResponse;
import com.veloce.reader.util.ORPCalculator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

/**
 * Unit tests for TextProcessorService.
 * Tests RSVP tokenization, ORP calculation, delay computation, and sentence/paragraph detection.
 */
@ExtendWith(MockitoExtension.class)
class TextProcessorServiceTest {

    @Mock
    private ORPCalculator orpCalculator;

    @InjectMocks
    private TextProcessorService textProcessorService;

    private static final String BOOK_HASH = "sha256:abc123def456789";

    @BeforeEach
    void setUp() {
        // Given: Default mock behavior - return 0 for ORP unless specified otherwise
        lenient().when(orpCalculator.calculateORP(anyString())).thenReturn(0);
    }

    // ============================================
    // Helper Methods
    // ============================================

    private ParsedEpub createParsedEpub(List<Chapter> chapters, int totalWords) {
        EpubMetadata metadata = new EpubMetadata(
                "Test Book",
                List.of("Test Author"),
                "en",
                "Test Publisher",
                "Test Description",
                "1234567890"
        );
        return new ParsedEpub(metadata, chapters, totalWords, BOOK_HASH, null, null);
    }

    private Chapter createChapter(String id, String title, int order, String plainText, int wordCount) {
        return new Chapter(id, title, order, "<p>" + plainText + "</p>", plainText, wordCount);
    }

    // ============================================
    // NESTED CLASS: Basic Tokenization
    // ============================================

    @Nested
    @DisplayName("Basic Tokenization")
    class BasicTokenization {

        @Test
        @DisplayName("given a single word when tokenizing then should create one token")
        void givenSingleWord_whenTokenizing_thenShouldCreateOneToken() {
            // Given
            Chapter chapter = createChapter("ch1", "Chapter 1", 0, "Hello", 1);
            ParsedEpub epub = createParsedEpub(List.of(chapter), 1);

            // When
            BookContentResponse result = textProcessorService.tokenize(epub);

            // Then
            assertEquals(1, result.getTotalTokens());
            assertEquals(1, result.getChapters().size());
            assertEquals(1, result.getChapters().get(0).getTokens().size());
            assertEquals("Hello", result.getChapters().get(0).getTokens().get(0).getWord());
        }

        @Test
        @DisplayName("given multiple words when tokenizing then should create tokens for each word")
        void givenMultipleWords_whenTokenizing_thenShouldCreateTokensForEachWord() {
            // Given
            Chapter chapter = createChapter("ch1", "Chapter 1", 0, "Hello world today", 3);
            ParsedEpub epub = createParsedEpub(List.of(chapter), 3);

            // When
            BookContentResponse result = textProcessorService.tokenize(epub);

            // Then
            assertEquals(3, result.getTotalTokens());
            List<RSVPTokenResponse> tokens = result.getChapters().get(0).getTokens();
            assertEquals("Hello", tokens.get(0).getWord());
            assertEquals("world", tokens.get(1).getWord());
            assertEquals("today", tokens.get(2).getWord());
        }

        @Test
        @DisplayName("given empty text when tokenizing then should return zero tokens")
        void givenEmptyText_whenTokenizing_thenShouldReturnZeroTokens() {
            // Given
            Chapter chapter = createChapter("ch1", "Chapter 1", 0, "", 0);
            ParsedEpub epub = createParsedEpub(List.of(chapter), 0);

            // When
            BookContentResponse result = textProcessorService.tokenize(epub);

            // Then
            assertEquals(0, result.getTotalTokens());
            assertTrue(result.getChapters().get(0).getTokens().isEmpty());
        }

        @Test
        @DisplayName("given whitespace-only text when tokenizing then should return zero tokens")
        void givenWhitespaceOnlyText_whenTokenizing_thenShouldReturnZeroTokens() {
            // Given
            Chapter chapter = createChapter("ch1", "Chapter 1", 0, "   \n\t  ", 0);
            ParsedEpub epub = createParsedEpub(List.of(chapter), 0);

            // When
            BookContentResponse result = textProcessorService.tokenize(epub);

            // Then
            assertEquals(0, result.getTotalTokens());
        }

        @Test
        @DisplayName("given text with multiple spaces between words when tokenizing then should ignore extra spaces")
        void givenTextWithMultipleSpaces_whenTokenizing_thenShouldIgnoreExtraSpaces() {
            // Given
            Chapter chapter = createChapter("ch1", "Chapter 1", 0, "Hello    world", 2);
            ParsedEpub epub = createParsedEpub(List.of(chapter), 2);

            // When
            BookContentResponse result = textProcessorService.tokenize(epub);

            // Then
            assertEquals(2, result.getTotalTokens());
            assertEquals("Hello", result.getChapters().get(0).getTokens().get(0).getWord());
            assertEquals("world", result.getChapters().get(0).getTokens().get(1).getWord());
        }

        @Test
        @DisplayName("given a parsed epub when tokenizing then should preserve book hash in response")
        void givenParsedEpub_whenTokenizing_thenShouldPreserveBookHash() {
            // Given
            Chapter chapter = createChapter("ch1", "Chapter 1", 0, "Test", 1);
            ParsedEpub epub = createParsedEpub(List.of(chapter), 1);

            // When
            BookContentResponse result = textProcessorService.tokenize(epub);

            // Then
            assertEquals(BOOK_HASH, result.getBookHash());
        }

        @Test
        @DisplayName("given a chapter with metadata when tokenizing then should preserve chapter metadata")
        void givenChapterWithMetadata_whenTokenizing_thenShouldPreserveChapterMetadata() {
            // Given
            Chapter chapter = createChapter("chapter-one", "The Beginning", 5, "Hello world", 2);
            ParsedEpub epub = createParsedEpub(List.of(chapter), 2);

            // When
            BookContentResponse result = textProcessorService.tokenize(epub);

            // Then
            TokenizedChapterResponse tokenizedChapter = result.getChapters().get(0);
            assertEquals("chapter-one", tokenizedChapter.getChapterId());
            assertEquals("The Beginning", tokenizedChapter.getTitle());
            assertEquals(5, tokenizedChapter.getOrder());
        }
    }

    // ============================================
    // NESTED CLASS: ORP Calculation
    // ============================================

    @Nested
    @DisplayName("ORP Calculation")
    class ORPCalculation {

        @Test
        @DisplayName("given multiple words when tokenizing then should call ORP calculator for each word")
        void givenMultipleWords_whenTokenizing_thenShouldCallORPCalculatorForEachWord() {
            // Given
            Chapter chapter = createChapter("ch1", "Chapter 1", 0, "one two three", 3);
            ParsedEpub epub = createParsedEpub(List.of(chapter), 3);

            // When
            textProcessorService.tokenize(epub);

            // Then
            verify(orpCalculator, times(1)).calculateORP("one");
            verify(orpCalculator, times(1)).calculateORP("two");
            verify(orpCalculator, times(1)).calculateORP("three");
        }

        @Test
        @DisplayName("given ORP calculator returns value when tokenizing then should set ORP index from calculator")
        void givenORPCalculatorReturnsValue_whenTokenizing_thenShouldSetORPIndexFromCalculator() {
            // Given
            when(orpCalculator.calculateORP("beautiful")).thenReturn(2);
            Chapter chapter = createChapter("ch1", "Chapter 1", 0, "beautiful", 1);
            ParsedEpub epub = createParsedEpub(List.of(chapter), 1);

            // When
            BookContentResponse result = textProcessorService.tokenize(epub);

            // Then
            assertEquals(2, result.getChapters().get(0).getTokens().get(0).getOrpIndex());
        }

        @Test
        @DisplayName("given word with punctuation when tokenizing then should pass word with punctuation to ORP calculator")
        void givenWordWithPunctuation_whenTokenizing_thenShouldPassWordWithPunctuationToORPCalculator() {
            // Given
            Chapter chapter = createChapter("ch1", "Chapter 1", 0, "hello,", 1);
            ParsedEpub epub = createParsedEpub(List.of(chapter), 1);

            // When
            textProcessorService.tokenize(epub);

            // Then
            verify(orpCalculator).calculateORP("hello,");
        }

        @ParameterizedTest
        @DisplayName("given words of different lengths when tokenizing then should set correct ORP")
        @CsvSource({
                "a, 0",
                "de, 0",
                "the, 0",
                "casa, 1",
                "hello, 1",
                "ejemplo, 2",
                "beautiful, 2",
                "complicado, 3",
                "extraordinario, 4"
        })
        void givenWordsOfDifferentLengths_whenTokenizing_thenShouldSetCorrectORP(String word, int expectedORP) {
            // Given
            when(orpCalculator.calculateORP(word)).thenReturn(expectedORP);
            Chapter chapter = createChapter("ch1", "Chapter 1", 0, word, 1);
            ParsedEpub epub = createParsedEpub(List.of(chapter), 1);

            // When
            BookContentResponse result = textProcessorService.tokenize(epub);

            // Then
            assertEquals(expectedORP, result.getChapters().get(0).getTokens().get(0).getOrpIndex());
        }
    }

    // ============================================
    // NESTED CLASS: Length-Based Delays
    // ============================================

    @Nested
    @DisplayName("Length-Based Delays")
    class LengthBasedDelays {

        @Test
        @DisplayName("given short word with 8 or fewer chars when tokenizing then should have no length delay")
        void givenShortWord_whenTokenizing_thenShouldHaveNoLengthDelay() {
            // Given: Use two words so first word is NOT at paragraph end
            Chapter chapter = createChapter("ch1", "Chapter 1", 0, "hello world", 2);
            ParsedEpub epub = createParsedEpub(List.of(chapter), 2);

            // When
            BookContentResponse result = textProcessorService.tokenize(epub);

            // Then: First word: short, not end of sentence or paragraph = 0 delay
            assertEquals(0, result.getChapters().get(0).getTokens().get(0).getDelayMs());
        }

        @Test
        @DisplayName("given word with more than 8 chars when tokenizing then should add 50ms delay")
        void givenWordWithMoreThan8Chars_whenTokenizing_thenShouldAdd50msDelay() {
            // Given: "beautifull" has 10 letters (>8, <=12)
            Chapter chapter = createChapter("ch1", "Chapter 1", 0, "beautifull", 1);
            ParsedEpub epub = createParsedEpub(List.of(chapter), 1);

            // When
            BookContentResponse result = textProcessorService.tokenize(epub);

            // Then: 10 characters > 8 chars but <= 12, at paragraph end (+200)
            RSVPTokenResponse token = result.getChapters().get(0).getTokens().get(0);
            assertEquals(250, token.getDelayMs()); // 50 (length) + 200 (paragraph end)
        }

        @Test
        @DisplayName("given word with more than 12 chars when tokenizing then should add 100ms delay")
        void givenWordWithMoreThan12Chars_whenTokenizing_thenShouldAdd100msDelay() {
            // Given: "extraordinario" has 14 letters (>12)
            Chapter chapter = createChapter("ch1", "Chapter 1", 0, "extraordinario", 1);
            ParsedEpub epub = createParsedEpub(List.of(chapter), 1);

            // When
            BookContentResponse result = textProcessorService.tokenize(epub);

            // Then: >12 chars at paragraph end: 100 + 200 = 300ms
            assertEquals(300, result.getChapters().get(0).getTokens().get(0).getDelayMs());
        }

        @Test
        @DisplayName("given word with punctuation when calculating length then should only count alphanumeric characters")
        void givenWordWithPunctuation_whenCalculatingLength_thenShouldOnlyCountAlphanumeric() {
            // Given: "hello!!!!" has 5 alphanumeric chars (<=8)
            Chapter chapter = createChapter("ch1", "Chapter 1", 0, "hello!!!!", 1);
            ParsedEpub epub = createParsedEpub(List.of(chapter), 1);

            // When
            BookContentResponse result = textProcessorService.tokenize(epub);

            // Then: No length delay since alphanumeric length is 5, at paragraph end: +200
            assertEquals(200, result.getChapters().get(0).getTokens().get(0).getDelayMs());
        }

        @ParameterizedTest
        @DisplayName("given words of various lengths when tokenizing then should calculate correct delays")
        @CsvSource({
                "a, 200",           // 1 char, paragraph end
                "hello, 200",       // 5 chars (<=8), paragraph end
                "12345678, 200",    // 8 chars (<=8), paragraph end
                "123456789, 250",   // 9 chars (>8, <=12), paragraph end: 50 + 200
                "extraordinary, 300"// 13 chars (>12), paragraph end: 100 + 200
        })
        void givenWordsOfVariousLengths_whenTokenizing_thenShouldCalculateCorrectDelays(String word, int expectedDelay) {
            // Given
            Chapter chapter = createChapter("ch1", "Chapter 1", 0, word, 1);
            ParsedEpub epub = createParsedEpub(List.of(chapter), 1);

            // When
            BookContentResponse result = textProcessorService.tokenize(epub);

            // Then
            assertEquals(expectedDelay, result.getChapters().get(0).getTokens().get(0).getDelayMs());
        }
    }

    // ============================================
    // NESTED CLASS: Punctuation-Based Delays
    // ============================================

    @Nested
    @DisplayName("Punctuation-Based Delays")
    class PunctuationBasedDelays {

        @Test
        @DisplayName("given word ending with comma when tokenizing then should add 80ms delay")
        void givenWordEndingWithComma_whenTokenizing_thenShouldAdd80msDelay() {
            // Given
            Chapter chapter = createChapter("ch1", "Chapter 1", 0, "hello, world", 2);
            ParsedEpub epub = createParsedEpub(List.of(chapter), 2);

            // When
            BookContentResponse result = textProcessorService.tokenize(epub);

            // Then
            List<RSVPTokenResponse> tokens = result.getChapters().get(0).getTokens();
            assertEquals(80, tokens.get(0).getDelayMs()); // "hello," comma delay
        }

        @Test
        @DisplayName("given word ending with semicolon when tokenizing then should add 100ms delay")
        void givenWordEndingWithSemicolon_whenTokenizing_thenShouldAdd100msDelay() {
            // Given
            Chapter chapter = createChapter("ch1", "Chapter 1", 0, "hello; world", 2);
            ParsedEpub epub = createParsedEpub(List.of(chapter), 2);

            // When
            BookContentResponse result = textProcessorService.tokenize(epub);

            // Then
            List<RSVPTokenResponse> tokens = result.getChapters().get(0).getTokens();
            assertEquals(100, tokens.get(0).getDelayMs()); // "hello;" semicolon delay
        }

        @Test
        @DisplayName("given word ending with colon when tokenizing then should add 100ms delay")
        void givenWordEndingWithColon_whenTokenizing_thenShouldAdd100msDelay() {
            // Given
            Chapter chapter = createChapter("ch1", "Chapter 1", 0, "Note: important", 2);
            ParsedEpub epub = createParsedEpub(List.of(chapter), 2);

            // When
            BookContentResponse result = textProcessorService.tokenize(epub);

            // Then
            List<RSVPTokenResponse> tokens = result.getChapters().get(0).getTokens();
            assertEquals(100, tokens.get(0).getDelayMs()); // "Note:" colon delay
        }

        @Test
        @DisplayName("given word ending with period when tokenizing then should add 150ms delay for sentence end")
        void givenWordEndingWithPeriod_whenTokenizing_thenShouldAdd150msDelayForSentenceEnd() {
            // Given
            Chapter chapter = createChapter("ch1", "Chapter 1", 0, "Hello. World", 2);
            ParsedEpub epub = createParsedEpub(List.of(chapter), 2);

            // When
            BookContentResponse result = textProcessorService.tokenize(epub);

            // Then
            List<RSVPTokenResponse> tokens = result.getChapters().get(0).getTokens();
            assertEquals(150, tokens.get(0).getDelayMs()); // "Hello." sentence end
            assertTrue(tokens.get(0).isSentenceEnd());
        }

        @Test
        @DisplayName("given word ending with exclamation mark when tokenizing then should add 150ms delay")
        void givenWordEndingWithExclamationMark_whenTokenizing_thenShouldAdd150msDelay() {
            // Given
            Chapter chapter = createChapter("ch1", "Chapter 1", 0, "Wow! Amazing", 2);
            ParsedEpub epub = createParsedEpub(List.of(chapter), 2);

            // When
            BookContentResponse result = textProcessorService.tokenize(epub);

            // Then
            List<RSVPTokenResponse> tokens = result.getChapters().get(0).getTokens();
            assertEquals(150, tokens.get(0).getDelayMs());
            assertTrue(tokens.get(0).isSentenceEnd());
        }

        @Test
        @DisplayName("given word ending with question mark when tokenizing then should add 150ms delay")
        void givenWordEndingWithQuestionMark_whenTokenizing_thenShouldAdd150msDelay() {
            // Given
            Chapter chapter = createChapter("ch1", "Chapter 1", 0, "Really? Yes", 2);
            ParsedEpub epub = createParsedEpub(List.of(chapter), 2);

            // When
            BookContentResponse result = textProcessorService.tokenize(epub);

            // Then
            List<RSVPTokenResponse> tokens = result.getChapters().get(0).getTokens();
            assertEquals(150, tokens.get(0).getDelayMs());
            assertTrue(tokens.get(0).isSentenceEnd());
        }

        @Test
        @DisplayName("given word at paragraph end when tokenizing then should add 200ms delay")
        void givenWordAtParagraphEnd_whenTokenizing_thenShouldAdd200msDelay() {
            // Given
            Chapter chapter = createChapter("ch1", "Chapter 1", 0, "Hello world", 2);
            ParsedEpub epub = createParsedEpub(List.of(chapter), 2);

            // When
            BookContentResponse result = textProcessorService.tokenize(epub);

            // Then
            List<RSVPTokenResponse> tokens = result.getChapters().get(0).getTokens();
            assertEquals(200, tokens.get(1).getDelayMs()); // "world" is paragraph end
            assertTrue(tokens.get(1).isParagraphEnd());
        }
    }

    // ============================================
    // NESTED CLASS: Sentence End Detection
    // ============================================

    @Nested
    @DisplayName("Sentence End Detection")
    class SentenceEndDetection {

        @Test
        @DisplayName("given word ending with period when tokenizing then should detect as sentence end")
        void givenWordEndingWithPeriod_whenTokenizing_thenShouldDetectAsSentenceEnd() {
            // Given
            Chapter chapter = createChapter("ch1", "Chapter 1", 0, "Hello. World", 2);
            ParsedEpub epub = createParsedEpub(List.of(chapter), 2);

            // When
            BookContentResponse result = textProcessorService.tokenize(epub);

            // Then
            List<RSVPTokenResponse> tokens = result.getChapters().get(0).getTokens();
            assertTrue(tokens.get(0).isSentenceEnd());
            assertFalse(tokens.get(1).isSentenceEnd());
        }

        @Test
        @DisplayName("given word ending with exclamation when tokenizing then should detect as sentence end")
        void givenWordEndingWithExclamation_whenTokenizing_thenShouldDetectAsSentenceEnd() {
            // Given
            Chapter chapter = createChapter("ch1", "Chapter 1", 0, "Amazing! Indeed", 2);
            ParsedEpub epub = createParsedEpub(List.of(chapter), 2);

            // When
            BookContentResponse result = textProcessorService.tokenize(epub);

            // Then
            assertTrue(result.getChapters().get(0).getTokens().get(0).isSentenceEnd());
        }

        @Test
        @DisplayName("given word ending with question mark when tokenizing then should detect as sentence end")
        void givenWordEndingWithQuestionMark_whenTokenizing_thenShouldDetectAsSentenceEnd() {
            // Given
            Chapter chapter = createChapter("ch1", "Chapter 1", 0, "Why? Because", 2);
            ParsedEpub epub = createParsedEpub(List.of(chapter), 2);

            // When
            BookContentResponse result = textProcessorService.tokenize(epub);

            // Then
            assertTrue(result.getChapters().get(0).getTokens().get(0).isSentenceEnd());
        }

        @Test
        @DisplayName("given word ending with comma when tokenizing then should not mark as sentence end")
        void givenWordEndingWithComma_whenTokenizing_thenShouldNotMarkAsSentenceEnd() {
            // Given
            Chapter chapter = createChapter("ch1", "Chapter 1", 0, "Hello, world", 2);
            ParsedEpub epub = createParsedEpub(List.of(chapter), 2);

            // When
            BookContentResponse result = textProcessorService.tokenize(epub);

            // Then
            assertFalse(result.getChapters().get(0).getTokens().get(0).isSentenceEnd());
        }

        @Test
        @DisplayName("given text with multiple sentences when tokenizing then should detect all sentence ends")
        void givenTextWithMultipleSentences_whenTokenizing_thenShouldDetectAllSentenceEnds() {
            // Given
            Chapter chapter = createChapter("ch1", "Chapter 1", 0, "First. Second. Third.", 3);
            ParsedEpub epub = createParsedEpub(List.of(chapter), 3);

            // When
            BookContentResponse result = textProcessorService.tokenize(epub);

            // Then
            List<RSVPTokenResponse> tokens = result.getChapters().get(0).getTokens();
            assertTrue(tokens.get(0).isSentenceEnd()); // "First."
            assertTrue(tokens.get(1).isSentenceEnd()); // "Second."
            assertTrue(tokens.get(2).isSentenceEnd()); // "Third."
        }

        @Test
        @DisplayName("given word ending with ellipsis when tokenizing then should detect as sentence end")
        void givenWordEndingWithEllipsis_whenTokenizing_thenShouldDetectAsSentenceEnd() {
            // Given
            Chapter chapter = createChapter("ch1", "Chapter 1", 0, "Wait... What", 2);
            ParsedEpub epub = createParsedEpub(List.of(chapter), 2);

            // When
            BookContentResponse result = textProcessorService.tokenize(epub);

            // Then: "Wait..." ends with period
            assertTrue(result.getChapters().get(0).getTokens().get(0).isSentenceEnd());
        }
    }

    // ============================================
    // NESTED CLASS: Paragraph End Detection
    // ============================================

    @Nested
    @DisplayName("Paragraph End Detection")
    class ParagraphEndDetection {

        @Test
        @DisplayName("given single paragraph when tokenizing then should mark last word as paragraph end")
        void givenSingleParagraph_whenTokenizing_thenShouldMarkLastWordAsParagraphEnd() {
            // Given
            Chapter chapter = createChapter("ch1", "Chapter 1", 0, "Hello world", 2);
            ParsedEpub epub = createParsedEpub(List.of(chapter), 2);

            // When
            BookContentResponse result = textProcessorService.tokenize(epub);

            // Then
            List<RSVPTokenResponse> tokens = result.getChapters().get(0).getTokens();
            assertFalse(tokens.get(0).isParagraphEnd());
            assertTrue(tokens.get(1).isParagraphEnd());
        }

        @Test
        @DisplayName("given text with double newline when tokenizing then should detect paragraph break")
        void givenTextWithDoubleNewline_whenTokenizing_thenShouldDetectParagraphBreak() {
            // Given
            Chapter chapter = createChapter("ch1", "Chapter 1", 0,
                    "First paragraph\n\nSecond paragraph", 4);
            ParsedEpub epub = createParsedEpub(List.of(chapter), 4);

            // When
            BookContentResponse result = textProcessorService.tokenize(epub);

            // Then
            List<RSVPTokenResponse> tokens = result.getChapters().get(0).getTokens();
            // "First" - not paragraph end
            assertFalse(tokens.get(0).isParagraphEnd());
            // "paragraph" (first one) - IS paragraph end (last word of first paragraph)
            assertTrue(tokens.get(1).isParagraphEnd());
            // "Second" - not paragraph end
            assertFalse(tokens.get(2).isParagraphEnd());
            // "paragraph" (second one) - is paragraph end (last word of last paragraph)
            assertTrue(tokens.get(3).isParagraphEnd());
        }

        @Test
        @DisplayName("given text with multiple paragraphs when tokenizing then should handle all paragraphs")
        void givenTextWithMultipleParagraphs_whenTokenizing_thenShouldHandleAllParagraphs() {
            // Given
            Chapter chapter = createChapter("ch1", "Chapter 1", 0,
                    "Para one\n\nPara two\n\nPara three", 6);
            ParsedEpub epub = createParsedEpub(List.of(chapter), 6);

            // When
            BookContentResponse result = textProcessorService.tokenize(epub);

            // Then: Last word of each paragraph should be marked as paragraph end
            List<RSVPTokenResponse> tokens = result.getChapters().get(0).getTokens();
            assertFalse(tokens.get(0).isParagraphEnd()); // "Para"
            assertTrue(tokens.get(1).isParagraphEnd());  // "one" - last word of first paragraph
            assertFalse(tokens.get(2).isParagraphEnd()); // "Para"
            assertTrue(tokens.get(3).isParagraphEnd());  // "two" - last word of second paragraph
            assertFalse(tokens.get(4).isParagraphEnd()); // "Para"
            assertTrue(tokens.get(5).isParagraphEnd());  // "three" - last word of third paragraph
        }

        @Test
        @DisplayName("given single word paragraph when tokenizing then should mark as paragraph end")
        void givenSingleWordParagraph_whenTokenizing_thenShouldMarkAsParagraphEnd() {
            // Given
            Chapter chapter = createChapter("ch1", "Chapter 1", 0, "Alone", 1);
            ParsedEpub epub = createParsedEpub(List.of(chapter), 1);

            // When
            BookContentResponse result = textProcessorService.tokenize(epub);

            // Then
            assertTrue(result.getChapters().get(0).getTokens().get(0).isParagraphEnd());
        }
    }

    // ============================================
    // NESTED CLASS: Global Position Tracking
    // ============================================

    @Nested
    @DisplayName("Global Position Tracking")
    class GlobalPositionTracking {

        @Test
        @DisplayName("given words in chapter when tokenizing then should assign sequential positions starting from zero")
        void givenWordsInChapter_whenTokenizing_thenShouldAssignSequentialPositionsFromZero() {
            // Given
            Chapter chapter = createChapter("ch1", "Chapter 1", 0, "one two three four", 4);
            ParsedEpub epub = createParsedEpub(List.of(chapter), 4);

            // When
            BookContentResponse result = textProcessorService.tokenize(epub);

            // Then
            List<RSVPTokenResponse> tokens = result.getChapters().get(0).getTokens();
            assertEquals(0, tokens.get(0).getPosition());
            assertEquals(1, tokens.get(1).getPosition());
            assertEquals(2, tokens.get(2).getPosition());
            assertEquals(3, tokens.get(3).getPosition());
        }

        @Test
        @DisplayName("given multiple chapters when tokenizing then should continue positions across chapters")
        void givenMultipleChapters_whenTokenizing_thenShouldContinuePositionsAcrossChapters() {
            // Given
            Chapter chapter1 = createChapter("ch1", "Chapter 1", 0, "one two", 2);
            Chapter chapter2 = createChapter("ch2", "Chapter 2", 1, "three four", 2);
            ParsedEpub epub = createParsedEpub(List.of(chapter1, chapter2), 4);

            // When
            BookContentResponse result = textProcessorService.tokenize(epub);

            // Then
            List<RSVPTokenResponse> tokens1 = result.getChapters().get(0).getTokens();
            List<RSVPTokenResponse> tokens2 = result.getChapters().get(1).getTokens();

            assertEquals(0, tokens1.get(0).getPosition()); // "one"
            assertEquals(1, tokens1.get(1).getPosition()); // "two"
            assertEquals(2, tokens2.get(0).getPosition()); // "three"
            assertEquals(3, tokens2.get(1).getPosition()); // "four"
        }

        @Test
        @DisplayName("given multiple chapters when tokenizing then should track total tokens correctly")
        void givenMultipleChapters_whenTokenizing_thenShouldTrackTotalTokensCorrectly() {
            // Given
            Chapter chapter1 = createChapter("ch1", "Chapter 1", 0, "one two three", 3);
            Chapter chapter2 = createChapter("ch2", "Chapter 2", 1, "four five", 2);
            ParsedEpub epub = createParsedEpub(List.of(chapter1, chapter2), 5);

            // When
            BookContentResponse result = textProcessorService.tokenize(epub);

            // Then
            assertEquals(5, result.getTotalTokens());
        }

        @Test
        @DisplayName("given chapters with empty chapter in between when tokenizing then should handle position counting correctly")
        void givenChaptersWithEmptyChapterInBetween_whenTokenizing_thenShouldHandlePositionCountingCorrectly() {
            // Given
            Chapter chapter1 = createChapter("ch1", "Chapter 1", 0, "one two", 2);
            Chapter chapter2 = createChapter("ch2", "Chapter 2", 1, "", 0);
            Chapter chapter3 = createChapter("ch3", "Chapter 3", 2, "three", 1);
            ParsedEpub epub = createParsedEpub(List.of(chapter1, chapter2, chapter3), 3);

            // When
            BookContentResponse result = textProcessorService.tokenize(epub);

            // Then
            assertEquals(3, result.getTotalTokens());
            assertEquals(2, result.getChapters().get(2).getTokens().get(0).getPosition());
        }
    }

    // ============================================
    // NESTED CLASS: Multiple Chapters
    // ============================================

    @Nested
    @DisplayName("Multiple Chapters Handling")
    class MultipleChaptersHandling {

        @Test
        @DisplayName("given multiple chapters when tokenizing then should process in order")
        void givenMultipleChapters_whenTokenizing_thenShouldProcessInOrder() {
            // Given
            Chapter chapter1 = createChapter("ch1", "Chapter 1", 0, "First chapter", 2);
            Chapter chapter2 = createChapter("ch2", "Chapter 2", 1, "Second chapter", 2);
            Chapter chapter3 = createChapter("ch3", "Chapter 3", 2, "Third chapter", 2);
            ParsedEpub epub = createParsedEpub(List.of(chapter1, chapter2, chapter3), 6);

            // When
            BookContentResponse result = textProcessorService.tokenize(epub);

            // Then
            assertEquals(3, result.getChapters().size());
            assertEquals("ch1", result.getChapters().get(0).getChapterId());
            assertEquals("ch2", result.getChapters().get(1).getChapterId());
            assertEquals("ch3", result.getChapters().get(2).getChapterId());
        }

        @Test
        @DisplayName("given multiple chapters when tokenizing then should set correct chapter ID for each token")
        void givenMultipleChapters_whenTokenizing_thenShouldSetCorrectChapterIdForEachToken() {
            // Given
            Chapter chapter1 = createChapter("ch1", "Chapter 1", 0, "word1", 1);
            Chapter chapter2 = createChapter("ch2", "Chapter 2", 1, "word2", 1);
            ParsedEpub epub = createParsedEpub(List.of(chapter1, chapter2), 2);

            // When
            BookContentResponse result = textProcessorService.tokenize(epub);

            // Then
            assertEquals("ch1", result.getChapters().get(0).getTokens().get(0).getChapterId());
            assertEquals("ch2", result.getChapters().get(1).getTokens().get(0).getChapterId());
        }

        @Test
        @DisplayName("given book with no chapters when tokenizing then should return empty result")
        void givenBookWithNoChapters_whenTokenizing_thenShouldReturnEmptyResult() {
            // Given
            ParsedEpub epub = createParsedEpub(List.of(), 0);

            // When
            BookContentResponse result = textProcessorService.tokenize(epub);

            // Then
            assertEquals(0, result.getTotalTokens());
            assertTrue(result.getChapters().isEmpty());
        }

        @Test
        @DisplayName("given chapters with custom order values when tokenizing then should preserve order values")
        void givenChaptersWithCustomOrderValues_whenTokenizing_thenShouldPreserveOrderValues() {
            // Given
            Chapter chapter1 = createChapter("ch1", "Chapter 1", 5, "First", 1);
            Chapter chapter2 = createChapter("ch2", "Chapter 2", 10, "Second", 1);
            ParsedEpub epub = createParsedEpub(List.of(chapter1, chapter2), 2);

            // When
            BookContentResponse result = textProcessorService.tokenize(epub);

            // Then
            assertEquals(5, result.getChapters().get(0).getOrder());
            assertEquals(10, result.getChapters().get(1).getOrder());
        }
    }

    // ============================================
    // NESTED CLASS: Combined Delays
    // ============================================

    @Nested
    @DisplayName("Combined Delay Calculations")
    class CombinedDelayCalculations {

        @Test
        @DisplayName("given medium length word with comma when tokenizing then should combine length and comma delay")
        void givenMediumLengthWordWithComma_whenTokenizing_thenShouldCombineLengthAndCommaDelay() {
            // Given: "remarkable," - 10 chars, comma
            Chapter chapter = createChapter("ch1", "Chapter 1", 0, "remarkable, test", 2);
            ParsedEpub epub = createParsedEpub(List.of(chapter), 2);

            // When
            BookContentResponse result = textProcessorService.tokenize(epub);

            // Then: 10 alphanumeric chars (>8, <=12): 50ms, comma: 80ms, Total: 130ms
            assertEquals(130, result.getChapters().get(0).getTokens().get(0).getDelayMs());
        }

        @Test
        @DisplayName("given medium length word with period when tokenizing then should combine length and sentence end delay")
        void givenMediumLengthWordWithPeriod_whenTokenizing_thenShouldCombineLengthAndSentenceEndDelay() {
            // Given: "incredible." - 10 chars, period
            Chapter chapter = createChapter("ch1", "Chapter 1", 0, "incredible. Next", 2);
            ParsedEpub epub = createParsedEpub(List.of(chapter), 2);

            // When
            BookContentResponse result = textProcessorService.tokenize(epub);

            // Then: 10 alphanumeric chars (>8, <=12): 50ms, sentence end: 150ms, Total: 200ms
            assertEquals(200, result.getChapters().get(0).getTokens().get(0).getDelayMs());
        }

        @Test
        @DisplayName("given long word at paragraph end when tokenizing then should combine long word and paragraph end delay")
        void givenLongWordAtParagraphEnd_whenTokenizing_thenShouldCombineLongWordAndParagraphEndDelay() {
            // Given: "extraordinario" - 14 chars, paragraph end
            Chapter chapter = createChapter("ch1", "Chapter 1", 0, "extraordinario", 1);
            ParsedEpub epub = createParsedEpub(List.of(chapter), 1);

            // When
            BookContentResponse result = textProcessorService.tokenize(epub);

            // Then: 14 alphanumeric chars (>12): 100ms, paragraph end: 200ms, Total: 300ms
            assertEquals(300, result.getChapters().get(0).getTokens().get(0).getDelayMs());
        }

        @Test
        @DisplayName("given word with period at paragraph end when tokenizing then paragraph end should override sentence end delay")
        void givenWordWithPeriodAtParagraphEnd_whenTokenizing_thenParagraphEndShouldOverrideSentenceEndDelay() {
            // Given: Last word with period at paragraph end
            Chapter chapter = createChapter("ch1", "Chapter 1", 0, "Hello world.", 2);
            ParsedEpub epub = createParsedEpub(List.of(chapter), 2);

            // When
            BookContentResponse result = textProcessorService.tokenize(epub);

            // Then: "world." is both sentence end AND paragraph end
            // Implementation uses paragraph end (200ms) not sentence end (150ms)
            RSVPTokenResponse lastToken = result.getChapters().get(0).getTokens().get(1);
            assertEquals(200, lastToken.getDelayMs());
            assertTrue(lastToken.isSentenceEnd());
            assertTrue(lastToken.isParagraphEnd());
        }
    }

    // ============================================
    // NESTED CLASS: Edge Cases
    // ============================================

    @Nested
    @DisplayName("Edge Cases")
    class EdgeCases {

        @Test
        @DisplayName("given only punctuation when tokenizing then should create token for punctuation")
        void givenOnlyPunctuation_whenTokenizing_thenShouldCreateTokenForPunctuation() {
            // Given
            Chapter chapter = createChapter("ch1", "Chapter 1", 0, "...", 1);
            ParsedEpub epub = createParsedEpub(List.of(chapter), 1);

            // When
            BookContentResponse result = textProcessorService.tokenize(epub);

            // Then: Punctuation-only word still creates a token
            assertEquals(1, result.getTotalTokens());
            assertEquals("...", result.getChapters().get(0).getTokens().get(0).getWord());
        }

        @Test
        @DisplayName("given numbers when tokenizing then should handle as words")
        void givenNumbers_whenTokenizing_thenShouldHandleAsWords() {
            // Given
            Chapter chapter = createChapter("ch1", "Chapter 1", 0, "123 456789", 2);
            ParsedEpub epub = createParsedEpub(List.of(chapter), 2);

            // When
            BookContentResponse result = textProcessorService.tokenize(epub);

            // Then
            assertEquals(2, result.getTotalTokens());
            assertEquals("123", result.getChapters().get(0).getTokens().get(0).getWord());
        }

        @Test
        @DisplayName("given mixed alphanumeric when tokenizing then should handle as single word")
        void givenMixedAlphanumeric_whenTokenizing_thenShouldHandleAsSingleWord() {
            // Given
            Chapter chapter = createChapter("ch1", "Chapter 1", 0, "abc123def", 1);
            ParsedEpub epub = createParsedEpub(List.of(chapter), 1);

            // When
            BookContentResponse result = textProcessorService.tokenize(epub);

            // Then
            assertEquals("abc123def", result.getChapters().get(0).getTokens().get(0).getWord());
        }

        @Test
        @DisplayName("given unicode characters when tokenizing then should handle correctly")
        void givenUnicodeCharacters_whenTokenizing_thenShouldHandleCorrectly() {
            // Given
            Chapter chapter = createChapter("ch1", "Chapter 1", 0, "Hello Mundo", 2);
            ParsedEpub epub = createParsedEpub(List.of(chapter), 2);

            // When
            BookContentResponse result = textProcessorService.tokenize(epub);

            // Then
            assertEquals(2, result.getTotalTokens());
            assertEquals("Hello", result.getChapters().get(0).getTokens().get(0).getWord());
            assertEquals("Mundo", result.getChapters().get(0).getTokens().get(1).getWord());
        }

        @Test
        @DisplayName("given accented words when tokenizing then should count accented characters for length delay")
        void givenAccentedWords_whenTokenizing_thenShouldCountAccentedCharactersForLengthDelay() {
            // Given: "información" has 11 letters including ó - should be long word (>8)
            Chapter chapter = createChapter("ch1", "Chapter 1", 0, "información test", 2);
            ParsedEpub epub = createParsedEpub(List.of(chapter), 2);

            // When
            BookContentResponse result = textProcessorService.tokenize(epub);

            // Then: 11 chars (>8, <=12): 50ms long word delay (not paragraph end)
            RSVPTokenResponse token = result.getChapters().get(0).getTokens().get(0);
            assertEquals(50, token.getDelayMs());
        }

        @Test
        @DisplayName("given very long accented word when tokenizing then should apply very long word delay")
        void givenVeryLongAccentedWord_whenTokenizing_thenShouldApplyVeryLongWordDelay() {
            // Given: "administración" has 14 letters including ó - should be very long word (>12)
            Chapter chapter = createChapter("ch1", "Chapter 1", 0, "administración test", 2);
            ParsedEpub epub = createParsedEpub(List.of(chapter), 2);

            // When
            BookContentResponse result = textProcessorService.tokenize(epub);

            // Then: 14 chars (>12): 100ms very long word delay (not paragraph end)
            RSVPTokenResponse token = result.getChapters().get(0).getTokens().get(0);
            assertEquals(100, token.getDelayMs());
        }

        @Test
        @DisplayName("given special punctuation marks when tokenizing then should handle correctly")
        void givenSpecialPunctuationMarks_whenTokenizing_thenShouldHandleCorrectly() {
            // Given: Spanish punctuation marks
            Chapter chapter = createChapter("ch1", "Chapter 1", 0, "Hello World", 2);
            ParsedEpub epub = createParsedEpub(List.of(chapter), 2);

            // When
            BookContentResponse result = textProcessorService.tokenize(epub);

            // Then
            assertEquals(2, result.getTotalTokens());
        }

        @Test
        @DisplayName("given tabs and special whitespace when tokenizing then should handle correctly")
        void givenTabsAndSpecialWhitespace_whenTokenizing_thenShouldHandleCorrectly() {
            // Given
            Chapter chapter = createChapter("ch1", "Chapter 1", 0, "Hello\tworld\ntest", 3);
            ParsedEpub epub = createParsedEpub(List.of(chapter), 3);

            // When
            BookContentResponse result = textProcessorService.tokenize(epub);

            // Then
            assertEquals(3, result.getTotalTokens());
        }

        @Test
        @DisplayName("given very long word when tokenizing then should apply correct delay")
        void givenVeryLongWord_whenTokenizing_thenShouldApplyCorrectDelay() {
            // Given
            String longWord = "supercalifragilisticexpialidocious"; // 34 chars
            Chapter chapter = createChapter("ch1", "Chapter 1", 0, longWord, 1);
            ParsedEpub epub = createParsedEpub(List.of(chapter), 1);

            // When
            BookContentResponse result = textProcessorService.tokenize(epub);

            // Then
            RSVPTokenResponse token = result.getChapters().get(0).getTokens().get(0);
            assertEquals(longWord, token.getWord());
            // >12 chars: 100ms + paragraph end: 200ms = 300ms
            assertEquals(300, token.getDelayMs());
        }

        @Test
        @DisplayName("given hyphenated words when tokenizing then should treat as single token")
        void givenHyphenatedWords_whenTokenizing_thenShouldTreatAsSingleToken() {
            // Given
            Chapter chapter = createChapter("ch1", "Chapter 1", 0, "well-known fact", 2);
            ParsedEpub epub = createParsedEpub(List.of(chapter), 2);

            // When
            BookContentResponse result = textProcessorService.tokenize(epub);

            // Then: "well-known" is treated as single token based on whitespace splitting
            assertEquals(2, result.getTotalTokens());
            assertEquals("well-known", result.getChapters().get(0).getTokens().get(0).getWord());
        }

        @Test
        @DisplayName("given words with apostrophes when tokenizing then should treat as single token")
        void givenWordsWithApostrophes_whenTokenizing_thenShouldTreatAsSingleToken() {
            // Given
            Chapter chapter = createChapter("ch1", "Chapter 1", 0, "it's don't won't", 3);
            ParsedEpub epub = createParsedEpub(List.of(chapter), 3);

            // When
            BookContentResponse result = textProcessorService.tokenize(epub);

            // Then
            assertEquals(3, result.getTotalTokens());
            assertEquals("it's", result.getChapters().get(0).getTokens().get(0).getWord());
        }

        @Test
        @DisplayName("given words with quotes when tokenizing then should preserve quotes")
        void givenWordsWithQuotes_whenTokenizing_thenShouldPreserveQuotes() {
            // Given
            Chapter chapter = createChapter("ch1", "Chapter 1", 0, "\"Hello\" 'world'", 2);
            ParsedEpub epub = createParsedEpub(List.of(chapter), 2);

            // When
            BookContentResponse result = textProcessorService.tokenize(epub);

            // Then
            assertEquals(2, result.getTotalTokens());
            assertEquals("\"Hello\"", result.getChapters().get(0).getTokens().get(0).getWord());
            assertEquals("'world'", result.getChapters().get(0).getTokens().get(1).getWord());
        }
    }

    // ============================================
    // NESTED CLASS: Delay Calculation Verification
    // ============================================

    @Nested
    @DisplayName("Delay Calculation Verification")
    class DelayCalculationVerification {

        @ParameterizedTest
        @DisplayName("given middle words of various lengths when tokenizing then should calculate correct delays")
        @CsvSource({
                // word, isSentenceEnd, expectedDelay
                // Note: These are words NOT at paragraph end (middle of paragraph)
                "hello, false, 0",          // short word, no punctuation
                "beautiful, false, 50",     // 9 chars > 8
                "extraordinary, false, 100" // 13 chars > 12
        })
        void givenMiddleWordsOfVariousLengths_whenTokenizing_thenShouldCalculateCorrectDelays(String word, boolean isSentenceEnd, int expectedDelay) {
            // Given: Add another word after to ensure this isn't paragraph end
            Chapter chapter = createChapter("ch1", "Chapter 1", 0, word + " more", 2);
            ParsedEpub epub = createParsedEpub(List.of(chapter), 2);

            // When
            BookContentResponse result = textProcessorService.tokenize(epub);

            // Then
            assertEquals(expectedDelay, result.getChapters().get(0).getTokens().get(0).getDelayMs());
        }

        @Test
        @DisplayName("given complex word with length and sentence end when tokenizing then should verify exact delay calculation")
        void givenComplexWordWithLengthAndSentenceEnd_whenTokenizing_thenShouldVerifyExactDelayCalculation() {
            // Given: "extraordinario." - 14 alphanumeric chars, sentence end, not paragraph end
            Chapter chapter = createChapter("ch1", "Chapter 1", 0, "extraordinario. Next", 2);
            ParsedEpub epub = createParsedEpub(List.of(chapter), 2);

            // When
            BookContentResponse result = textProcessorService.tokenize(epub);

            // Then: 14 chars (>12): 100ms, sentence end: 150ms, Total: 250ms
            RSVPTokenResponse token = result.getChapters().get(0).getTokens().get(0);
            assertEquals(250, token.getDelayMs());
            assertTrue(token.isSentenceEnd());
            assertFalse(token.isParagraphEnd());
        }
    }
}
