package dev.azamir.anagrams.http;

import dev.azamir.anagrams.AnagramIndex;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AnagramHttpServerTest {
    @Test
    void servesLookupsHealthAndStatistics() throws Exception {
        AnagramIndex index = AnagramIndex.fromWords(List.of("listen", "silent", "enlist"));
        try (AnagramHttpServer server = AnagramHttpServer.start(
                index, new InetSocketAddress("127.0.0.1", 0), 10);
             HttpClient client = HttpClient.newHttpClient()) {
            HttpResponse<String> lookup = get(client, server.port(), "/v1/anagrams?word=listen");
            assertEquals(200, lookup.statusCode());
            assertTrue(lookup.body().contains("\"matches\":[\"enlist\",\"silent\"]"));

            HttpResponse<String> health = get(client, server.port(), "/healthz");
            assertEquals(200, health.statusCode());

            HttpResponse<String> stats = get(client, server.port(), "/v1/stats");
            assertEquals(200, stats.statusCode());
            assertTrue(stats.body().contains("\"dictionary_entries\":3"));
            assertTrue(stats.body().contains("\"total\":1"));
        }
    }

    @Test
    void rejectsInvalidRequestsAndTruncatesResults() throws Exception {
        AnagramIndex index = AnagramIndex.fromWords(List.of("abc", "acb", "bac", "bca"));
        try (AnagramHttpServer server = AnagramHttpServer.start(
                index, new InetSocketAddress("127.0.0.1", 0), 2);
             HttpClient client = HttpClient.newHttpClient()) {
            HttpResponse<String> missing = get(client, server.port(), "/v1/anagrams");
            assertEquals(400, missing.statusCode());

            HttpResponse<String> lookup = get(client, server.port(), "/v1/anagrams?word=abc");
            assertEquals(200, lookup.statusCode());
            assertTrue(lookup.body().contains("\"count\":3"));
            assertTrue(lookup.body().contains("\"truncated\":true"));
        }
    }

    private static HttpResponse<String> get(HttpClient client, int port, String path) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + path)).GET().build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }
}
