package com.dframework.host;

import com.dframework.core.host.Hosting;
import com.dframework.core.json.Json;
import com.sun.net.httpserver.Filter;
import com.sun.net.httpserver.HttpContext;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.function.Predicate;

/**
 * What every request to an App Deck on a cloud host goes through first. It answers only the web addresses in the settings,
 * sends anyone who came without HTTPS to it, and turns away what's too large, or what the memory has no room for. The health
 * check is beside it, not behind it: the host asks for that by an address of its own.
 */
public final class HostedDoor extends Filter {

    /** More than this over the limit isn't read, even to say no to. The connection ends instead. */
    private static final long MOST_IGNORED = 200L << 20;

    private final Hosting hosting;
    private final Room room;
    private final Predicate<String> needsRoom;

    HostedDoor(Hosting hosting, Room room, Predicate<String> needsRoom) {
        this.hosting = hosting;
        this.room = room;
        this.needsRoom = needsRoom;
    }

    /** Before the server is made: what the JDK's HTTP server needs to be told when it's behind a proxy and anyone can reach it. */
    public static void prepare() {
        // Proxies keep a connection for the next request. If this end closes it first, someone's request is lost.
        usual("sun.net.httpserver.idleInterval", "300");
        // A request that never ends doesn't hold a connection for ever, in seconds.
        usual("sun.net.httpserver.maxReqTime", "300");
        usual("jdk.httpserver.maxConnections", "2000");
    }

    private static void usual(String property, String value) {
        if (System.getProperty(property) == null) {
            System.setProperty(property, value);
        }
    }

    /**
     * Puts the door in front of all of these, and the health check beside them.
     *
     * @param needsRoom whether a change, by its path, needs memory that it goes on using, such as opening a picture
     */
    public static void on(HttpServer server, Hosting hosting, Predicate<String> needsRoom, HttpContext... contexts) {
        Room room = new Room(hosting.memoryMb());
        for (HttpContext context : contexts) {
            context.getFilters().addFirst(new HostedDoor(hosting, room, needsRoom));
        }
        server.createContext(Hosting.HEALTH, HostedDoor::health);
    }

    /** It's running. That's all it says. */
    private static void health(HttpExchange exchange) throws IOException {
        try (exchange) {
            boolean asked = exchange.getRequestURI().getPath().equals(Hosting.HEALTH)
                    && (exchange.getRequestMethod().equals("GET") || exchange.getRequestMethod().equals("HEAD"));
            byte[] said = (asked ? "OK\n" : "Not found\n").getBytes(StandardCharsets.US_ASCII);
            exchange.getResponseHeaders().set("Content-Type", "text/plain; charset=utf-8");
            exchange.getResponseHeaders().set("Cache-Control", "no-store");
            send(exchange, asked ? 200 : 404, said);
        }
    }

    @Override
    public void doFilter(HttpExchange exchange, Chain chain) throws IOException {
        String host = Callers.all(exchange.getRequestHeaders(), "Host");
        if (!hosting.answers(host)) {
            no(exchange, 421, "There's nothing at this address.");
            return;
        }
        String proto = Callers.all(exchange.getRequestHeaders(), "X-Forwarded-Proto");
        String method = exchange.getRequestMethod();
        if ("http".equalsIgnoreCase(proto)) {
            if (method.equals("GET") || method.equals("HEAD")) {
                exchange.getResponseHeaders().set("Location", "https://" + host.replaceFirst(":\\d+$", "") + exchange.getRequestURI().toASCIIString());
                exchange.sendResponseHeaders(308, -1);
                exchange.close();
            } else {
                no(exchange, 403, "This needs HTTPS.");
            }
            return;
        }
        if ("https".equalsIgnoreCase(proto)) {
            exchange.getResponseHeaders().set("Strict-Transport-Security", "max-age=31536000");
        }
        long most = (long) hosting.uploadMb() << 20;
        long length = length(exchange);
        if (length > most) {
            // Read and dropped, so that the browser gets as far as hearing why.
            if (length <= most + MOST_IGNORED) {
                exchange.getRequestBody().transferTo(OutputStream.nullOutputStream());
            }
            no(exchange, 413, hosting.tooLarge());
            return;
        }
        if (!method.equals("GET") && needsRoom.test(exchange.getRequestURI().getPath()) && room.full()) {
            no(exchange, 507, hosting.full());
            return;
        }
        exchange.setStreams(new Limited(exchange.getRequestBody(), most, hosting.tooLarge()), null);
        try {
            chain.doFilter(exchange);
        } catch (OutOfMemoryError e) {
            no(exchange, 507, hosting.full());   // if the answer has begun, this ends it
        }
    }

    private static long length(HttpExchange exchange) {
        String length = exchange.getRequestHeaders().getFirst("Content-Length");
        return length != null && length.matches("\\d{1,18}") ? Long.parseLong(length) : 0;
    }

    /** As the App Decks' own servers say no: with JSON, which their pages show. */
    private static void no(HttpExchange exchange, int status, String why) throws IOException {
        try (exchange) {
            boolean page = !exchange.getRequestURI().getPath().contains("-api/");
            exchange.getResponseHeaders().set("Content-Type", (page ? "text/plain" : "application/json") + "; charset=utf-8");
            exchange.getResponseHeaders().set("Cache-Control", "no-store");
            send(exchange, status, (page ? why + "\n" : Json.write(Map.of("error", why))).getBytes(StandardCharsets.UTF_8));
        }
    }

    private static void send(HttpExchange exchange, int status, byte[] data) throws IOException {
        boolean head = exchange.getRequestMethod().equals("HEAD");
        exchange.sendResponseHeaders(status, head ? -1 : data.length);
        if (!head) {
            exchange.getResponseBody().write(data);
        }
    }

    @Override
    public String description() {
        return "Hosted mode's web address check and limits";
    }

    /** For a request that doesn't say how long it is. */
    private static final class Limited extends FilterInputStream {

        private final String why;
        private long left;

        Limited(InputStream in, long most, String why) {
            super(in);
            this.left = most;
            this.why = why;
        }

        private int took(int count) throws IOException {
            left -= Math.max(0, count);
            if (left < 0) {
                throw new IOException(why);
            }
            return count;
        }

        @Override
        public int read() throws IOException {
            int one = super.read();
            took(one < 0 ? 0 : 1);
            return one;
        }

        @Override
        public int read(byte[] to, int from, int most) throws IOException {
            return took(super.read(to, from, most));
        }
    }
}
