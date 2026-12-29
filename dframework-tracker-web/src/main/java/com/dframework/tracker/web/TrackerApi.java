package com.dframework.tracker.web;

import com.dframework.core.export.ExportException;
import com.dframework.core.export.OwnExport;
import com.dframework.core.DFramework;
import com.dframework.core.applet.AppletConfig;
import com.dframework.core.json.Json;
import com.dframework.core.json.JsonException;
import com.dframework.tracker.AccessFlag;
import com.dframework.tracker.Help;
import com.dframework.tracker.Screen;
import com.dframework.tracker.Session;
import com.dframework.tracker.Tracker;
import com.dframework.tracker.TrackerDeck;
import com.dframework.tracker.TrackerInfo;
import com.dframework.tracker.page.Action;
import com.dframework.tracker.page.Outcome;
import com.dframework.tracker.page.Page;
import com.dframework.tracker.report.Reports;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.sf.jasperreports.engine.JasperPrint;

/**
 * Tracker Three's API for the browser, under {@value #PATH}. Each browser has a {@link WebSession}, found by a
 * cookie, with its own login and its own pages: the same pages the Swing and JavaFX versions show.
 *
 * <ul>
 *   <li>{@code GET info}: the name, version, About, and who's logged in here;</li>
 *   <li>{@code GET logo.png}: the Image 7 Synthetics logo;</li>
 *   <li>{@code GET bar}: the App Deck's bar, with only what this person may use;</li>
 *   <li>{@code POST page/<key>/open|change|action|request}: a screen, or {@code login}, as {@link PageState} says;</li>
 *   <li>{@code GET report/<n>/<page>.png} and {@code GET report/<n>/report.html}: a report's pages, and the whole of
 *       it as one web page;</li>
 *   <li>{@code GET export}: the kinds of export, and why some can't be made here; {@code POST export?kind=WEB}: Tracker Three
 *       as a zip ({@link OwnExport}), with none of its data. Both need {@link AccessFlag#ADMIN_BAR};</li>
 *   <li>{@code POST logout}.</li>
 * </ul>
 *
 * <p>Every POST must carry the header {@value #HEADER}: a page on another site can't send that without asking
 * first, and this server never says yes, so another site can't press Tracker Three's buttons with someone's cookie.
 * The cookie is {@code HttpOnly} and {@code SameSite=Strict} as well. The pages aren't safe to change from two
 * threads, and nor is the database, so the work is done one request at a time.
 */
final class TrackerApi implements HttpHandler {

    static final String PATH = "/tracker-api/";
    static final String HEADER = "X-Tracker-Three";
    static final String COOKIE = "tracker-three";
    /** A browser left this long is forgotten, and logs in again. */
    static final Duration IDLE = Duration.ofHours(12);
    /** The most browsers kept at once; past this the one left longest is forgotten. */
    static final int MOST_SESSIONS = 1000;
    /** The most a request may send: a call's comment is long, but not this long. */
    static final int MOST_BYTES = 1 << 20;
    /** Wrong logins allowed from one address before it has to wait. */
    static final int TRIES = 5;

    private static final Pattern PAGE = Pattern.compile("page/([a-z-]+)/(open|change|action|request)");
    private static final Pattern REPORT = Pattern.compile("report/(\\d{1,9})/(\\d{1,4}\\.png|report\\.html)");

    private final Tracker tracker;
    private final Path deckFile;
    private final Clock clock;
    private final OwnExport export;
    private final Object lock = new Object();
    private final SecureRandom random = new SecureRandom();
    private final Map<String, WebSession> sessions = new ConcurrentHashMap<>();
    private final Map<String, Tries> tries = new ConcurrentHashMap<>();
    private final Map<JasperPrint, List<byte[]>> drawn = new WeakHashMap<>();
    private final byte[] logo;

    /** Wrong logins from one address, and when it may try again. */
    private record Tries(int wrong, Instant waitUntil) {
    }

