package dev.azamir.anagrams;

import org.junit.jupiter.api.Test;

import java.io.StringReader;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AnagramIndexTest {
    @Test
    void findsExactAnagramsWithDeterministicOrdering() {
        AnagramIndex index = AnagramIndex.fromWords(List.of("stressed", "desserts", "rested"));

        assertEquals(List.of("desserts"), index.find("stressed"));
        assertEquals(List.of("desserts", "stressed"), index.findIncludingSelf("stressed"));
    }

    @Test
    void storesFullSignaturesInsteadOfHashCodes() {
        AnagramOptions options = new AnagramOptions(true, true, 32);
        AnagramIndex index = AnagramIndex.fromWords(List.of("Aa", "BB"), options);

        assertEquals("Aa".hashCode(), "BB".hashCode());
        assertEquals(List.of(), index.find("Aa"));
        assertEquals(List.of("Aa"), index.findIncludingSelf("Aa"));
    }

    @Test
    void normalizesUnicodeAndWhitespace() {
        AnagramIndex index = AnagramIndex.fromWords(List.of("résumé", "sérumé", "New York", "York New"));

        assertEquals(List.of("sérumé"), index.find("re\u0301sume\u0301"));
        assertEquals(List.of("York New"), index.find("New York"));
    }

    @Test
    void reportsBuildStatisticsAndIgnoresDuplicates() throws Exception {
        AnagramIndex index = AnagramIndex.load(
                new StringReader("listen\nsilent\nlisten\n\n"),
                AnagramOptions.defaults());

        assertEquals(2, index.statistics().dictionaryEntries());
        assertEquals(1, index.statistics().duplicateEntries());
        assertEquals(1, index.statistics().ignoredBlankLines());
        assertEquals(1, index.statistics().anagramGroups());
    }

    @Test
    void validatesWords() {
        AnagramIndex index = AnagramIndex.fromWords(List.of("abc"), new AnagramOptions(false, true, 3));

        assertThrows(IllegalArgumentException.class, () -> index.find("   "));
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> index.find("abcd"));
        assertTrue(exception.getMessage().contains("3"));
    }
}
