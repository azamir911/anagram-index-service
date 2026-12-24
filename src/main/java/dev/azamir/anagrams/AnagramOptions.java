package dev.azamir.anagrams;

/**
 * Normalization and validation options used by an {@link AnagramIndex}.
 *
 * <p>All input is normalized with Unicode NFKC. By default lookups are
 * case-insensitive, Unicode whitespace is ignored, and words are limited to
 * 256 Unicode code points.</p>
 */
public record AnagramOptions(
        boolean caseSensitive,
        boolean ignoreWhitespace,
        int maxWordCodePoints) {

    public static final int DEFAULT_MAX_WORD_CODE_POINTS = 256;

    public AnagramOptions {
        if (maxWordCodePoints < 1) {
            throw new IllegalArgumentException("maxWordCodePoints must be positive");
        }
    }

    public static AnagramOptions defaults() {
        return new AnagramOptions(false, true, DEFAULT_MAX_WORD_CODE_POINTS);
    }
}
