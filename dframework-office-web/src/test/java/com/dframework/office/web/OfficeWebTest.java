package com.dframework.office.web;

import static org.assertj.core.api.Assertions.assertThat;

import com.dframework.core.json.Json;
import com.dframework.core.login.WebLogin.Reach;
import com.dframework.dpaint.exported.HostedCheck;
import com.dframework.dpaint.exported.WebLoginCheck;
import com.dframework.office.OfficeInfo;
import com.dframework.office.answers.Papers;
import com.dframework.office.verba.Doc;
import com.dframework.office.verba.DocFile;
import com.dframework.office.verba.TextForm;
import java.net.URI;
import java.net.URLDecoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Office's web server, used as its browser version uses it. */
class OfficeWebTest {

    @TempDir
    Path folder;

    private final HttpClient client = HttpClient.newHttpClient();
    private OfficeWeb web;

    @BeforeEach
    void start() throws Exception {
        Files.createDirectories(folder.resolve("site/office"));
        Files.writeString(folder.resolve("site").resolve(OfficeWeb.PAGE), "the page");
        web = OfficeWeb.start(new OfficeWeb.Options(0, true, Reach.LOCAL, Optional.of(folder.resolve("site")), false), Clock.systemUTC(),
                WebLoginCheck.logins(OfficeInfo.PROGRAM, folder.resolve("logins")), WebLoginCheck.NO_OWNER);
    }

    @AfterEach
    void stop() {
        web.close();
    }

    private HttpRequest.Builder at(String route) {
        return HttpRequest.newBuilder(URI.create(web.url() + "office-api/" + route));
    }

