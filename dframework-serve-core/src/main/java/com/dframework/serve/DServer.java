package com.dframework.serve;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

import com.sun.net.httpserver.Filter;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.SimpleFileServer;

/**
 * A running D Server: a folder served over HTTP by the JDK's own file server,
 * the one behind {@code jwebserver}.
 *
 * <p>That server only answers GET and HEAD, never writes anything, and won't
 * follow symbolic links or step outside the folder with {@code ..}. Nor are
 * hidden files (such as {@code .env} or {@code .git}) served: the JDK's server
 * sees to that on Linux and macOS, and this class does on Windows, where a
 * name beginning with a dot isn't hidden. Each request is passed to a
 * listener, on one of the server's own threads.
 *
 * <pre>{@code
 * try (DServer server = DServer.start(new ServeOptions("~/site", 8000, false), log::add)) {
 *     System.out.println("Serving at " + server.url());
 *     ...
 * }   // stops
 * }</pre>
 */
public final class DServer implements AutoCloseable {

    private static final String STARTED_AT = "com.dframework.serve.started";

    private final HttpServer server;
    private final ExecutorService threads;
    private final ServeOptions options;
    private final Path folder;
    private final Instant started = Instant.now();
    private final AtomicInteger requests = new AtomicInteger();
    private volatile boolean running = true;

    private DServer(HttpServer server, ExecutorService threads, ServeOptions options, Path folder) {
        this.server = server;
        this.threads = threads;
        this.options = options;
        this.folder = folder;
    }

    /**
     * Starts serving {@code options.folder()}.
     *
     * @param onRequest told about each request once it has been answered, on a server thread
     * @throws IOException if the port can't be used, for example because it's taken
     *                     ({@link java.net.BindException}); see {@link ServeReport#couldNotStart}
     */
    public static DServer start(ServeOptions options, Consumer<ServeRequest> onRequest) throws IOException {
        return start(options, onRequest, Map.of());
    }

    /**
     * Starts serving {@code options.folder()}, with each of {@code extra} answering the addresses under its path
     * in place of the files. Only {@link WebLauncher} uses this, for DFramework Web's local API, so it isn't
     * public: the D Server plugin stays a plain file server.
     *
     * @param extra handlers by path, such as {@code /dframework-api/}; each path must start and end with /
     */
    static DServer start(ServeOptions options, Consumer<ServeRequest> onRequest, Map<String, HttpHandler> extra)
            throws IOException {
        Objects.requireNonNull(onRequest, "onRequest");
        Path folder = ServeInput.resolve(options.folder()).toAbsolutePath();
        InetAddress address = options.network() ? null : InetAddress.getLoopbackAddress();
        InetSocketAddress socket = address == null ? new InetSocketAddress(options.port())
                : new InetSocketAddress(address, options.port());
        HttpServer server = HttpServer.create(socket, 0);
        ExecutorService threads = Executors.newVirtualThreadPerTaskExecutor();
        DServer d = new DServer(server, threads, options, folder);
        var context = server.createContext("/", SimpleFileServer.createFileHandler(folder));
        context.getFilters().add(Filter.beforeHandler("Note the time",
                exchange -> exchange.setAttribute(STARTED_AT, System.nanoTime())));
        context.getFilters().add(Filter.afterHandler("Report the request", exchange -> {
            d.requests.incrementAndGet();
            try {
                onRequest.accept(d.describe(exchange));
            } catch (RuntimeException listenerFailed) {
                // A listener's problem mustn't break serving.
            }
        }));
        context.getFilters().add(new KeepPrivate(folder.toRealPath()));
        // The JDK's server sends each request to the context with the longest matching path, so these take
        // their own addresses and the files keep everything else.
        extra.forEach((path, handler) -> {
            if (!path.startsWith("/") || !path.endsWith("/") || path.equals("/")) {
                throw new IllegalArgumentException("An extra path must start and end with /, like /api/: " + path);
            }
            server.createContext(path, handler);
        });
        server.setExecutor(threads);
        server.start();
        return d;
    }

    /**
     * Answers 404 for anything whose name, or whose folder's name, begins with
     * a dot, and for anything that's really outside the folder.
     *
     * <p>It looks at the file's real name as well as the one asked for, because
     * on Windows {@code .git} can also be asked for as {@code GIT~1}, and a
     * folder can be a junction to somewhere else.
     */
    private static final class KeepPrivate extends Filter {

        private final Path folder;

        KeepPrivate(Path folder) {
            this.folder = folder;
        }

        @Override
        public String description() {
            return "Keep hidden files private";
        }

        @Override
        public void doFilter(HttpExchange exchange, Chain chain) throws IOException {
            if (isPrivate(exchange.getRequestURI().getPath())) {
                byte[] page = "<!DOCTYPE html><title>Not found</title><h1>File not found</h1>".getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "text/html; charset=utf-8");
                boolean head = exchange.getRequestMethod().equals("HEAD");
                exchange.sendResponseHeaders(404, head ? -1 : page.length);
                try (exchange) {
                    if (!head) {
                        exchange.getResponseBody().write(page);
                    }
                }
            } else {
                chain.doFilter(exchange);
            }
        }

        private boolean isPrivate(String asked) {
            for (String name : asked.split("[/\\\\]")) {
                if (name.startsWith(".")) {
                    return true;
                }
            }
            try {
                Path real = folder.resolve(asked.replaceFirst("^/+", "")).toRealPath();
                if (!real.startsWith(folder)) {
                    return true;
                }
                for (Path name : folder.relativize(real)) {
                    if (name.toString().startsWith(".")) {
                        return true;
                    }
                }
                return false;
            } catch (IOException | InvalidPathException notThere) {
                return false;   // the file server says so itself
            }
        }
    }

    private ServeRequest describe(HttpExchange exchange) {
        Object at = exchange.getAttribute(STARTED_AT);
        long ms = at instanceof Long nanos ? Duration.ofNanos(System.nanoTime() - nanos).toMillis() : 0;
        String length = exchange.getResponseHeaders().getFirst("Content-length");
        long bytes;
        try {
            bytes = length == null ? -1 : Long.parseLong(length);
        } catch (NumberFormatException e) {
            bytes = -1;
        }
        InetSocketAddress from = exchange.getRemoteAddress();
        String client = from == null ? "?" : from.getAddress().getHostAddress();
        return new ServeRequest(Instant.now(), client, exchange.getRequestMethod(),
                exchange.getRequestURI().getRawPath(), exchange.getResponseCode(), bytes, ms);
    }

    /** The port in use: the one asked for, or the one the system chose for port 0. */
    public int port() {
        return server.getAddress().getPort();
    }

    /** The address to open on this computer, such as {@code http://127.0.0.1:8000/}. */
    public String url() {
        return "http://127.0.0.1:" + port() + "/";
    }

    /** The folder being served, absolute. */
    public Path folder() {
        return folder;
    }

    public ServeOptions options() {
        return options;
    }

    public Instant started() {
        return started;
    }

    /** How many requests have been answered so far. */
    public int requestCount() {
        return requests.get();
    }

    public boolean isRunning() {
        return running;
    }

    /** Stops serving straight away; requests still being answered are cut off. Does nothing if already stopped. */
    public void stop() {
        if (running) {
            running = false;
            server.stop(0);
            threads.shutdownNow();
        }
    }

    @Override
    public void close() {
        stop();
    }
}
