package dev.azamir.anagrams.http;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import dev.azamir.anagrams.AnagramIndex;
import dev.azamir.anagrams.IndexStatistics;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

/** Standard-library HTTP adapter for {@link AnagramIndex}. */
public final class AnagramHttpServer implements AutoCloseable {
    private static final String JSON_CONTENT_TYPE = "application/json; charset=utf-8";

    private final AnagramIndex index;
    private final HttpServer server;
    private final ExecutorService executor;
    private final RequestMetrics metrics = new RequestMetrics();
    private final int maxResults;
    private final AtomicBoolean closed = new AtomicBoolean();

    private AnagramHttpServer(AnagramIndex index, InetSocketAddress address, int maxResults)
            throws IOException {
        this.index = Objects.requireNonNull(index, "index");
        if (maxResults < 1) {
            throw new IllegalArgumentException("maxResults must be positive");
        }
        this.maxResults = maxResults;
        this.server = HttpServer.create(address, 128);
        this.executor = Executors.newVirtualThreadPerTaskExecutor();
        server.setExecutor(executor);
        server.createContext("/healthz", this::handleHealth);
        server.createContext("/v1/anagrams", this::handleAnagrams);
        server.createContext("/v1/stats", this::handleStats);
    }

    public static AnagramHttpServer start(
            AnagramIndex index,
            InetSocketAddress address,
            int maxResults) throws IOException {
        AnagramHttpServer service = new AnagramHttpServer(index, address, maxResults);
        service.server.start();
        return service;
    }

    public int port() {
        return server.getAddress().getPort();
    }

    public RequestStatistics requestStatistics() {
        return metrics.snapshot();
    }

    private void handleHealth(HttpExchange exchange) throws IOException {
        if (!requireExactPath(exchange, "/healthz") || !requireGet(exchange)) {
            return;
        }
        send(exchange, 200, "{\"status\":\"ok\"}");
    }

    private void handleAnagrams(HttpExchange exchange) throws IOException {
        if (!requireExactPath(exchange, "/v1/anagrams")) {
            return;
        }
        long started = System.nanoTime();
        int status = 500;
        try {
            if (!"GET".equals(exchange.getRequestMethod())) {
                exchange.getResponseHeaders().set("Allow", "GET");
                status = 405;
                send(exchange, status, error("method_not_allowed", "only GET is supported"));
                return;
            }
            Map<String, List<String>> query = parseQuery(exchange.getRequestURI());
            List<String> words = query.get("word");
            if (words == null || words.size() != 1 || words.getFirst().isBlank()) {
                status = 400;
                send(exchange, status, error("invalid_word", "exactly one non-empty word is required"));
                return;
            }
            String word = words.getFirst();
            if (word.codePointCount(0, word.length()) > index.options().maxWordCodePoints()) {
                status = 413;
                send(exchange, status, error("word_too_long", "word exceeds the configured code-point limit"));
                return;
            }

            List<String> all = index.find(word);
            boolean truncated = all.size() > maxResults;
            List<String> matches = truncated ? all.subList(0, maxResults) : all;
            String response = "{\"word\":" + Json.string(word)
                    + ",\"matches\":" + Json.strings(matches)
                    + ",\"count\":" + all.size()
                    + ",\"truncated\":" + truncated + "}";
            status = 200;
            send(exchange, status, response);
        } catch (IllegalArgumentException exception) {
            status = 400;
            send(exchange, status, error("invalid_word", exception.getMessage()));
        } catch (RuntimeException exception) {
            status = 500;
            send(exchange, status, error("internal_error", "request processing failed"));
        } finally {
            metrics.record(status, System.nanoTime() - started);
        }
    }

    private void handleStats(HttpExchange exchange) throws IOException {
        if (!requireExactPath(exchange, "/v1/stats") || !requireGet(exchange)) {
            return;
        }
        IndexStatistics indexStats = index.statistics();
        RequestStatistics requestStats = metrics.snapshot();
        String response = "{\"index\":{"
                + "\"dictionary_entries\":" + indexStats.dictionaryEntries()
                + ",\"signature_groups\":" + indexStats.signatureGroups()
                + ",\"anagram_groups\":" + indexStats.anagramGroups()
                + ",\"largest_group_size\":" + indexStats.largestGroupSize()
                + ",\"ignored_blank_lines\":" + indexStats.ignoredBlankLines()
                + ",\"duplicate_entries\":" + indexStats.duplicateEntries()
                + "},\"requests\":{"
                + "\"total\":" + requestStats.totalRequests()
                + ",\"successful\":" + requestStats.successfulRequests()
                + ",\"rejected\":" + requestStats.rejectedRequests()
                + ",\"failed\":" + requestStats.failedRequests()
                + ",\"average_processing_time_ns\":" + requestStats.averageProcessingTimeNanos()
                + "}}";
        send(exchange, 200, response);
    }

    private static boolean requireExactPath(HttpExchange exchange, String expected) throws IOException {
        if (expected.equals(exchange.getRequestURI().getPath())) {
            return true;
        }
        send(exchange, 404, error("not_found", "endpoint not found"));
        return false;
    }

    private static boolean requireGet(HttpExchange exchange) throws IOException {
        if ("GET".equals(exchange.getRequestMethod())) {
            return true;
        }
        exchange.getResponseHeaders().set("Allow", "GET");
        send(exchange, 405, error("method_not_allowed", "only GET is supported"));
        return false;
    }

    private static Map<String, List<String>> parseQuery(URI uri) {
        Map<String, List<String>> values = new LinkedHashMap<>();
        String rawQuery = uri.getRawQuery();
        if (rawQuery == null || rawQuery.isEmpty()) {
            return values;
        }
        for (String pair : rawQuery.split("&")) {
            int separator = pair.indexOf('=');
            String rawKey = separator < 0 ? pair : pair.substring(0, separator);
            String rawValue = separator < 0 ? "" : pair.substring(separator + 1);
            String key = URLDecoder.decode(rawKey, StandardCharsets.UTF_8);
            String value = URLDecoder.decode(rawValue, StandardCharsets.UTF_8);
            values.computeIfAbsent(key, ignored -> new ArrayList<>()).add(value);
        }
        return values;
    }

    private static String error(String code, String message) {
        return "{\"error\":{\"code\":" + Json.string(code)
                + ",\"message\":" + Json.string(message) + "}}";
    }

    private static void send(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", JSON_CONTENT_TYPE);
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        exchange.sendResponseHeaders(status, bytes.length);
        try (var responseBody = exchange.getResponseBody()) {
            responseBody.write(bytes);
        } finally {
            exchange.close();
        }
    }

    @Override
    public void close() {
        if (closed.compareAndSet(false, true)) {
            server.stop(1);
            executor.close();
        }
    }
}
