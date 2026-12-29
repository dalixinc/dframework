package com.dframework.dscribbler.web;

import com.dframework.dscribbler.DScribblerInfo;
import com.dframework.dscribbler.Notes;
import com.sun.net.httpserver.Filter;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.SimpleFileServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.BindException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * DScribbler for the web: a server that opens this user's notes ({@link NotesApi}) and serves the browser version,
 * built from {@code web/dscribbler/index.html}. Only this computer can connect: there's no login, and the notes are
 * its user's own. Master Studio's App Decks group starts it in its own process with {@code --open}.
 *
 * <pre>
 * dscribbler-web [--port 8300] [--site folder] [--open]
 * </pre>
 *
 * <p>If port 8300 is taken by another DScribbler, {@code --open} opens that one; if by something else, another free
 * port is used, unless the port was given.
 */
public final class DScribblerWeb implements AutoCloseable {

    /** The port it serves on, at first: not the D Server's 8000, DFramework Web's 8100 nor Tracker Three's 8200. */
    public static final int PORT = 8300;
    /** Where the browser version's own page is, under the site. */
    public static final String PAGE = "dscribbler/index.html";

    private final HttpServer server;
    private final NotesApi api;
    private final Optional<Path> site;
    private final ScheduledExecutorService sweeper = Executors.newSingleThreadScheduledExecutor(work -> {
        Thread thread = new Thread(work, "dscribbler-web-tabs");
        thread.setDaemon(true);
        return thread;
    });

    private DScribblerWeb(HttpServer server, NotesApi api, Optional<Path> site) {
        this.server = server;
        this.api = api;
        this.site = site;
        sweeper.scheduleWithFixedDelay(api::sweep, 5, 5, TimeUnit.SECONDS);
    }

    /** What it was started with. */
    record Options(int port, boolean portGiven, Optional<Path> site, boolean open) {

        static Options parse(String... args) {
            int port = PORT;
            boolean portGiven = false;
            boolean open = false;
            Path site = null;
            for (int i = 0; i < args.length; i++) {
                String arg = args[i];
                if (arg.equals("--open")) {
                    open = true;
                } else if (arg.equals("--no-open")) {
                    open = false;   // after an export's run.sh, which has --open
                } else if (!arg.equals("--port") && !arg.equals("--site")) {
                    throw new IllegalArgumentException("DScribbler for the web doesn't know " + arg
                            + ". It takes --port, --site, --open and --no-open.");
                } else if (i + 1 >= args.length) {
                    throw new IllegalArgumentException(arg + " needs a value after it.");
                } else if (arg.equals("--site")) {
                    site = Path.of(args[++i]);
                } else {
                    String value = args[++i];
                    if (!value.matches("\\d{1,5}") || Integer.parseInt(value) > 65_535) {
                        throw new IllegalArgumentException("The port must be 0 to 65535: " + value);
                    }
                    port = Integer.parseInt(value);
                    portGiven = true;
                }
            }
            return new Options(port, portGiven, Optional.ofNullable(site), open);
        }
    }

    public static void main(String[] args) {
        Options options;
        try {
            options = Options.parse(args);
        } catch (IllegalArgumentException e) {
            System.err.println(e.getMessage());
            System.exit(2);
            return;
        }
        String url = "http://localhost:" + options.port() + "/";
        if (isDScribbler(url)) {
            System.out.println(DScribblerInfo.NAME + " is already running at " + url);
            if (options.open()) {
                Browser.open(url);
            }
            return;
        }
        try {
            DScribblerWeb web = start(Notes.defaultFolder(), options, Clock.systemUTC());
            Runtime.getRuntime().addShutdownHook(new Thread(web::close, "dscribbler-web-shutdown"));
            System.out.println(web.site.map(folder -> "Serving " + folder).orElse(NOT_BUILT));
            System.out.println("Open " + web.url() + " (this computer only). Ctrl+C stops it.");
            if (options.open()) {
                Browser.open(web.url());
            }
        } catch (IOException e) {
            System.err.println(DScribblerInfo.NAME + " for the web can't start: " + e.getMessage());
            System.exit(1);
        }
    }

