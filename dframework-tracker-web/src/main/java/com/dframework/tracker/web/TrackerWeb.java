package com.dframework.tracker.web;

import com.dframework.core.export.OwnExport;
import com.dframework.core.export.OwnSite;
import com.dframework.core.export.WebBuild;
import com.dframework.core.host.HostedFolder;
import com.dframework.core.host.Hosting;
import com.dframework.core.host.HostingException;
import com.dframework.core.login.LoginException;
import com.dframework.core.login.OwnerSetting;
import com.dframework.core.login.WebLogin;
import com.dframework.host.HostedDoor;
import com.dframework.tracker.Tracker;
import com.dframework.tracker.TrackerInfo;
import com.dframework.tracker.TrackerSettings;
import com.dframework.tracker.data.SqliteConnector;
import com.dframework.tracker.report.Reports;
import com.sun.net.httpserver.Filter;
import com.sun.net.httpserver.HttpServer;
import com.sun.net.httpserver.SimpleFileServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.BindException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.sql.SQLException;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Supplier;
import java.util.concurrent.Executors;

/**
 * Tracker Three for the web: a server that answers Tracker Three's API ({@link TrackerApi}) and serves its browser
 * version, built from {@code web/tracker/index.html}. It runs on its own, so it can be put on a server, and the
 * demos' App Decks group starts it in its own process with {@code --open}.
 *
 * <pre>
 * tracker-three-web [--port 8200] [--network | --proxy] [--site folder] [--database file] [--applet deck.json] [--open] [--no-open]
 * </pre>
 *
 * <p>On a cloud host it's started in hosted mode, which takes all its settings from environment variables, not options: see
 * {@link Hosting}.
 *
 * <ul>
 *   <li>{@code --port}: the port, 8200 at first. If it's taken by another Tracker Three, {@code --open} opens that
 *       one; if it's taken by something else, another free port is used, unless the port was given.</li>
 *   <li>{@code --network}: listen on every network interface, for a server. Without it only this computer can
 *       connect. It doesn't start until someone who can add users has a password, which {@link OwnerSetting} can give.</li>
 *   <li>{@code --proxy}: the same rules, but listen to this computer only, for a web server on it that has the HTTPS.</li>
 *   <li>{@code --site}: the built browser version: {@code web/dist}, which holds {@code tracker/index.html}. Without
 *       it, a {@code site} folder beside the jars is used, as in the download, or {@code web/dist} above where it
 *       started, as in the repository.</li>
 *   <li>{@code --database}: the SQLite file. Without it, the one Tracker Three's settings name, as on the desktop.</li>
 *   <li>{@code --applet}: another App Deck file for the bar, as the Meta Creator's test run gives the desktop one.</li>
 *   <li>{@code --open}: open it in the browser once it's ready. {@code --no-open} after it takes it back.</li>
 * </ul>
 */
public final class TrackerWeb implements AutoCloseable {

    /** The port it serves on, at first: not the D Server's 8000 nor DFramework Web's 8100. */
    public static final int PORT = 8200;
    /** Where the browser version's own page is, under the site. */
    public static final String PAGE = "tracker/index.html";

    private final HttpServer server;
    private final TrackerApi api;
    private final Optional<Path> site;
    /** Where the database and settings are, in hosted mode. */
    private Optional<HostedFolder> kept = Optional.empty();

    private TrackerWeb(HttpServer server, TrackerApi api, Optional<Path> site) {
        this.server = server;
        this.api = api;
        this.site = site;
    }

