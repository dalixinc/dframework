package com.dframework.dpaint.exported;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.dframework.core.export.OwnProgram;
import com.dframework.core.host.Hosting;
import com.dframework.core.host.HostingException;
import com.dframework.core.json.Json;
import com.dframework.core.login.OwnerSetting;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/** What every App Deck's web version must do in hosted mode, each tested with its own server, as a host's proxy would ask it. */
public final class HostedCheck {

    public static final String ADDRESS = "deck.example.com";
    public static final String OWNER = "Dana";
    public static final String PASSWORD = "correct horse";

    private final OwnProgram program;
    private final String api;
    private final String header;
    private final String work;
    private final Path data;
    private final Starter starter;
    private final Entrance entrance;

    /** Starts the App Deck's server in hosted mode. */
    @FunctionalInterface
    public interface Starter {
        AutoCloseable start(Hosting hosting) throws Exception;
    }

    /** How a name and password are sent to log in. */
    @FunctionalInterface
    public interface Entrance {
        Answer logIn(Visitor visitor, String name, String password) throws Exception;
    }

    /** Gives someone else a login, with the same password, and says their name. */
    @FunctionalInterface
    public interface Newcomer {
        String add(Visitor owner) throws Exception;
    }

    /** As the owner does it in the Login window. */
    public static final Newcomer SAM = owner -> {
        assertThat(owner.post("login", Map.of("button", "add", "typed", Map.of("added", "Sam", "level", "User", "first", PASSWORD,
                "firstAgain", PASSWORD))).text()).contains("Sam can log in.");
        return "Sam";
    };

    /**
     * @param api    such as {@code dpaint-api/}
     * @param header the one its changes need
     * @param work   something it answers with a 401 for those who aren't logged in, with a GET
     * @param data   a folder for its storage
     */
    public HostedCheck(OwnProgram program, String api, String header, String work, Path data, Starter starter) {
        this(program, api, header, work, data, starter, (visitor, name, password) ->
                visitor.post("login", Map.of("button", "in", "typed", Map.of("name", name, "password", password))));
    }

    /** With a login of its own. */
    public HostedCheck(OwnProgram program, String api, String header, String work, Path data, Starter starter, Entrance entrance) {
        this.program = program;
        this.api = api;
        this.header = header;
        this.work = work;
        this.data = data;
        this.starter = starter;
        this.entrance = entrance;
    }

    /** An answer, as it came. */
    public record Answer(int status, Map<String, String> headers, String text) {

        public Map<?, ?> json() {
            try {
                return (Map<?, ?>) Json.parse(text);
            } catch (Exception e) {
                throw new AssertionError(status + " " + text, e);
            }
        }
    }

    /** A browser on another computer, through the host's proxy. */
    public final class Visitor {
        private final int port;
        private final String from;
        private String cookie = "";

        private Visitor(int port, String from) {
            this.port = port;
            this.from = from;
        }

        public String cookie() {
            return cookie;
        }

        public Answer get(String route) throws IOException {
            return ask("GET", api + route, "");
        }

        public Answer post(String route, Map<String, ?> body) throws IOException {
            return ask("POST", api + route, Json.write(body));
        }

        private Answer ask(String method, String path, String body) throws IOException {
            Answer answer = raw(port, method, "/" + path, List.of("Host: " + ADDRESS, "X-Forwarded-Proto: https", "X-Forwarded-For: " + from,
                    header + ": tab", "Cookie: " + cookie), body.getBytes(StandardCharsets.UTF_8));
            String set = answer.headers().get("set-cookie");
            if (set != null) {
                assertThat(set).contains("HttpOnly", "SameSite=Strict", "; Secure");
                cookie = set.split(";", 2)[0];
            }
            return answer;
        }

        public Answer logIn(String name, String password) throws Exception {
            return entrance.logIn(this, name, password);
        }

        /** Whether they're let in as far as the work. */
        public boolean mayWork() throws IOException {
            return get(work).status() != 401;
        }

        /** Logs in as the owner. */
        public Visitor in() throws Exception {
            logIn(OWNER, PASSWORD);
            assertThat(mayWork()).as("logged in").isTrue();
            return this;
        }
    }

