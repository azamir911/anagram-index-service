package dev.azamir.anagrams.http;

import java.util.concurrent.atomic.LongAdder;

final class RequestMetrics {
    private final LongAdder total = new LongAdder();
    private final LongAdder successful = new LongAdder();
    private final LongAdder rejected = new LongAdder();
    private final LongAdder failed = new LongAdder();
    private final LongAdder totalNanos = new LongAdder();

    void record(int status, long elapsedNanos) {
        total.increment();
        totalNanos.add(Math.max(0, elapsedNanos));
        if (status >= 500) {
            failed.increment();
        } else if (status >= 400) {
            rejected.increment();
        } else {
            successful.increment();
        }
    }

    RequestStatistics snapshot() {
        long count = total.sum();
        return new RequestStatistics(
                count,
                successful.sum(),
                rejected.sum(),
                failed.sum(),
                count == 0 ? 0 : totalNanos.sum() / count);
    }
}
