package com.dframework.dpaint.exported;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.dframework.core.export.OwnProgram;
import com.dframework.core.json.Json;
import com.dframework.core.login.LoginException;
import com.dframework.core.login.Logins;
import com.dframework.core.login.OwnerSetting;
import com.dframework.core.login.WebLogin.Reach;
import java.io.IOException;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** What every App Deck's web version must do about the optional login, each tested with its own server. */
public final class WebLoginCheck {

    public static final String PASSWORD = "correct horse";
    /** Nothing in the settings. */
    public static final OwnerSetting NO_OWNER = new OwnerSetting(Optional.empty(), Optional.empty());

    private final OwnProgram program;
    private final String api;
    private final String header;
    private final String work;
    private final Path folder;
    private final Starter starter;

    /** A server that's running. */
    public interface Running extends AutoCloseable {
        String url();

        @Override
        void close();
    }

    /** Starts the App Deck's server, on any free port. */
    @FunctionalInterface
    public interface Starter {
        Running start(Reach reach, Logins logins, OwnerSetting owner) throws Exception;
    }

    /**
     * @param api    such as {@code dpaint-api/}
     * @param header the one its changes need
     * @param work   something it only answers for those who may use it, with a GET
     */
    public WebLoginCheck(OwnProgram program, String api, String header, String work, Path folder, Starter starter) {
        this.program = program;
        this.api = api;
        this.header = header;
        this.work = work;
        this.folder = folder;
        this.starter = starter;
    }

    /** Logins kept in this folder, as a new App Deck's are. */
    public static Logins logins(OwnProgram program, Path folder) {
        return new Logins(program.name(), program.login(), folder, Clock.systemUTC());
    }

    private Logins logins() {
        return logins(program, folder);
    }

    /** A browser, with its own cookie. */
    public static final class Browser {
        private final HttpClient client = HttpClient.newHttpClient();
        private final String base;
        private final String header;
        private String cookie = "";

        public Browser(String url, String api, String header) {
            this.base = url + api;
            this.header = header;
        }

        public String cookie() {
            return cookie;
        }

        public HttpResponse<byte[]> get(String route) throws Exception {
            return send(HttpRequest.newBuilder(URI.create(base + route)));
        }

        public HttpResponse<byte[]> post(String route, Map<String, ?> body) throws Exception {
            return send(HttpRequest.newBuilder(URI.create(base + route)).header(header, "tab")
                    .POST(HttpRequest.BodyPublishers.ofString(Json.write(body))));
        }

        private HttpResponse<byte[]> send(HttpRequest.Builder request) throws Exception {
            HttpResponse<byte[]> response = client.send(request.header("Cookie", cookie).build(), HttpResponse.BodyHandlers.ofByteArray());
            response.headers().firstValue("Set-Cookie").ifPresent(set -> {
                assertThat(set).contains("HttpOnly", "SameSite=Strict");
                cookie = set.split(";", 2)[0];
            });
            return response;
        }

        /** The login as it is now. */
        public Map<?, ?> login() throws Exception {
            return json(get("login"));
        }

        /** Presses one of the login's buttons, with its fields and what's typed in each: name, value, name, value. */
        public Map<?, ?> press(String button, String... typed) throws Exception {
            Map<String, String> fields = new java.util.HashMap<>();
            for (int i = 0; i < typed.length; i += 2) {
                fields.put(typed[i], typed[i + 1]);
            }
            return json(post("login", Map.of("button", button, "typed", fields)));
        }

        /** Turns the login on, which makes this browser the owner's. */
        public void turnOn(String name) throws Exception {
            assertThat(press("on", "name", name, "new", PASSWORD, "again", PASSWORD).get("what")).isEqualTo("IN");
        }

        public void logIn(String name) throws Exception {
            Map<?, ?> said = press("in", "name", name, "password", PASSWORD);
            assertThat(said.get("what")).as(said.toString()).isEqualTo("IN");
        }
    }

    private static Map<?, ?> json(HttpResponse<byte[]> response) throws Exception {
        String text = new String(response.body(), StandardCharsets.UTF_8);
        assertThat(response.statusCode()).as(text).isEqualTo(200);
        return (Map<?, ?>) Json.parse(text);
    }

    private Browser browser(Running server) {
        return new Browser(server.url(), api, header);
    }

    /** With a new, empty folder it's off, as it always was, and other computers are refused. */
    public void offAtFirst() throws Exception {
        try (Running server = starter.start(Reach.LOCAL, logins(), NO_OWNER)) {
            Browser browser = browser(server);
            assertThat(browser.get(work).statusCode()).isEqualTo(200);
            Map<?, ?> login = browser.login();
            assertThat(login.get("in")).isEqualTo(true);
            assertThat(login.get("title")).isEqualTo("Login");
            assertThat(browser.cookie()).isEmpty();
            for (String route : List.of("info", work, "login")) {
                assertThat(raw(server.url(), route, "Host: elsewhere.example")).as(route).contains(" 403 ");
                assertThat(raw(server.url(), route, "Host: localhost\r\nX-Forwarded-For: 192.0.2.7")).as(route).contains(" 403 ");
            }
        }
        assertThat(folder.resolve(Logins.FILE)).doesNotExist();
    }

