package com.dframework.dpaint.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.dframework.core.host.Hosting;
import com.dframework.core.export.OwnSite;
import com.dframework.core.json.Json;
import com.dframework.core.login.WebLogin.Reach;
import com.dframework.dpaint.DPaintInfo;
import com.dframework.dpaint.Layer;
import com.dframework.dpaint.Picture;
import com.dframework.dpaint.PictureFile;
import com.dframework.dpaint.exported.HostedCheck;
import com.dframework.dpaint.exported.WebLoginCheck;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** DPaint's web server, used as its browser version uses it. */
class DPaintWebTest {

    private Instant now = Instant.parse("2026-12-27T10:00:00Z");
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

    @TempDir
    Path folder;

    private final HttpClient client = HttpClient.newHttpClient();
    private DPaintWeb web;

    @BeforeEach
    void start() throws Exception {
        Files.createDirectories(folder.resolve("site/dpaint"));
        Files.writeString(folder.resolve("site").resolve(DPaintWeb.PAGE), "the page");
        web = DPaintWeb.start(new DPaintWeb.Options(0, true, Reach.LOCAL, Optional.of(folder.resolve("site")), false), clock,
                WebLoginCheck.logins(DPaintInfo.PROGRAM, folder.resolve("logins")), WebLoginCheck.NO_OWNER);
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

    /** What an answer about the picture says, and the pixels it brings. */
    private record Shown(Map<?, ?> state, byte[] pixels) {

        int number(String key) {
            return ((Number) state.get(key)).intValue();
        }

        String id() {
            return (String) state.get("id");
        }
    }

    private HttpResponse<byte[]> post(String route, byte[] body) throws Exception {
        return client.send(at("dpaint-api/" + route).header(PaintApi.HEADER, "1")
                .POST(HttpRequest.BodyPublishers.ofByteArray(body)).build(), HttpResponse.BodyHandlers.ofByteArray());
    }

    private Shown shown(String route, byte[] body) throws Exception {
        HttpResponse<byte[]> response = post(route, body);
        assertThat(response.statusCode()).as(new String(response.body(), StandardCharsets.UTF_8)).isEqualTo(200);
        int length = ByteBuffer.wrap(response.body()).getInt();
        return new Shown((Map<?, ?>) Json.parse(new String(response.body(), 4, length, StandardCharsets.UTF_8)),
                Arrays.copyOfRange(response.body(), 4 + length, response.body().length));
    }

    private Shown shown(String route, Map<String, ?> asked) throws Exception {
        return shown(route, Json.write(asked).getBytes(StandardCharsets.UTF_8));
    }

    private String problem(String route, byte[] body, int status) throws Exception {
        HttpResponse<byte[]> response = post(route, body);
        assertThat(response.statusCode()).isEqualTo(status);
        return (String) ((Map<?, ?>) Json.parse(new String(response.body(), StandardCharsets.UTF_8))).get("error");
    }

    private static Map<String, ?> press(String tool, int colour, double x, double y) {
        return Map.of("tool", tool, "colour", colour, "thickness", 4, "filled", true, "x", x, "y", y,
                "strength", 100, "tolerance", 5);
    }

    @Test
    void sendsTheHelpAndTheUserGuidesChapter() throws Exception {
        HttpResponse<String> response = send(at("dpaint-api/help").GET());
        assertThat(response.statusCode()).isEqualTo(200);
        Map<?, ?> help = (Map<?, ?>) Json.parse(response.body());
        assertThat(help.get("title")).isEqualTo("DPaint Help");
        assertThat((List<?>) help.get("topics")).extracting(block -> String.valueOf(((Map<?, ?>) block).get("anchor"))).contains("pencil", "drop-shadow");
        assertThat((List<?>) help.get("guide")).extracting(block -> String.valueOf(((Map<?, ?>) block).get("kind")))
                .contains("heading", "paragraph", "list", "table", "code");
        assertThat(response.body()).contains("\"to\":\"guide#layers\"").doesNotContain("<kbd>");
    }

    @Test
    void paintsWithTheDesktopsEngine() throws Exception {
        Shown first = shown("start", Map.of());
        assertThat(first.pixels()).hasSize(800 * 600 * 4);
        String id = "?id=" + first.id();
        assertThat(shown("new" + id, Map.of("width", 100, "height", 50)).pixels()).hasSize(100 * 50 * 4);
        shown("press" + id, press("RECTANGLE", 0xFF8000, 10, 10));
        Shown drawn = shown("drag" + id, Map.of("places", List.of(15, 15, 29, 19)));
        assertThat(drawn.state().get("area")).isEqualTo(Map.of("x", 10L, "y", 10L, "width", 20L, "height", 10L));
        assertThat(Arrays.copyOf(drawn.pixels(), 4)).containsExactly((byte) 0xFF, (byte) 0x80, (byte) 0, (byte) 0xFF);
        Shown released = shown("release" + id, Map.of());
        assertThat(released.state().get("undo")).isEqualTo(true);
        assertThat(released.state().get("changed")).isEqualTo(true);
        shown("press" + id, press("CROP", 0, 0, 0));
        shown("drag" + id, Map.of("places", List.of(49, 24)));
        assertThat(shown("release" + id, Map.of()).state().get("marked"))
                .isEqualTo(Map.of("x", 0L, "y", 0L, "width", 50L, "height", 25L));
        assertThat(shown("crop" + id, Map.of()).number("width")).isEqualTo(50);
        assertThat(shown("scale" + id, Map.of("width", 100, "height", 10)).pixels()).hasSize(100 * 10 * 4);
        shown("undo" + id, Map.of());
        assertThat(shown("undo" + id, Map.of()).number("width")).isEqualTo(100);
        assertThat(shown("redo" + id, Map.of()).number("height")).isEqualTo(25);
        assertThat(shown("saved" + id, Map.of("kind", "PNG")).state().get("changed")).isEqualTo(false);
    }

    @Test
    void opensAFileAndGivesItBackAsPngOrJpeg() throws Exception {
        String id = "?id=" + shown("start", Map.of()).id();
        shown("new" + id, Map.of("width", 20, "height", 10));
        byte[] png = post("file" + id + "&kind=PNG", new byte[0]).body();
        HttpResponse<byte[]> jpeg = post("file" + id + "&kind=JPEG", new byte[0]);
        assertThat(jpeg.headers().firstValue("Content-Type")).contains("image/jpeg");
        shown("new" + id, Map.of("width", 5, "height", 5));
        assertThat(shown("open" + id, png).number("width")).isEqualTo(20);
        assertThat(problem("open" + id, "words".getBytes(StandardCharsets.UTF_8), 422))
                .isEqualTo("It isn't a PNG, JPEG, GIF or ORA picture.");
        assertThat(shown("open" + id, jpeg.body()).number("height")).isEqualTo(10);
        assertThat(problem("scale" + id, "{\"width\": 0, \"height\": 5}".getBytes(StandardCharsets.UTF_8), 422))
                .contains("1 pixel");
        assertThat(problem("crop" + id, new byte[0], 422)).contains("Mark the part");
    }

    @Test
    void layersTextMovingAndFilters() throws Exception {
        String id = "?id=" + shown("start", Map.of()).id();
        shown("new" + id, Map.of("width", 100, "height", 60));
        Shown added = shown("add" + id, Map.of());
        assertThat(added.number("layer")).isEqualTo(1);
        assertThat((List<?>) added.state().get("layers")).hasSize(2);
        shown("name" + id, Map.of("layer", 1, "name", "Words"));
        Shown written = shown("write" + id, Map.of("words", "Hi", "font", "SansSerif", "size", 20, "colour", 0xFF0000, "x", 5, "y", 5,
                "outline", 0, "outlineColour", 0));
        assertThat(written.state().get("selection")).isEqualTo(true);
        assertThat(written.state().get("layers").toString()).contains("Words");
        assertThat(shown("clear" + id, Map.of()).state().get("marked")).isNotEqualTo(written.state().get("marked"));
        shown("choose" + id, Map.of("layer", 0));
        Shown dark = shown("filter" + id, Map.of("BRIGHTNESS", -100));
        assertThat(Arrays.copyOf(dark.pixels(), 3)).containsExactly((byte) 105, (byte) 105, (byte) 105);
        shown("keep" + id, Map.of("every", true));
        assertThat(shown("undo" + id, Map.of()).pixels()[0]).isEqualTo((byte) 0xFF);
        shown("fade" + id, Map.of("layer", 1, "opacity", 40));
        shown("show" + id, Map.of("layer", 1, "visible", false));
        assertThat(shown("here" + id, Map.of()).state().get("layers").toString()).contains("40").contains("false");
        assertThat(problem("choose" + id, "{\"layer\": 7}".getBytes(StandardCharsets.UTF_8), 400)).contains("no such layer");
        assertThat(send(at("dpaint-api/fonts")).body()).contains("SansSerif");
        assertThat(shown("saved" + id, Map.of("kind", "JPEG")).state().get("notice").toString()).isNotEmpty();
        byte[] kept = post("file" + id + "&kind=ORA", new byte[0]).body();
        shown("new" + id, Map.of("width", 5, "height", 5));
        assertThat((List<?>) shown("open" + id, kept).state().get("layers")).hasSize(2);
        assertThat(problem("file" + id + "&kind=BMP", new byte[0], 400)).contains("no such kind");
    }

    @Test
    void copiesPastesTurnsAndPicks() throws Exception {
        String id = "?id=" + shown("start", Map.of()).id();
        shown("new" + id, Map.of("width", 60, "height", 40));
        shown("press" + id, press("RECTANGLE", 0xFF0000, 10, 10));
        shown("drag" + id, Map.of("places", List.of(29, 19)));
        shown("release" + id, Map.of());
        assertThat(shown("pick" + id, Map.of("x", 15, "y", 15)).state().get("picked"))
                .isEqualTo(Map.of("colour", 0xFF0000L, "words", "Picked #FF0000"));
        shown("press" + id, press("SELECT", 0, 10, 10));
        shown("drag" + id, Map.of("places", List.of(29, 19)));
        shown("release" + id, Map.of());
        byte[] part = post("copied" + id, new byte[0]).body();
        assertThat(PictureFile.open(part).image().getWidth()).isEqualTo(20);
        shown("cut" + id, Map.of());
        assertThat(shown("pick" + id, Map.of("x", 15, "y", 15)).state().get("picked").toString()).contains("#FFFFFF");
        Shown pasted = shown("paste" + id + "&x=40.50&y=30.00", part);
        assertThat((List<?>) pasted.state().get("layers")).hasSize(2);
        assertThat(pasted.state().get("selection")).isEqualTo(true);
        assertThat(pasted.state().get("marked")).isEqualTo(Map.of("x", 30L, "y", 25L, "width", 20L, "height", 10L));
        assertThat(shown("turn" + id, Map.of("how", "RIGHT", "what", "PART")).state().get("marked"))
                .isEqualTo(Map.of("x", 35L, "y", 20L, "width", 10L, "height", 20L));
        assertThat(shown("turn" + id, Map.of("how", "LEFT", "what", "PICTURE")).number("width")).isEqualTo(40);
        assertThat(problem("turn" + id, "{\"how\":\"UP\"}".getBytes(StandardCharsets.UTF_8), 400)).contains("how");
    }

    @Test
    void asksBeforePastingSomethingLarger() throws Exception {
        String id = "?id=" + shown("start", Map.of()).id();
        byte[] large = post("copied" + id, new byte[0]).body();
        shown("new" + id, Map.of("width", 60, "height", 40));
        assertThat(problem("paste" + id + "&x=1&y=1", large, 409)).contains("800 \u00d7 600 pixels");
        assertThat(shown("paste" + id + "&x=1&y=1&grow=no", large).number("width")).isEqualTo(60);
        assertThat(shown("paste" + id + "&x=1&y=1&grow=yes", large).number("width")).isEqualTo(800);
        assertThat(problem("paste" + id + "&x=1&y=1", "words".getBytes(StandardCharsets.UTF_8), 422)).contains("isn't a PNG");
    }

    @Test
    void keepsAnAnimatedGifAnimated() throws Exception {
        List<BufferedImage> pictures = new ArrayList<>();
        for (int colour : new int[] {0xFF0000, 0x00FF00, 0x0000FF}) {
            BufferedImage picture = new BufferedImage(8, 6, BufferedImage.TYPE_INT_ARGB);
            for (int i = 0; i < 48; i++) {
                picture.setRGB(i % 8, i / 8, 0xFF000000 | colour);
            }
            pictures.add(picture);
        }
        Picture animated = new Picture(8, 6, List.of(new Layer("Animation", true, 100, false, pictures)), List.of(10, 20, 30), 0);
        String id = "?id=" + shown("start", Map.of()).id();
        Shown opened = shown("open" + id, PictureFile.bytes(animated, 0, PictureFile.Kind.GIF));
        assertThat(opened.number("frames")).isEqualTo(3);
        assertThat(opened.number("milliseconds")).isEqualTo(100);
        Shown second = shown("frame" + id, Map.of("frame", 1));
        assertThat(second.number("frame")).isEqualTo(1);
        assertThat(Arrays.copyOf(second.pixels(), 3)).containsExactly((byte) 0, (byte) 0xFF, (byte) 0);
        HttpResponse<byte[]> gif = post("file" + id + "&kind=GIF", new byte[0]);
        assertThat(gif.headers().firstValue("Content-Type")).contains("image/gif");
        assertThat(shown("open" + id, gif.body()).number("frames")).isEqualTo(3);
    }

    @Test
    void selectsByColourAndFillsWithAGradient() throws Exception {
        String id = "?id=" + shown("start", Map.of()).id();
        shown("new" + id, Map.of("width", 40, "height", 30));
        shown("press" + id, press("RECTANGLE", 0xFF0000, 5, 5));
        shown("drag" + id, Map.of("places", List.of(14.5, 14.5)));
        shown("release" + id, Map.of());
        Shown marked = shown("press" + id, press("WAND", 0, 8, 8));
        assertThat(marked.state().get("selection")).isEqualTo(true);
        assertThat(marked.state().get("outlines")).asInstanceOf(org.assertj.core.api.InstanceOfAssertFactories.LIST).hasSize(1)
                .first().asString().startsWith("[5").contains("15");
        shown("release" + id, Map.of());
        Shown blended = shown("blend" + id, Map.of("from", 0, "to", 0xFFFFFF, "down", false, "where", "PART"));
        assertThat(blended.number("width")).isEqualTo(40);
        assertThat(blended.pixels()).startsWith(0, 0, 0, 255);
        shown("cancel" + id, Map.of());
        assertThat(problem("blend" + id, "{\"from\":0,\"to\":1,\"where\":\"PART\"}".getBytes(StandardCharsets.UTF_8), 422))
                .contains("Select a part first");
    }

    @Test
    void triesWordsAndShadowsAndHidesAPart() throws Exception {
        String id = "?id=" + shown("start", Map.of()).id();
        shown("new" + id, Map.of("width", 60, "height", 40));
        Map<String, Object> words = Map.of("words", "I", "font", "SansSerif", "size", 24, "bold", true, "colour", 0xFF0000,
                "x", 8, "y", 4, "outline", 2, "outlineColour", 0x0000FF);
        assertThat(shown("tryWords" + id, words).state().get("undo")).isEqualTo(false);
        assertThat(shown("cancel" + id, Map.of()).state().get("selection")).isEqualTo(false);
        Shown written = shown("write" + id, words);
        assertThat(written.state().get("undo")).isEqualTo(true);
        Map<String, Object> shadow = Map.of("colour", 0, "ACROSS", 5, "DOWN", 5, "SOFTNESS", 2, "STRENGTH", 80);
        Shown tried = shown("shadow" + id, shadow);
        assertThat(tried.state().get("marked")).isNotEqualTo(written.state().get("marked"));
        assertThat(shown("shadow" + id, Map.of()).state().get("marked")).isEqualTo(written.state().get("marked"));
        shown("shadow" + id, shadow);
        shown("keepShadow" + id, Map.of("every", false));
        shown("filter" + id, Map.of("PIXELATE", 8, "SEPIA", 40));
        shown("keep" + id, Map.of("every", false));
        shown("undo" + id, Map.of());
        shown("undo" + id, Map.of());
        assertThat(shown("undo" + id, Map.of()).state().get("undo")).isEqualTo(false);
        assertThat(problem("shadow" + id, "{\"colour\":0}".getBytes(StandardCharsets.UTF_8), 400)).contains("ACROSS");
    }

    @Test
    void makesAnAnimation() throws Exception {
        String id = "?id=" + shown("start", Map.of()).id();
        assertThat(problem("removeFrame" + id, new byte[0], 422)).contains("only frame");
        Shown made = shown("new" + id, Map.of("width", 8, "height", 6, "animation", true));
        assertThat(made.state().get("animation")).isEqualTo(true);
        assertThat(shown("addFrame" + id, Map.of()).number("frame")).isEqualTo(1);
        assertThat(shown("copyFrame" + id, Map.of()).number("frames")).isEqualTo(3);
        assertThat(shown("moveFrame" + id, Map.of("by", -2)).number("frame")).isZero();
        Shown timed = shown("time" + id, Map.of("seconds", 0.4, "every", false, "percent", 100, "forever", false, "times", 2));
        assertThat(timed.number("milliseconds")).isEqualTo(400);
        assertThat(timed.number("repeats")).isEqualTo(2);
        assertThat(shown("undo" + id, Map.of()).number("milliseconds")).isEqualTo(100);
        assertThat(shown("removeFrame" + id, Map.of()).number("frames")).isEqualTo(2);
    }

    @Test
    void eachPageHasItsOwnPictureUntilItsClosed() throws Exception {
        String one = "?id=" + shown("start", Map.of()).id();
        shown("new" + one, Map.of("width", 7, "height", 7));
        for (int i = 1; i < PaintApi.MOST_OPEN; i++) {
            assertThat(shown("start", Map.of()).number("width")).isEqualTo(800);
        }
        assertThat(problem("start", new byte[0], 409)).contains("Close one");
        assertThat(shown("cancel" + one, Map.of()).number("width")).isEqualTo(7);
        assertThat(post("close" + one, new byte[0]).statusCode()).isEqualTo(200);
        assertThat(problem("undo" + one, new byte[0], 410)).contains("Reload");
        shown("start", Map.of());
    }

    @Test
    void aPageThatIsNotHeardFromMakesRoomForANewOne() throws Exception {
        String kept = "?id=" + shown("start", Map.of()).id();
        String gone = "?id=" + shown("start", Map.of()).id();
        for (int i = 2; i < PaintApi.MOST_OPEN; i++) {
            shown("start", Map.of());
        }
        now = now.plus(PaintApi.GONE).plusSeconds(1);
        shown("here" + kept, Map.of());
        assertThat(shown("here" + gone, Map.of()).number("width")).as("kept until there's no room").isEqualTo(800);
        now = now.plus(PaintApi.GONE).plusSeconds(1);
        shown("here" + kept, Map.of());
        shown("start", Map.of());
        assertThat(shown("here" + kept, Map.of()).number("width")).isEqualTo(800);
        assertThat(problem("here" + gone, new byte[0], 410)).contains("Reload");
    }

    @Test
    void refusesWhatItDoesNotKnow() throws Exception {
        String id = "?id=" + shown("start", Map.of()).id();
        problem("press" + id, "words".getBytes(StandardCharsets.UTF_8), 400);
        problem("press" + id, "{\"tool\": \"SPRAY\"}".getBytes(StandardCharsets.UTF_8), 400);
        problem("drag" + id, "{\"places\": [\"x\"]}".getBytes(StandardCharsets.UTF_8), 400);
        problem("drag" + id, new byte[PaintApi.MOST_TEXT + 1], 413);
        problem("elsewhere" + id, new byte[0], 404);
        assertThat(send(at("dpaint-api/elsewhere")).statusCode()).isEqualTo(404);
    }

    @Test
    void onlyThisComputersOwnPageCanUseIt() throws Exception {
        assertThat(send(at("dpaint-api/start").POST(HttpRequest.BodyPublishers.ofString("{}"))).statusCode())
                .as("no header").isEqualTo(403);
        try (Socket socket = new Socket("localhost", web.port())) {
            socket.getOutputStream().write(("GET /dpaint-api/info HTTP/1.1\r\nHost: elsewhere.example\r\n"
                    + "Connection: close\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
            assertThat(new String(socket.getInputStream().readAllBytes(), StandardCharsets.UTF_8)).contains(" 403 ");
        }
    }

    @Test
    void servesThePageAndAbout() throws Exception {
        HttpResponse<String> top = send(at(""));
        assertThat(top.statusCode()).isEqualTo(302);
        assertThat(top.headers().firstValue("Location")).contains("/dpaint/");
        assertThat(send(at("dpaint/")).body()).isEqualTo("the page");
        assertThat(send(at("dpaint-api/info")).body()).contains("Built by Image 7 Synthetics");
        assertThat(send(at("dpaint-api/logo.png")).headers().firstValue("Content-Type")).contains("image/png");
        assertThat(DPaintWeb.isDPaint(web.url())).isTrue();
    }

    @Test
    void readsItsOptionsAndFindsTheSite() throws Exception {
        assertThat(DPaintWeb.Options.parse()).isEqualTo(new DPaintWeb.Options(8500, false, Reach.LOCAL, Optional.empty(), false));
        assertThat(DPaintWeb.Options.parse("--open", "--port", "9000").port()).isEqualTo(9000);
        assertThatThrownBy(() -> DPaintWeb.Options.parse("--colour")).hasMessageContaining("--colour");
        assertThat(DPaintWeb.Options.parse("--open", "--no-open").open()).isFalse();
        assertThat(OwnSite.find(DPaintInfo.PROGRAM, List.of(folder)).web()).contains(folder.resolve("site"));
        assertThat(OwnSite.find(DPaintInfo.PROGRAM, List.of(folder.resolve("nowhere/very/deep"))).web()).isEmpty();
    }

    private WebLoginCheck login() {
        return new WebLoginCheck(DPaintInfo.PROGRAM, "dpaint-api/", PaintApi.HEADER, "fonts", folder.resolve("login"),
                (reach, logins, owner) -> {
                    DPaintWeb started = DPaintWeb.start(new DPaintWeb.Options(0, true, reach,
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

    @Test
    void eachPersonHasTheirOwnPictures() throws Exception {
        String before = shown("start", Map.of()).id();   // painted before there was a login
        WebLoginCheck.Browser owner = new WebLoginCheck.Browser(web.url(), "dpaint-api/", PaintApi.HEADER);
        owner.turnOn("Dana");
        assertThat(owner.post("here?id=" + before, Map.of()).statusCode()).as("it's still there").isEqualTo(200);
        assertThat(owner.press("add", "added", "Sam", "level", "User", "first", WebLoginCheck.PASSWORD, "firstAgain",
                WebLoginCheck.PASSWORD).get("message")).isEqualTo("Sam can log in.");
        WebLoginCheck.Browser sam = new WebLoginCheck.Browser(web.url(), "dpaint-api/", PaintApi.HEADER);
        sam.logIn("Sam");
        for (String route : List.of("here", "file", "copied", "close")) {
            int answer = sam.post(route + "?id=" + before + "&kind=PNG", Map.of()).statusCode();
            assertThat(answer).as(route).isEqualTo(route.equals("close") ? 200 : 410);
        }
        assertThat(owner.post("here?id=" + before, Map.of()).statusCode()).as("Sam couldn't close it").isEqualTo(200);
        String sams = new String(sam.post("start", Map.of()).body(), StandardCharsets.UTF_8).replaceAll("(?s).*?\"id\":\\s*\"([0-9a-f-]{36})\".*", "$1");
        assertThat(sam.post("here?id=" + sams, Map.of()).statusCode()).isEqualTo(200);
        assertThat(owner.post("here?id=" + sams, Map.of()).statusCode()).as("nor the owner Sam's").isEqualTo(410);

        // Sam can't turn it off, or add anyone.
        assertThat(sam.press("off").get("message")).isEqualTo("Only the owner can do that.");
        assertThat(sam.press("add", "added", "Eve", "level", "User", "first", "12345678", "firstAgain", "12345678").get("bad")).isEqualTo(true);
        // Turned off, Sam is out at once, and can't come back.
        Map<?, ?> people = owner.login();
        String id = people.toString().replaceAll("(?s).*\\{(?=[^{}]*Sam \\(User\\))[^{}]*id=([0-9a-f-]{36}).*", "$1");
        assertThat(owner.press("stop", "person", id).get("message")).isEqualTo("They can't log in any more.");
        assertThat(sam.get("fonts").statusCode()).isEqualTo(401);
        assertThat(sam.press("in", "name", "Sam", "password", WebLoginCheck.PASSWORD).get("message")).isEqualTo("This login isn't allowed in. Ask the owner.");
        // With the login off again, nothing is hidden.
        owner.press("off");
        assertThat(shown("here?id=" + sams, Map.of()).id()).isEqualTo(sams);
    }

    private HostedCheck hosted() {
        return new HostedCheck(DPaintInfo.PROGRAM, "dpaint-api/", PaintApi.HEADER, "fonts", folder.resolve("data"), hosting ->
                started(DPaintWeb.host(new DPaintWeb.Options(0, false, Reach.LOCAL, Optional.of(folder.resolve("site")), false), hosting, clock)));
    }

    private static AutoCloseable started(DPaintWeb web) {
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

    /** An open page says it's there each minute. That alone doesn't keep someone logged in, or a picture for ever. */
    @Test
    void hostedAPictureLeftTooLongIsLetGo() throws Exception {
        HostedCheck check = hosted();
        Files.createDirectories(folder.resolve("data"));
        Map<String, String> settings = check.settings();
        settings.put(Hosting.IDLE, "30");
        Hosting hosting = check.hosting(settings);
        try (AutoCloseable server = started(DPaintWeb.host(DPaintWeb.Options.parse("--site", folder.resolve("site").toString()), hosting, clock))) {
            assertThat(server).isNotNull();
            HostedCheck.Visitor owner = check.visitor(hosting).in();
            String id = owner.post("start", Map.of()).text().replaceAll("(?s).*?\"id\":\\s*\"([0-9a-f-]{36})\".*", "$1");
            String here = "here?id=" + id;
            for (int i = 0; i < 29; i++) {
                now = now.plus(Duration.ofMinutes(1));
                assertThat(owner.post(here, Map.of()).status()).isEqualTo(200);
            }
            now = now.plus(Duration.ofMinutes(2));
            assertThat(owner.post(here, Map.of()).status()).as("left for half an hour").isEqualTo(401);
            owner.in();
            assertThat(owner.post(here, Map.of()).status()).as("the picture is still there").isEqualTo(200);
            now = now.plus(Duration.ofMinutes(31));
            owner.in();
            HostedCheck.Answer gone = owner.post(here, Map.of());
            assertThat(gone.status()).isEqualTo(410);
            assertThat(gone.text()).contains("left too long");
        }
    }
}
