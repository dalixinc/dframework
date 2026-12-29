package com.dframework.dscribbler.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.dframework.core.host.Hosting;
import com.dframework.core.json.Json;
import com.dframework.core.login.WebLogin.Reach;
import com.dframework.dscribbler.DScribblerInfo;
import com.dframework.dpaint.exported.HostedCheck;
import com.dframework.dpaint.exported.WebLoginCheck;
import com.dframework.dscribbler.Notes;
import java.io.IOException;
import java.net.Socket;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** DScribbler's web server, used as its browser version uses it. */
class DScribblerWebTest {

    private static final byte[] GIF = "GIF89a, as it was".getBytes(StandardCharsets.US_ASCII);

    @TempDir
    Path folder;

    private final HttpClient client = HttpClient.newHttpClient();
    private Instant now = Instant.EPOCH;
    private DScribblerWeb web;

    @BeforeEach
    void start() throws Exception {
        Path site = Files.createDirectories(folder.resolve("site"));
        Files.createDirectories(site.resolve("dscribbler"));
        Files.writeString(site.resolve(DScribblerWeb.PAGE), "the page");
        web = DScribblerWeb.start(folder.resolve("notes"), new DScribblerWeb.Options(0, true, Reach.LOCAL, Optional.of(site), false),
                clock, WebLoginCheck.logins(DScribblerInfo.PROGRAM, folder.resolve("logins")), WebLoginCheck.NO_OWNER);
    }