    /**
     * @param deckFile the App Deck to use, or {@code null} for the one that comes with Tracker Three
     */
    TrackerApi(Tracker tracker, Path deckFile, Clock clock, OwnExport export) throws IOException {
        this.tracker = tracker;
        this.deckFile = deckFile;
        this.clock = clock;
        this.export = export;
        try (InputStream in = TrackerInfo.class.getResourceAsStream(TrackerInfo.LOGO)) {
            if (in == null) {
                throw new IOException("The Image 7 Synthetics logo is missing from Tracker Three.");
            }
            logo = in.readAllBytes();
        }
    }

    /** How many browsers are known, for the tests. */
    int sessionCount() {
        return sessions.size();
    }

    @Override
    public void handle(HttpExchange exchange) throws IOException {
        try (exchange) {   // around the other try, as it closes before that one's catches would have answered
            try {
                String path = exchange.getRequestURI().getPath();
                String route = path.startsWith(PATH) ? path.substring(PATH.length()) : "";
                String method = exchange.getRequestMethod();
                exchange.getResponseHeaders().set("Cache-Control", "no-store");
                exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
                if (method.equals("POST") && !exchange.getRequestHeaders().containsKey(HEADER)) {
                    send(exchange, 403, Map.of("error", "This needs the " + HEADER + " header."));
                    return;
                }
                WebSession web = session(exchange);
                Matcher page = PAGE.matcher(route);
                Matcher report = REPORT.matcher(route);
                if (method.equals("GET") && route.equals("info")) {
                    send(exchange, 200, info(web));
                } else if (method.equals("GET") && route.equals("help")) {   // for anyone, logged in or not
                    send(exchange, 200, Help.DECK.pages());
                } else if (method.equals("GET") && route.equals("logo.png")) {
                    bytes(exchange, "image/png", logo);
                } else if (method.equals("GET") && route.equals("bar")) {
                    synchronized (lock) {
                        Optional<Session> who = web.session();
                        if (who.isEmpty()) {
                            send(exchange, 401, Map.of("error", "Log in first."));
                        } else {
                            send(exchange, 200, bar(who.get()));
                        }
                    }
                } else if (method.equals("POST") && page.matches()) {
                    Map<String, Object> body = body(exchange);
                    synchronized (lock) {
                        page(exchange, web, page.group(1), page.group(2), body);
                    }
                } else if (route.equals("export") && (method.equals("GET") || method.equals("POST"))) {
                    export(exchange, web, method.equals("POST"));
                } else if (method.equals("POST") && route.equals("logout")) {
                    synchronized (lock) {
                        web.logOut();
                    }
                    send(exchange, 200, Map.of("loggedIn", false));
                } else if (method.equals("GET") && report.matches()) {
                    synchronized (lock) {
                        report(exchange, web, Integer.parseInt(report.group(1)), report.group(2));
                    }
                } else {
                    send(exchange, 404, Map.of("error", "There's nothing at " + path + "."));
                }
            } catch (ExportException e) {
                send(exchange, 422, Map.of("error", e.getMessage()));
            } catch (BadRequest e) {
                send(exchange, 400, Map.of("error", e.getMessage()));
            } catch (RuntimeException e) {
                send(exchange, 500, Map.of("error", "Something went wrong: " + PageState.why(e)));
            }
        }
    }

    /** Not under the lock: a zip takes a while, and has nothing of the database in it. */
    private void export(HttpExchange exchange, WebSession web, boolean make) throws IOException, ExportException, BadRequest {
        Optional<Session> who;
        synchronized (lock) {
            who = web.session();
        }
        if (who.isEmpty()) {
            send(exchange, 401, Map.of("error", "Log in first."));
        } else if (!who.get().may(AccessFlag.ADMIN_BAR)) {
            send(exchange, 403, Map.of("error", "Your access level doesn't allow exporting."));
        } else if (make) {
            body(exchange);
            sendExport(exchange);
        } else {
            send(exchange, 200, export.describe());
        }
    }

