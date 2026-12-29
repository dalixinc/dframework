package com.dframework.dvisualiser.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.dframework.core.json.Json;
import com.dframework.core.login.WebLogin.Reach;
import com.dframework.dvisualiser.DVisualiserInfo;
import com.dframework.dpaint.exported.HostedCheck;
import com.dframework.dpaint.exported.WebLoginCheck;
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
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** DVisualiser's web server, used as its browser version uses it. */
class DVisualiserWebTest {

    @TempDir
    Path folder;

    private final HttpClient client = HttpClient.newHttpClient();
    private DVisualiserWeb web;

    @BeforeEach
    void start() throws Exception {
        Files.createDirectories(folder.resolve("site/dvisualiser"));
        Files.writeString(folder.resolve("site").resolve(DVisualiserWeb.PAGE), "the page");
        web = DVisualiserWeb.start(new DVisualiserWeb.Options(0, true, Reach.LOCAL, Optional.of(folder.resolve("site")), false),
                Clock.systemUTC(), WebLoginCheck.logins(DVisualiserInfo.PROGRAM, folder.resolve("logins")), WebLoginCheck.NO_OWNER);
    }

    @AfterEach
    void stop() {
        web.close();
    }

    private HttpRequest.Builder at(String route) {
        return HttpRequest.newBuilder(URI.create(web.url() + route));
    }

