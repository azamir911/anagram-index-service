package dev.azamir.anagrams.cli;

import dev.azamir.anagrams.AnagramIndex;
import dev.azamir.anagrams.http.AnagramHttpServer;

import java.net.InetSocketAddress;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;

/** Command-line entry point for lookups and the standalone HTTP service. */
public final class AnagramApplication {
    private static final Path DEFAULT_DICTIONARY = Path.of("data", "words_clean.txt");

    private AnagramApplication() {
    }

    public static void main(String[] args) {
        int exitCode;
        try {
            exitCode = run(args);
        } catch (IllegalArgumentException exception) {
            System.err.println("Invalid arguments: " + exception.getMessage());
            exitCode = 2;
        } catch (Exception exception) {
            System.err.println("Command failed: " + exception.getMessage());
            exitCode = 1;
        }
        if (exitCode != 0) {
            System.exit(exitCode);
        }
    }

    static int run(String[] args) throws Exception {
        if (args.length == 0 || "--help".equals(args[0]) || "help".equals(args[0])) {
            printUsage();
            return 0;
        }
        String command = args[0];
        Map<String, String> options = parseOptions(args, 1);
        Path dictionary = Path.of(options.getOrDefault("dictionary", DEFAULT_DICTIONARY.toString()));
        AnagramIndex index = AnagramIndex.load(dictionary);

        return switch (command) {
            case "find" -> find(index, options);
            case "serve" -> serve(index, options);
            default -> {
                System.err.println("Unknown command: " + command);
                printUsage();
                yield 2;
            }
        };
    }

    private static int find(AnagramIndex index, Map<String, String> options) {
        String word = options.get("word");
        if (word == null || word.isBlank()) {
            System.err.println("find requires --word <value>");
            return 2;
        }
        boolean includeSelf = Boolean.parseBoolean(options.getOrDefault("include-self", "false"));
        int maxResults = positiveInt(options.getOrDefault("max-results", "100"), "max-results");
        List<String> matches = includeSelf ? index.findIncludingSelf(word) : index.find(word);
        matches.stream().limit(maxResults).forEach(System.out::println);
        if (matches.size() > maxResults) {
            System.err.printf("Result truncated: showing %d of %d matches%n", maxResults, matches.size());
        }
        return 0;
    }

    private static int serve(AnagramIndex index, Map<String, String> options) throws Exception {
        String bind = options.getOrDefault("bind", "0.0.0.0");
        int port = positiveInt(options.getOrDefault("port", "8000"), "port");
        int maxResults = positiveInt(options.getOrDefault("max-results", "100"), "max-results");
        AnagramHttpServer server = AnagramHttpServer.start(
                index,
                new InetSocketAddress(bind, port),
                maxResults);
        Runtime.getRuntime().addShutdownHook(new Thread(server::close, "anagram-shutdown"));
        System.out.printf("Anagram service listening on http://%s:%d with %,d dictionary entries%n",
                bind, server.port(), index.statistics().dictionaryEntries());
        new CountDownLatch(1).await();
        return 0;
    }

    private static Map<String, String> parseOptions(String[] args, int start) {
        Map<String, String> options = new HashMap<>();
        for (int i = start; i < args.length; i++) {
            String token = args[i];
            if (!token.startsWith("--")) {
                throw new IllegalArgumentException("expected an option but found: " + token);
            }
            String key = token.substring(2);
            if ("include-self".equals(key)) {
                options.put(key, "true");
                continue;
            }
            if (i + 1 >= args.length || args[i + 1].startsWith("--")) {
                throw new IllegalArgumentException("missing value for --" + key);
            }
            if (options.put(key, args[++i]) != null) {
                throw new IllegalArgumentException("duplicate option --" + key);
            }
        }
        return options;
    }

    private static int positiveInt(String value, String option) {
        try {
            int parsed = Integer.parseInt(value);
            if (parsed < 1) {
                throw new NumberFormatException();
            }
            if ("port".equals(option) && parsed > 65_535) {
                throw new NumberFormatException();
            }
            return parsed;
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("--" + option + " must be a positive integer", exception);
        }
    }

    private static void printUsage() {
        System.out.println("""
                Usage:
                  java -jar anagram-index-service.jar find [options]
                  java -jar anagram-index-service.jar serve [options]

                Find options:
                  --dictionary <path>   Dictionary file (default: data/words_clean.txt)
                  --word <value>        Word to search
                  --include-self        Include the query word when present
                  --max-results <n>     Maximum printed results (default: 100)

                Serve options:
                  --dictionary <path>   Dictionary file (default: data/words_clean.txt)
                  --bind <address>      Bind address (default: 0.0.0.0)
                  --port <port>         HTTP port (default: 8000)
                  --max-results <n>     Maximum matches returned per request (default: 100)
                """);
    }
}