    /** Asks with exactly these headers, some of which Java's own client won't send. */
    public static Answer raw(int port, String method, String path, List<String> headers, byte[] body) throws IOException {
        try (Socket socket = new Socket("localhost", port)) {
            socket.setSoTimeout(30_000);
            ByteArrayOutputStream asked = new ByteArrayOutputStream();
            asked.writeBytes((method + " " + path + " HTTP/1.1\r\n" + String.join("\r\n", headers) + "\r\nConnection: close\r\n"
                    + (method.equals("GET") ? "" : "Content-Length: " + body.length + "\r\n") + "\r\n").getBytes(StandardCharsets.UTF_8));
            asked.writeBytes(body);
            asked.writeTo(socket.getOutputStream());
            String all = new String(socket.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            String[] parts = all.split("\r\n\r\n", 2);
            String[] lines = parts[0].split("\r\n");
            Map<String, String> answered = new HashMap<>();
            for (int i = 1; i < lines.length; i++) {
                String[] pair = lines[i].split(":", 2);
                answered.put(pair[0].toLowerCase(Locale.ROOT), pair[1].strip());
            }
            return new Answer(Integer.parseInt(lines[0].split(" ")[1]), answered, parts.length > 1 ? parts[1] : "");
        }
    }

    /** Settings that work, on a free port. */
    public Map<String, String> settings() throws IOException {
        Map<String, String> settings = new HashMap<>(Map.of(Hosting.HOSTED, "yes", Hosting.ADDRESSES, "https://" + ADDRESS + "/",
                OwnerSetting.NAME, OWNER, OwnerSetting.PASSWORD, PASSWORD, Hosting.DATA, data.toAbsolutePath().toString()));
        try (ServerSocket free = new ServerSocket(0)) {
            settings.put(Hosting.PORT, String.valueOf(free.getLocalPort()));
        }
        return settings;
    }

    public Hosting hosting(Map<String, String> settings) throws HostingException {
        return Hosting.read(program, settings).orElseThrow();
    }

    private Visitor visitor(Hosting hosting, String from) {
        return new Visitor(hosting.port(), from);
    }

    /** Someone at an address of their own. */
    public Visitor visitor(Hosting hosting) {
        return visitor(hosting, "203.0.113.7");
    }

    /** Without the owner, the address or lasting storage, or beside another copy, it doesn't start, and says why. */
    public void refusesToStart() throws Exception {
        assertThat(Hosting.read(program, Map.of())).as("off unless it's turned on").isEmpty();
        assertThatThrownBy(() -> Hosting.read(program, Map.of(Hosting.HOSTED, "yes"))).isInstanceOf(HostingException.class)
                .hasMessageContainingAll(Hosting.PORT, Hosting.ADDRESSES, OwnerSetting.NAME, OwnerSetting.PASSWORD, Hosting.DATA);
        for (String needed : List.of(OwnerSetting.NAME, OwnerSetting.PASSWORD)) {
            Map<String, String> settings = settings();
            settings.remove(needed);
            assertThatThrownBy(() -> hosting(settings)).hasMessageContaining(needed);
        }
        Map<String, String> nowhere = settings();
        nowhere.put(Hosting.DATA, data.resolve("not-there").toAbsolutePath().toString());
        assertThatThrownBy(() -> starter.start(hosting(nowhere))).isInstanceOf(HostingException.class).hasMessageContaining("Attach lasting storage");
        assertThat(data.resolve("not-there")).doesNotExist();
        Files.createDirectories(data);
        Files.writeString(data.resolve("a-file"), "");
        Map<String, String> file = settings();
        file.put(Hosting.DATA, data.resolve("a-file").toAbsolutePath().toString());
        assertThatThrownBy(() -> starter.start(hosting(file))).isInstanceOf(HostingException.class);
        try (AutoCloseable first = starter.start(hosting(settings()))) {
            assertThat(first).isNotNull();
            assertThatThrownBy(() -> starter.start(hosting(settings()))).isInstanceOf(HostingException.class).hasMessageContaining("Another copy");
        }
    }

    /** Only its own web address, over HTTPS, and only for those who log in. The health check is for anyone, and says nothing. */
    public void answersOnlyThoseItShould() throws Exception {
        Files.createDirectories(data);
        Hosting hosting = hosting(settings());
        try (AutoCloseable server = starter.start(hosting)) {
            assertThat(server).isNotNull();
            int port = hosting.port();
            for (String host : List.of("elsewhere.example", "localhost", "127.0.0.1:" + port, ADDRESS + ".elsewhere.example")) {
                for (String path : List.of("/", "/" + api + "info", "/" + api + work, "/" + program.web().orElseThrow().page() + "/")) {
                    Answer no = raw(port, "GET", path, List.of("Host: " + host), new byte[0]);
                    assertThat(no.status()).as(host + " " + path).isEqualTo(421);
                    assertThat(no.text()).doesNotContain(program.name());
                }
                Answer health = raw(port, "GET", Hosting.HEALTH, List.of("Host: " + host), new byte[0]);
                assertThat(health.status()).isEqualTo(200);
                assertThat(health.text()).isEqualTo("OK\n");
                assertThat(health.headers().keySet()).containsExactlyInAnyOrder("date", "content-type", "cache-control", "content-length");
            }
            assertThat(raw(port, "GET", Hosting.HEALTH + "/more", List.of("Host: x"), new byte[0]).status()).isEqualTo(404);

            Answer plain = raw(port, "GET", "/" + api + "info?a=b", List.of("Host: " + ADDRESS, "X-Forwarded-Proto: http"), new byte[0]);
            assertThat(plain.status()).isEqualTo(308);
            assertThat(plain.headers().get("location")).isEqualTo("https://" + ADDRESS + "/" + api + "info?a=b");
            assertThat(raw(port, "POST", "/" + api + "login", List.of("Host: " + ADDRESS, "X-Forwarded-Proto: http", header + ": tab"),
                    "{}".getBytes(StandardCharsets.UTF_8)).status()).isEqualTo(403);

            Visitor visitor = visitor(hosting);
            assertThat(visitor.get("info").status()).isEqualTo(200);
            assertThat(visitor.mayWork()).as("no login").isFalse();
            assertThat(visitor.get("export").status()).as("no login").isEqualTo(401);
            visitor.in();
            Answer export = visitor.get("export");
            assertThat(export.status()).as("not even for the owner").isEqualTo(403);
            assertThat(export.text()).contains("isn't offered here");
            assertThat(visitor.post("export?kind=WEB", Map.of()).status()).isEqualTo(403);
        }
    }

    /** Wrong passwords make the visitor who typed them wait, and nobody else, whatever address they make up. */
    public void waitsForEachVisitor() throws Exception {
        Files.createDirectories(data);
        Hosting hosting = hosting(settings());
        try (AutoCloseable server = starter.start(hosting)) {
            assertThat(server).isNotNull();
            for (int i = 0; i < 5; i++) {
                assertThat(visitor(hosting, "198.51.100." + i + ", 203.0.113.7").logIn(OWNER, "not it at all").text()).contains("don't match");
            }
            assertThat(visitor(hosting, "10.9.8.7, 203.0.113.7").logIn(OWNER, PASSWORD).text()).contains("Too many wrong logins");
            // Sent as a header of its own, before the proxy's.
            assertThat(entrance.logIn(new Visitor(hosting.port(), "10.9.8.7\r\nX-Forwarded-For: 203.0.113.7"), OWNER, PASSWORD).text())
                    .contains("Too many wrong logins");
            visitor(hosting, "203.0.113.8").in();
        }
    }

    /** What's too large, or more people than there's room for, is turned away, and it says so. */
    public void saysWhenALimitIsReached(Optional<Newcomer> newcomer) throws Exception {
        Files.createDirectories(data);
        Map<String, String> settings = settings();
        settings.put(Hosting.MOST_UPLOAD, "1");
        settings.put(Hosting.MOST_PEOPLE, "1");
        Hosting hosting = hosting(settings);
        try (AutoCloseable server = starter.start(hosting)) {
            assertThat(server).isNotNull();
            Visitor owner = visitor(hosting).in();
            Answer large = owner.post("anything", Map.of("text", "x".repeat(3 << 20)));
            assertThat(large.status()).isEqualTo(413);
            assertThat(large.json().get("error")).isEqualTo("That's too large. The most that " + program.name() + "'s settings allow here is 1 MB.");
            assertThat(owner.mayWork()).as("still in").isTrue();
            if (newcomer.isPresent()) {
                String name = newcomer.get().add(owner);
                Visitor other = visitor(hosting);
                assertThat(other.logIn(name, PASSWORD).text()).contains("as many people logged in as its settings allow");
                assertThat(other.mayWork()).isFalse();
            }
            visitor(hosting).in();   // the owner always can
        }
    }

    /** Users last when the server is replaced by another with the same storage, and the first password is used only once. */
    public void keepsItsUsers() throws Exception {
        Files.createDirectories(data);
        Hosting hosting = hosting(settings());
        String cookie;
        try (AutoCloseable server = starter.start(hosting)) {
            assertThat(server).isNotNull();
            cookie = visitor(hosting).in().cookie();
        }
        Map<String, String> settings = settings();
        settings.put(OwnerSetting.PASSWORD, "another password");
        Hosting next = hosting(settings);
        try (AutoCloseable server = starter.start(next)) {
            assertThat(server).isNotNull();
            Visitor visitor = visitor(next);
            visitor.cookie = cookie;
            assertThat(visitor.mayWork()).as("they log in again").isFalse();
            visitor(next).in();
            assertThat(visitor(next).logIn(OWNER, "another password").text()).contains("don't match");
        }
        List<Path> kept = new ArrayList<>();
        try (var files = Files.walk(data)) {
            files.filter(Files::isRegularFile).forEach(kept::add);
        }
        for (Path each : kept) {
            assertThat(new String(Files.readAllBytes(each), StandardCharsets.ISO_8859_1)).as(each.toString()).doesNotContain(PASSWORD);
        }
    }

    /**
     * What's wrong with how an App Deck's server runs in hosted mode, started from its jars as a host does, for the standard.
     *
     * @param jars its class path
     */
    public static List<String> problems(OwnProgram program, String jars, Path data) throws Exception {
        String main = program.web().orElseThrow().main();
        Process bare = java(jars, main, Map.of(Hosting.HOSTED, "yes"), ProcessBuilder.Redirect.PIPE);
        String said = new String(bare.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        if (bare.waitFor() == 0 || !said.contains(OwnerSetting.PASSWORD)) {
            return List.of(program.name() + " has no hosted mode that needs an owner's password: " + said.strip());
        }
        Files.createDirectories(data);
        HostedCheck check = new HostedCheck(program, "", "X", "", data, hosting -> null);
        Map<String, String> settings = check.settings();
        int port = Integer.parseInt(settings.get(Hosting.PORT));
        Path output = Files.createTempFile(data.toAbsolutePath().getParent(), "hosted", ".txt");
        Process hosted = java(jars, main, settings, ProcessBuilder.Redirect.to(output.toFile()));
        try {
            for (int i = 0; ; i++) {
                try {
                    if (raw(port, "GET", Hosting.HEALTH, List.of("Host: 10.0.0.1"), new byte[0]).text().equals("OK\n")) {
                        break;
                    }
                } catch (IOException notYet) {
                    // Not listening yet.
                }
                if (i == 300 || !hosted.isAlive()) {
                    return List.of(program.name() + " has no health check in hosted mode after " + i / 10 + " seconds, and "
                            + (hosted.isAlive() ? "is still running" : "ended with " + hosted.exitValue()) + ". It said: "
                            + new String(Files.readAllBytes(output), StandardCharsets.UTF_8).strip());
                }
                Thread.sleep(100);
            }
            return raw(port, "GET", "/", List.of("Host: elsewhere.example"), new byte[0]).status() == 421 ? List.of()
                    : List.of(program.name() + " answers any web address in hosted mode");
        } finally {
            hosted.destroy();
            hosted.waitFor();
        }
    }

    private static Process java(String jars, String main, Map<String, String> settings, ProcessBuilder.Redirect output) throws IOException {
        ProcessBuilder java = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(), "-Xmx128m",
                "-Djava.awt.headless=true", "-cp", jars, main).redirectErrorStream(true).redirectOutput(output);
        java.environment().putAll(settings);
        return java.start();
    }
}
