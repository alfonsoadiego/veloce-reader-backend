package com.veloce.reader.util;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for the ORPCalculator class.
 *
 * <p>Tests verify that the ORP calculation matches the expected values
 * from the specification table.</p>
 */
class ORPCalculatorTest {

    private ORPCalculator calculator;

    @BeforeEach
    void setUp() {
        calculator = new ORPCalculator();
    }

    @Nested
    @DisplayName("calculateORP tests")
    class CalculateORPTests {

        @ParameterizedTest(name = "given word \"{0}\" when calculateORP then returns {1}")
        @CsvSource({
            // Specified test cases from the requirements
            "a, 0",
            "de, 0",
            "the, 0",
            "casa, 1",
            "hello, 1",
            "ejemplo, 2",
            "beautiful, 2",
            "complicado, 3",
            "extraordinario, 4",
            // With punctuation
            "'hello,', 1",
            "'¡Hola!', 1"
        })
        @DisplayName("given valid word when calculateORP then returns correct ORP index")
        void givenValidWord_whenCalculateORP_thenReturnsCorrectORPIndex(String word, int expectedORP) {
            // Given
            // word is provided as parameter

            // When
            int result = calculator.calculateORP(word);

            // Then
            assertEquals(expectedORP, result,
                    "ORP for word '" + word + "' should be " + expectedORP);
        }

        @Test
        @DisplayName("given null word when calculateORP then returns zero")
        void givenNullWord_whenCalculateORP_thenReturnsZero() {
            // Given
            String word = null;

            // When
            int result = calculator.calculateORP(word);

            // Then
            assertEquals(0, result);
        }

        @Test
        @DisplayName("given empty word when calculateORP then returns zero")
        void givenEmptyWord_whenCalculateORP_thenReturnsZero() {
            // Given
            String word = "";

            // When
            int result = calculator.calculateORP(word);

            // Then
            assertEquals(0, result);
        }

        @Test
        @DisplayName("given word with only punctuation when calculateORP then returns zero")
        void givenWordWithOnlyPunctuation_whenCalculateORP_thenReturnsZero() {
            // Given
            String[] punctuationOnlyWords = {"...", "!!!", "¿?"};

            for (String word : punctuationOnlyWords) {
                // When
                int result = calculator.calculateORP(word);

                // Then
                assertEquals(0, result, "ORP for punctuation-only word '" + word + "' should be 0");
            }
        }
    }

    @Nested
    @DisplayName("stripPunctuation tests")
    class StripPunctuationTests {

        @Test
        @DisplayName("given word with leading punctuation when stripPunctuation then removes leading punctuation")
        void givenWordWithLeadingPunctuation_whenStripPunctuation_thenRemovesLeadingPunctuation() {
            // Given
            String word = "¡Hola";

            // When
            String result = calculator.stripPunctuation(word);

            // Then
            assertEquals("Hola", result);
        }

        @Test
        @DisplayName("given word with trailing punctuation when stripPunctuation then removes trailing punctuation")
        void givenWordWithTrailingPunctuation_whenStripPunctuation_thenRemovesTrailingPunctuation() {
            // Given
            String[] words = {"hello,", "hello!", "hello..."};
            String expectedResult = "hello";

            for (String word : words) {
                // When
                String result = calculator.stripPunctuation(word);

                // Then
                assertEquals(expectedResult, result, "Stripping punctuation from '" + word + "' should yield 'hello'");
            }
        }

        @Test
        @DisplayName("given word with both leading and trailing punctuation when stripPunctuation then removes both")
        void givenWordWithBothPunctuation_whenStripPunctuation_thenRemovesBoth() {
            // Given
            String word1 = "¡Hola!";
            String word2 = "\"word\"";

            // When
            String result1 = calculator.stripPunctuation(word1);
            String result2 = calculator.stripPunctuation(word2);

            // Then
            assertEquals("Hola", result1);
            assertEquals("word", result2);
        }

        @Test
        @DisplayName("given word without punctuation when stripPunctuation then preserves word")
        void givenWordWithoutPunctuation_whenStripPunctuation_thenPreservesWord() {
            // Given
            String word = "hello";

            // When
            String result = calculator.stripPunctuation(word);

            // Then
            assertEquals("hello", result);
        }

        @Test
        @DisplayName("given null when stripPunctuation then returns empty string")
        void givenNull_whenStripPunctuation_thenReturnsEmptyString() {
            // Given
            String word = null;

            // When
            String result = calculator.stripPunctuation(word);

            // Then
            assertEquals("", result);
        }

