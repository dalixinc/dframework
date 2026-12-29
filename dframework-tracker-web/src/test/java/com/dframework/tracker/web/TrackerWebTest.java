package com.dframework.tracker.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.dframework.tracker.TrackerInfo;
import com.dframework.tracker.data.TrackerStore;
import com.dframework.dpaint.exported.HostedCheck;
import com.dframework.core.login.WebSessions;
import com.dframework.core.host.Hosting;
import com.dframework.core.login.LoginException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import com.dframework.core.json.Json;
import com.dframework.core.login.OwnerSetting;
import com.dframework.core.login.Waits;
import com.dframework.core.login.WebLogin;
import com.dframework.tracker.Tracker;
import com.dframework.tracker.TrackerSettings;
import com.dframework.tracker.data.SqliteConnector;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.prefs.Preferences;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Tracker Three for the web, over real HTTP, on a scratch database with the sample data. */
@SuppressWarnings("unchecked")
class TrackerWebTest {

    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-26T12:00:00Z"), ZoneOffset.UTC);
    private static final String PASSWORD = "correct horse";

    @TempDir
    Path folder;

    private String node;
    private TrackerWeb web;
    private Browser browser;

    @BeforeEach
    void start() throws Exception {
        node = "com/dframework/trackerthree-test/web-" + folder.getFileName();
        Preferences.userRoot().node(node).removeNode();
        TrackerSettings settings = new TrackerSettings(Preferences.userRoot().node(node));
        settings.setDatabaseLocation(folder.resolve("tracker.db"));
        Tracker tracker = Tracker.open(new SqliteConnector(folder.resolve("tracker.db")), settings, CLOCK);
        Path site = Files.createDirectories(folder.resolve("site/tracker"));
        Files.writeString(site.resolve("index.html"), "<!DOCTYPE html><title>Tracker Three</title>");
        web = TrackerWeb.start(tracker, new TrackerWeb.Options(0, true, WebLogin.Reach.LOCAL, Optional.of(folder.resolve("site")),
                Optional.empty(), Optional.empty(), false), CLOCK, new OwnerSetting(Optional.empty(), Optional.empty()));
        browser = new Browser(web.url());
    }

    @AfterEach
    void stop() throws Exception {
        web.close();
        Preferences.userRoot().node(node).removeNode();
    }

    @Test
    void theTopOfTheSiteIsTrackerThreeAndItsFilesAreServed() throws Exception {
        HttpResponse<String> top = browser.get("");
        assertThat(top.statusCode()).isEqualTo(302);
        assertThat(top.headers().firstValue("Location")).contains("/tracker/");
        assertThat(browser.get("tracker/").body()).contains("<title>Tracker Three</title>");
    }

    @Test
    void infoSaysWhoBuiltItAndNoOneIsLoggedIn() throws Exception {
        Map<?, ?> info = browser.json("GET", "info", null);
        assertThat(info.get("name")).isEqualTo("Tracker Three");
        assertThat(info.get("builtBy")).isEqualTo("Image 7 Synthetics");
        assertThat((String) info.get("about")).contains("Built by Image 7 Synthetics").doesNotContain("Independent");
        assertThat(info.get("loggedIn")).isEqualTo(false);
        assertThat(browser.get("tracker-api/logo.png").headers().firstValue("Content-Type")).contains("image/png");
    }

