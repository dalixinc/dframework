package com.dframework.dvisualiser.web;

import com.dframework.core.export.ExportException;
import com.dframework.core.export.OwnExport;
import com.dframework.core.DFramework;
import com.dframework.core.json.Json;
import com.dframework.core.json.JsonException;
import com.dframework.core.login.LoginException;
import com.dframework.core.login.WebLogin;
import com.dframework.dvisualiser.Bounds;
import com.dframework.dvisualiser.Curve;
import com.dframework.dvisualiser.DVisualiserInfo;
import com.dframework.host.Callers;
import com.dframework.dvisualiser.Graph;
import com.dframework.dvisualiser.Help;
import com.dframework.dvisualiser.Palette;
import com.dframework.dvisualiser.Range;
import com.dframework.dvisualiser.Sheet;
import com.dframework.dvisualiser.Waves;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.DoubleUnaryOperator;
import java.util.regex.Pattern;

/**
 * DVisualiser's API for the browser, under {@value #PATH}.
 *
 * <ul>
 *   <li>{@code GET login}, {@code POST login}: the login, and the Login window;</li>
 *   <li>{@code GET info}, {@code GET logo.png}: About;</li>
 *   <li>{@code POST graph}: what's on the screen, as typed. The answer is what to draw, and what's wrong beside each
 *       thing that is;</li>
 *   <li>{@code POST waves}: which sine waves to add on the Fourier screen. The answer is what to draw and say.</li>
 * </ul>
 *
 * <p>Nothing is kept between requests: each one builds a {@link Sheet} or {@link Waves}, so the browser has the desktop's own rules.
 * {@link WebLogin} says who may use it: with no login, only this computer. Each {@code POST} needs the header {@value #HEADER}, which another site's page can't send.
 */
final class GraphApi implements HttpHandler {

    static final String PATH = "/dvisualiser-api/";
    static final String HEADER = "X-DVisualiser";
    static final String COOKIE = "dvisualiser";
    /** The most text a request may send. */
    static final int MOST_TEXT = 1 << 20;
    /** The most equations: far more than can be told apart. */
    static final int MOST_EQUATIONS = 100;

    /** What anyone may ask for, logged in or not. */
    private static final Set<String> OPEN = Set.of("info", "help", "logo.png");
    /** A letter that needs a value. */
    private static final Pattern LETTER = Pattern.compile("[a-z]");

    private final WebLogin login;
    private final OwnExport export;