    /** Starts serving, on the options' port, or on any free one if that's taken and wasn't asked for. */
    static DScribblerWeb start(Path notes, Options options, Clock clock) throws IOException {
        NotesApi api = new NotesApi(notes, clock);
        Optional<Path> site = options.site().map(Path::toAbsolutePath).or(() -> findSite(usualStarts()));
        InetAddress here = InetAddress.getLoopbackAddress();
        HttpServer server;
        try {
            server = HttpServer.create(new InetSocketAddress(here, options.port()), 0);
        } catch (BindException taken) {
            if (options.portGiven()) {
                throw new BindException("Port " + options.port() + " is in use. Choose another with --port.");
            }
            server = HttpServer.create(new InetSocketAddress(here, 0), 0);
        }
        server.createContext(NotesApi.PATH, api);
        var files = site.isPresent() ? server.createContext("/", SimpleFileServer.createFileHandler(site.get()))
                : server.createContext("/", exchange -> {
                    try (exchange) {
                        byte[] page = ("<!DOCTYPE html><meta charset=utf-8><title>" + DScribblerInfo.NAME + "</title>"
                                + "<p>" + NOT_BUILT + "</p>").getBytes(StandardCharsets.UTF_8);
                        exchange.getResponseHeaders().set("Content-Type", "text/html; charset=utf-8");
                        exchange.sendResponseHeaders(503, page.length);
                        try (OutputStream out = exchange.getResponseBody()) {
                            out.write(page);
                        }
                    }
                });
        files.getFilters().add(new Filter() {
            @Override
            public void doFilter(HttpExchange exchange, Chain chain) throws IOException {
                exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
                exchange.getResponseHeaders().set("X-Frame-Options", "DENY");
                exchange.getResponseHeaders().set("Referrer-Policy", "same-origin");
                if (exchange.getRequestURI().getPath().equals("/") && site.isPresent()) {
                    exchange.getResponseHeaders().set("Location", "/dscribbler/");
                    exchange.sendResponseHeaders(302, -1);
                    exchange.close();
                    return;
                }
                chain.doFilter(exchange);
            }

            @Override
            public String description() {
                return "Safety headers, and / goes to DScribbler";
            }
        });
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        server.start();
        return new DScribblerWeb(server, api, site);
    }

    public int port() {
        return server.getAddress().getPort();
    }

    public String url() {
        return "http://localhost:" + port() + "/";
    }

    NotesApi api() {
        return api;
    }

    @Override
    public void close() {
        sweeper.shutdownNow();
        server.stop(0);
        api.close();
    }

    /** Where to look for the site from: the folder it started in, and the folder its jar or classes are in. */
    static List<Path> usualStarts() {
        List<Path> starts = new ArrayList<>();
        try {
            var source = DScribblerWeb.class.getProtectionDomain().getCodeSource();
            if (source != null && "file".equals(source.getLocation().getProtocol())) {
                starts.add(Path.of(source.getLocation().toURI()).toAbsolutePath());
            }
        } catch (URISyntaxException | SecurityException | IllegalArgumentException unusual) {
            // Then the starting folder alone will have to do.
        }
        starts.add(Path.of(System.getProperty("user.dir")).toAbsolutePath());
        return starts;
    }

    /**
     * The built browser version: a {@code site} folder in or beside the jars' folder (the download's), or
     * {@code web/dist} in or above any of {@code starts} (the repository's), whichever holds {@link #PAGE}.
     */
    static Optional<Path> findSite(List<Path> starts) {
        for (Path start : starts) {
            Path folder = Files.isDirectory(start) ? start : start.getParent();
            for (Path near : folder.getParent() == null ? List.of(folder) : List.of(folder, folder.getParent())) {
                if (Files.isRegularFile(near.resolve("site").resolve(PAGE))) {
                    return Optional.of(near.resolve("site"));
                }
            }
            for (Path above = folder; above != null; above = above.getParent()) {
                Path dist = above.resolve("web").resolve("dist");
                if (Files.isRegularFile(dist.resolve(PAGE))) {
                    return Optional.of(dist);
                }
            }
        }
        return Optional.empty();
    }

    private static final String NOT_BUILT = "The browser version of DScribbler hasn't been built. In the repository's "
            + "web folder, run npm ci and then npm run build, then start this again; or give its dist folder with "
            + "--site.";

    /** Whether a DScribbler answers at this address already. */
    static boolean isDScribbler(String url) {
        try {
            HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofMillis(500)).build();
            HttpResponse<String> response = client.send(HttpRequest.newBuilder(URI.create(url + "dscribbler-api/info"))
                    .timeout(Duration.ofSeconds(2)).GET().build(), HttpResponse.BodyHandlers.ofString());
            return response.statusCode() == 200
                    && response.body().contains("\"name\":\"" + DScribblerInfo.NAME + "\"");
        } catch (IOException | IllegalArgumentException e) {
            return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    /** Opens an address in the default browser: Desktop where it can, else the system's own opener. */
    static final class Browser {

        private Browser() {
        }

        static void open(String url) {
            try {
                if (java.awt.Desktop.isDesktopSupported()
                        && java.awt.Desktop.getDesktop().isSupported(java.awt.Desktop.Action.BROWSE)) {
                    java.awt.Desktop.getDesktop().browse(URI.create(url));
                    return;
                }
            } catch (IOException | UnsupportedOperationException | SecurityException e) {
                // Then the system's opener.
            }
            String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
            List<String> command = os.contains("win") ? List.of("rundll32", "url.dll,FileProtocolHandler", url)
                    : os.contains("mac") ? List.of("open", url) : List.of("xdg-open", url);
            try {
                new ProcessBuilder(command).redirectErrorStream(true)
                        .redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
            } catch (IOException e) {
                System.out.println("Couldn't open a browser here. Open " + url);
            }
        }
    }
}