    /** The zip, for the page to download. */
    private void sendExport(HttpExchange exchange) throws IOException, ExportException {
        export.send(exchange.getRequestURI().getQuery(), zip -> {
            exchange.getResponseHeaders().set("Content-Type", "application/zip");
            exchange.sendResponseHeaders(200, Files.size(zip));
            Files.copy(zip, exchange.getResponseBody());
        });
    }

    private Map<String, Object> info(WebSession web) {
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("name", TrackerInfo.NAME);
        info.put("version", DFramework.version());
        info.put("builtBy", TrackerInfo.BUILT_BY);
        info.put("rebuilds", TrackerInfo.REBUILDS);
        info.put("about", TrackerInfo.about());
        info.put("database", tracker.store().connector().describe());
        Optional<Session> who = web.session();
        info.put("loggedIn", who.isPresent());
        who.ifPresent(session -> {
            info.put("who", session.who());
            info.put("loginName", session.loginName());
            info.put("title", TrackerDeck.title(tracker, session));
        });
        return info;
    }

    /** The App Deck's bar for this person, as the desktop's {@code TrackerDeck.forSession} makes it. */
    private Map<String, Object> bar(Session session) {
        List<Object> groups = new ArrayList<>();
        int elsewhere = 0;
        try {
            AppletConfig deck = TrackerDeck.forSession(TrackerDeck.read(deckFile), session);
            for (AppletConfig.Group group : deck.bar()) {
                List<Object> items = new ArrayList<>();
                for (AppletConfig.Item item : group.items()) {
                    Optional<Screen> screen = Screen.byPluginId(item.plugin());
                    if (screen.isEmpty()) {
                        elsewhere++;   // another Cartridge, added in the Meta Creator: the desktop's only
                        continue;
                    }
                    String title = item.title() == null || item.title().isBlank() ? screen.get().title() : item.title();
                    items.add(Map.of("id", screen.get().key(), "title", title, "iconId", screen.get().iconId(),
                            "description", screen.get().description()));
                }
                if (!items.isEmpty()) {
                    groups.add(Map.of("title", group.title(), "items", items));
                }
            }
        } catch (Exception e) {
            return Map.of("groups", List.of(), "error", "Tracker Three's App Deck can't be read: " + PageState.why(e));
        }
        return Map.of("groups", groups, "elsewhere", elsewhere, "mayExport", session.may(AccessFlag.ADMIN_BAR));
    }

    private void page(HttpExchange exchange, WebSession web, String key, String verb, Map<String, Object> body)
            throws IOException {
        boolean login = WebSession.LOGIN.equals(key);
        String address = exchange.getRemoteAddress().getAddress().getHostAddress();
        String lastName = body.get("lastName") instanceof String s ? s : "";
        boolean wasOpen = login || web.isOpen(key);
        Optional<Page> found = web.page(key, lastName);
        if (found.isEmpty()) {
            send(exchange, web.session().isEmpty() ? 401 : 404,
                    Map.of("error", web.session().isEmpty() ? "Log in first." : "Tracker Three has no screen " + key + "."));
            return;
        }
        Page page = found.get();
        Map<String, String> wrong = new HashMap<>();
        Map<String, String> typed = new HashMap<>();
        if (body.get("values") instanceof Map<?, ?> values) {
            PageState.apply(page, strings(values), wrong, typed);
        }
        Outcome outcome = Outcome.NOTHING;
        boolean pressed = false;
        try {
            switch (verb) {
                case "open" -> {
                    if (!wasOpen) {
                        page.opened();
                    }
                }
                case "change" -> outcome = page.changed(text(body, "key"));
                case "request" -> outcome = body.get("request") instanceof Map<?, ?> request
                        ? page.request(request(request)) : Outcome.NOTHING;
                default -> {
                    pressed = true;
                    String actionKey = text(body, "key");
                    Optional<Action> action = page.actions().stream().filter(a -> a.key().equals(actionKey)).findFirst();
                    if (action.isEmpty() || page.disabled().contains(actionKey)) {
                        outcome = Outcome.problem("That button can't be pressed now.");
                    } else if (login && waiting(address).isPresent()) {
                        outcome = Outcome.problem(waiting(address).get());
                    } else {
                        outcome = action.get().run().run(page.values());
                        if (login) {
                            counted(address, web.session().isPresent(), outcome);
                        }
                    }
                }
            }
        } catch (Exception e) {
            outcome = Outcome.failed("Something went wrong: " + PageState.why(e));
        }
        Map<String, Object> extra = new LinkedHashMap<>();
        Outcome.Open open = outcome.open();
        if (open != null) {
            Screen.byPluginId(open.pluginId()).ifPresent(screen -> {
                Map<String, Object> request = new LinkedHashMap<>();
                open.request().forEach((name, value) -> request.put(name,
                        value instanceof Integer || value instanceof Long || value instanceof Boolean ? value
                                : String.valueOf(value)));
                extra.put("open", Map.of("screen", screen.key(), "request", request));
            });
        }
        if (outcome.report() != null) {
            int number = web.keep(page.title(), outcome.report());
            extra.put("report", Map.of("id", number, "title", page.title(), "pages", outcome.report().getPages().size()));
        }
        if (login) {
            extra.put("loggedIn", web.session().isPresent());
        }
        Outcome said = pressed || !outcome.message().isEmpty() ? outcome : Outcome.NOTHING;
        send(exchange, 200, PageState.describe(page, said, wrong, typed, extra));
    }