    private HttpResponse<String> send(HttpRequest.Builder request) throws Exception {
        return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private HttpResponse<String> post(String body) throws Exception {
        return post("graph", body);
    }

    private HttpResponse<String> post(String route, String body) throws Exception {
        return send(at("dvisualiser-api/" + route).header(GraphApi.HEADER, "1").POST(HttpRequest.BodyPublishers.ofString(body)));
    }

    private Map<?, ?> graph(Map<String, ?> letters, Map<String, ?> x, Map<String, ?> y, Object... equations) throws Exception {
        HttpResponse<String> response = post(Json.write(Map.of("equations", List.of(equations), "letters", letters, "x", x,
                "y", y)));
        assertThat(response.statusCode()).as(response.body()).isEqualTo(200);
        return (Map<?, ?>) Json.parse(response.body());
    }

    private static Map<String, ?> range(String from, String to) {
        return Map.of("from", from, "to", to);
    }

    private static final Map<String, ?> AUTO = range("", "");

    private static Map<?, ?> item(Map<?, ?> of, String list, int number) {
        return (Map<?, ?>) ((List<?>) of.get(list)).get(number);
    }

    private static double number(Map<?, ?> of, String key) {
        return ((Number) of.get(key)).doubleValue();
    }

    @Test
    void worksOutTheCurvesAndSaysWhatIsWrongBesideEachEquation() throws Exception {
        Map<?, ?> graph = graph(Map.of("c", "4"), AUTO, AUTO, Map.of("text", "y = x² + c", "shown", true),
                Map.of("text", "Sy = 200sin(x)"), Map.of("text", "y = 2x", "shown", false), Map.of("text", ""));
        assertThat((List<?>) graph.get("curves")).hasSize(1);
        assertThat(item(graph, "curves", 0).get("text")).isEqualTo("y = x² + c");
        assertThat(item(graph, "equations", 0).get("problem")).isEqualTo("");
        assertThat((String) item(graph, "equations", 1).get("problem")).startsWith("Write it as y = ");
        assertThat(item(graph, "equations", 3).get("problem")).isEqualTo("");
        assertThat(item(graph, "letters", 0)).isEqualTo(Map.of("name", "c", "value", "4", "problem", ""));
        Map<?, ?> piece = item(item(graph, "curves", 0), "pieces", 0);
        assertThat((List<?>) piece.get("xs")).hasSameSizeAs((List<?>) piece.get("ys"));
        assertThat(((Number) ((List<?>) piece.get("ys")).get(0)).doubleValue()).isEqualTo(104);
    }

    @Test
    void anEquationKeepsItsColourAndANewOneGetsAnother() throws Exception {
        Map<?, ?> graph = graph(Map.of(), AUTO, AUTO, Map.of("text", "x", "colour", 1), Map.of("text", "2x"));
        assertThat(item(graph, "equations", 0).get("light")).isEqualTo("#d0342c");
        assertThat(item(graph, "equations", 1).get("light")).isEqualTo("#1f6fd6");
        assertThat(item(graph, "curves", 1).get("dark")).isEqualTo("#6cb2ff");
    }

    @Test
    void theRangesAreTheOnesTypedOrElseChosen() throws Exception {
        Map<String, String> cube = Map.of("text", "x^3");
        Map<?, ?> graph = graph(Map.of(), range("-1e2", "100"), range("-50", "50"), cube);
        Map<?, ?> x = (Map<?, ?>) graph.get("x");
        Map<?, ?> y = (Map<?, ?>) graph.get("y");
        assertThat(number(x, "from")).isEqualTo(-100);
        assertThat(number(x, "step")).isEqualTo(10);
        assertThat(number(y, "to")).isEqualTo(50);
        assertThat(y.get("problem")).isEqualTo("");
        y = (Map<?, ?>) graph(Map.of(), AUTO, range("5", ""), cube).get("y");
        assertThat((String) y.get("problem")).contains("both ends");
        assertThat(number(y, "to")).isGreaterThan(900);
        assertThat((String) ((Map<?, ?>) graph(Map.of(), AUTO, range("1e999999999", "1"), cube).get("y")).get("problem"))
                .isNotEmpty();
    }

    @Test
    void addsSineWavesTogether() throws Exception {
        Map<?, ?> first = (Map<?, ?>) Json.parse(post("waves", "{}").body());
        assertThat((List<?>) first.get("curves")).as("three sine waves, the square wave and the sum").hasSize(5);
        assertThat((List<?>) first.get("shapes")).hasSize(3);
        assertThat(number(item(first, "curves", 4), "width")).isEqualTo(3);
        HttpResponse<String> response = post("waves",
                "{\"shape\": \"SAWTOOTH\", \"count\": 2, \"each\": false, \"target\": false}");
        Map<?, ?> waves = (Map<?, ?>) Json.parse(response.body());
        assertThat((List<?>) waves.get("curves")).hasSize(1);
        assertThat(waves.get("formula")).isEqualTo("y = 2/\u03c0 (sin x \u2212 sin 2x / 2)");
        assertThat(post("waves", "{\"count\": 50}").body().length()).as("small enough to play").isLessThan(3_000_000);
        assertThat(post("waves", "{\"shape\": \"ROUND\"}").statusCode()).isEqualTo(400);
        assertThat(send(at("dvisualiser-api/waves").POST(HttpRequest.BodyPublishers.ofString("{}"))).statusCode())
                .as("no header").isEqualTo(403);
    }

    @Test
    void refusesWhatIsNotAGraph() throws Exception {
        assertThat(post("words").statusCode()).isEqualTo(400);
        assertThat(post("{\"equations\": [5]}").statusCode()).isEqualTo(400);
        assertThat(post("{\"equations\": [" + "{\"text\":\"x\"},".repeat(100) + "{\"text\":\"x\"}]}").statusCode()).isEqualTo(400);
        assertThat(post(" ".repeat(GraphApi.MOST_TEXT + 1)).statusCode()).isEqualTo(413);
        assertThat(post("{}").statusCode()).isEqualTo(200);
        assertThat(send(at("dvisualiser-api/elsewhere")).statusCode()).isEqualTo(404);
    }

    @Test
    void onlyThisComputersOwnPageCanUseIt() throws Exception {
        assertThat(send(at("dvisualiser-api/graph").POST(HttpRequest.BodyPublishers.ofString("{}"))).statusCode())
                .as("no header").isEqualTo(403);
        try (Socket socket = new Socket("localhost", web.port())) {
            socket.getOutputStream().write(("GET /dvisualiser-api/info HTTP/1.1\r\nHost: elsewhere.example\r\n"
                    + "Connection: close\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
            assertThat(new String(socket.getInputStream().readAllBytes(), StandardCharsets.UTF_8)).contains(" 403 ");
        }
    }

    @Test
    void servesThePageAndAbout() throws Exception {
        HttpResponse<String> top = send(at(""));
        assertThat(top.statusCode()).isEqualTo(302);
        assertThat(top.headers().firstValue("Location")).contains("/dvisualiser/");
        assertThat(send(at("dvisualiser/")).body()).isEqualTo("the page");
        assertThat(send(at("dvisualiser-api/info")).body()).contains("Built by Image 7 Synthetics");
        assertThat(send(at("dvisualiser-api/help")).body()).contains("DVisualiser Help", "Examples to try", "45. DVisualiser");
        assertThat(send(at("dvisualiser-api/logo.png")).headers().firstValue("Content-Type")).contains("image/png");
        assertThat(DVisualiserWeb.isDVisualiser(web.url())).isTrue();
    }

    @Test
    void exportsItselfOnlyToItsOwnPage() throws Exception {
        assertThat(send(at("dvisualiser-api/export")).body()).contains("Export DVisualiser");
        assertThat(send(at("dvisualiser-api/export?kind=WEB").POST(HttpRequest.BodyPublishers.ofString("{}"))).statusCode()).isEqualTo(403);
        HttpResponse<String> zip = post("export?kind=WEB", "{}");
        assertThat(zip.statusCode()).isEqualTo(200);
        assertThat(zip.body()).startsWith("PK").contains("dvisualiser-web/site/dvisualiser/index.html");
        assertThat(post("export?kind=NATIVE", "{}").statusCode()).isEqualTo(422);
    }

    @Test
    void readsItsOptions() throws Exception {
        assertThat(DVisualiserWeb.Options.parse()).isEqualTo(new DVisualiserWeb.Options(8400, false, Reach.LOCAL, Optional.empty(), false));
        assertThat(DVisualiserWeb.Options.parse("--open", "--port", "9000").port()).isEqualTo(9000);
        assertThatThrownBy(() -> DVisualiserWeb.Options.parse("--colour")).hasMessageContaining("--colour");
    }

    private WebLoginCheck login() {
        return new WebLoginCheck(DVisualiserInfo.PROGRAM, "dvisualiser-api/", GraphApi.HEADER, "export", folder.resolve("login"),
                (reach, logins, owner) -> {
                    DVisualiserWeb started = DVisualiserWeb.start(new DVisualiserWeb.Options(0, true, reach,
                            Optional.of(folder.resolve("site")), false), Clock.systemUTC(), logins, owner);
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
        return new HostedCheck(DVisualiserInfo.PROGRAM, "dvisualiser-api/", GraphApi.HEADER, "graph", folder.resolve("data"), hosting ->
                started(DVisualiserWeb.host(new DVisualiserWeb.Options(0, false, Reach.LOCAL, Optional.of(folder.resolve("site")), false), hosting, Clock.systemUTC())));
    }

    private static AutoCloseable started(DVisualiserWeb web) {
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
        hosted().saysWhenALimitIsReached(Optional.of(HostedCheck.SAM));
    }

    @Test
    void hostedItKeepsItsUsers() throws Exception {
        hosted().keepsItsUsers();
    }
}
