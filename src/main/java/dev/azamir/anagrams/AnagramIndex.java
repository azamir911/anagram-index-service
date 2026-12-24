package dev.azamir.anagrams;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeSet;

/**
 * Immutable, thread-safe in-memory index for exact anagram lookups.
 *
 * <p>The index stores the full normalized signature rather than a hash code, so
 * different signatures cannot be merged by a hash collision. After construction,
 * all lookup state is immutable and concurrent reads require no locks.</p>
 */
public final class AnagramIndex {
    private final Map<String, List<String>> groups;
    private final AnagramNormalizer normalizer;
    private final AnagramOptions options;
    private final IndexStatistics statistics;

    private AnagramIndex(
            Map<String, List<String>> groups,
            AnagramOptions options,
            IndexStatistics statistics) {
        this.groups = groups;
        this.options = options;
        this.normalizer = new AnagramNormalizer(options);
        this.statistics = statistics;
    }

    public static AnagramIndex fromWords(Iterable<String> words) {
        return fromWords(words, AnagramOptions.defaults());
    }

    public static AnagramIndex fromWords(Iterable<String> words, AnagramOptions options) {
        Objects.requireNonNull(words, "words");
        IndexBuilder builder = new IndexBuilder(options);
        for (String word : words) {
            builder.add(word);
        }
        return builder.build();
    }

    public static AnagramIndex load(Path dictionary) throws IOException {
        return load(dictionary, StandardCharsets.UTF_8, AnagramOptions.defaults());
    }

    public static AnagramIndex load(Path dictionary, Charset charset, AnagramOptions options)
            throws IOException {
        Objects.requireNonNull(dictionary, "dictionary");
        Objects.requireNonNull(charset, "charset");
        try (BufferedReader reader = Files.newBufferedReader(dictionary, charset)) {
            return load(reader, options);
        }
    }

    /** Reads a dictionary without closing the caller-owned reader. */
    public static AnagramIndex load(Reader reader, AnagramOptions options) throws IOException {
        Objects.requireNonNull(reader, "reader");
        IndexBuilder builder = new IndexBuilder(options);
        BufferedReader buffered = reader instanceof BufferedReader br ? br : new BufferedReader(reader);
        String line;
        while ((line = buffered.readLine()) != null) {
            builder.add(line);
        }
        return builder.build();
    }

    /** Returns matching dictionary words, excluding normalized equivalents of the query. */
    public List<String> find(String word) {
        String normalized = normalizer.normalize(word);
        List<String> group = groups.get(normalizer.signature(normalized));
        if (group == null) {
            return List.of();
        }
        return group.stream()
                .filter(candidate -> !normalizer.normalize(candidate).equals(normalized))
                .toList();
    }

    /** Returns all words sharing the query signature, including the query when present. */
    public List<String> findIncludingSelf(String word) {
        String normalized = normalizer.normalize(word);
        return groups.getOrDefault(normalizer.signature(normalized), List.of());
    }

    public AnagramOptions options() {
        return options;
    }

    public IndexStatistics statistics() {
        return statistics;
    }

    private static final class IndexBuilder {
        private final AnagramOptions options;
        private final AnagramNormalizer normalizer;
        private final Map<String, TreeSet<String>> groups = new HashMap<>();
        private long entries;
        private long ignoredBlankLines;
        private long duplicateEntries;

        private IndexBuilder(AnagramOptions options) {
            this.options = Objects.requireNonNull(options, "options");
            this.normalizer = new AnagramNormalizer(options);
        }

        private void add(String rawWord) {
            Objects.requireNonNull(rawWord, "dictionary contains a null entry");
            String word = rawWord.strip();
            if (word.isEmpty()) {
                ignoredBlankLines++;
                return;
            }
            String normalized = normalizer.normalize(word);
            String signature = normalizer.signature(normalized);
            TreeSet<String> group = groups.computeIfAbsent(
                    signature,
                    ignored -> new TreeSet<>(Comparator.naturalOrder()));
            if (group.add(word)) {
                entries++;
            } else {
                duplicateEntries++;
            }
        }

        private AnagramIndex build() {
            Map<String, List<String>> immutable = new HashMap<>(groups.size());
            long anagramGroups = 0;
            int largestGroup = 0;
            for (Map.Entry<String, TreeSet<String>> entry : groups.entrySet()) {
                List<String> group = List.copyOf(entry.getValue());
                immutable.put(entry.getKey(), group);
                if (group.size() > 1) {
                    anagramGroups++;
                }
                largestGroup = Math.max(largestGroup, group.size());
            }
            IndexStatistics statistics = new IndexStatistics(
                    entries,
                    immutable.size(),
                    anagramGroups,
                    largestGroup,
                    ignoredBlankLines,
                    duplicateEntries);
            return new AnagramIndex(Map.copyOf(immutable), options, statistics);
        }
    }
}
