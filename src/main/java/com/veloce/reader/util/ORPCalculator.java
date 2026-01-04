package com.veloce.reader.util;

import org.springframework.stereotype.Component;

/**
 * Calculates the Optimal Recognition Point (ORP) for words in RSVP reading.
 *
 * <p>The ORP is the character position in a word where the eye should focus for
 * optimal reading speed. This is based on research showing that readers naturally
 * fixate on a specific position in words, typically slightly left of center.</p>
 *
 * <p>The algorithm:
 * <ul>
 *   <li>First, punctuation is stripped from the word</li>
 *   <li>Then, based on word length, an ORP index is calculated:
 *     <ul>
 *       <li>length = 0: ORP = 0</li>
 *       <li>length = 1: ORP = 0</li>
 *       <li>length 2-3: ORP = 0</li>
 *       <li>length 4-5: ORP = 1</li>
 *       <li>length 6-9: ORP = 2</li>
 *       <li>length 10-13: ORP = 3</li>
 *       <li>length > 13: ORP = 4</li>
 *     </ul>
 *   </li>
 * </ul>
 * </p>
 *
 * @author Veloce Reader Team
 */
@Component
public class ORPCalculator {

    /**
     * Calculates the Optimal Recognition Point (ORP) index for a given word.
     *
     * <p>The ORP index indicates which character in the word should be highlighted
     * as the focal point for RSVP reading.</p>
     *
     * @param word the word to calculate ORP for (may include punctuation)
     * @return the zero-based index of the ORP character in the cleaned word
     */
    public int calculateORP(String word) {
        if (word == null || word.isEmpty()) {
            return 0;
        }

        String cleanedWord = stripPunctuation(word);
        int length = cleanedWord.length();

        if (length == 0) {
            return 0;
        }
        if (length == 1) {
            return 0;
        }
        if (length <= 3) {
            return 0;
        }
        if (length <= 5) {
            return 1;
        }
        if (length <= 9) {
            return 2;
        }
        if (length <= 13) {
            return 3;
        }
        return 4;
    }

    /**
     * Strips punctuation from the beginning and end of a word.
     *
     * <p>This method removes any non-letter characters from the start and end
     * of the word, preserving only the core alphabetic content.</p>
     *
     * @param word the word to strip punctuation from
     * @return the word with leading and trailing punctuation removed
     */
    public String stripPunctuation(String word) {
        if (word == null || word.isEmpty()) {
            return "";
        }

        // Find the start index (first letter)
        int start = 0;
        while (start < word.length() && !Character.isLetter(word.charAt(start))) {
            start++;
        }

        // Find the end index (last letter)
        int end = word.length() - 1;
        while (end >= start && !Character.isLetter(word.charAt(end))) {
            end--;
        }

        if (start > end) {
            return "";
        }

        return word.substring(start, end + 1);
    }

    /**
     * Splits a word into three parts based on its ORP position.
     *
     * <p>Returns an array of three strings:
     * <ul>
     *   <li>Index 0: characters before the ORP</li>
     *   <li>Index 1: the ORP character itself</li>
     *   <li>Index 2: characters after the ORP</li>
     * </ul>
     * </p>
     *
     * @param word the word to split
     * @return a String array with [before, orp, after] parts
     */
    public String[] splitWordByORP(String word) {
        if (word == null || word.isEmpty()) {
            return new String[]{"", "", ""};
        }

        int orpIndex = calculateORPIndex(word);

        if (orpIndex >= word.length()) {
            return new String[]{word, "", ""};
        }

        String before = orpIndex > 0 ? word.substring(0, orpIndex) : "";
        String orp = String.valueOf(word.charAt(orpIndex));
        String after = orpIndex < word.length() - 1 ? word.substring(orpIndex + 1) : "";

        return new String[]{before, orp, after};
    }

    /**
     * Calculates the actual ORP index for the original word (including punctuation).
     *
     * <p>This method accounts for any leading punctuation when calculating the
     * display position of the ORP.</p>
     *
     * @param word the original word (may include punctuation)
     * @return the zero-based index of the ORP in the original word
     */
    public int calculateORPIndex(String word) {
        if (word == null || word.isEmpty()) {
            return 0;
        }

        // Count leading punctuation
        int leadingPunctuation = 0;
        while (leadingPunctuation < word.length() && !Character.isLetter(word.charAt(leadingPunctuation))) {
            leadingPunctuation++;
        }

        // Calculate ORP based on cleaned word
        int orpInCleanWord = calculateORP(word);

        // Return ORP index adjusted for leading punctuation
        return leadingPunctuation + orpInCleanWord;
    }
}
