package com.dframework.connectors;

import java.io.IOException;
import java.io.OutputStream;
import java.net.BindException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

/**
 * The sample bookshop API, on the JDK's own HTTP server, for Connectors Demo's REST tab to call. It listens on
 * 127.0.0.1 only, so nothing else on the network can reach it, and it only reads.
 *
 * <ul>
 *   <li>{@code GET /api/health}: {@code {"status":"ok"}}</li>
 *   <li>{@code GET /api/books}, {@code /api/books/1}</li>
 *   <li>{@code GET /api/authors}, {@code /api/authors/1}</li>
 * </ul>
 *
 * Anything else answers 404, or 405 for a method other than GET, with a short JSON error.
 */
public final class SampleApi implements AutoCloseable {

    public static final int DEFAULT_PORT = 8765;

    private final HttpServer server;
    private final ExecutorService threads;

    private SampleApi(HttpServer server, ExecutorService threads) {
        this.server = server;
        this.threads = threads;
    }

    /**
     * Starts it on 127.0.0.1:{@code port}; 0 picks a free port.
     *
     * @throws IOException with a plain message if the port is taken
     */
    public static SampleApi start(int port) throws IOException {
        if (port < 0 || port > 65535) {
            throw new IOException("The port should be a number from 1 to 65535, such as " + DEFAULT_PORT + ".");
        }
        HttpServer server;
        try {
            server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), port), 0);
        } catch (BindException e) {
            throw new IOException("Port " + port + " is already in use, perhaps by the sample API started "
                    + "somewhere else. Stop that, or choose another port.", e);
        }
        ExecutorService threads = Executors.newFixedThreadPool(2, r -> {
            Thread t = new Thread(r, "Connectors Demo sample API");
            t.setDaemon(true);
            return t;
        });
        server.setExecutor(threads);
        server.createContext("/", SampleApi::handle);
        server.start();
        return new SampleApi(server, threads);
    }

    public int port() {
        return server.getAddress().getPort();
    }

    /** "http://127.0.0.1:8765/api/" */
    public String base() {
        return "http://127.0.0.1:" + port() + "/api/";
    }

    @Override
    public void close() {
        server.stop(0);
        threads.shutdownNow();
    }

    private static void handle(HttpExchange x) throws IOException {
        try (x) {
            String path = x.getRequestURI().getPath();
            if (path.length() > 1 && path.endsWith("/")) {
                path = path.substring(0, path.length() - 1);
            }
            Answer a = answer(x.getRequestMethod().toUpperCase(Locale.ROOT), path);
            byte[] body = a.json.getBytes(StandardCharsets.UTF_8);
            x.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
            x.getResponseHeaders().set("Cache-Control", "no-store");
            if (a.status == 405) {
                x.getResponseHeaders().set("Allow", "GET, HEAD");
            }
            boolean head = x.getRequestMethod().equalsIgnoreCase("HEAD");
            x.sendResponseHeaders(a.status, head ? -1 : body.length);
            if (!head) {
                try (OutputStream out = x.getResponseBody()) {
                    out.write(body);
                }
            }
        }
    }

    private record Answer(int status, String json) {
    }

    private static Answer answer(String method, String path) {
        String[] parts = path.split("/");   // "", "api", "books", "1"
        boolean known = parts.length >= 3 && parts.length <= 4 && parts[1].equals("api")
                && (parts[2].equals("health") ? parts.length == 3 : parts[2].equals("books") || parts[2].equals("authors"));
        if (!known) {
            return error(404, "Not found: " + path + ". Try /api/health, /api/books, /api/books/1 or /api/authors.");
        }
        if (!method.equals("GET") && !method.equals("HEAD")) {
            return error(405, "The sample API only reads, so " + method + " isn't allowed here. Use GET.");
        }
        if (parts[2].equals("health")) {
            return new Answer(200, "{\"status\":\"ok\"}");
        }
        if (parts.length == 3) {
            return new Answer(200, parts[2].equals("books")
                    ? Bookshop.BOOKS.stream().map(SampleApi::json).collect(Collectors.joining(",\n  ", "[\n  ", "\n]"))
                    : Bookshop.AUTHORS.stream().map(SampleApi::json).collect(Collectors.joining(",\n  ", "[\n  ", "\n]")));
        }
        Optional<Integer> id = number(parts[3]);
        String what = parts[2].equals("books") ? "book" : "author";
        Optional<String> found = id.flatMap(n -> what.equals("book")
                ? Bookshop.book(n).map(SampleApi::json) : Bookshop.author(n).map(SampleApi::json));
        return found.map(j -> new Answer(200, j))
                .orElseGet(() -> error(404, "There's no " + what + " " + parts[3] + "."));
    }

    private static Optional<Integer> number(String s) {
        return s.matches("\\d{1,6}") ? Optional.of(Integer.parseInt(s)) : Optional.empty();
    }

    private static Answer error(int status, String message) {
        return new Answer(status, "{\"error\":" + quote(message) + ",\"status\":" + status + "}");
    }

    static String json(Bookshop.Book b) {
        String author = Bookshop.author(b.authorId()).map(Bookshop.Author::name).orElse("");
        return "{\"id\":" + b.id() + ",\"title\":" + quote(b.title()) + ",\"authorId\":" + b.authorId()
                + ",\"author\":" + quote(author) + ",\"year\":" + b.year() + ",\"genre\":" + quote(b.genre())
                + ",\"price\":" + String.format(Locale.ROOT, "%.2f", b.price()) + ",\"stock\":" + b.stock() + "}";
    }

    static String json(Bookshop.Author a) {
        long books = Bookshop.BOOKS.stream().filter(b -> b.authorId() == a.id()).count();
        return "{\"id\":" + a.id() + ",\"name\":" + quote(a.name()) + ",\"country\":" + quote(a.country())
                + ",\"born\":" + a.born() + ",\"books\":" + books + "}";
    }

    static String quote(String s) {
        StringBuilder b = new StringBuilder("\"");
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"' -> b.append("\\\"");
                case '\\' -> b.append("\\\\");
                case '\n' -> b.append("\\n");
                case '\r' -> b.append("\\r");
                case '\t' -> b.append("\\t");
                default -> {
                    if (c < 0x20) {
                        b.append(String.format("\\u%04x", (int) c));
                    } else {
                        b.append(c);
                    }
                }
            }
        }
        return b.append('"').toString();
    }

    /** Runs it on its own, until stopped: {@code SampleApi [port]}. */
    public static void main(String[] args) throws Exception {
        int port = DEFAULT_PORT;
        if (args.length > 0) {
            try {
                port = Integer.parseInt(args[0]);
            } catch (NumberFormatException e) {
                System.err.println("The port should be a number, such as " + DEFAULT_PORT + ".");
                System.exit(2);
            }
        }
        SampleApi api;
        try {
            api = start(port);
        } catch (IOException e) {
            System.err.println(e.getMessage());
            System.exit(1);
            return;
        }
        Runtime.getRuntime().addShutdownHook(new Thread(api::close));
        System.out.println(ConnectorsDemoInfo.NAME + "'s sample API is running at " + api.base());
        System.out.println("Try " + api.base() + "health, " + api.base() + "books or " + api.base() + "books/1.");
        System.out.println("Press Ctrl+C to stop it.");
        Thread.currentThread().join();
    }
}
