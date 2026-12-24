package dev.azamir.anagrams;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Objects;

final class AnagramNormalizer {
    private final AnagramOptions options;

    AnagramNormalizer(AnagramOptions options) {
        this.options = Objects.requireNonNull(options, "options");
    }

    String normalize(String value) {
        Objects.requireNonNull(value, "value");
        String normalized = Normalizer.normalize(value, Normalizer.Form.NFKC);
        if (!options.caseSensitive()) {
            normalized = normalized.toLowerCase(Locale.ROOT);
        }
        if (options.ignoreWhitespace()) {
            StringBuilder compact = new StringBuilder(normalized.length());
            normalized.codePoints()
                    .filter(codePoint -> !Character.isWhitespace(codePoint))
                    .forEach(compact::appendCodePoint);
            normalized = compact.toString();
        }
        if (normalized.isBlank()) {
            throw new IllegalArgumentException("word must contain at least one non-whitespace character");
        }
        int codePoints = normalized.codePointCount(0, normalized.length());
        if (codePoints > options.maxWordCodePoints()) {
            throw new IllegalArgumentException(
                    "word exceeds the configured limit of " + options.maxWordCodePoints() + " code points");
        }
        return normalized;
    }

    String signature(String normalized) {
        int[] codePoints = normalized.codePoints().sorted().toArray();
        StringBuilder signature = new StringBuilder(normalized.length());
        for (int codePoint : codePoints) {
            signature.appendCodePoint(codePoint);
        }
        return signature.toString();
    }
}