        @Test
        @DisplayName("given empty string when stripPunctuation then returns empty string")
        void givenEmptyString_whenStripPunctuation_thenReturnsEmptyString() {
            // Given
            String word = "";

            // When
            String result = calculator.stripPunctuation(word);

            // Then
            assertEquals("", result);
        }

        @Test
        @DisplayName("given punctuation only when stripPunctuation then returns empty string")
        void givenPunctuationOnly_whenStripPunctuation_thenReturnsEmptyString() {
            // Given
            String word = "...";

            // When
            String result = calculator.stripPunctuation(word);

            // Then
            assertEquals("", result);
        }
    }

    @Nested
    @DisplayName("splitWordByORP tests")
    class SplitWordByORPTests {

        @Test
        @DisplayName("given single character word when splitWordByORP then returns correct split")
        void givenSingleCharWord_whenSplitWordByORP_thenReturnsCorrectSplit() {
            // Given
            String word = "a";

            // When
            String[] result = calculator.splitWordByORP(word);

            // Then
            assertArrayEquals(new String[]{"", "a", ""}, result);
        }

        @Test
        @DisplayName("given short word when splitWordByORP then returns correct split")
        void givenShortWord_whenSplitWordByORP_thenReturnsCorrectSplit() {
            // Given
            String word = "the";

            // When
            String[] result = calculator.splitWordByORP(word);

            // Then
            assertArrayEquals(new String[]{"", "t", "he"}, result);
        }

        @Test
        @DisplayName("given medium word when splitWordByORP then returns correct split")
        void givenMediumWord_whenSplitWordByORP_thenReturnsCorrectSplit() {
            // Given
            // 'hello' has ORP at index 1 -> 'e'
            String word = "hello";

            // When
            String[] result = calculator.splitWordByORP(word);

            // Then
            assertArrayEquals(new String[]{"h", "e", "llo"}, result);
        }

        @Test
        @DisplayName("given long word when splitWordByORP then returns correct split")
        void givenLongWord_whenSplitWordByORP_thenReturnsCorrectSplit() {
            // Given
            // 'beautiful' has ORP at index 2 -> 'a'
            String word = "beautiful";

            // When
            String[] result = calculator.splitWordByORP(word);

            // Then
            assertArrayEquals(new String[]{"be", "a", "utiful"}, result);
        }

        @Test
        @DisplayName("given word with leading punctuation when splitWordByORP then handles correctly")
        void givenWordWithLeadingPunctuation_whenSplitWordByORP_thenHandlesCorrectly() {
            // Given
            // '¡Hola' - leading punctuation shifts the ORP index
            // Cleaned word is 'Hola' (4 chars, ORP=1)
            // In original word, ORP is at index 2 (after '¡')
            String word = "¡Hola";

            // When
            String[] result = calculator.splitWordByORP(word);

            // Then
            assertArrayEquals(new String[]{"¡H", "o", "la"}, result);
        }

        @Test
        @DisplayName("given word with trailing punctuation when splitWordByORP then handles correctly")
        void givenWordWithTrailingPunctuation_whenSplitWordByORP_thenHandlesCorrectly() {
            // Given
            // 'hello,' - ORP is at index 1 -> 'e'
            String word = "hello,";

            // When
            String[] result = calculator.splitWordByORP(word);

            // Then
            assertArrayEquals(new String[]{"h", "e", "llo,"}, result);
        }

        @Test
        @DisplayName("given word with both leading and trailing punctuation when splitWordByORP then handles correctly")
        void givenWordWithBothPunctuation_whenSplitWordByORP_thenHandlesCorrectly() {
            // Given
            // '¡Hola!' - Cleaned word is 'Hola' (4 chars, ORP=1)
            // In original word, ORP is at index 2 (after '¡')
            String word = "¡Hola!";

            // When
            String[] result = calculator.splitWordByORP(word);

            // Then
            assertArrayEquals(new String[]{"¡H", "o", "la!"}, result);
        }

        @Test
        @DisplayName("given null when splitWordByORP then returns empty strings")
        void givenNull_whenSplitWordByORP_thenReturnsEmptyStrings() {
            // Given
            String word = null;

            // When
            String[] result = calculator.splitWordByORP(word);

            // Then
            assertArrayEquals(new String[]{"", "", ""}, result);
        }

        @Test
        @DisplayName("given empty string when splitWordByORP then returns empty strings")
        void givenEmptyString_whenSplitWordByORP_thenReturnsEmptyStrings() {
            // Given
            String word = "";

            // When
            String[] result = calculator.splitWordByORP(word);

            // Then
            assertArrayEquals(new String[]{"", "", ""}, result);
        }
    }