    private void report(HttpExchange exchange, WebSession web, int number, String part) throws IOException {
        Optional<WebSession.Report> found = web.session().isPresent() ? web.report(number) : Optional.empty();
        if (found.isEmpty()) {
            send(exchange, 404, Map.of("error", "That report isn't kept any more. Make it again."));
            return;
        }
        JasperPrint print = found.get().print();
        try {
            if (part.equals("report.html")) {
                exchange.getResponseHeaders().set("Content-Disposition",
                        "attachment; filename=\"" + found.get().title().replaceAll("[^A-Za-z0-9 -]", "") + ".html\"");
                bytes(exchange, "text/html; charset=utf-8", Reports.html(print).getBytes(StandardCharsets.UTF_8));
                return;
            }
            int index = Integer.parseInt(part.substring(0, part.indexOf('.')));
            List<byte[]> pages = drawn.get(print);
            if (pages == null) {
                pages = Reports.pages(print, 1.5f);
                drawn.put(print, pages);
            }
            if (index < 0 || index >= pages.size()) {
                send(exchange, 404, Map.of("error", "The report has no page " + (index + 1) + "."));
                return;
            }
            bytes(exchange, "image/png", pages.get(index));
        } catch (Exception e) {
            send(exchange, 500, Map.of("error", "The report can't be shown: " + PageState.why(e)));
        }
    }

    /** This browser's session, from its cookie, or a new one with a new cookie. Long-forgotten ones are dropped. */
    private WebSession session(HttpExchange exchange) {
        Instant now = clock.instant();
        sessions.values().removeIf(web -> web.used().plus(IDLE).isBefore(now));
        String token = cookie(exchange).orElse("");
        WebSession web = sessions.get(token);
        if (web == null) {
            if (sessions.size() >= MOST_SESSIONS) {
                sessions.entrySet().stream().min(Map.Entry.comparingByValue(
                        java.util.Comparator.comparing(WebSession::used))).ifPresent(e -> sessions.remove(e.getKey()));
            }
            byte[] bytes = new byte[32];
            random.nextBytes(bytes);
            token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
            web = new WebSession(tracker);
            sessions.put(token, web);
            boolean https = "https".equalsIgnoreCase(exchange.getRequestHeaders().getFirst("X-Forwarded-Proto"));
            exchange.getResponseHeaders().add("Set-Cookie", COOKIE + "=" + token
                    + "; Path=/; HttpOnly; SameSite=Strict" + (https ? "; Secure" : ""));
        }
        web.touch();
        return web;
    }

