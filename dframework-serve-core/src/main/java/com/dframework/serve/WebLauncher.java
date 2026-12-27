package com.dframework.serve;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.BindException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

import com.dframework.core.export.WebBuild;
import com.sun.net.httpserver.HttpHandler;

/**
 * Opens DFramework Web, the browser version in the repository's {@code web/} folder, from the desktop demos'
 * <em>Web</em> group. It finds the built app in {@code web/dist}, serves it on this computer with the D Server's
 * engine, and leaves the screens to open the browser with {@link Browser}.
 *
 * <pre>{@code
 * WebLauncher launcher = new WebLauncher();
 * if (WebLauncher.find(WebLauncher.usualStarts(DemoApp.class)) instanceof WebLauncher.Built built) {
 *     Browser.open(launcher.start(built.dist()));
 * }
 * launcher.stop();
 * }</pre>
 *
 * <p>It always serves on {@link #PORT} if it can, because the browser keeps the web app's choices (theme, icon
 * set) for each address: the same address each time keeps them. If that port is taken, any free one is used.
 */
public final class WebLauncher implements AutoCloseable {

    /** The port it serves on when it's free: not the D Server's usual 8000, so the two can run side by side. */
    public static final int PORT = 8100;

    /** What the demos' Web group is called, and its one screen. */
    public static final String GROUP = "Web";
    public static final String TITLE = "DFramework Web";

    public static final String INTRO = "The browser version of DFramework: the same Outlook bar, breadcrumbs, "
            + "command palette, themes, toasts and Erin's icons, built with React. Master Studio serves it on this "
            + "computer only, and opens it in your browser.";

    /** What was found: where the built app is, or why there isn't one. */
    public sealed interface Found permits Built, NotBuilt, Missing {
        /** A line saying where things stand. */
        String status();
    }

    /**
     * The app is built, in {@code dist}.
     *
     * @param changed a file that changed after the build, such as {@code web/src/App.tsx} after a {@code git pull},
     *                or empty if the build is up to date. It can still be opened, but it's the old version.
     */
    public record Built(Path dist, Optional<Path> changed) implements Found {

        /** A build that's up to date. */
        public Built(Path dist) {
            this(dist, Optional.empty());
        }

        @Override
        public String status() {
            return "Ready to open, from " + dist + "." + outOfDate().map(note -> " " + note).orElse("");
        }

        /** What to say when the build is older than its sources, or empty when it's up to date. */
        public Optional<String> outOfDate() {
            return changed.map(file -> "But it was built before the latest changes (" + file.getFileName()
                    + " is newer), so it's the old version. To update it, run npm run build in "
                    + dist.getParent() + ", then press Look again.");
        }
    }

    /** The web folder is there, but hasn't been built. */
    public record NotBuilt(Path web) implements Found {
        @Override
        public String status() {
            return "DFramework Web hasn't been built yet. In a terminal, in " + web + ", run npm ci and then "
                    + "npm run build (see its README.md). Then press Look again.";
        }
    }

    /** There's no web folder above anywhere it looked. */
    public record Missing(List<Path> looked) implements Found {
        @Override
        public String status() {
            return "DFramework Web isn't in this copy: there's no web folder with a package.json above "
                    + String.join(" or ", looked.stream().map(Path::toString).toList()) + ".";
        }
    }

    /**
     * Where the build is, for the Meta Creator's Export App Deck (its Condensed Web Zip), found as the Web screen
     * finds it, with the same check that it's up to date.
     *
     * @param main the demo's main class, to look above where it was started from
     */
    public static WebBuild forExport(Class<?> main) {
        return switch (find(usualStarts(main))) {
            case Built built -> WebBuild.built(built.dist().getParent(), built.changed().map(file ->
                    "But it was built before the latest changes (" + file.getFileName() + " is newer), so it's the old "
                            + "version. To update it, run npm run build in " + built.dist().getParent() + "."));
            case NotBuilt notBuilt -> WebBuild.notThere("DFramework Web hasn't been built yet. In a terminal, in "
                    + notBuilt.web() + ", run npm ci and then npm run build (see its README.md). Then choose it again.");
            case Missing missing -> WebBuild.notThere(missing.status());
        };
    }

    /**
     * Where DFramework Web's local API lives, beside the app's files. The web app asks for it with a relative
     * address ({@code ./dframework-api/status}), and on any other server finds nothing there.
     */
    public static final String API_PATH = "/dframework-api/";

    private final HttpHandler api;
    private DServer server;

    /** A launcher serving the app's files only: {@link #start} serves them. */
    public WebLauncher() {
        this(null);
    }

    /**
     * A launcher that also answers {@link #API_PATH} with {@code api}, such as the demos' DNS Dig endpoint
     * ({@code com.dframework.webapi.WebApi}). That handler checks its own requests.
     *
     * @param api the handler for {@link #API_PATH}, or {@code null} for none
     */
    public WebLauncher(HttpHandler api) {
        this.api = api;
    }

    /** Whether this launcher serves a local API as well as the files. */
    public boolean hasApi() {
        return api != null;
    }