    @Nested
    @DisplayName("calculateORPIndex tests")
    class CalculateORPIndexTests {

        @Test
        @DisplayName("given word without punctuation when calculateORPIndex then returns correct index")
        void givenWordWithoutPunctuation_whenCalculateORPIndex_thenReturnsCorrectIndex() {
            // Given
            String[] words = {"a", "the", "hello", "beautiful"};
            int[] expectedIndices = {0, 0, 1, 2};

            for (int i = 0; i < words.length; i++) {
                // When
                int result = calculator.calculateORPIndex(words[i]);

                // Then
                assertEquals(expectedIndices[i], result,
                    "ORP index for '" + words[i] + "' should be " + expectedIndices[i]);
            }
        }

        @Test
        @DisplayName("given word with leading punctuation when calculateORPIndex then accounts for offset")
        void givenWordWithLeadingPunctuation_whenCalculateORPIndex_thenAccountsForOffset() {
            // Given
            // '¡Hola' - '¡' is at index 0, 'H' is at index 1
            // ORP for 'Hola' is 1, so final index is 1 + 1 = 2
            String word = "¡Hola";

            // When
            int result = calculator.calculateORPIndex(word);

            // Then
            assertEquals(2, result);
        }

        @Test
        @DisplayName("given null when calculateORPIndex then returns zero")
        void givenNull_whenCalculateORPIndex_thenReturnsZero() {
            // Given
            String word = null;

            // When
            int result = calculator.calculateORPIndex(word);

            // Then
            assertEquals(0, result);
        }

        @Test
        @DisplayName("given empty string when calculateORPIndex then returns zero")
        void givenEmptyString_whenCalculateORPIndex_thenReturnsZero() {
            // Given
            String word = "";

            // When
            int result = calculator.calculateORPIndex(word);

            // Then
            assertEquals(0, result);
        }
    }

    @Nested
    @DisplayName("Edge cases and boundary tests")
    class EdgeCaseTests {

        @Test
        @DisplayName("given words at length boundaries when calculateORP then returns correct ORP")
        void givenWordsAtLengthBoundaries_whenCalculateORP_thenReturnsCorrectORP() {
            // Given - words at various length boundaries
            // Length 3 -> ORP 0
            // When & Then
            assertEquals(0, calculator.calculateORP("abc"));

            // Given - Length 4 -> ORP 1
            // When & Then
            assertEquals(1, calculator.calculateORP("abcd"));

            // Given - Length 5 -> ORP 1
            // When & Then
            assertEquals(1, calculator.calculateORP("abcde"));

            // Given - Length 6 -> ORP 2
            // When & Then
            assertEquals(2, calculator.calculateORP("abcdef"));

            // Given - Length 9 -> ORP 2
            // When & Then
            assertEquals(2, calculator.calculateORP("abcdefghi"));

            // Given - Length 10 -> ORP 3
            // When & Then
            assertEquals(3, calculator.calculateORP("abcdefghij"));

            // Given - Length 13 -> ORP 3
            // When & Then
            assertEquals(3, calculator.calculateORP("abcdefghijklm"));

            // Given - Length 14 -> ORP 4
            // When & Then
            assertEquals(4, calculator.calculateORP("abcdefghijklmn"));
        }

        @Test
        @DisplayName("given Unicode letters when calculateORP then handles correctly")
        void givenUnicodeLetters_whenCalculateORP_thenHandlesCorrectly() {
            // Given - Spanish: niño = 4 chars -> ORP=1
            // When & Then
            assertEquals(1, calculator.calculateORP("niño"));

            // Given - French: café = 4 chars -> ORP=1
            // When & Then
            assertEquals(1, calculator.calculateORP("café"));

            // Given - German: größe = 5 chars (g-r-ö-ß-e) -> ORP=1
            // When & Then
            assertEquals(1, calculator.calculateORP("größe"));

            // Given - German: größere = 7 chars -> ORP=2
            // When & Then
            assertEquals(2, calculator.calculateORP("größere"));
        }

        @Test
        @DisplayName("given numbers treated as punctuation when calculateORP then handles correctly")
        void givenNumbersAsPunctuation_whenCalculateORP_thenHandlesCorrectly() {
            // Given
            // Numbers are treated as non-letters (punctuation)
            String word = "3hello";

            // When
            int result = calculator.calculateORP(word);

            // Then
            assertEquals(1, result);
        }
    }
}