    GraphApi(WebLogin login, OwnExport export) {
        this.login = login;
        this.export = export;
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
        return List.of("graph", "waves").contains(path.substring(path.lastIndexOf('/') + 1));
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
            } catch (ExportException e) {
                send(exchange, 422, Map.of("error", e.getMessage()));
            } catch (OutOfMemoryError e) {
                send(exchange, 507, Map.of("error", "There isn't enough memory for that."));
            } catch (IOException | RuntimeException e) {
                send(exchange, 500, Map.of("error", e.getMessage() == null ? e.toString() : e.getMessage()));
            }
        }
    }

    private void answer(HttpExchange exchange) throws IOException, Refused, ExportException, LoginException {
        WebLogin.Caller caller = Callers.of(exchange);
        Optional<String> refusal = login.refusal(caller);
        if (refusal.isPresent()) {
            throw new Refused(403, refusal.get());
        }
        String route = exchange.getRequestURI().getPath().substring(PATH.length());
        if (!OPEN.contains(route) && !route.equals("login")) {
            login.enter(caller);
        }
        if (route.equals("export") && login.hosting().isPresent()) {
            throw new Refused(403, OwnExport.NOT_HOSTED);
        }
        switch (exchange.getRequestMethod() + " " + route) {
            case "GET login" -> logIn(exchange, login.screen(caller));
            case "POST login" -> logIn(exchange, login.press(caller, json(exchange)));
            case "GET info" -> send(exchange, 200, Map.of("name", DVisualiserInfo.NAME, "version", DFramework.version(),
                    "about", DVisualiserInfo.about(), "mayExport", login.hosting().isEmpty()));
            case "GET help" -> send(exchange, 200, Help.DECK.pages());
            case "GET export" -> send(exchange, 200, export.describe());
            case "POST export" -> {
                json(exchange);
                sendExport(exchange);
            }
            case "GET logo.png" -> logo(exchange);
            case "POST graph" -> send(exchange, 200, graph(json(exchange)));
            case "POST waves" -> send(exchange, 200, waves(json(exchange)));
            default -> throw new Refused(404, "There's nothing at " + route + ".");
        }
    }

    private void logIn(HttpExchange exchange, WebLogin.Reply reply) throws IOException {
        if (!reply.cookie().isEmpty()) {
            exchange.getResponseHeaders().add("Set-Cookie", reply.cookie());
        }
        send(exchange, 200, reply.json());
    }

    /** The zip, for the page to download. */
    private void sendExport(HttpExchange exchange) throws IOException, ExportException {
        export.send(exchange.getRequestURI().getQuery(), zip -> {
            exchange.getResponseHeaders().set("Content-Type", "application/zip");
            exchange.sendResponseHeaders(200, Files.size(zip));
            Files.copy(zip, exchange.getResponseBody());
        });
    }

    // ---- the graph --------------------------------------------------------------------------

    private static Map<String, Object> graph(Map<?, ?> body) throws Refused {
        Sheet sheet = new Sheet();
        List<?> equations = body.get("equations") instanceof List<?> list ? list : List.of();
        if (equations.size() > MOST_EQUATIONS) {
            throw new Refused(400, "That's too many equations: the most is " + MOST_EQUATIONS + ".");
        }
        for (Object each : equations) {
            if (!(each instanceof Map<?, ?> equation)) {
                throw new Refused(400, "An equation here isn't one.");
            }
            String text = text(equation, "text");
            // One without a colour is new, and gets one no other has.
            Sheet.Line line = equation.get("colour") instanceof Number colour ? sheet.add(text, colour.intValue())
                    : sheet.add(text);
            line.setShown(!Boolean.FALSE.equals(equation.get("shown")));
        }
        if (body.get("letters") instanceof Map<?, ?> letters) {
            for (Object letter : letters.keySet()) {
                if (LETTER.matcher(letter.toString()).matches()) {
                    sheet.setLetter(letter.toString(), text(letters, letter.toString()));
                }
            }
        }
        set(sheet.x(), body.get("x"));
        set(sheet.y(), body.get("y"));

        Graph graph = sheet.graph();
        Map<String, Object> answer = new LinkedHashMap<>();
        answer.put("equations", sheet.lines().stream().map(line -> Map.of("problem", line.problem(), "colour",
                line.colour(), "light", hex(line.colour(), false), "dark", hex(line.colour(), true))).toList());
        answer.put("letters", sheet.letters().stream().map(letter -> Map.of("name", letter, "value",
                sheet.letterText(letter), "problem", sheet.letterProblem(letter))).toList());
        answer.put("x", axis(graph.x(), sheet.x().problem()));
        answer.put("y", axis(graph.y(), sheet.y().problem()));
        answer.put("curves", graph.curves().stream().map(curve -> curve(curve, value -> value)).toList());
        return answer;
    }

    /** The sine waves asked for. Anything left out is as it is when the desktop's Fourier screen opens. */
    private static Map<String, Object> waves(Map<?, ?> body) throws Refused {
        Waves waves = new Waves();
        if (body.get("shape") != null) {
            String wanted = text(body, "shape");
            waves.setShape(Arrays.stream(Waves.Shape.values()).filter(shape -> shape.name().equals(wanted)).findFirst()
                    .orElseThrow(() -> new Refused(400, "There's no shape called " + wanted + ".")));
        }
        if (body.get("count") instanceof Number count) {
            waves.setCount(count.intValue());
        }
        waves.setEachShown(!Boolean.FALSE.equals(body.get("each")));
        waves.setTargetShown(!Boolean.FALSE.equals(body.get("target")));
        Graph graph = waves.graph();
        Map<String, Object> answer = new LinkedHashMap<>();
        answer.put("shapes", Arrays.stream(Waves.Shape.values())
                .map(shape -> Map.of("id", shape.name(), "label", shape.label())).toList());
        answer.put("most", Waves.MOST);
        answer.put("formula", waves.formula());
        answer.put("note", waves.shape().note());
        answer.put("x", axis(graph.x(), ""));
        answer.put("y", axis(graph.y(), ""));
        answer.put("curves", graph.curves().stream().map(curve -> curve(curve, GraphApi::shorter)).toList());
        return answer;
    }

    /** Up to 52 curves are sent several times a second, so their numbers have only the digits that can be seen. */
    private static double shorter(double value) {
        return Math.round(value * 1e4) / 1e4;
    }

    private static void set(Bounds bounds, Object typed) throws Refused {
        if (typed instanceof Map<?, ?> range) {
            bounds.set(plain(text(range, "from")), plain(text(range, "to")));
        }
    }

    /** A number box can hold 1e6, where an equation would read e as a letter. */
    private static String plain(String number) {
        try {
            BigDecimal value = new BigDecimal(number.strip());
            return Math.abs(value.scale()) > 400 ? number : value.toPlainString();
        } catch (NumberFormatException notOne) {
            return number;
        }
    }

    /** The range to draw, what's wrong with what's typed, and how far an arrow moves an end. */
    private static Map<String, Object> axis(Range shown, String problem) {
        return Map.of("from", shown.from(), "to", shown.to(), "step", Bounds.step(shown), "problem", problem);
    }

    private static Map<String, Object> curve(Curve curve, DoubleUnaryOperator digits) {
        return Map.of("text", curve.text(), "light", hex(curve.colour(), false), "dark", hex(curve.colour(), true),
                "width", curve.width(), "pieces", curve.pieces().stream().map(piece -> Map.of(
                        "xs", numbers(piece.xs(), digits), "ys", numbers(piece.ys(), digits))).toList());
    }

    private static List<Double> numbers(double[] values, DoubleUnaryOperator digits) {
        return Arrays.stream(values).map(digits).boxed().toList();
    }

    private static String hex(int colour, boolean dark) {
        return String.format("#%06x", Palette.rgb(colour, dark));
    }

    // ---- requests and answers ---------------------------------------------------------------

    private static Map<?, ?> json(HttpExchange exchange) throws IOException, Refused {
        if (exchange.getRequestHeaders().getFirst(HEADER) == null) {
            throw new Refused(403, "This needs the " + HEADER + " header.");
        }
        byte[] data = exchange.getRequestBody().readNBytes(MOST_TEXT + 1);
        if (data.length > MOST_TEXT) {
            throw new Refused(413, "That's too big: the most is " + (MOST_TEXT >> 20) + " MB.");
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

    private static String text(Map<?, ?> body, String key) throws Refused {
        if (body.get(key) instanceof String text) {
            return text;
        }
        throw new Refused(400, "The request has no " + key + ".");
    }

    private static void logo(HttpExchange exchange) throws IOException {
        try (InputStream in = DVisualiserInfo.class.getResourceAsStream(DVisualiserInfo.LOGO)) {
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