    private final Clock clock = new Clock() {
        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return now;
        }
    };

    @AfterEach
    void stop() {
        web.close();
    }

    private record Answer(int status, Map<?, ?> body) {
    }

    private Answer send(HttpRequest.Builder request) throws Exception {
        HttpResponse<String> response = client.send(request.build(), HttpResponse.BodyHandlers.ofString());
        return new Answer(response.statusCode(), (Map<?, ?>) Json.parse(response.body()));
    }

    private HttpRequest.Builder at(String route) {
        return HttpRequest.newBuilder(URI.create(web.url() + "dscribbler-api/" + route));
    }

    private Answer get(String route) throws Exception {
        return send(at(route));
    }

    private Answer post(String route, Map<String, ?> body) throws Exception {
        return send(at(route).header(NotesApi.HEADER, "tab-1").POST(HttpRequest.BodyPublishers.ofString(Json.write(body))));
    }

    private static Map<?, ?> first(Object list) {
        return (Map<?, ?>) ((List<?>) list).getFirst();
    }

    private String firstPage() throws Exception {
        Map<?, ?> notebook = first(get("notes").body().get("notebooks"));
        return (String) first(first(notebook.get("sections")).get("pages")).get("id");
    }

    private static String encoded(String text) {
        return URLEncoder.encode(text, StandardCharsets.UTF_8);
    }

    @Test
    void exportsItselfWithoutTheNotes() throws Exception {
        assertThat(get("export").body().get("title")).isEqualTo("Export DScribbler");
        assertThat(send(at("export?kind=WEB").POST(HttpRequest.BodyPublishers.ofString("{}"))).status()).isEqualTo(403);
        assertThat(post("export?kind=NATIVE", Map.of()).status()).isEqualTo(422);
        HttpResponse<String> zip = client.send(at("export?kind=WEB").header(NotesApi.HEADER, "tab-1")
                .POST(HttpRequest.BodyPublishers.ofString("{}")).build(), HttpResponse.BodyHandlers.ofString());
        assertThat(zip.statusCode()).isEqualTo(200);
        assertThat(zip.body()).startsWith("PK").contains("dscribbler-web/site/dscribbler/index.html").doesNotContain("notebooks");
    }

    @Test
    void theHelpOpensWithoutTheNotes() throws Exception {
        Map<?, ?> help = get("help").body();
        assertThat(help.get("title")).isEqualTo("DScribbler Help");
        assertThat(help.get("topics").toString()).contains("Pasting a picture");
        assertThat(help.get("guide").toString()).contains("44. DScribbler");
    }

    @Test
    void aPageIsSavedInTheSameFilesAsTheDesktops() throws Exception {
        String id = firstPage();
        Map<?, ?> page = get("page?id=" + encoded(id)).body();
        assertThat(post("page", Map.of("id", id, "title", "Trip", "text", "Ünïcode\n\n", "version",
                page.get("version"))).status()).isEqualTo(200);
        assertThat(get("search?q=" + encoded("ünï trip")).body().get("hits").toString()).contains("Trip");
        assertThat(post("bye", Map.of()).status()).isEqualTo(200);
        try (Notes desktop = Notes.open(folder.resolve("notes"))) {
            assertThat(desktop.search("trip").getFirst().page().body()).isEqualTo("Ünïcode\n\n");
        }
    }

    @Test
    void anOldCopyOfAPageCannotOverwriteANewerOne() throws Exception {
        String id = firstPage();
        Object version = get("page?id=" + encoded(id)).body().get("version");
        Map<String, Object> save = Map.of("id", id, "title", "", "text", "newer", "version", version);
        assertThat(post("page", save).status()).isEqualTo(200);
        assertThat(post("page", save).status()).isEqualTo(409);
        assertThat(get("page?id=" + encoded(id)).body().get("text")).isEqualTo("newer");
    }

    @Test
    void addingRenamingAndDeleting() throws Exception {
        Answer added = post("add", Map.of("kind", "notebook", "name", "Work"));
        String page = (String) added.body().get("page");
        String notebook = page.substring(0, page.indexOf('/'));
        String section = page.substring(0, page.lastIndexOf('/'));
        assertThat(post("add", Map.of("kind", "page", "in", section)).status()).isEqualTo(200);
        assertThat(post("add", Map.of("kind", "page", "in", notebook)).status()).isEqualTo(400);
        assertThat(post("rename", Map.of("id", section, "name", "Meetings")).body().toString()).contains("Meetings");
        assertThat(get("question?id=" + encoded(section)).body().get("question"))
                .isEqualTo("Delete the section \u201cMeetings\u201d and its 2 pages? This can't be undone.");
        assertThat(post("delete", Map.of("id", notebook)).body().toString()).doesNotContain("Work");
        assertThat(post("delete", Map.of("id", "../../elsewhere")).status()).isEqualTo(404);
    }

    @Test
    void picturesAreKeptAndShown() throws Exception {
        String id = firstPage();
        Answer kept = send(at("picture?id=" + encoded(id)).header(NotesApi.HEADER, "tab-1")
                .POST(HttpRequest.BodyPublishers.ofByteArray(GIF)));
        String name = (String) kept.body().get("name");
        HttpResponse<byte[]> shown = client.send(at("picture?id=" + encoded(id) + "&name=" + name).build(),
                HttpResponse.BodyHandlers.ofByteArray());
        assertThat(shown.body()).isEqualTo(GIF);
        assertThat(shown.headers().firstValue("Content-Type")).contains("image/gif");
        Answer photo = send(at("picture?id=" + encoded(id)).header(NotesApi.HEADER, "tab-1")
                .POST(HttpRequest.BodyPublishers.ofByteArray(new byte[] {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0})));
        assertThat(client.send(at("picture?id=" + encoded(id) + "&name=" + photo.body().get("name")).build(),
                HttpResponse.BodyHandlers.discarding()).headers().firstValue("Content-Type")).contains("image/jpeg");
        assertThat(get("picture?id=" + encoded(id) + "&name=" + encoded("../name.txt")).status()).isEqualTo(404);
        assertThat(send(at("picture?id=" + encoded(id)).header(NotesApi.HEADER, "tab-1")
                .POST(HttpRequest.BodyPublishers.ofString("<svg>"))).status()).isEqualTo(400);
        String marker = "[picture: " + name + "]";
        assertThat(post("adopt", Map.of("id", id, "text", "a" + marker)).body().get("text")).isEqualTo("a" + marker);
    }

    @Test
    void theNotesAreLetGoWhenTheLastTabCloses() throws Exception {
        firstPage();
        post("here", Map.of());
        send(at("here").header(NotesApi.HEADER, "tab-2").POST(HttpRequest.BodyPublishers.noBody()));
        post("bye", Map.of());
        assertThatThrownBy(() -> Notes.open(folder.resolve("notes"))).hasMessageContaining("already open");
        now = now.plus(NotesApi.IDLE).plusSeconds(1);   // tab-2 vanished without saying so
        web.api().sweep();
        try (Notes desktop = Notes.open(folder.resolve("notes"))) {
            assertThat(desktop.notebooks()).hasSize(1);
            Answer refused = get("notes");
            assertThat(refused.status()).isEqualTo(423);
            assertThat(refused.body().get("error").toString()).contains("already open");
        }
        assertThat(get("notes").status()).isEqualTo(200);   // and it's back once the desktop closes
    }

    @Test
    void closingATabSavesWhatWasJustTyped() throws Exception {
        String id = firstPage();
        Object version = get("page?id=" + encoded(id)).body().get("version");
        post("bye", Map.of("page", Map.of("id", id, "title", "", "text", "last words", "version", version)));
        try (Notes desktop = Notes.open(folder.resolve("notes"))) {
            assertThat(desktop.search("last words")).hasSize(1);
        }
    }

    @Test
    void anotherSiteCannotReachTheNotes() throws Exception {
        assertThat(send(at("add").POST(HttpRequest.BodyPublishers.ofString("{\"kind\":\"notebook\",\"name\":\"x\"}")))
                .status()).isEqualTo(403);
        try (Socket socket = new Socket("localhost", web.port())) {   // a site whose own name points here
            socket.getOutputStream().write("GET /dscribbler-api/notes HTTP/1.1\r\nHost: evil.example\r\nConnection: close\r\n\r\n"
                    .getBytes(StandardCharsets.US_ASCII));
            assertThat(new String(socket.getInputStream().readAllBytes(), StandardCharsets.UTF_8))
                    .startsWith("HTTP/1.1 403");
        }
    }

    @Test
    void theTopOfTheSiteIsDScribblerAndItsOptionsAreChecked() throws Exception {
        HttpResponse<String> top = client.send(HttpRequest.newBuilder(URI.create(web.url())).build(),
                HttpResponse.BodyHandlers.ofString());
        assertThat(top.headers().firstValue("Location")).contains("/dscribbler/");
        assertThat(DScribblerWeb.isDScribbler(web.url())).isTrue();
        assertThat(DScribblerWeb.Options.parse("--open", "--port", "81").port()).isEqualTo(81);
        assertThatThrownBy(() -> DScribblerWeb.Options.parse("--colour")).hasMessageContaining("doesn't know");
        assertThatThrownBy(() -> DScribblerWeb.Options.parse("--port", "99999")).hasMessageContaining("65535");
    }

    private WebLoginCheck login() {
        return new WebLoginCheck(DScribblerInfo.PROGRAM, "dscribbler-api/", NotesApi.HEADER, "notes", folder.resolve("login"),
                (reach, logins, owner) -> {
                    DScribblerWeb started = DScribblerWeb.start(folder.resolve("other notes"), new DScribblerWeb.Options(0, true, reach,
                            Optional.of(folder.resolve("site")), false), clock, logins, owner);
                    return new WebLoginCheck.Running() {
                        @Override
                        public String url() {
                            return started.url();
                        }

                        @Override
                        public void close() {
                            started.close();
                        }
                    };
                });
    }

    @Test
    void opensWithNoLoginAtFirst() throws Exception {
        login().offAtFirst();
    }

    @Test
    void theLoginCanBeTurnedOnAndOff() throws Exception {
        login().turnedOnAndOff();
    }

    @Test
    void otherComputersAlwaysNeedALogin() throws Exception {
        login().alwaysOnForOthers();
    }

    private HostedCheck hosted() {
        return new HostedCheck(DScribblerInfo.PROGRAM, "dscribbler-api/", NotesApi.HEADER, "notes", folder.resolve("data"), hosting ->
                started(DScribblerWeb.host(new DScribblerWeb.Options(0, false, Reach.LOCAL, Optional.of(folder.resolve("site")), false), hosting, clock)));
    }

    private static AutoCloseable started(DScribblerWeb web) {
        return web::close;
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
        hosted().saysWhenALimitIsReached(Optional.empty());
    }

    @Test
    void hostedItKeepsItsUsers() throws Exception {
        hosted().keepsItsUsers();
    }

    @Test
    void hostedItKeepsItsNotes() throws Exception {
        Files.createDirectories(folder.resolve("data"));
        HostedCheck check = hosted();
        for (int time = 0; time < 2; time++) {
            Hosting hosting = check.hosting(check.settings());
            try (AutoCloseable server = started(DScribblerWeb.host(DScribblerWeb.Options.parse(), hosting, clock))) {
                assertThat(server).isNotNull();
                HostedCheck.Visitor owner = check.visitor(hosting).in();
                if (time == 0) {
                    assertThat(owner.get("notes").text()).doesNotContain("Minutes of the meeting");
                    assertThat(owner.post("add", Map.of("kind", "notebook", "parent", "", "name", "Minutes of the meeting")).status()).isEqualTo(200);
                }
                assertThat(owner.get("notes").text()).contains("Minutes of the meeting");
            }
        }
    }
}