    /**
     * Where to look from: the folder the program started in, and the folder of the jar or classes {@code main}
     * came from. A demo run with Gradle starts in its own folder; an installed one can start anywhere, but its jars
     * are still inside the repository.
     */
    public static List<Path> usualStarts(Class<?> main) {
        List<Path> starts = new ArrayList<>();
        starts.add(Path.of(System.getProperty("user.dir")).toAbsolutePath());
        try {
            var source = main.getProtectionDomain().getCodeSource();
            if (source != null && "file".equals(source.getLocation().getProtocol())) {
                starts.add(Path.of(source.getLocation().toURI()).toAbsolutePath());
            }
        } catch (URISyntaxException | SecurityException | IllegalArgumentException unusual) {
            // Then the starting folder alone will have to do.
        }
        return starts;
    }

    /**
     * Looks in each of {@code starts} and the folders above it for {@code web/package.json}, the web app's own
     * file, and then for {@code web/dist/index.html}, what building it makes.
     */
    public static Found find(List<Path> starts) {
        Path notBuilt = null;
        for (Path start : starts) {
            for (Path folder = start; folder != null; folder = folder.getParent()) {
                Path web = folder.resolve("web");
                if (Files.isRegularFile(web.resolve("package.json"))) {
                    if (Files.isRegularFile(web.resolve("dist").resolve("index.html"))) {
                        return new Built(web.resolve("dist"), changedSinceBuilt(web));
                    }
                    notBuilt = notBuilt == null ? web : notBuilt;
                }
            }
        }
        return notBuilt != null ? new NotBuilt(notBuilt) : new Missing(List.copyOf(starts));
    }

    /**
     * What the build is made from, in {@code web}: the app's own files, the version beside it, and the tutorials'
     * files, which the build reads from the desktop's engines: Special Relativity's and Escape Velocity's
     * backgrounds, Spring and Spring Boot's tour and background, and Orbits', General Relativity's and How a
     * Processor Works' backgrounds.
     */
    private static final List<String> SOURCES = List.of(
            "src", "scripts", "index.html", "package.json", "package-lock.json", "vite.config.ts", "tsconfig.json",
            "../gradle.properties",
            "../dframework-relativity-core/src/main/resources/com/dframework/relativity/background.txt",
            "../dframework-escape-core/src/main/resources/com/dframework/escape/background.txt",
            "../dframework-spring-core/src/main/resources/com/dframework/spring/tour.txt",
            "../dframework-spring-core/src/main/resources/com/dframework/spring/background.txt",
            "../dframework-orbits-core/src/main/resources/com/dframework/orbits/background.txt",
            "../dframework-gravity-core/src/main/resources/com/dframework/gravity/background.txt",
            "../dframework-processor-core/src/main/resources/com/dframework/processor/background.txt");

    /**
     * A source of the build in {@code web} that changed after {@code web/dist/index.html} was written, or empty.
     * A {@code git pull} that brings new web code gives the files it changes the time of the pull, so they're
     * newer than an earlier build. Unreadable files are passed over: this is a hint, not a check.
     */
    static Optional<Path> changedSinceBuilt(Path web) {
        try {
            FileTime built = Files.getLastModifiedTime(web.resolve("dist").resolve("index.html"));
            for (String name : SOURCES) {
                Path source = web.resolve(name).normalize();
                if (!Files.exists(source)) {
                    continue;
                }
                try (Stream<Path> files = Files.walk(source)) {
                    Optional<Path> newer = files.filter(Files::isRegularFile)
                            .filter(file -> modified(file).compareTo(built) > 0)
                            .findFirst();
                    if (newer.isPresent()) {
                        return newer;
                    }
                }
            }
        } catch (IOException | UncheckedIOException unreadable) {
            // Then say nothing about it.
        }
        return Optional.empty();
    }

    private static FileTime modified(Path file) {
        try {
            return Files.getLastModifiedTime(file);
        } catch (IOException e) {
            return FileTime.fromMillis(0);
        }
    }

    /**
     * Serves {@code dist} on this computer, unless it's being served already.
     *
     * @return the address to open, such as {@code http://127.0.0.1:8100/}
     * @throws IOException if it can't be served on any port
     */
    public synchronized String start(Path dist) throws IOException {
        if (server != null && server.isRunning() && server.folder().equals(dist.toAbsolutePath())) {
            return server.url();
        }
        stop();
        Map<String, HttpHandler> extra = api == null ? Map.of() : Map.of(API_PATH, api);
        try {
            server = DServer.start(new ServeOptions(dist.toString(), PORT, false), request -> { }, extra);
        } catch (BindException taken) {
            server = DServer.start(new ServeOptions(dist.toString(), 0, false), request -> { }, extra);   // any free port
        }
        return server.url();
    }

    /** The address being served, if it is. */
    public synchronized Optional<String> url() {
        return server != null && server.isRunning() ? Optional.of(server.url()) : Optional.empty();
    }

    /** How many requests it has answered since it started, or 0. */
    public synchronized int requests() {
        return server == null ? 0 : server.requestCount();
    }

    /** Stops serving, if it is. */
    public synchronized void stop() {
        if (server != null) {
            server.stop();
            server = null;
        }
    }

    @Override
    public void close() {
        stop();
    }
}
