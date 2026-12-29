package com.dframework.dvisualiser.web;

import com.dframework.core.DFramework;
import com.dframework.core.export.OwnExport;
import com.dframework.core.export.OwnSite;
import com.dframework.core.export.WebBuild;
import com.dframework.core.host.HostedFolder;
import com.dframework.core.host.Hosting;
import com.dframework.core.host.HostingException;
import com.dframework.core.login.LoginException;
import com.dframework.core.login.Logins;
import com.dframework.core.login.OwnerSetting;
import com.dframework.core.login.WebLogin;
import com.dframework.dvisualiser.DVisualiserInfo;
import com.dframework.host.HostedDoor;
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
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.concurrent.Executors;

/**
 * DVisualiser for the web: a server that works graphs out for the browser ({@link GraphApi}) and serves the browser
 * version, built from {@code web/dvisualiser/index.html}. Master Studio's App Decks group starts it in its own process with {@code --open}.
 *
 * <pre>
 * dvisualiser-web [--port 8400] [--network | --proxy] [--site folder] [--open]
 * </pre>
 *
 * <p>Without {@code --network} or {@code --proxy}, only this computer can connect, and there's a login only if someone turned it
 * on. With either, other computers can, there's always a login, and it doesn't start until there's an owner with a password,
 * which {@link OwnerSetting} can give. {@code --proxy} is for a web server on this computer that has the HTTPS.
 *
 * <p>On a cloud host it's started in hosted mode, which takes all its settings from environment variables, not options: see
 * {@link Hosting}.
 *
 * <p>If port 8400 is taken by another DVisualiser, {@code --open} opens that one; if by something else, another free
 * port is used, unless the port was given.
 */
public final class DVisualiserWeb implements AutoCloseable {

    /** The port it serves on, at first: not the D Server's 8000, DFramework Web's 8100, Tracker Three's 8200 nor
     *  DScribbler's 8300. */
    public static final int PORT = 8400;
    /** Where the browser version's own page is, under the site. */
    public static final String PAGE = "dvisualiser/index.html";

    private final HttpServer server;
    private final Optional<Path> site;
    /** Where the users are, in hosted mode. */
    private Optional<HostedFolder> kept = Optional.empty();

    private DVisualiserWeb(HttpServer server, Optional<Path> site) {
        this.server = server;
        this.site = site;
    }

    /** What it was started with. */
    record Options(int port, boolean portGiven, WebLogin.Reach reach, Optional<Path> site, boolean open, Optional<Hosting> hosting) {

        Options(int port, boolean portGiven, WebLogin.Reach reach, Optional<Path> site, boolean open) {
            this(port, portGiven, reach, site, open, Optional.empty());
        }

        /** The same, but in hosted mode, whose settings say the rest. */
        Options hosted(Hosting hosting) {
            return new Options(hosting.port(), true, WebLogin.Reach.HOSTED, site, false, Optional.of(hosting));
        }