    private String raw(String url, String route, String headers) throws IOException {
        try (Socket socket = new Socket("localhost", URI.create(url).getPort())) {
            socket.getOutputStream().write(("GET /" + api + route + " HTTP/1.1\r\n" + headers + "\r\nConnection: close\r\n\r\n")
                    .getBytes(StandardCharsets.US_ASCII));
            return new String(socket.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    /** On, off, in, out, a wrong password and a changed one, and it's remembered when the server starts again. */
    public void turnedOnAndOff() throws Exception {
        try (Running server = starter.start(Reach.LOCAL, logins(), NO_OWNER)) {
            Browser owner = browser(server);
            owner.turnOn("Dana");
            assertThat(owner.get(work).statusCode()).isEqualTo(200);
            Browser other = browser(server);
            assertThat(other.get(work).statusCode()).isEqualTo(401);
            assertThat(other.post("anything", Map.of()).statusCode()).isEqualTo(401);
            assertThat(other.get("help").statusCode()).as("help is for anyone").isEqualTo(200);
            assertThat(other.press("off").get("bad")).isEqualTo(true);
            assertThat(other.press("on", "name", "Eve", "new", PASSWORD, "again", PASSWORD).get("bad")).isEqualTo(true);
        }
        String kept = Files.readString(folder.resolve(Logins.FILE));
        assertThat(kept).contains("pbkdf2-sha256$").doesNotContain(PASSWORD);

        try (Running server = starter.start(Reach.LOCAL, logins(), NO_OWNER)) {
            Browser owner = browser(server);
            assertThat(owner.get(work).statusCode()).isEqualTo(401);
            assertThat(owner.login().get("title")).isEqualTo("Log in to " + program.name());
            Map<?, ?> wrong = owner.press("in", "name", "Dana", "password", "not it at all");
            assertThat(wrong.get("message")).isEqualTo("That user name and password don't match.");
            assertThat(wrong.get("in")).isEqualTo(false);
            owner.logIn("dana");
            String first = owner.cookie();
            Browser elsewhere = browser(server);
            elsewhere.logIn("Dana");
            assertThat(owner.press("change", "password", PASSWORD, "new", "another one", "again", "another one").get("message"))
                    .isEqualTo("Your password is changed.");
            assertThat(owner.cookie()).as("a new token").isNotEqualTo(first);
            assertThat(owner.get(work).statusCode()).isEqualTo(200);
            assertThat(elsewhere.get(work).statusCode()).as("the other login has ended").isEqualTo(401);
            String before = owner.cookie();
            assertThat(owner.press("out").get("what")).isEqualTo("OUT");
            assertThat(owner.cookie()).isEqualTo(before);   // sent again, it's worth nothing
            assertThat(owner.get(work).statusCode()).isEqualTo(401);
            assertThat(owner.press("in", "name", "Dana", "password", PASSWORD).get("bad")).as("the old one").isEqualTo(true);
            assertThat(owner.press("in", "name", "Dana", "password", "another one").get("what")).isEqualTo("IN");
            assertThat(owner.press("off").get("bad")).isEqualTo(false);
            assertThat(browser(server).get(work).statusCode()).isEqualTo(200);
        }
    }

    /** Other computers always need a login, whatever the setting, and there's no owner to claim. */
    public void alwaysOnForOthers() throws Exception {
        for (Reach reach : List.of(Reach.NETWORK, Reach.PROXY)) {
            assertThatThrownBy(() -> starter.start(reach, logins(), NO_OWNER)).isInstanceOf(LoginException.class)
                    .hasMessageContaining(OwnerSetting.PASSWORD);
        }
        OwnerSetting owner = OwnerSetting.read(Map.of(OwnerSetting.PASSWORD, PASSWORD));
        try (Running server = starter.start(Reach.NETWORK, logins(), owner)) {
            assertThat(raw(server.url(), work, "Host: elsewhere.example")).contains(" 401 ");
            Browser browser = browser(server);
            assertThat(browser.login().toString()).contains("Log in to ").doesNotContain("Set up");
            assertThat(browser.press("on", "name", "Eve", "new", PASSWORD, "again", PASSWORD).get("bad")).isEqualTo(true);
            browser.logIn("owner");
            assertThat(browser.get(work).statusCode()).isEqualTo(200);
            Map<?, ?> off = browser.press("off");
            assertThat(off.get("message")).isEqualTo("It can't be turned off while other computers can connect.");
            for (int i = 0; i < 5; i++) {
                browser(server).press("in", "name", "owner", "password", "guess " + i);
            }
            assertThat(browser(server).press("in", "name", "owner", "password", PASSWORD).get("message").toString())
                    .startsWith("Too many wrong logins");
        }
        // The setting for this computer is as it was, and the owner's password is there for next time.
        assertThat(logins().asks()).isFalse();
        starter.start(Reach.PROXY, logins(), NO_OWNER).close();
    }
}
