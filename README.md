# Anagram Index Service

[![CI](https://github.com/azamir911/anagram-index-service/actions/workflows/ci.yml/badge.svg)](https://github.com/azamir911/anagram-index-service/actions/workflows/ci.yml)
[![License](https://img.shields.io/github/license/azamir911/anagram-index-service)](LICENSE)

A Java 21 library and standalone HTTP service for fast, exact anagram lookups over a precomputed word list.

The index normalizes input with Unicode NFKC, stores complete sorted-code-point signatures rather than hash codes, and becomes fully immutable after construction. Concurrent lookups require no locks.

## Requirements

- Java 21+
- Maven 3.9+

## Build

```bash
mvn verify
```

The runnable jar is created at:

```text
target/anagram-index-service-0.1.0-SNAPSHOT.jar
```

## Use as a Java library

```java
import dev.azamir.anagrams.AnagramIndex;

import java.nio.file.Path;

AnagramIndex index = AnagramIndex.load(Path.of("data/words_clean.txt"));

System.out.println(index.find("stressed"));
// [desserts]
```

Create an index from application data:

```java
AnagramIndex index = AnagramIndex.fromWords(
        List.of("listen", "silent", "enlist", "inlets"));
```

`find` excludes normalized equivalents of the query. Use `findIncludingSelf` when the complete signature group is needed.

## Command line

Find matching words:

```bash
java -jar target/anagram-index-service-0.1.0-SNAPSHOT.jar find \
  --dictionary data/words_clean.txt \
  --word stressed
```

Start the HTTP service:

```bash
java -jar target/anagram-index-service-0.1.0-SNAPSHOT.jar serve \
  --dictionary data/words_clean.txt \
  --bind 127.0.0.1 \
  --port 8000
```

## HTTP API

### Find anagrams

```bash
curl -sS 'http://127.0.0.1:8000/v1/anagrams?word=stressed'
```

```json
{
  "word": "stressed",
  "matches": ["desserts"],
  "count": 1,
  "truncated": false
}
```

### Statistics

```text
GET /v1/stats
```

The response includes immutable index statistics and request counters. Health checks are available at `GET /healthz`.

## Docker

```bash
docker build -t anagram-index-service .
docker run --rm -p 8000:8000 anagram-index-service
```

The image runs as an unprivileged user and uses the included sample data by default.

## Algorithm and guarantees

For each word, the index:

1. applies Unicode NFKC normalization;
2. lowercases with `Locale.ROOT` unless case-sensitive mode is enabled;
3. optionally removes Unicode whitespace;
4. sorts Unicode code points to create an exact signature;
5. stores an immutable, deterministically ordered signature group.

Lookup complexity is `O(k log k)` for a query containing `k` code points, followed by an average `O(1)` map lookup. Index construction is proportional to the total input size and word lengths. No mutable index state is exposed after construction.

Different signatures are never merged merely because their Java hash codes collide.

## Configuration

```java
var options = new AnagramOptions(
        false, // caseSensitive
        true,  // ignoreWhitespace
        256    // maxWordCodePoints
);

AnagramIndex index = AnagramIndex.fromWords(words, options);
```

The HTTP service also limits the number of returned matches per request. It uses Java 21 virtual threads for request handling.

## Benchmarks

```bash
mvn -Pbenchmarks -DskipTests package
java -jar target/benchmarks.jar
```

JMH results are environment-specific and should be compared on the same hardware and JVM configuration.

## Sample data

The included `data/words_clean.txt` is a small synthetic data set created specifically for this repository. It exists only so the examples and Docker image run out of the box.

Production applications should provide their own UTF-8 word list with one word or phrase per line.

## Scope

This project intentionally uses an in-memory index. It is suitable when the input fits comfortably in process memory and read latency matters. It is not a distributed search system and does not coordinate updates across replicas.

## License

The source code, project documentation, and included synthetic sample data are available under the MIT License.