        static Options parse(String... args) {
            int port = PORT;
            boolean portGiven = false;
            WebLogin.Reach reach = WebLogin.Reach.LOCAL;
            boolean open = false;
            Path site = null;
            for (int i = 0; i < args.length; i++) {
                String arg = args[i];
                if (arg.equals("--open")) {
                    open = true;
                } else if (arg.equals("--no-open")) {
                    open = false;   // after an export's run.sh, which has --open
                } else if (WebLogin.Reach.option(arg).isPresent()) {
                    reach = WebLogin.Reach.option(arg).get();
                } else if (!arg.equals("--port") && !arg.equals("--site")) {
                    throw new IllegalArgumentException("DVisualiser for the web doesn't know " + arg
                            + ". It takes --port, --network, --proxy, --site, --open and --no-open.");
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
            return new Options(port, portGiven, reach, Optional.ofNullable(site), open);
        }
    }

    public static void main(String[] args) {
        Options options;
        Optional<Hosting> hosting;
        try {
            options = Options.parse(args);
            hosting = Hosting.read(DVisualiserInfo.PROGRAM, System.getenv());
        } catch (IllegalArgumentException | HostingException e) {
            System.err.println(e.getMessage());
            System.exit(2);
            return;
        }
        String url = "http://localhost:" + options.port() + "/";
        if (hosting.isEmpty() && !options.reach().others() && isDVisualiser(url)) {
            System.out.println(DVisualiserInfo.NAME + " is already running at " + url);
            if (options.open()) {
                Browser.open(url);
            }
            return;
        }
        try {
            DVisualiserWeb web = hosting.isPresent() ? host(options, hosting.get(), Clock.systemUTC())
                    : start(options, Clock.systemUTC(), Logins.of(DVisualiserInfo.PROGRAM),
                    OwnerSetting.read(System.getenv()));
            Runtime.getRuntime().addShutdownHook(new Thread(web::close, "dvisualiser-web-shutdown"));
            if (hosting.isPresent()) {
                System.out.println(DVisualiserInfo.NAME + " " + DFramework.version() + " is hosted on port " + web.port() + ", for "
                        + String.join(", ", hosting.get().addresses()) + ". It keeps users in " + web.kept.orElseThrow().folder() + ".");
                return;
            }
            System.out.println(web.site.map(folder -> "Serving " + folder).orElse(NOT_BUILT));
            System.out.println("Open " + web.url() + (options.reach() == WebLogin.Reach.NETWORK
                    ? " (or this computer's address, port " + web.port() + ")" : " (this computer only)") + ". Ctrl+C stops it.");
            if (options.open()) {
                Browser.open(web.url());
            }
        } catch (IOException | LoginException e) {
            System.err.println(DVisualiserInfo.NAME + " for the web can't start: " + e.getMessage());
            System.exit(1);
        }
    }

    /** Starts in hosted mode, with its users in the storage that the settings name. */
    static DVisualiserWeb host(Options options, Hosting hosting, Clock clock) throws IOException, LoginException {
        HostedFolder kept = HostedFolder.open(hosting);
        try {
            DVisualiserWeb web = start(options.hosted(hosting), clock, Logins.of(DVisualiserInfo.PROGRAM, kept.folder()), hosting.owner());
            web.kept = Optional.of(kept);
            return web;
        } catch (IOException | LoginException | RuntimeException e) {
            kept.close();
            throw e;
        }
    }

    /** Starts serving, on the options' port, or on any free one if that's taken and wasn't asked for. */
    static DVisualiserWeb start(Options options, Clock clock, Logins logins, OwnerSetting owner)
            throws IOException, LoginException {
        WebLogin login = options.hosting().isPresent() ? new WebLogin(logins, options.hosting().get(), GraphApi.COOKIE, clock)
                : new WebLogin(logins, options.reach(), owner, GraphApi.COOKIE, clock);
        WebBuild found = OwnSite.find(DVisualiserInfo.PROGRAM, OwnSite.usualStarts(DVisualiserWeb.class));
        Optional<Path> site = options.site().map(Path::toAbsolutePath).or(found::web);
        OwnExport export = OwnExport.onServer(DVisualiserInfo.PROGRAM,
                options.site().isPresent() ? WebBuild.built(site.orElseThrow(), Optional.empty()) : found);
        InetAddress here = options.reach().listensHere() ? InetAddress.getLoopbackAddress() : null;   // null is every address
        if (options.hosting().isPresent()) {
            HostedDoor.prepare();
        }
        HttpServer server;
        try {
            server = HttpServer.create(new InetSocketAddress(here, options.port()), 0);
        } catch (BindException taken) {
            if (options.portGiven()) {
                throw new BindException("Port " + options.port() + " is in use. Choose another with " + (options.hosting().isPresent() ? Hosting.PORT : "--port") + ".");
            }
            server = HttpServer.create(new InetSocketAddress(here, 0), 0);
        }
        var api = server.createContext(GraphApi.PATH, new GraphApi(login, export));
        var files = site.isPresent() ? server.createContext("/", SimpleFileServer.createFileHandler(site.get()))
                : server.createContext("/", exchange -> {
                    try (exchange) {
                        byte[] page = ("<!DOCTYPE html><meta charset=utf-8><title>" + DVisualiserInfo.NAME + "</title>"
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
                    exchange.getResponseHeaders().set("Location", "/dvisualiser/");
                    exchange.sendResponseHeaders(302, -1);
                    exchange.close();
                    return;
                }
                chain.doFilter(exchange);
            }

            @Override
            public String description() {
                return "Safety headers, and / goes to DVisualiser";
            }
        });
        if (options.hosting().isPresent()) {
            HostedDoor.on(server, options.hosting().get(), GraphApi::needsRoom, api, files);
        }
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        server.start();
        return new DVisualiserWeb(server, site);
    }

    public int port() {
        return server.getAddress().getPort();
    }

    public String url() {
        return "http://localhost:" + port() + "/";
    }

    @Override
    public void close() {
        server.stop(0);
        kept.ifPresent(HostedFolder::close);
    }

    private static final String NOT_BUILT = "The browser version of DVisualiser hasn't been built. In the repository's "
            + "web folder, run npm ci and then npm run build, then start this again; or give its dist folder with "
            + "--site.";

    /** Whether a DVisualiser answers at this address already. */
    static boolean isDVisualiser(String url) {
        try {
            HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofMillis(500)).build();
            HttpResponse<String> response = client.send(HttpRequest.newBuilder(URI.create(url + "dvisualiser-api/info"))
                    .timeout(Duration.ofSeconds(2)).GET().build(), HttpResponse.BodyHandlers.ofString());
            return response.statusCode() == 200
                    && response.body().contains("\"name\":\"" + DVisualiserInfo.NAME + "\"");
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
