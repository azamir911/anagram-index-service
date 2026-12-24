package dev.azamir.anagrams;

import org.openjdk.jmh.annotations.Benchmark;
import org.openjdk.jmh.annotations.BenchmarkMode;
import org.openjdk.jmh.annotations.Fork;
import org.openjdk.jmh.annotations.Measurement;
import org.openjdk.jmh.annotations.Mode;
import org.openjdk.jmh.annotations.OutputTimeUnit;
import org.openjdk.jmh.annotations.Scope;
import org.openjdk.jmh.annotations.Setup;
import org.openjdk.jmh.annotations.State;
import org.openjdk.jmh.annotations.Warmup;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;

@BenchmarkMode(Mode.Throughput)
@OutputTimeUnit(TimeUnit.SECONDS)
@Warmup(iterations = 2, time = 500, timeUnit = TimeUnit.MILLISECONDS)
@Measurement(iterations = 3, time = 500, timeUnit = TimeUnit.MILLISECONDS)
@Fork(1)
public class AnagramIndexBenchmark {
    @State(Scope.Benchmark)
    public static class IndexState {
        AnagramIndex index;

        @Setup
        public void setup() {
            List<String> words = new ArrayList<>(100_004);
            for (int i = 0; i < 100_000; i++) {
                words.add("word" + i);
            }
            words.addAll(List.of("listen", "silent", "enlist", "inlets"));
            Collections.shuffle(words, new java.util.Random(42));
            index = AnagramIndex.fromWords(words);
        }
    }

    @Benchmark
    public List<String> lookup(IndexState state) {
        return state.index.find("listen");
    }
}