    private HttpResponse<byte[]> post(String route, byte[] body) throws Exception {
        return client.send(at(route).header(VerbaApi.HEADER, "1").POST(HttpRequest.BodyPublishers.ofByteArray(body)).build(),
                HttpResponse.BodyHandlers.ofByteArray());
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> json(HttpResponse<byte[]> response, int status) throws Exception {
        String words = new String(response.body(), StandardCharsets.UTF_8);
        assertThat(response.statusCode()).as(words).isEqualTo(status);
        return (Map<String, Object>) Json.parse(words);
    }

    private Map<String, Object> json(String route, Object asked) throws Exception {
        return json(post(route, Json.write(asked).getBytes(StandardCharsets.UTF_8)), 200);
    }

    private String blank() throws Exception {
        return (String) json("start", Map.of()).get("id");
    }

    private static Map<String, Object> action(Object... all) {
        Map<String, Object> action = new LinkedHashMap<>();
        action.put("do", all[0]);
        for (int i = 1; i < all.length; i += 2) {
            action.put((String) all[i], all[i + 1]);
        }
        return action;
    }

    private Map<?, ?> act(String id, Map<?, ?>... actions) throws Exception {
        return json("do?id=" + id, Map.of("actions", Arrays.asList(actions), "first", 0, "last", 1));
    }

    private Doc saved(String id) throws Exception {
        HttpResponse<byte[]> file = post("file?as=RICH&id=" + id, new byte[0]);
        assertThat(file.statusCode()).isEqualTo(200);
        return DocFile.read(file.body(), "x.rtf").doc();
    }

    private static List<?> drawn(Map<?, ?> state) {
        return ((List<?>) state.get("drawn")).stream().flatMap(page -> ((List<?>) ((Map<?, ?>) page).get("ops")).stream()).toList();
    }

    @Test
    void whatsTypedIsDrawnAndSaved() throws Exception {
        String id = blank();
        Map<?, ?> state = act(id, action("toggle", "effect", "BOLD"), action("type", "text", "Καλημέρα, привет"), action("enter"), action("type", "text", "two"));
        assertThat(state.get("unsaved")).isEqualTo(true);
        assertThat(drawn(state)).anySatisfy(op -> assertThat(op.toString()).startsWith("[w").contains("Καλημέρα,"));
        assertThat(((Map<?, ?>) state.get("now")).get("effects")).isEqualTo(List.of("BOLD"));
        Doc doc = saved(id);
        assertThat(doc.text()).isEqualTo("Καλημέρα, привет\ntwo");
        assertThat(doc.paragraphs().get(0).runs().get(0).format().bold()).isTrue();
        assertThat(json("saved?id=" + id, Map.of("name", "letter.rtf"))).containsEntry("name", "letter.rtf").containsEntry("unsaved", false);
    }

    /** A page that's drawn already isn't sent again. */
    @Test
    void onlyWhatChangedIsSent() throws Exception {
        String id = blank();
        Map<?, ?> page = (Map<?, ?>) ((List<?>) act(id, action("type", "text", "a")).get("drawn")).get(0);
        Map<?, ?> again = json("do?id=" + id, Map.of("actions", List.of(action("move", "to", "START", "height", 500)), "first", 0, "last", 0, "have", Map.of("0", page.get("key"))));
        assertThat((List<?>) again.get("drawn")).isEmpty();
    }

    @Test
    void aFileComesBackAsItWas() throws Exception {
        Doc doc = Papers.hundredPages();
        Map<String, Object> opened = json(post("open?name=long.rtf", DocFile.write(doc, DocFile.Kind.RICH, TextForm.USUAL)), 200);
        String id = (String) opened.get("id");
        assertThat(opened).containsEntry("name", "long.rtf").containsEntry("unsaved", false).containsEntry("cantKeep", "");
        assertThat(((Number) opened.get("pages")).intValue()).isGreaterThan(90);
        assertThat(saved(id)).isEqualTo(doc);
        // Every page can be shown, and the fonts and pictures that it's drawn with are there.
        Map<?, ?> far = json("do?id=" + id, Map.of("actions", List.of(action("move", "to", "END", "height", 500)), "first", 0, "last", 11));
        for (Object font : (List<?>) far.get("fonts")) {
            HttpResponse<byte[]> file = client.send(at("font?n=" + ((Map<?, ?>) font).get("n")).build(), HttpResponse.BodyHandlers.ofByteArray());
            assertThat(file.statusCode()).isEqualTo(200);
            assertThat(file.body().length).isGreaterThan(1000);
        }
        List<?> picture = (List<?>) drawn(far).stream().filter(op -> ((List<?>) op).get(0).equals("p")).findFirst().orElseThrow();
        assertThat(client.send(at("picture?id=" + id + "&n=" + picture.get(1)).build(), HttpResponse.BodyHandlers.ofByteArray()).statusCode()).isEqualTo(200);
    }

    @Test
    void whatsCopiedIsPastedWhole() throws Exception {
        String id = blank();
        act(id, action("style", "style", "HEADING_1"), action("type", "text", "Title"), action("all"));
        Map<?, ?> copied = json("copied?id=" + id, Map.of());
        assertThat(copied.get("text")).isEqualTo("Title");
        assertThat((String) copied.get("html")).contains("<h1");
        String other = blank();
        json("paste?id=" + other, Map.of("own", copied.get("own")));
        assertThat(saved(other).paragraphs().get(0).style()).isEqualTo(saved(id).paragraphs().get(0).style());
        // From somewhere else, it's cleaned, and nothing on the web is fetched.
        String web = blank();
        Map<?, ?> state = json("paste?id=" + web, Map.of("html", "<b>hi</b><script>alert(1)</script><img src='https://example.com/x.png'><a href='javascript:x()'>go</a>"));
        assertThat((String) state.get("note")).contains("left out");
        assertThat(saved(web).text()).contains("hi").contains("go").doesNotContain("alert");
    }

    @Test
    void savingAsWordsAsksFirst() throws Exception {
        String id = blank();
        act(id, action("toggle", "effect", "BOLD"), action("type", "text", "x"));
        assertThat((List<?>) json("questions?as=TEXT&id=" + id, Map.of()).get("questions")).hasSize(1);
        assertThat((List<?>) json("questions?as=RICH&id=" + id, Map.of()).get("questions")).isEmpty();
        HttpResponse<byte[]> pdf = post("pdf?id=" + id, new byte[0]);
        assertThat(new String(pdf.body(), 0, 5, StandardCharsets.ISO_8859_1)).isEqualTo("%PDF-");
        assertThat(URLDecoder.decode(pdf.headers().firstValue("X-Notes").orElseThrow(), StandardCharsets.UTF_8)).isNotNull();
    }

    /** The page shows them just as they come, and sends them back the same way. */
    @Test
    void marginsAreInCentimetresTopBottomLeftRight() throws Exception {
        String id = blank();
        assertThat(((Map<?, ?>) act(id).get("page")).get("margins")).hasToString("[2.5, 2.5, 2.5, 2.5]");
        Map<?, ?> state = act(id, action("page", "paper", "A4", "sideways", false, "margins", List.of(2, 1, 4, 3)));
        assertThat(((Map<?, ?>) state.get("page")).get("margins").toString().replace(".0", "")).isEqualTo("[2, 1, 4, 3]");
        assertThat(((Number) ((Map<?, ?>) state.get("caret")).get("x")).doubleValue()).as("the left one, in points").isCloseTo(4 * 72 / 2.54, org.assertj.core.data.Offset.offset(0.1));
    }

    @Test
    void nonsenseIsRefusedAndTheDocumentStays() throws Exception {
        String id = blank();
        act(id, action("type", "text", "still here"));
        assertThat(json(post("open?name=x.txt", "%PDF-1.4".getBytes(StandardCharsets.US_ASCII)), 422).get("error").toString()).contains("PDF");
        assertThat(json(post("do?id=" + id, "{\"actions\":[{\"do\":\"dance\"}]}".getBytes(StandardCharsets.UTF_8)), 400)).containsKey("error");
        assertThat(json(post("do?id=" + id, "{\"actions\":[{\"do\":\"click\",\"page\":1e300,\"x\":-1e300,\"y\":0}]}".getBytes(StandardCharsets.UTF_8)), 200)).containsKey("caret");
        assertThat(post("do?id=nobody", new byte[0]).statusCode()).isEqualTo(410);
        assertThat(client.send(at("start").POST(HttpRequest.BodyPublishers.noBody()).build(), HttpResponse.BodyHandlers.ofString()).statusCode()).isEqualTo(403);
        assertThat(client.send(at("font?n=99999").build(), HttpResponse.BodyHandlers.ofString()).statusCode()).isEqualTo(404);
        assertThat(saved(id).text()).isEqualTo("still here");
    }

    @Test
    void sendsTheHelpAndTheUserGuidesChapter() throws Exception {
        HttpResponse<String> response = client.send(at("help").GET().build(), HttpResponse.BodyHandlers.ofString());
        Map<?, ?> help = (Map<?, ?>) Json.parse(response.body());
        assertThat(help.get("title")).isEqualTo("Office Help");
        assertThat(help.get("guide").toString()).contains("A login for Office");
    }

    private WebLoginCheck login() {
        return new WebLoginCheck(OfficeInfo.PROGRAM, "office-api/", VerbaApi.HEADER, "fonts", folder.resolve("login"), (reach, logins, owner) -> {
            OfficeWeb started = OfficeWeb.start(new OfficeWeb.Options(0, true, reach, Optional.of(folder.resolve("site")), false), Clock.systemUTC(),
                    logins, owner);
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

    @Test
    void eachPersonHasTheirOwnDocuments() throws Exception {
        String before = blank();   // written before there was a login
        WebLoginCheck.Browser owner = new WebLoginCheck.Browser(web.url(), "office-api/", VerbaApi.HEADER);
        owner.turnOn("Dana");
        assertThat(owner.post("here?id=" + before, Map.of()).statusCode()).as("it's still there").isEqualTo(200);
        owner.press("add", "added", "Sam", "level", "User", "first", WebLoginCheck.PASSWORD, "firstAgain", WebLoginCheck.PASSWORD);
        WebLoginCheck.Browser sam = new WebLoginCheck.Browser(web.url(), "office-api/", VerbaApi.HEADER);
        sam.logIn("Sam");
        for (String route : List.of("here?", "file?as=RICH&", "pdf?", "copied?", "questions?as=TEXT&", "do?", "saved?", "paste?", "close?")) {
            assertThat(sam.post(route + "id=" + before, Map.of("actions", List.of(), "name", "mine.rtf")).statusCode()).as(route)
                    .isEqualTo(route.equals("close?") ? 200 : 410);
        }
        assertThat(sam.get("picture?id=" + before + "&n=1").statusCode()).isEqualTo(410);
        assertThat(owner.post("here?id=" + before, Map.of()).statusCode()).as("Sam couldn't close it").isEqualTo(200);
        String sams = (String) ((Map<?, ?>) Json.parse(new String(sam.post("start", Map.of()).body(), StandardCharsets.UTF_8))).get("id");
        assertThat(owner.post("here?id=" + sams, Map.of()).statusCode()).as("nor the owner see Sam's").isEqualTo(410);
    }

    private HostedCheck hosted() {
        return new HostedCheck(OfficeInfo.PROGRAM, "office-api/", VerbaApi.HEADER, "fonts", folder.resolve("data"), hosting -> {
            OfficeWeb started = OfficeWeb.host(new OfficeWeb.Options(0, false, Reach.LOCAL, Optional.of(folder.resolve("site")), false), hosting,
                    Clock.systemUTC());
            return started::close;
        });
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
        hosted().saysWhenALimitIsReached(Optional.of(HostedCheck.SAM));
    }

    @Test
    void hostedItKeepsItsUsers() throws Exception {
        hosted().keepsItsUsers();
    }
}