    /** What it was started with. */
    record Options(int port, boolean portGiven, WebLogin.Reach reach, Optional<Path> site, Optional<Path> database,
            Optional<Path> deck, boolean open, Optional<Hosting> hosting) {

        Options(int port, boolean portGiven, WebLogin.Reach reach, Optional<Path> site, Optional<Path> database,
                Optional<Path> deck, boolean open) {
            this(port, portGiven, reach, site, database, deck, open, Optional.empty());
        }

        /** The same, but in hosted mode, whose settings say the rest. */
        Options hosted(Hosting hosting) {
            return new Options(hosting.port(), true, WebLogin.Reach.HOSTED, site, Optional.empty(), deck, false, Optional.of(hosting));
        }

        static Options parse(String... args) {
            int port = PORT;
            boolean portGiven = false;
            WebLogin.Reach reach = WebLogin.Reach.LOCAL;
            boolean open = false;
            Path site = null;
            Path database = null;
            Path deck = null;
            for (int i = 0; i < args.length; i++) {
                String arg = args[i];
                switch (arg) {
                    case "--network", "--proxy" -> reach = WebLogin.Reach.option(arg).orElseThrow();
                    case "--open" -> open = true;
                    case "--no-open" -> open = false;   // after an export's run.sh, which has --open
                    case "--port", "--site", "--database", "--applet" -> {
                        if (i + 1 >= args.length) {
                            throw new IllegalArgumentException(arg + " needs a value after it.");
                        }
                        String value = args[++i];
                        switch (arg) {
                            case "--port" -> {
                                try {
                                    port = Integer.parseInt(value);
                                } catch (NumberFormatException e) {
                                    throw new IllegalArgumentException("The port must be a number: " + value);
                                }
                                if (port < 0 || port > 65_535) {
                                    throw new IllegalArgumentException("The port must be 0 to 65535: " + value);
                                }
                                portGiven = true;
                            }
                            case "--site" -> site = Path.of(value);
                            case "--database" -> database = Path.of(value);
                            default -> deck = Path.of(value);
                        }
                    }
                    default -> throw new IllegalArgumentException("Tracker Three for the web doesn't know " + arg
                            + ". It takes --port, --network, --proxy, --site, --database, --applet, --open and --no-open.");
                }
            }
            return new Options(port, portGiven, reach, Optional.ofNullable(site), Optional.ofNullable(database),
                    Optional.ofNullable(deck), open);
        }
    }

    public static void main(String[] args) {
        Options options;
        Optional<Hosting> hosting;
        try {
            options = Options.parse(args);
            hosting = Hosting.read(TrackerInfo.PROGRAM, System.getenv());
        } catch (IllegalArgumentException | HostingException e) {
            System.err.println(e.getMessage());
            System.exit(2);
            return;
        }
        String url = "http://localhost:" + options.port() + "/";
        if (hosting.isEmpty() && !options.reach().others() && isTracker(url)) {
            System.out.println(TrackerInfo.NAME + " is already running at " + url);
            if (options.open()) {
                Browser.open(url);
            }
            return;
        }
        try {
            if (hosting.isPresent()) {
                Reports.warmUp();
                TrackerWeb web = host(options, hosting.get(), TrackerSettings::forThisUser, Clock.systemDefaultZone());
                Runtime.getRuntime().addShutdownHook(new Thread(web::close, "tracker-three-web-shutdown"));
                System.out.println(TrackerInfo.nameAndVersion() + " is hosted on port " + web.port() + ", for "
                        + String.join(", ", hosting.get().addresses()) + ". It keeps its database in "
                        + web.kept.orElseThrow().folder() + ".");
                return;
            }
            Tracker tracker = options.database().isPresent()
                    ? Tracker.open(new SqliteConnector(options.database().get()), TrackerSettings.forThisUser(),
                            Clock.systemDefaultZone())
                    : Tracker.get();
            Reports.warmUp();
            TrackerWeb web = start(tracker, options, Clock.systemDefaultZone(), OwnerSetting.read(System.getenv()));
            Runtime.getRuntime().addShutdownHook(new Thread(() -> {
                tracker.closing();
                web.close();
            }, "tracker-three-web-shutdown"));
            System.out.println(TrackerInfo.nameAndVersion() + " for the web, on " + tracker.store().connector().describe());
            System.out.println(web.site.map(folder -> "Serving " + folder).orElse(notBuilt()));
            System.out.println("Open " + web.url() + (options.reach() == WebLogin.Reach.NETWORK ? " (or this computer's address, port "
                    + web.port() + ")" : ""));
            if (options.open()) {
                Browser.open(web.url());
            }
        } catch (Exception e) {
            System.err.println(TrackerInfo.NAME + " for the web can't start: " + PageState.why(e));
            System.exit(1);
        }
    }

    /** The database's name, in the storage of a cloud host. It's the same as in the home folder. */
    static final String DATABASE = "tracker-three.db";

    /** Starts in hosted mode, with its database and settings in the storage that the settings name. */
    static TrackerWeb host(Options options, Hosting hosting, Supplier<TrackerSettings> settings, Clock clock)
            throws IOException, SQLException, LoginException {
        HostedFolder kept = HostedFolder.open(hosting);
        try {
            // Tracker Three's settings, such as its colours, are Java Preferences, which are in the home folder at first.
            System.setProperty("java.util.prefs.userRoot", kept.folder().toString());
            Tracker tracker = Tracker.open(new SqliteConnector(kept.folder().resolve(DATABASE)), settings.get(), clock);
            TrackerWeb web = start(tracker, options.hosted(hosting), clock, hosting.owner());
            web.kept = Optional.of(kept);
            return web;
        } catch (IOException | SQLException | LoginException | RuntimeException e) {
            kept.close();
            throw e;
        }
    }

