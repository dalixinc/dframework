package com.dframework.dscribbler.web;

import com.dframework.core.export.ExportException;
import com.dframework.core.export.OwnExport;
import com.dframework.core.DFramework;
import com.dframework.core.json.Json;
import com.dframework.core.json.JsonException;
import com.dframework.core.login.LoginException;
import com.dframework.core.login.WebLogin;
import com.dframework.dscribbler.DScribblerInfo;
import com.dframework.host.Callers;
import com.dframework.dscribbler.Entry;
import com.dframework.dscribbler.Help;
import com.dframework.dscribbler.Notebook;
import com.dframework.dscribbler.Notes;
import com.dframework.dscribbler.NotesDesk;
import com.dframework.dscribbler.Page;
import com.dframework.dscribbler.Section;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * DScribbler's API for the browser, under {@value #PATH}. A notebook, section or page is known by its place under the
 * notebooks folder, such as {@code 20261227-101500-000/20261227-101500-001/20261227-101500-002.txt}.
 *
 * <ul>
 *   <li>{@code GET login}, {@code POST login}: the login, and the Login window;</li>
 *   <li>{@code GET info}, {@code GET logo.png}: About;</li>
 *   <li>{@code GET notes}: every notebook, section and page, by name;</li>
 *   <li>{@code GET page?id=}, {@code POST page}: a page's title and text, and saving them;</li>
 *   <li>{@code POST add}, {@code rename}, {@code delete}, and {@code GET question?id=}, what to ask before a delete;</li>
 *   <li>{@code GET search?q=};</li>
 *   <li>{@code POST picture?id=}, {@code GET picture?id=&name=}: keeping a picture with a page, and showing it;</li>
 *   <li>{@code POST adopt}: text with pictures, copied from any page, made ready for this one;</li>
 *   <li>{@code POST here}, {@code POST bye}: a tab is still open, or has closed.</li>
 * </ul>
 *
 * <p>The notes are opened when a tab asks for something, and let go when the last tab closes, so that DScribbler on
 * the desktop can open them. A tab that vanishes without saying so counts as closed after {@link #IDLE}.
 *
 * <p>{@link WebLogin} says who may use it: with no login, only this computer. Every change must carry the header
 * {@value #HEADER}, which another site's page can't send.
 */
final class NotesApi implements HttpHandler {

    static final String PATH = "/dscribbler-api/";
    /** Holds the tab's own made-up name. */
    static final String HEADER = "X-DScribbler";
    static final String COOKIE = "dscribbler";
    /** Browsers may run a hidden tab's timers only once a minute, so this is more than two of those. */
    static final Duration IDLE = Duration.ofSeconds(150);
    /** The most text a request may send. */
    static final int MOST_TEXT = 20 << 20;
    /** The most a picture may be. */
    static final int MOST_PICTURE = 100 << 20;

    /** What anyone may ask for, logged in or not. */
    private static final Set<String> OPEN = Set.of("info", "help", "logo.png");

    private final Path folder;
    private final Clock clock;
    private final WebLogin login;
    private final OwnExport export;
    private final Map<String, Instant> tabs = new HashMap<>();
    private Notes notes;

    /** A request that can't be done, and why. */
    private static final class Refused extends Exception {

        private static final long serialVersionUID = 1L;
        private final int status;

        Refused(int status, String why) {
            super(why);
            this.status = status;
        }
    }

    NotesApi(Path folder, Clock clock, WebLogin login, OwnExport export) {
        this.login = login;
        this.folder = folder;
        this.clock = clock;
        this.export = export;
    }

    /** In hosted mode, what isn't begun when the server's memory is nearly full. */
    static boolean needsRoom(String path) {
        return List.of("picture").contains(path.substring(path.lastIndexOf('/') + 1));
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
        boolean post = exchange.getRequestMethod().equals("POST");
        String tab = exchange.getRequestHeaders().getFirst(HEADER);
        if (post && (tab == null || tab.isBlank())) {
            throw new Refused(403, "This needs the " + HEADER + " header.");
        }
        if (route.equals("login")) {
            logIn(exchange, post ? login.press(caller, json(exchange)) : login.screen(caller));
            return;
        }
        if (!OPEN.contains(route)) {
            login.enter(caller, !route.equals("here"));
        }
        if (route.equals("export") && login.hosting().isPresent()) {
            throw new Refused(403, OwnExport.NOT_HOSTED);
        }
        Map<String, String> query = query(exchange);
        byte[] picture = post && route.equals("picture") ? read(exchange, MOST_PICTURE) : null;
        Map<?, ?> body = post && picture == null ? json(exchange) : Map.of();
        if (post && route.equals("export")) {   // not holding up the notes: a zip takes a while, and has none of them in it
            sendExport(exchange);
            return;
        }
        synchronized (this) {
            switch ((post ? "POST " : "GET ") + route) {
                case "GET info" -> send(exchange, 200, Map.of("name", DScribblerInfo.NAME, "version",
                        DFramework.version(), "about", DScribblerInfo.about(), "mayExport", login.hosting().isEmpty()));
                case "GET help" -> send(exchange, 200, Help.DECK.pages());
                case "GET export" -> send(exchange, 200, export.describe());
                case "GET logo.png" -> logo(exchange);
                case "GET notes" -> send(exchange, 200, tree());
                case "GET page" -> send(exchange, 200, describe(page(query.get("id"))));
                case "POST page" -> send(exchange, 200, save(body));
                case "POST add" -> send(exchange, 200, add(body));
                case "POST rename" -> {
                    open().rename(find(text(body, "id")), text(body, "name"));
                    send(exchange, 200, tree());
                }
                case "POST delete" -> {
                    open().delete(find(text(body, "id")));
                    send(exchange, 200, tree());
                }
                case "GET question" -> send(exchange, 200,
                        Map.of("question", NotesDesk.deleteQuestion(find(query.get("id")))));
                case "GET search" -> send(exchange, 200, Map.of("hits", open().search(query.getOrDefault("q", ""))
                        .stream().map(hit -> Map.of("id", id(hit.page()), "title", hit.page().label(),
                                "where", hit.where(), "extract", hit.extract())).toList()));
                case "POST picture" -> {
                    if (picture.length == 0) {
                        throw new Refused(400, "There's no picture in that.");
                    }
                    Page page = page(query.get("id"));
                    try {
                        send(exchange, 200, Map.of("name", open().addPicture(page, picture)));
                    } catch (IOException e) {
                        throw new Refused(400, e.getMessage());
                    }
                }
                case "GET picture" -> showPicture(exchange, page(query.get("id")), query.getOrDefault("name", ""));
                case "POST adopt" -> send(exchange, 200,
                        Map.of("text", open().adopt(page(text(body, "id")), text(body, "text"))));
                case "POST here" -> send(exchange, 200, Map.of());
                case "POST bye" -> {
                    if (body.get("page") instanceof Map<?, ?> last) {
                        save(last);
                    }
                    send(exchange, 200, Map.of());
                }
                default -> throw new Refused(404, "There's nothing at " + route + ".");
            }
            if (route.equals("bye")) {
                tabs.remove(tab);
                letGoIfAlone();
            } else if (tab != null) {
                tabs.put(tab, clock.instant());
            }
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

    // ---- the notes --------------------------------------------------------------------------

    private Notes open() throws Refused {
        if (notes == null) {
            try {
                notes = Notes.open(folder);
            } catch (IOException e) {
                throw new Refused(423, e.getMessage());   // "Locked": usually DScribbler is open on the desktop
            }
        }
        return notes;
    }

    /** Forgets tabs not heard from, and lets go of the notes if none is left. Called every few seconds. */
    synchronized void sweep() {
        Instant now = clock.instant();
        if (tabs.values().removeIf(seen -> seen.plus(IDLE).isBefore(now))) {
            letGoIfAlone();
        }
    }

    private void letGoIfAlone() {
        if (tabs.isEmpty()) {
            close();
        }
    }

    /** Lets go of the notes, so another DScribbler can open them. */
    synchronized void close() {
        if (notes == null) {
            return;
        }
        try (Notes closing = notes) {
            closing.tidy();
        } catch (IOException e) {
            System.err.println("DScribbler couldn't tidy its pictures: " + e.getMessage());
        } finally {
            notes = null;
        }
    }

    private String id(Entry entry) {
        return notes.folder().relativize(entry.path()).toString().replace('\\', '/');
    }

    private Entry find(String id) throws Refused {
        for (Notebook notebook : open().notebooks()) {
            if (id(notebook).equals(id)) {
                return notebook;
            }
            for (Section section : notebook.sections()) {
                if (id(section).equals(id)) {
                    return section;
                }
                for (Page page : section.pages()) {
                    if (id(page).equals(id)) {
                        return page;
                    }
                }
            }
        }
        throw new Refused(404, "That isn't in your notes any more.");
    }

    private Page page(String id) throws Refused {
        if (find(id) instanceof Page page) {
            return page;
        }
        throw new Refused(400, "That isn't a page.");
    }

    private Map<String, Object> tree() throws Refused {
        List<Object> notebooks = new ArrayList<>();
        for (Notebook notebook : open().notebooks()) {
            List<Object> sections = new ArrayList<>();
            for (Section section : notebook.sections()) {
                sections.add(Map.of("id", id(section), "name", section.name(), "pages", section.pages().stream()
                        .map(page -> Map.of("id", id(page), "name", page.name())).toList()));
            }
            notebooks.add(Map.of("id", id(notebook), "name", notebook.name(), "sections", sections));
        }
        return Map.of("notebooks", notebooks);
    }

    private Map<String, Object> describe(Page page) {
        return Map.of("id", id(page), "title", page.name(), "text", page.body(), "version", version(page));
    }

    /** Changes when the page does, so a tab can't write over what another DScribbler saved after it looked. */
    private static String version(Page page) {
        return Integer.toHexString((page.name() + "\n" + page.body()).hashCode()) + "-" + page.body().length();
    }

    private Map<String, Object> save(Map<?, ?> body) throws IOException, Refused {
        Page page = page(text(body, "id"));
        if (!version(page).equals(text(body, "version"))) {
            throw new Refused(409, "This page was changed in another tab or DScribbler since you opened it. Copy what "
                    + "you've typed, then reload.");
        }
        open().save(page, text(body, "title"), text(body, "text"));
        return Map.of("version", version(page), "title", page.name());
    }

    /** Adds what the desktop adds: a new notebook gets a section, and a new section a blank page. */
    private Map<String, Object> add(Map<?, ?> body) throws IOException, Refused {
        Page made = switch (text(body, "kind")) {
            case "notebook" -> open().addPage(open().addSection(open().addNotebook(text(body, "name")), "Notes"));
            case "section" -> {
                if (!(find(text(body, "in")) instanceof Notebook notebook)) {
                    throw new Refused(400, "A section goes in a notebook.");
                }
                yield open().addPage(open().addSection(notebook, text(body, "name")));
            }
            case "page" -> {
                if (!(find(text(body, "in")) instanceof Section section)) {
                    throw new Refused(400, "A page goes in a section.");
                }
                yield open().addPage(section);
            }
            default -> throw new Refused(400, "Only a notebook, a section or a page can be added.");
        };
        Map<String, Object> answer = new LinkedHashMap<>(tree());
        answer.put("page", id(made));
        return answer;
    }

    private void showPicture(HttpExchange exchange, Page page, String name) throws IOException, Refused {
        Path file;
        try {
            file = open().picture(page, name);
        } catch (IllegalArgumentException e) {
            throw new Refused(404, e.getMessage());
        }
        if (!Files.isRegularFile(file)) {
            throw new Refused(404, "That picture's file has gone.");
        }
        String type = switch (name.substring(name.lastIndexOf('.') + 1)) {
            case "gif" -> "image/gif";
            case "jpg" -> "image/jpeg";
            default -> "image/png";
        };
        bytes(exchange, type, Files.readAllBytes(file));
    }

    // ---- requests and answers ---------------------------------------------------------------

    private static Map<String, String> query(HttpExchange exchange) {
        Map<String, String> query = new HashMap<>();
        String raw = exchange.getRequestURI().getRawQuery();
        for (String part : raw == null ? new String[0] : raw.split("&")) {
            int at = part.indexOf('=');
            if (at > 0) {
                query.put(part.substring(0, at), URLDecoder.decode(part.substring(at + 1), StandardCharsets.UTF_8));
            }
        }
        return query;
    }

    private static byte[] read(HttpExchange exchange, int most) throws IOException, Refused {
        byte[] data = exchange.getRequestBody().readNBytes(most + 1);
        if (data.length > most) {
            throw new Refused(413, "That's too big: the most is " + (most >> 20) + " MB.");
        }
        return data;
    }

    private static Map<?, ?> json(HttpExchange exchange) throws IOException, Refused {
        String text = new String(read(exchange, MOST_TEXT), StandardCharsets.UTF_8);
        try {
            if (text.isBlank()) {
                return Map.of();
            }
            if (Json.parse(text) instanceof Map<?, ?> map) {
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
        try (InputStream in = DScribblerInfo.class.getResourceAsStream(DScribblerInfo.LOGO)) {
            if (in == null) {
                throw new IOException("The logo is missing.");
            }
            bytes(exchange, "image/png", in.readAllBytes());
        }
    }

    private static void send(HttpExchange exchange, int status, Map<String, ?> answer) throws IOException {
        byte[] data = Json.write(answer).getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(status, data.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(data);
        }
    }

    private static void bytes(HttpExchange exchange, String type, byte[] data) throws IOException {
        exchange.getResponseHeaders().set("Content-Type", type);
        exchange.sendResponseHeaders(200, data.length == 0 ? -1 : data.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(data);
        }
    }
}