    private static Optional<String> cookie(HttpExchange exchange) {
        for (String header : exchange.getRequestHeaders().getOrDefault("Cookie", List.of())) {
            for (String part : header.split(";")) {
                String[] pair = part.strip().split("=", 2);
                if (pair.length == 2 && pair[0].equals(COOKIE)) {
                    return Optional.of(pair[1]);
                }
            }
        }
        return Optional.empty();
    }

    /** Why this address must wait before trying to log in again, if it must. */
    private Optional<String> waiting(String address) {
        Tries seen = tries.get(address);
        if (seen == null || seen.waitUntil() == null || !clock.instant().isBefore(seen.waitUntil())) {
            return Optional.empty();
        }
        long seconds = Math.max(1, Duration.between(clock.instant(), seen.waitUntil()).toSeconds());
        return Optional.of("Too many wrong logins from here. Try again in " + seconds + " seconds.");
    }

    /** Counts a wrong login, and makes the address wait after {@value #TRIES}, longer each time, up to 15 minutes. */
    private void counted(String address, boolean in, Outcome outcome) {
        if (in) {
            tries.remove(address);
            return;
        }
        if (outcome.tone() != Outcome.Tone.WARNING) {
            return;   // choosing a first password, say: not a wrong guess
        }
        Tries seen = tries.getOrDefault(address, new Tries(0, null));
        int wrong = seen.wrong() + 1;
        Instant wait = null;
        if (wrong >= TRIES) {
            long seconds = Math.min(15 * 60, 30L << Math.min(5, wrong - TRIES));
            wait = clock.instant().plusSeconds(seconds);
        }
        tries.put(address, new Tries(wrong, wait));
    }

    private static Map<String, Object> body(HttpExchange exchange) throws IOException {
        byte[] bytes = exchange.getRequestBody().readNBytes(MOST_BYTES + 1);
        if (bytes.length > MOST_BYTES) {
            throw new BadRequest("That's too much to send at once.");
        }
        if (bytes.length == 0) {
            return Map.of();
        }
        try {
            return Json.parse(new String(bytes, StandardCharsets.UTF_8)) instanceof Map<?, ?> map ? strings(map) : Map.of();
        } catch (JsonException e) {
            throw new BadRequest("That isn't JSON: " + e.getMessage());
        }
    }

    private static Map<String, Object> strings(Map<?, ?> map) {
        Map<String, Object> out = new HashMap<>();
        map.forEach((key, value) -> out.put(String.valueOf(key), value));
        return out;
    }

    /** Another screen's request, with whole numbers as numbers, as the desktop's views pass it on. */
    private static Map<String, Object> request(Map<?, ?> request) {
        Map<String, Object> out = new HashMap<>();
        request.forEach((key, value) -> out.put(String.valueOf(key), switch (value) {
            case Long l when l >= Integer.MIN_VALUE && l <= Integer.MAX_VALUE -> (Object) l.intValue();
            case String s when s.matches("-?\\d{1,9}") -> Integer.valueOf(s);
            case null -> "";
            default -> value;
        }));
        return out;
    }

    private static String text(Map<String, Object> body, String key) {
        return body.get(key) instanceof String s ? s : "";
    }

    private static void send(HttpExchange exchange, int status, Map<String, Object> json) throws IOException {
        bytes(exchange, status, "application/json; charset=utf-8", Json.write(json).getBytes(StandardCharsets.UTF_8));
    }

    private static void bytes(HttpExchange exchange, String type, byte[] bytes) throws IOException {
        bytes(exchange, 200, type, bytes);
    }

    private static void bytes(HttpExchange exchange, int status, String type, byte[] bytes) throws IOException {
        exchange.getResponseHeaders().set("Content-Type", type);
        exchange.sendResponseHeaders(status, bytes.length == 0 ? -1 : bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }

    /** A request this server can't make sense of. */
    private static final class BadRequest extends RuntimeException {
        private static final long serialVersionUID = 1L;

        BadRequest(String message) {
            super(message);
        }
    }
}