    @Test
    void aPostWithoutTheHeaderIsRefused() throws Exception {
        HttpResponse<String> response = browser.http.send(HttpRequest.newBuilder(URI.create(web.url()
                + "tracker-api/page/login/open")).POST(HttpRequest.BodyPublishers.ofString("{}")).build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(response.statusCode()).isEqualTo(403);
    }

    @Test
    void theHelpNeedsNoLogin() throws Exception {
        assertThat(browser.json("GET", "info", null).get("loggedIn")).isEqualTo(false);
        Map<?, ?> help = browser.json("GET", "help", null);
        assertThat(help.get("title")).isEqualTo("Tracker Three Help");
        assertThat(help.get("topics").toString()).contains("Logging in the first time");
        assertThat(help.get("guide").toString()).contains("38. Tracker Three");
    }

    @Test
    void screensAndTheBarNeedALogin() throws Exception {
        assertThat(browser.post("page/my-calls/open", Map.of()).statusCode()).isEqualTo(401);
        assertThat(browser.get("tracker-api/bar").statusCode()).isEqualTo(401);
    }

    @Test
    void theFirstLoginChoosesAPasswordWhichIsThenNeeded() throws Exception {
        Map<?, ?> login = browser.page("login", "open", Map.of("lastName", "tom"));
        assertThat(login.get("title")).isEqualTo("Log in to Tracker Three");
        assertThat(((Map<?, ?>) login.get("values")).get("name")).isEqualTo("tom");

        Map<?, ?> asked = browser.page("login", "action", Map.of("key", "login", "values", Map.of("name", "tom")));
        assertThat(message(asked)).isEqualTo("Choose a password for tom.");
        assertThat((List<Object>) asked.get("locked")).contains("password");

        Map<?, ?> in = browser.page("login", "action", Map.of("key", "login",
                "values", Map.of("new", PASSWORD, "again", PASSWORD)));
        assertThat(in.get("loggedIn")).isEqualTo(true);
        assertThat(((Map<?, ?>) in.get("values")).get("new")).isEqualTo("");   // a password is never sent back

        // Another browser must know it now.
        Browser other = new Browser(web.url());
        Map<?, ?> wrong = other.page("login", "action", Map.of("key", "login",
                "values", Map.of("name", "tom", "password", "not it")));
        assertThat(wrong.get("loggedIn")).isEqualTo(false);
        Map<?, ?> right = other.page("login", "action", Map.of("key", "login",
                "values", Map.of("name", "tom", "password", PASSWORD)));
        assertThat(right.get("loggedIn")).isEqualTo(true);
    }

    @Test
    void theBarShowsOnlyWhatTheirAccessAllowsAsOnTheDesktop() throws Exception {
        logIn(browser, "tom");
        Map<?, ?> bar = browser.json("GET", "bar", null);
        Map<String, List<String>> items = items(bar);
        assertThat(items.keySet()).containsExactly("Logging", "Reports", "Admin");
        // Tracker Two's Worker template has the Admin Bar flag, for customers and contacts, but not users or settings,
        // as the desktop's TrackerDeckTest has it.
        assertThat(items.get("Admin")).contains("customer-list", "contact-list")
                .doesNotContain("add-user", "user-list", "settings");

        Browser alex = new Browser(web.url());
        logIn(alex, "alex");
        assertThat(items(alex.json("GET", "bar", null)).get("Admin")).contains("add-user", "settings");
    }

    @Test
    void myCallsListsCallsAndOpensOneInOpenCall() throws Exception {
        logIn(browser, "alex");
        Map<?, ?> calls = browser.page("my-calls", "open", Map.of());
        Map<?, ?> table = (Map<?, ?>) ((List<?>) ((Map<?, ?>) ((List<?>) calls.get("tabs")).get(0)).get("tables")).get(0);
        List<?> rows = (List<?>) table.get("rows");
        assertThat(rows).isNotEmpty();
        Number first = (Number) ((Map<?, ?>) rows.get(0)).get("id");

        Map<?, ?> opened = browser.page("my-calls", "action", Map.of("key", "open",
                "values", Map.of((String) table.get("key"), first)));
        Map<?, ?> open = (Map<?, ?>) opened.get("open");
        assertThat(open.get("screen")).isEqualTo("open-call");

        browser.page("open-call", "open", Map.of());
        Map<?, ?> call = browser.page("open-call", "request", Map.of("request", open.get("request")));
        assertThat(((Map<?, ?>) call.get("values")).get("ref")).isEqualTo(String.valueOf(first));
    }

    @Test
    void aDateThatCantBeReadIsSaidToBeWrongAndKeptAsTyped() throws Exception {
        logIn(browser, "alex");
        browser.page("my-calls", "open", Map.of());
        Map<?, ?> state = browser.page("my-calls", "change", Map.of("key", "from", "values", Map.of("from", "soon")));
        assertThat(((Map<?, ?>) state.get("wrong")).containsKey("from")).isTrue();
        assertThat(((Map<?, ?>) state.get("values")).get("from")).isEqualTo("soon");
    }

    @Test
    void aReportIsMadeAndItsPagesAndWebPageCanBeFetched() throws Exception {
        logIn(browser, "alex");
        browser.page("report-customers", "open", Map.of());
        Map<?, ?> shown = browser.page("report-customers", "action", Map.of("key", "show"));
        Map<?, ?> report = (Map<?, ?>) shown.get("report");
        assertThat(((Number) report.get("pages")).intValue()).isPositive();
        int id = ((Number) report.get("id")).intValue();

        HttpResponse<byte[]> page = browser.http.send(HttpRequest.newBuilder(URI.create(web.url()
                + "tracker-api/report/" + id + "/0.png")).header("Cookie", browser.cookie).build(),
                HttpResponse.BodyHandlers.ofByteArray());
        assertThat(page.statusCode()).isEqualTo(200);
        assertThat(page.body()).startsWith((byte) 0x89, (byte) 'P', (byte) 'N', (byte) 'G');

        HttpResponse<String> html = browser.get("tracker-api/report/" + id + "/report.html");
        assertThat(html.headers().firstValue("Content-Disposition")).hasValueSatisfying(
                value -> assertThat(value).contains("attachment"));
        assertThat(html.body()).contains("<html");

        // Another browser can't see it.
        Browser other = new Browser(web.url());
        logIn(other, "jordan");
        assertThat(other.get("tracker-api/report/" + id + "/0.png").statusCode()).isEqualTo(404);
    }

    @Test
    void afterFiveWrongLoginsTheAddressMustWait() throws Exception {
        logIn(browser, "tom");
        Browser guesser = new Browser(web.url());
        for (int i = 0; i < Waits.TRIES; i++) {
            guesser.page("login", "action", Map.of("key", "login", "values", Map.of("name", "tom", "password", "x" + i)));
        }
        Map<?, ?> refused = guesser.page("login", "action", Map.of("key", "login",
                "values", Map.of("name", "tom", "password", PASSWORD)));
        assertThat(refused.get("loggedIn")).isEqualTo(false);
        assertThat(message(refused)).startsWith("Too many wrong logins");
    }

    @Test
    void loggingOutForgetsTheScreens() throws Exception {
        logIn(browser, "alex");
        browser.post("logout", Map.of());
        assertThat(browser.json("GET", "info", null).get("loggedIn")).isEqualTo(false);
        assertThat(browser.post("page/my-calls/open", Map.of()).statusCode()).isEqualTo(401);
    }

    @Test
    void saysWhyItRefuses() throws Exception {
        HttpResponse<String> refused = browser.post("page/login/open", Map.of("text", "x".repeat(3_000_000)));
        assertThat(refused.statusCode()).isEqualTo(400);
        assertThat(refused.body()).contains("too much to send");
    }

    @Test
    void theExportNeedsTheAdminGroup() throws Exception {
        assertThat(browser.get("tracker-api/export").statusCode()).isEqualTo(401);
        assertThat(browser.post("export?kind=WEB", Map.of()).statusCode()).isEqualTo(401);
        logIn(browser, "tom");
        assertThat(browser.json("GET", "bar", null).get("mayExport")).isEqualTo(true);
        assertThat(browser.json("GET", "export", null).get("title")).isEqualTo("Export Tracker Three");
        HttpResponse<String> zip = browser.post("export?kind=WEB", Map.of());
        assertThat(zip.statusCode()).isEqualTo(200);
        assertThat(zip.headers().firstValue("Content-Type")).contains("application/zip");
        assertThat(zip.body()).startsWith("PK").contains("tracker-three-web/site/tracker/index.html", "woodstox-core")
                .doesNotContain("tracker.db");
        HttpResponse<String> desktop = browser.post("export?kind=DESKTOP", Map.of());
        assertThat(desktop.statusCode()).isEqualTo(422);
        assertThat(desktop.body()).contains("can't be made from the browser");
    }

    /** Starts it again on the same database, for other computers. */
    private void startForOthers(WebLogin.Reach reach, Map<String, String> settings) throws Exception {
        web.close();
        TrackerSettings kept = new TrackerSettings(Preferences.userRoot().node(node));
        Tracker tracker = Tracker.open(new SqliteConnector(folder.resolve("tracker.db")), kept, CLOCK);
        web = TrackerWeb.start(tracker, new TrackerWeb.Options(0, true, reach, Optional.of(folder.resolve("site")), Optional.empty(),
                Optional.empty(), false), CLOCK, OwnerSetting.read(settings));
        browser = new Browser(web.url());
    }

    @Test
    void forOtherComputersItNeedsAnOwnersPasswordAndNobodyChoosesAFirstOneThere() throws Exception {
        assertThatThrownBy(() -> startForOthers(WebLogin.Reach.NETWORK, Map.of())).isInstanceOf(LoginException.class)
                .hasMessageContaining(OwnerSetting.PASSWORD);
        for (WebLogin.Reach reach : List.of(WebLogin.Reach.NETWORK, WebLogin.Reach.PROXY)) {
            startForOthers(reach, Map.of(OwnerSetting.NAME, "alex", OwnerSetting.PASSWORD, PASSWORD));
            Map<?, ?> tom = browser.page("login", "action", Map.of("key", "login", "values", Map.of("name", "tom")));
            assertThat(tom.get("loggedIn")).isEqualTo(false);
            assertThat(message(tom)).doesNotContain("Choose a password");
            tom = browser.page("login", "action", Map.of("key", "login", "values", Map.of("name", "tom", "new", PASSWORD, "again", PASSWORD)));
            assertThat(tom.get("loggedIn")).isEqualTo(false);
            Map<?, ?> alex = new Browser(web.url()).page("login", "action", Map.of("key", "login",
                    "values", Map.of("name", "alex", "password", PASSWORD)));
            assertThat(alex.get("loggedIn")).as(message(alex)).isEqualTo(true);
        }
    }

    @Test
    void aLoginGetsANewTokenAndSomeoneTurnedOffIsOutAtOnce() throws Exception {
        browser.json("GET", "info", null);
        browser.page("login", "open", Map.of());
        String before = browser.cookie;
        logIn(browser, "tom");
        assertThat(browser.cookie).isNotEqualTo(before);
        assertThat(browser.get("tracker-api/bar").statusCode()).isEqualTo(200);
        try (Connection db = DriverManager.getConnection("jdbc:sqlite:" + folder.resolve("tracker.db")); Statement run = db.createStatement()) {
            assertThat(run.executeUpdate("UPDATE AccessControl SET Enabled = 0 WHERE LoginName = 'tom'")).isEqualTo(1);
        }
        assertThat(browser.get("tracker-api/bar").statusCode()).isEqualTo(401);
        assertThat(browser.post("page/my-calls/open", Map.of()).statusCode()).isEqualTo(401);
    }

    @Test
    void optionsAreReadAndMistakesExplained() {
        TrackerWeb.Options options = TrackerWeb.Options.parse("--port", "9000", "--network", "--open");
        assertThat(options.port()).isEqualTo(9000);
        assertThat(options.portGiven()).isTrue();
        assertThat(options.reach()).isEqualTo(WebLogin.Reach.NETWORK);
        assertThat(options.open()).isTrue();
        assertThat(TrackerWeb.Options.parse().port()).isEqualTo(TrackerWeb.PORT);
        org.assertj.core.api.Assertions.assertThatThrownBy(() -> TrackerWeb.Options.parse("--colour"))
                .hasMessageContaining("--colour");
    }

    private static void logIn(Browser browser, String name) throws Exception {
        browser.page("login", "open", Map.of("lastName", name));
        Map<?, ?> first = browser.page("login", "action", Map.of("key", "login",
                "values", Map.of("name", name, "password", PASSWORD)));
        if (first.get("loggedIn") != Boolean.TRUE) {
            first = browser.page("login", "action", Map.of("key", "login",
                    "values", Map.of("name", name, "new", PASSWORD, "again", PASSWORD)));
        }
        assertThat(first.get("loggedIn")).as(message(first)).isEqualTo(true);
    }

    private static String message(Map<?, ?> state) {
        return state.get("message") instanceof Map<?, ?> m ? (String) m.get("text") : "";
    }

    private static Map<String, List<String>> items(Map<?, ?> bar) {
        Map<String, List<String>> items = new java.util.LinkedHashMap<>();
        for (Object group : (List<?>) bar.get("groups")) {
            Map<?, ?> g = (Map<?, ?>) group;
            items.put((String) g.get("title"), ((List<?>) g.get("items")).stream()
                    .map(item -> (String) ((Map<?, ?>) item).get("id")).toList());
        }
        return items;
    }

    /** A browser: its own cookie, so its own session. */
    private static final class Browser {
        final HttpClient http = HttpClient.newHttpClient();
        final String url;
        String cookie = "";

        Browser(String url) {
            this.url = url;
        }

        HttpResponse<String> get(String path) throws Exception {
            return remember(http.send(HttpRequest.newBuilder(URI.create(url + path)).header("Cookie", cookie).build(),
                    HttpResponse.BodyHandlers.ofString()));
        }

        HttpResponse<String> post(String route, Map<String, ?> body) throws Exception {
            return remember(http.send(HttpRequest.newBuilder(URI.create(url + "tracker-api/" + route))
                    .header("Cookie", cookie).header(TrackerApi.HEADER, "1")
                    .POST(HttpRequest.BodyPublishers.ofString(Json.write(body))).build(),
                    HttpResponse.BodyHandlers.ofString()));
        }

        Map<?, ?> json(String method, String route, Map<String, ?> body) throws Exception {
            HttpResponse<String> response = method.equals("GET") ? get("tracker-api/" + route) : post(route, body);
            assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
            return (Map<?, ?>) Json.parse(response.body());
        }

        Map<?, ?> page(String key, String verb, Map<String, ?> body) throws Exception {
            return json("POST", "page/" + key + "/" + verb, body);
        }

        private HttpResponse<String> remember(HttpResponse<String> response) {
            response.headers().firstValue("Set-Cookie").ifPresent(set -> cookie = set.split(";", 2)[0]);
            return response;
        }
    }

    private HostedCheck hosted() {
        return new HostedCheck(TrackerInfo.PROGRAM, "tracker-api/", TrackerApi.HEADER, "bar", folder.resolve("data"), this::host,
                (visitor, name, password) -> visitor.post("page/login/action", Map.of("key", "login", "values",
                        Map.of("name", name, "password", password))));
    }

    private AutoCloseable host(Hosting hosting) throws Exception {
        TrackerWeb hosted = TrackerWeb.host(TrackerWeb.Options.parse("--site", folder.resolve("site").toString()), hosting,
                () -> new TrackerSettings(Preferences.userRoot().node(node)), CLOCK);
        return hosted::close;
    }

    @Test
    void hostedItNeedsAnOwnerAnAddressAndLastingStorage() throws Exception {
        hosted().refusesToStart();
    }

    @Test
    void hostedItAnswersOnlyThoseItShould() throws Exception {
        hosted().answersOnlyThoseItShould();
    }

    @Test
    void hostedItWaitsForEachVisitor() throws Exception {
        hosted().waitsForEachVisitor();
    }

    @Test
    void hostedItSaysWhenALimitIsReached() throws Exception {
        hosted().saysWhenALimitIsReached(Optional.of(owner -> {
            new TrackerStore(new SqliteConnector(database())).setPassword(4, HostedCheck.PASSWORD.toCharArray());
            return "tom";
        }));
    }

    @Test
    void hostedItKeepsItsUsers() throws Exception {
        hosted().keepsItsUsers();
    }

    private Path database() {
        return folder.resolve("data").resolve("tracker-three").resolve(TrackerWeb.DATABASE);
    }

    /** The first who can add users takes the owner's name from the settings, and what they do is there after a restart. */
    @Test
    void hostedItKeepsItsDatabase() throws Exception {
        Files.createDirectories(folder.resolve("data"));
        HostedCheck check = hosted();
        Hosting hosting = check.hosting(check.settings());
        try (AutoCloseable server = host(hosting)) {
            assertThat(server).isNotNull();
            HostedCheck.Visitor owner = check.visitor(hosting).in();
            assertThat(owner.get("info").text()).contains("\"loginName\":\"" + HostedCheck.OWNER + "\"");
            assertThat(check.visitor(hosting).get("info").text()).contains("is sent to the server");
            for (String name : List.of("alex", "tom")) {
                assertThat(check.visitor(hosting).logIn(name, "").text()).as("no first password from elsewhere").contains("\"loggedIn\":false")
                        .doesNotContain("Choose a password");
            }
        }
        assertThat(database()).isRegularFile();
        try (var connection = new SqliteConnector(database()).connect(); var change = connection.createStatement()) {
            change.executeUpdate("UPDATE Employee SET FirstName = 'Kept' WHERE EmployeeAID = 1");
        }
        Hosting again = check.hosting(check.settings());
        try (AutoCloseable server = host(again)) {
            assertThat(server).isNotNull();
            assertThat(check.visitor(again).in().get("info").text()).contains("Kept");
        }
    }

    @Test
    void hostedAStrangersVisitsDontLogAnyoneOut() throws Exception {
        Files.createDirectories(folder.resolve("data"));
        HostedCheck check = hosted();
        Hosting hosting = check.hosting(check.settings());
        try (AutoCloseable server = host(hosting)) {
            assertThat(server).isNotNull();
            HostedCheck.Visitor owner = check.visitor(hosting).in();
            for (int i = 0; i < WebSessions.MOST + 5; i++) {
                check.visitor(hosting).get("info");
            }
            assertThat(owner.mayWork()).isTrue();
        }
    }
}
