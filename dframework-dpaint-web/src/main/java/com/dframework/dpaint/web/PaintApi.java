package com.dframework.dpaint.web;

import com.dframework.core.DFramework;
import com.dframework.core.export.ExportException;
import com.dframework.core.export.OwnExport;
import com.dframework.core.json.Json;
import com.dframework.core.json.JsonException;
import com.dframework.core.login.LoginException;
import com.dframework.core.login.WebLogin;
import com.dframework.core.login.Who;
import com.dframework.dpaint.Amount;
import com.dframework.dpaint.Area;
import com.dframework.dpaint.Brush;
import com.dframework.dpaint.Clip;
import com.dframework.dpaint.Colours;
import com.dframework.dpaint.DPaintInfo;
import com.dframework.host.Callers;
import com.dframework.dpaint.Filters;
import com.dframework.dpaint.Gradient;
import com.dframework.dpaint.Help;
import com.dframework.dpaint.PaintException;
import com.dframework.dpaint.PictureFile;
import com.dframework.dpaint.Shadow;
import com.dframework.dpaint.Studio;
import com.dframework.dpaint.Timing;
import com.dframework.dpaint.Tool;
import com.dframework.dpaint.Turn;
import com.dframework.dpaint.Words;
import com.dframework.dpaint.Zoom;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import java.awt.image.BufferedImage;
import java.io.BufferedOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * DPaint's API for the browser, under {@value #PATH}.
 *
 * <ul>
 *   <li>{@code GET login}, {@code POST login}: the login, and the Login window;</li>
 *   <li>{@code GET info}, {@code GET logo.png}: the tools, the colours, the filters, the zooms and About;</li>
 *   <li>{@code GET fonts}: the fonts on this computer;</li>
 *   <li>{@code GET export}: the kinds of export, and why some can't be made here; {@code POST export?kind=WEB}: DPaint as a
 *       zip ({@link OwnExport}), with nothing of the picture in it;</li>
 *   <li>{@code POST start}: a new blank picture, with an id for the rest to name, as {@code ?id=};</li>
 *   <li>{@code POST new}, {@code open} (a file's contents), {@code press}, {@code drag}, {@code release}, {@code cancel},
 *       {@code undo}, {@code redo}, {@code crop}, {@code scale}, {@code clear}, {@code write}, {@code filter}, {@code keep},
 *       {@code frame}, {@code saved}, and for layers {@code choose}, {@code add}, {@code copy}, {@code remove},
 *       {@code move}, {@code merge}, {@code name}, {@code show} and {@code fade}: what the desktop's {@link Studio} does;</li>
 *   <li>{@code POST tryWords}, {@code shadow} (nothing, for none) and {@code keepShadow};</li>
 *   <li>{@code POST cut}, {@code turn} and {@code pick}, which adds the colour at a place to the answer;</li>
 *   <li>{@code POST copied}: the selected part, or else the layer, as a PNG file for the browser to put on the clipboard;</li>
 *   <li>{@code POST paste?x=&y=&grow=} (a file's contents): a new layer. If it's larger than the picture and {@code grow}
 *       isn't {@code yes} or {@code no}, the answer is 409 and what to ask;</li>
 *   <li>{@code POST file?kind=PNG}: the picture as a file's contents, for the browser to save;</li>
 *   <li>{@code POST here}, each minute, as a page that isn't heard from for a while can lose its picture to a new one;</li>
 *   <li>{@code POST close}: forgets the picture.</li>
 * </ul>
 *
 * <p>Each answer about the picture is the length of some JSON, in four bytes, then the JSON, then the pixels to show again:
 * red, green, blue and alpha, row by row, for the area the JSON names. So the browser paints nothing itself.
 *
 * <p>The pictures are kept in this program's memory, one for each page that's open, and go nowhere else. {@link WebLogin}
 * says who may use it: with no login, only this computer. Each {@code POST} needs the header {@value #HEADER}, which another site's page can't send.
 */
final class PaintApi implements HttpHandler {

    static final String PATH = "/dpaint-api/";
    static final String HEADER = "X-DPaint";
    static final String COOKIE = "dpaint";
    /** The most text a request may send, other than a picture. */
    static final int MOST_TEXT = 1 << 20;
    /** The most pictures one person can have open at once. */
    static final int MOST_OPEN = 8;

    /** After this long without a word, a page has gone. */
    static final Duration GONE = Duration.ofMinutes(30);

    /** What anyone may ask for, logged in or not. */
    private static final Set<String> OPEN = Set.of("info", "help", "logo.png");
    private static final Pattern PLACE = Pattern.compile("(?:^|&)([xy])=(-?[0-9]+(?:\\.[0-9]+)?)(?=&|$)");
    private static final Pattern ID = Pattern.compile("(?:^|&)id=([0-9a-f-]{36})(?:&|$)");

    private final Map<String, Opened> open = new ConcurrentHashMap<>();
    private final WebLogin login;
    /** When each picture's page was last heard from. An open page asks {@code here} every minute. */
    private final Map<String, Instant> heard = new ConcurrentHashMap<>();
    private final Clock clock;
    private final OwnExport export;

    PaintApi(Clock clock, WebLogin login, OwnExport export) {
        this.login = login;
        this.clock = clock;
        this.export = export;
    }

    /** A picture, and whose it is: {@link Who#place}. */
    private record Opened(Studio studio, String place) {
    }

    /** A request that can't be done, and why. */
    private static final class Refused extends Exception {

        private static final long serialVersionUID = 1L;
        private final int status;

        Refused(int status, String why) {
            super(why);
            this.status = status;
        }
    }

    /** In hosted mode, what isn't begun when the server's memory is nearly full. */
    static boolean needsRoom(String path) {
        return List.of("start", "new", "open", "paste", "add", "copy", "addFrame", "copyFrame", "scale").contains(path.substring(path.lastIndexOf('/') + 1));
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            exchange.getResponseHeaders().set("Cache-Control", "no-store");
            exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
            exchange.getResponseHeaders().set("Cross-Origin-Resource-Policy", "same-origin");
            try {
                answer(exchange);
            } catch (LoginException e) {
                send(exchange, 401, Map.of("error", e.getMessage()));
            } catch (Refused e) {
                send(exchange, e.status, Map.of("error", e.getMessage()));
            } catch (PaintException | ExportException e) {
                send(exchange, 422, Map.of("error", e.getMessage()));
            } catch (OutOfMemoryError e) {
                send(exchange, 507, Map.of("error", "There isn't enough memory for a picture this large."));
            } catch (IOException | RuntimeException e) {
                send(exchange, 500, Map.of("error", e.getMessage() == null ? e.toString() : e.getMessage()));
            }
        }
    }

    private void answer(HttpExchange exchange) throws IOException, Refused, PaintException, ExportException, LoginException {
        WebLogin.Caller caller = Callers.of(exchange);
        Optional<String> refusal = login.refusal(caller);
        if (refusal.isPresent()) {
            throw new Refused(403, refusal.get());
        }
        String route = exchange.getRequestURI().getPath().substring(PATH.length());
        if (exchange.getRequestMethod().equals("GET")) {
            if (route.equals("login")) {
                logIn(exchange, login.screen(caller));
                return;
            }
            if (!OPEN.contains(route)) {
                login.enter(caller);
            }
            switch (route) {
                case "info" -> {
                    Map<String, Object> info = info();
                    info.put("mayExport", login.hosting().isEmpty());
                    send(exchange, 200, info);
                }
                case "fonts" -> send(exchange, 200, Map.of("fonts", Words.fonts()));
                case "export" -> {
                    offered();
                    send(exchange, 200, export.describe());
                }
                case "help" -> send(exchange, 200, Help.DECK.pages());
                case "logo.png" -> logo(exchange);
                default -> throw new Refused(404, "There's nothing at " + route + ".");
            }
            return;
        }
        if (!exchange.getRequestMethod().equals("POST")) {
            throw new Refused(405, "This takes only GET and POST.");
        }
        if (exchange.getRequestHeaders().getFirst(HEADER) == null) {
            throw new Refused(403, "This needs the " + HEADER + " header.");
        }
        if (route.equals("login")) {
            logIn(exchange, login.press(caller, json(body(exchange, MOST_TEXT))));
            return;
        }
        // Whose pictures they may have. With no login, anyone at this computer may have any, by its id.
        Optional<Who> who = login.enter(caller, !route.equals("here"));
        letGo();
        String place = who.map(Who::place).orElse("");
        boolean any = who.isEmpty();
        if (route.equals("start")) {
            start(exchange, place);
            return;
        }
        if (route.equals("export")) {
            offered();
            body(exchange, MOST_TEXT);
            export.send(exchange.getRequestURI().getQuery(), zip -> {
                exchange.getResponseHeaders().set("Content-Type", "application/zip");
                exchange.sendResponseHeaders(200, Files.size(zip));
                Files.copy(zip, exchange.getResponseBody());
            });
            return;
        }
        String query = exchange.getRequestURI().getQuery();
        Matcher id = ID.matcher(query == null ? "" : query);
        String which = id.find() ? id.group(1) : "";
        if (route.equals("close")) {
            if (mine(which, place, any) != null) {
                open.remove(which);
                heard.remove(which);
            }
            send(exchange, 200, Map.of());
            return;
        }
        Studio studio = mine(which, place, any);
        if (studio == null) {
            throw new Refused(410, login.hosting().isPresent()
                    ? "DPaint no longer has this picture: its server was started again, or the picture was left too long. Reload the page to go on."
                    : "DPaint's server was started again, so it no longer has this picture. Reload the page to go on.");
        }
        heard.put(which, clock.instant());
        // Read before the picture is held, so that a slow request can't hold up the others.
        byte[] body = body(exchange, route.equals("open") || route.equals("paste") ? PictureFile.MOST_BYTES : MOST_TEXT);
        if (route.equals("file")) {
            PictureFile.Kind kind = kind(query.replaceAll(".*kind=([A-Z]+).*", "$1"));
            byte[] file;
            synchronized (studio) {
                file = PictureFile.bytes(studio.picture(), studio.frame(), kind);
            }
            bytes(exchange, 200, kind.type(), file);
            return;
        }
        if (route.equals("copied")) {
            PictureFile.Opened copied;
            synchronized (studio) {
                copied = Clip.picture(studio.copied());
            }
            bytes(exchange, 200, PictureFile.Kind.PNG.type(), PictureFile.bytes(copied.picture(), 0, PictureFile.Kind.PNG));
            return;
        }
        Map<?, ?> asked = route.equals("open") || route.equals("paste") ? Map.of() : json(body);
        Map<String, Object> state;
        Area area;
        int[] pixels;
        synchronized (studio) {
            String notice = "";
            if (route.equals("open")) {
                PictureFile.Opened opened = PictureFile.open(body);
                studio.open(opened);
                notice = opened.notice();
                area = studio.all();
            } else if (route.equals("paste")) {
                PictureFile.Opened opened = PictureFile.open(body);
                notice = opened.pasteNotice();
                area = paste(studio, opened.image(), query);
            } else {
                area = act(studio, route, asked);
                if (route.equals("saved")) {
                    notice = PictureFile.lost(studio.picture(), studio.frame(), kind(asked.get("kind")));
                }
            }
            state = state(studio, which, area, notice);
            if (route.equals("pick")) {
                int colour = studio.colourAt(number(asked, "x"), number(asked, "y"));
                state.put("picked", Map.of("colour", colour, "words", Colours.picked(colour)));
            }
            pixels = studio.pixels(area);
        }
        picture(exchange, state, pixels);
    }

    private static Area paste(Studio studio, BufferedImage image, String query) throws Refused, PaintException {
        double x = 0;
        double y = 0;
        for (Matcher place = PLACE.matcher(query); place.find();) {
            double at = Double.parseDouble(place.group(2));
            if (place.group(1).equals("x")) {
                x = at;
            } else {
                y = at;
            }
        }
        boolean grow = query.contains("grow=yes");
        String question = studio.tooLarge(image);
        if (!question.isEmpty() && !grow && !query.contains("grow=no")) {
            throw new Refused(409, question);
        }
        return studio.paste(image, x, y, grow);
    }

    /** This picture, if it's theirs. Someone else's is as if it weren't there. */
    private Studio mine(String id, String place, boolean any) {
        Opened opened = open.get(id);
        return opened == null || !any && !opened.place().equals(place) ? null : opened.studio();
    }

    private long count(String place) {
        return open.values().stream().filter(each -> each.place().equals(place)).count();
    }

    /** An export is made in a folder of the server's own, and is for whoever has a computer to run it on. */
    private void offered() throws Refused {
        if (login.hosting().isPresent()) {
            throw new Refused(403, OwnExport.NOT_HOSTED);
        }
    }

    private void logIn(HttpExchange exchange, WebLogin.Reply reply) throws IOException {
        if (!reply.cookie().isEmpty()) {
            exchange.getResponseHeaders().add("Set-Cookie", reply.cookie());
        }
        send(exchange, 200, reply.json());
    }

    private void start(HttpExchange exchange, String place) throws IOException, Refused {
        body(exchange, MOST_TEXT);
        if (count(place) >= MOST_OPEN) {
            letGo(GONE);
        }
        if (count(place) >= MOST_OPEN) {
            throw new Refused(409, "DPaint has " + MOST_OPEN + " pictures open already. Close one of its other pages first.");
        }
        Studio studio = new Studio();
        String id = UUID.randomUUID().toString();
        heard.put(id, clock.instant());
        open.put(id, new Opened(studio, place));
        picture(exchange, state(studio, id, studio.all(), ""), studio.pixels(studio.all()));
    }

    /** Lets go of pictures whose pages haven't been heard from for this long: one that crashed never said it was closing. */
    private void letGo(Duration after) {
        Instant gone = clock.instant().minus(after);
        heard.entrySet().removeIf(each -> each.getValue().isBefore(gone) && open.remove(each.getKey()) != null);
    }

    /** On a cloud host, a picture is let go once its page has been shut out, for being left, for as long again. */
    private void letGo() {
        login.hosting().ifPresent(hosting -> letGo(hosting.idle()));
    }

    private static PictureFile.Kind kind(Object name) throws Refused {
        return Arrays.stream(PictureFile.Kind.values()).filter(each -> each.name().equals(name)).findFirst()
                .orElseThrow(() -> new Refused(400, "There's no such kind of file."));
    }

    private static Area act(Studio studio, String route, Map<?, ?> asked) throws Refused, PaintException {
        return switch (route) {
            case "new" -> {
                studio.start(whole(asked, "width"), whole(asked, "height"), Boolean.TRUE.equals(asked.get("animation")));
                yield studio.all();
            }
            case "press" -> studio.press(brush(asked), number(asked, "x"), number(asked, "y"));
            case "drag" -> studio.drag(places(asked));
            case "release" -> {
                studio.release();
                yield Area.NONE;
            }
            case "cancel" -> studio.cancel();
            case "undo" -> studio.undo();
            case "redo" -> studio.redo();
            case "crop" -> studio.crop();
            case "scale" -> studio.scale(whole(asked, "width"), whole(asked, "height"));
            case "clear" -> studio.clear();
            case "cut" -> studio.cut();
            case "turn" -> studio.turn(one(Turn.values(), asked, "how"), one(Turn.What.values(), asked, "what"));
            case "pick" -> Area.NONE;
            case "write" -> studio.write(words(asked), whole(asked, "colour"), number(asked, "x"), number(asked, "y"));
            case "tryWords" -> studio.tryWords(words(asked), whole(asked, "colour"), number(asked, "x"), number(asked, "y"));
            case "filter" -> studio.filter(filters(asked));
            case "keep" -> {
                studio.keepFilters(Boolean.TRUE.equals(asked.get("every")));
                yield Area.NONE;
            }
            case "shadow" -> studio.shadow(asked.isEmpty() ? null : shadow(asked));
            case "keepShadow" -> {
                studio.keepShadow(Boolean.TRUE.equals(asked.get("every")));
                yield Area.NONE;
            }
            case "blend" -> studio.blend(new Gradient(whole(asked, "from"), whole(asked, "to"),
                    Boolean.TRUE.equals(asked.get("down")), one(Gradient.Where.values(), asked, "where")));
            case "frame" -> studio.showFrame(whole(asked, "frame"));
            case "addFrame" -> studio.addFrame();
            case "copyFrame" -> studio.copyFrame();
            case "moveFrame" -> studio.moveFrame(whole(asked, "by"));
            case "removeFrame" -> studio.removeFrame();
            case "time" -> studio.time(new Timing(number(asked, "seconds"), Boolean.TRUE.equals(asked.get("every")),
                    whole(asked, "percent"), Boolean.TRUE.equals(asked.get("forever")), whole(asked, "times")));
            case "choose" -> studio.choose(layer(studio, asked));
            case "add" -> studio.addLayer();
            case "copy" -> studio.copyLayer();
            case "remove" -> studio.removeLayer();
            case "move" -> studio.moveLayer(whole(asked, "by"));
            case "merge" -> studio.mergeDown();
            case "name" -> studio.nameLayer(layer(studio, asked), text(asked, "name"));
            case "show" -> studio.showLayer(layer(studio, asked), Boolean.TRUE.equals(asked.get("visible")));
            case "fade" -> studio.fadeLayer(layer(studio, asked), whole(asked, "opacity"));
            case "here" -> Area.NONE;
            case "saved" -> {
                studio.saved();
                yield Area.NONE;
            }
            default -> throw new Refused(404, "There's nothing at " + route + ".");
        };
    }

    private static <E extends Enum<E>> E one(E[] all, Map<?, ?> asked, String key) throws Refused {
        return Arrays.stream(all).filter(each -> each.name().equals(asked.get(key))).findFirst()
                .orElseThrow(() -> new Refused(400, "The request has no such " + key + "."));
    }

    private static Brush brush(Map<?, ?> asked) throws Refused {
        Tool tool = Arrays.stream(Tool.values()).filter(each -> each.name().equals(asked.get("tool"))).findFirst()
                .orElseThrow(() -> new Refused(400, "There's no such tool."));
        return new Brush(tool, whole(asked, "colour"), whole(asked, "thickness"), Boolean.TRUE.equals(asked.get("filled")),
                Boolean.TRUE.equals(asked.get("matching")), whole(asked, "strength"), whole(asked, "tolerance"));
    }

    private static int layer(Studio studio, Map<?, ?> asked) throws Refused {
        int layer = whole(asked, "layer");
        if (layer < 0 || layer >= studio.picture().layers().size()) {
            throw new Refused(400, "There's no such layer.");
        }
        return layer;
    }

    private static Words words(Map<?, ?> asked) throws Refused {
        return new Words(text(asked, "words"), text(asked, "font"), whole(asked, "size"),
                Boolean.TRUE.equals(asked.get("bold")), Boolean.TRUE.equals(asked.get("italic")), whole(asked, "outline"),
                whole(asked, "outlineColour"));
    }

    private static Shadow shadow(Map<?, ?> asked) throws Refused {
        Shadow shadow = Shadow.USUAL.withColour(whole(asked, "colour"));
        for (Shadow.Kind kind : Shadow.Kind.values()) {
            shadow = shadow.with(kind, whole(asked, kind.name()));
        }
        return shadow;
    }

    private static Filters filters(Map<?, ?> asked) throws Refused {
        Filters filters = Filters.NONE;
        for (Filters.Kind kind : Filters.Kind.values()) {
            if (asked.containsKey(kind.name())) {
                filters = filters.with(kind, whole(asked, kind.name()));
            }
        }
        return filters;
    }

    private static String text(Map<?, ?> asked, String key) throws Refused {
        if (asked.get(key) instanceof String text) {
            return text;
        }
        throw new Refused(400, "The request has no " + key + ".");
    }

    private static double[] places(Map<?, ?> asked) throws Refused {
        List<?> places = asked.get("places") instanceof List<?> list ? list : List.of();
        double[] numbers = new double[places.size()];
        for (int i = 0; i < numbers.length; i++) {
            if (!(places.get(i) instanceof Number number)) {
                throw new Refused(400, "A place has to be a number.");
            }
            numbers[i] = number.doubleValue();
        }
        return numbers;
    }

    private static double number(Map<?, ?> asked, String key) throws Refused {
        if (asked.get(key) instanceof Number number) {
            return number.doubleValue();
        }
        throw new Refused(400, "The request has no " + key + ".");
    }

    private static int whole(Map<?, ?> asked, String key) throws Refused {
        return (int) Math.round(Math.clamp(number(asked, key), Integer.MIN_VALUE, Integer.MAX_VALUE));
    }

    // ---- answers ----------------------------------------------------------------------------

    private static Map<String, Object> info() {
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("name", DPaintInfo.NAME);
        info.put("version", DFramework.version());
        info.put("about", DPaintInfo.about());
        info.put("tools", Arrays.stream(Tool.values()).map(PaintApi::tool).toList());
        info.put("gradient", Map.of("glyph", Gradient.GLYPH, "hint", Gradient.HINT, "wheres",
                Arrays.stream(Gradient.Where.values()).map(where -> Map.of("id", where.name(), "label", where.label())).toList()));
        info.put("faintest", Brush.FAINTEST);
        info.put("filters", Arrays.stream(Filters.Kind.values()).map(kind -> amount(kind.name(), kind)).toList());
        info.put("shadow", Arrays.stream(Shadow.Kind.values()).map(kind -> amount(kind.name(), kind)).toList());
        info.put("thickestOutline", Words.THICKEST_OUTLINE);
        info.put("turns", Arrays.stream(Turn.values()).map(turn -> Map.of("id", turn.name(), "label", turn.label())).toList());
        info.put("turned", Arrays.stream(Turn.What.values()).map(what -> Map.of("id", what.name(), "label", what.label())).toList());
        info.put("colours", Colours.ALL.stream().map(Colours::hex).toList());
        info.put("thickest", Brush.THICKEST);
        info.put("zooms", Zoom.STEPS);
        return info;
    }

    private static Map<String, Object> amount(String id, Amount kind) {
        return Map.of("id", id, "label", kind.label(), "least", kind.least(), "most", kind.most(), "first", kind.first());
    }

    private static Map<String, Object> tool(Tool tool) {
        Map<String, Object> each = new LinkedHashMap<>();
        each.put("id", tool.name());
        each.put("label", tool.label());
        each.put("hint", tool.hint());
        each.put("glyph", tool.glyph());
        each.put("thickness", tool.hasThickness());
        each.put("strength", tool.hasStrength());
        each.put("tolerance", tool.hasTolerance());
        each.put("fills", tool.canBeFilled());
        each.put("matches", tool.canMatch());
        each.put("moves", tool.canMove());
        each.put("picks", tool.canPick());
        return each;
    }

    private static Map<String, Object> state(Studio studio, String id, Area area, String notice) {
        Map<String, Object> state = new LinkedHashMap<>();
        state.put("id", id);
        state.put("width", studio.width());
        state.put("height", studio.height());
        state.put("area", area(area));
        state.put("marked", area(studio.marked()));
        state.put("selection", studio.isSelection());
        state.put("outlines", studio.outlines().stream()
                .map(line -> Arrays.stream(line).mapToObj(place -> Math.round(10 * place) / 10.0).toList()).toList());
        state.put("layers", studio.picture().layers().stream().map(layer -> Map.of("name", layer.name(),
                "visible", layer.visible(), "opacity", layer.opacity(), "animated", layer.isAnimated())).toList());
        state.put("layer", studio.layer());
        state.put("frames", studio.picture().frames());
        state.put("frame", studio.frame());
        state.put("milliseconds", studio.picture().milliseconds(studio.frame()));
        state.put("animation", studio.picture().isAnimation());
        state.put("repeats", studio.picture().loops());
        state.put("hint", studio.hint());
        state.put("undo", studio.canUndo());
        state.put("redo", studio.canRedo());
        state.put("changed", studio.isChanged());
        state.put("notice", notice);
        return state;
    }

    private static Map<String, Object> area(Area area) {
        return Map.of("x", area.x(), "y", area.y(), "width", area.width(), "height", area.height());
    }

    private static void picture(HttpExchange exchange, Map<String, Object> state, int[] pixels) throws IOException {
        byte[] words = Json.write(state).getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/octet-stream");
        exchange.sendResponseHeaders(200, 4L + words.length + 4L * pixels.length);
        try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(exchange.getResponseBody(), 1 << 16))) {
            out.writeInt(words.length);
            out.write(words);
            byte[] row = new byte[1 << 16];
            int at = 0;
            for (int pixel : pixels) {
                row[at++] = (byte) (pixel >> 16);
                row[at++] = (byte) (pixel >> 8);
                row[at++] = (byte) pixel;
                row[at++] = (byte) (pixel >>> 24);
                if (at == row.length) {
                    out.write(row);
                    at = 0;
                }
            }
            out.write(row, 0, at);
        }
    }

    private static byte[] body(HttpExchange exchange, int most) throws IOException, Refused {
        byte[] data = exchange.getRequestBody().readNBytes(most + 1);
        if (data.length > most) {
            throw new Refused(413, "The file is too large. The most is " + (most >> 20) + " MB.");
        }
        return data;
    }

    private static Map<?, ?> json(byte[] data) throws Refused {
        if (data.length == 0) {
            return Map.of();
        }
        try {
            if (Json.parse(new String(data, StandardCharsets.UTF_8)) instanceof Map<?, ?> map) {
                return map;
            }
        } catch (JsonException e) {
            // said below
        }
        throw new Refused(400, "That request isn't JSON.");
    }

    private static void logo(HttpExchange exchange) throws IOException {
        try (InputStream in = DPaintInfo.class.getResourceAsStream(DPaintInfo.LOGO)) {
            if (in == null) {
                throw new IOException("The logo is missing.");
            }
            bytes(exchange, 200, "image/png", in.readAllBytes());
        }
    }

    private static void send(HttpExchange exchange, int status, Map<String, ?> answer) throws IOException {
        bytes(exchange, status, "application/json; charset=utf-8", Json.write(answer).getBytes(StandardCharsets.UTF_8));
    }

    private static void bytes(HttpExchange exchange, int status, String type, byte[] data) throws IOException {
        exchange.getResponseHeaders().set("Content-Type", type);
        exchange.sendResponseHeaders(status, data.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(data);
        }
    }
}
