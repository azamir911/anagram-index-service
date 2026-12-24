package dev.azamir.anagrams;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

class AnagramIndexConcurrencyTest {
    @Test
    void supportsConcurrentLockFreeReads() {
        AnagramIndex index = AnagramIndex.fromWords(List.of(
                "listen", "silent", "enlist", "inlets", "stone", "tones"));

        assertTimeoutPreemptively(Duration.ofSeconds(5), () -> {
            try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
                List<Future<List<String>>> futures = java.util.stream.IntStream.range(0, 2_000)
                        .mapToObj(ignored -> executor.submit(() -> index.find("listen")))
                        .toList();
                for (var future : futures) {
                    assertEquals(List.of("enlist", "inlets", "silent"), future.get());
                }
            }
        });
    }
}
