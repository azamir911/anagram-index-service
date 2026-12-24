package dev.azamir.anagrams.http;

/** Immutable HTTP request metrics snapshot. */
public record RequestStatistics(
        long totalRequests,
        long successfulRequests,
        long rejectedRequests,
        long failedRequests,
        long averageProcessingTimeNanos) {
}