    /** Starts serving, on the options' port, or on any free one if that's taken and wasn't asked for. */
    static TrackerWeb start(Tracker tracker, Options options, Clock clock, OwnerSetting owner)
            throws IOException, SQLException, LoginException {
        if (options.hosting().isPresent()) {
            tracker.store().readyForHosting(owner);
        } else if (options.reach().others()) {
            tracker.store().readyForOthers(owner);
        }
        WebBuild found = OwnSite.find(TrackerInfo.PROGRAM, OwnSite.usualStarts(TrackerWeb.class));
        Optional<Path> site = options.site().map(Path::toAbsolutePath).or(found::web);
        OwnExport export = OwnExport.onServer(TrackerInfo.PROGRAM,
                options.site().isPresent() ? WebBuild.built(site.orElseThrow(), Optional.empty()) : found);
        TrackerApi api = new TrackerApi(tracker, options.deck().orElse(null), options.reach(), options.hosting(), clock, export);
        InetAddress address = options.reach().listensHere() ? InetAddress.getLoopbackAddress() : null;
        if (options.hosting().isPresent()) {
            HostedDoor.prepare();
        }
        HttpServer server;
        try {
            server = HttpServer.create(socket(address, options.port()), 0);
        } catch (BindException taken) {
            if (options.portGiven()) {
                throw new BindException("Port " + options.port() + " is in use. Choose another with " + (options.hosting().isPresent() ? Hosting.PORT : "--port") + ".");
            }
            server = HttpServer.create(socket(address, 0), 0);
        }
        var asked = server.createContext(TrackerApi.PATH, api);
        var files = site.isPresent() ? server.createContext("/", SimpleFileServer.createFileHandler(site.get()))
                : server.createContext("/", exchange -> {
                    try (exchange) {
                        byte[] page = ("<!DOCTYPE html><meta charset=utf-8><title>" + TrackerInfo.NAME + "</title>"
                                + "<p>" + notBuilt() + "</p>").getBytes(StandardCharsets.UTF_8);
                        exchange.getResponseHeaders().set("Content-Type", "text/html; charset=utf-8");
                        exchange.sendResponseHeaders(503, page.length);
                        try (OutputStream out = exchange.getResponseBody()) {
                            out.write(page);
                        }
                    }
                });
        // The top of the site is Tracker Three, not DFramework Web, whose page is beside it in web/dist.
        files.getFilters().add(new Filter() {
            @Override
            public void doFilter(com.sun.net.httpserver.HttpExchange exchange, Chain chain) throws IOException {
                exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
                exchange.getResponseHeaders().set("X-Frame-Options", "DENY");
                exchange.getResponseHeaders().set("Referrer-Policy", "same-origin");
                if (exchange.getRequestURI().getPath().equals("/") && site.isPresent()) {
                    exchange.getResponseHeaders().set("Location", "/tracker/");
                    exchange.sendResponseHeaders(302, -1);
                    exchange.close();
                    return;
                }
                chain.doFilter(exchange);
            }

            @Override
            public String description() {
                return "Safety headers, and / goes to Tracker Three";
            }
        });
        if (options.hosting().isPresent()) {
            HostedDoor.on(server, options.hosting().get(), TrackerApi::needsRoom, asked, files);
        }
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        server.start();
        return new TrackerWeb(server, api, site);
    }

    private static InetSocketAddress socket(InetAddress address, int port) {
        return address == null ? new InetSocketAddress(port) : new InetSocketAddress(address, port);
    }

    public int port() {
        return server.getAddress().getPort();
    }

    public String url() {
        return "http://localhost:" + port() + "/";
    }

    TrackerApi api() {
        return api;
    }

    @Override
    public void close() {
        server.stop(0);
        kept.ifPresent(HostedFolder::close);
    }

    private static String notBuilt() {
        return "The browser version of Tracker Three hasn't been built. In the repository's web folder, run npm ci "
                + "and then npm run build, then start this again; or give its dist folder with --site.";
    }

    /** Whether a Tracker Three answers at this address already. */
    static boolean isTracker(String url) {
        try {
            HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofMillis(500)).build();
            HttpResponse<String> response = client.send(HttpRequest.newBuilder(URI.create(url + "tracker-api/info"))
                    .timeout(Duration.ofSeconds(2)).GET().build(), HttpResponse.BodyHandlers.ofString());
            return response.statusCode() == 200 && response.body().contains("\"name\":\"" + TrackerInfo.NAME + "\"");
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
