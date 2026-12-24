package dev.azamir.anagrams;

/** Immutable statistics captured when an index is built. */
public record IndexStatistics(
        long dictionaryEntries,
        long signatureGroups,
        long anagramGroups,
        int largestGroupSize,
        long ignoredBlankLines,
        long duplicateEntries) {
}
