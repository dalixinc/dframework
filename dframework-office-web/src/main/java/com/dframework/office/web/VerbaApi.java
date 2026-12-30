package com.dframework.office.web;

import com.dframework.core.DFramework;
import com.dframework.core.export.ExportException;
import com.dframework.core.export.OwnExport;
import com.dframework.core.json.Json;
import com.dframework.core.json.JsonException;
import com.dframework.core.login.LoginException;
import com.dframework.core.login.WebLogin;
import com.dframework.core.login.Who;
import com.dframework.host.Callers;
import com.dframework.office.OfficeInfo;
import com.dframework.office.numeri.SheetException;
import com.dframework.office.verba.Clipped;
import com.dframework.office.verba.Commands;
import com.dframework.office.verba.Counts;
import com.dframework.office.verba.Desk;
import com.dframework.office.verba.Doc;
import com.dframework.office.verba.DocException;
import com.dframework.office.verba.DocFile;
import com.dframework.office.verba.Editor;
import com.dframework.office.verba.Finder;
import com.dframework.office.verba.Held;
import com.dframework.office.verba.Look;
import com.dframework.office.verba.PageLayout;
import com.dframework.office.verba.PageLayout.Box;
import com.dframework.office.verba.PageSetup;
import com.dframework.office.verba.ParaFormat;
import com.dframework.office.verba.PictureData;
import com.dframework.office.verba.Style;
import com.dframework.office.verba.Typeface;
import com.dframework.office.verba.Typefaces;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.UnaryOperator;

/**
 * Office's API for the browser, under {@value #PATH}, with DVerba's part of it. DNumeri's part is {@link NumeriApi}. Each open document is here, with the desktop's own {@link Editor} and
 * page layout. The browser says what was typed or clicked, and draws the pages it's given ({@link Drawn}).
 *
 * <ul>
 *   <li>{@code GET login}, {@code POST login}, {@code GET info}, {@code help}, {@code logo.png}, {@code export},
 *       {@code POST export?kind=WEB}: as in the other App Decks;</li>
 *   <li>{@code GET fonts}: the fonts to choose from; {@code GET font?n=}: the file of one that a page is drawn with;</li>
 *   <li>{@code POST start}: a new document, and {@code POST open?name=} (a file's contents): one from a file. Each gets an id
 *       for the rest to name, as {@code ?id=};</li>
 *   <li>{@code POST do}: a list of {@code actions}, in order, so that keys typed while an answer is on its way go together.
 *       {@code first} and {@code last} are the pages that show, and {@code have} the keys of those the browser has
 *       drawn already;</li>
 *   <li>{@code POST picture} (a file's contents) inserts one, and {@code GET picture?id=&n=} is one that a page shows;</li>
 *   <li>{@code POST copied}: what's selected, as a web page and as words; {@code POST paste}: the same, back;</li>
 *   <li>{@code POST questions?as=}, {@code file?as=}, {@code pdf} and {@code saved?name=}: to save it, which the browser does;</li>
 *   <li>{@code POST here}, each minute, and {@code close}.</li>
 * </ul>
 *
 * <p>The documents are kept in this program's memory and go nowhere else. {@link WebLogin} says who may use it, and someone
 * else's document is as if it weren't there. Each {@code POST} needs the header {@value #HEADER}, which another site's page can't send.
 */
final class VerbaApi implements HttpHandler {

    static final String PATH = "/office-api/";
    static final String HEADER = "X-Office";
    static final String COOKIE = "office";
    /** The most text a request may send, other than a file or something pasted. */
    static final int MOST_TEXT = 1 << 20;
    static final int MOST_PASTED = 64 << 20;
    /** The most documents one person can have open at once, and the most pages in one answer. */
    static final int MOST_OPEN = 12;
    static final int MOST_PAGES = 12;
    /** After this long without a word, a page has gone. */
    static final Duration GONE = Duration.ofMinutes(30);

    private static final Set<String> OPEN = Set.of("info", "help", "logo.png");

    private final Map<String, Opened> open = new ConcurrentHashMap<>();
    private final Map<String, Instant> heard = new ConcurrentHashMap<>();
    /** What each person copied last, so that pasting it here loses nothing. */
    private final Map<String, Copied> copies = new ConcurrentHashMap<>();
    private final Map<Typeface, Integer> fonts = new HashMap<>();
    private final List<Typeface> faces = new ArrayList<>();
    private final WebLogin login;
    private final Clock clock;
    private final OwnExport export;
    private final NumeriApi books;

    VerbaApi(Clock clock, WebLogin login, OwnExport export) {
        this.login = login;
        this.clock = clock;
        this.export = export;
        this.books = new NumeriApi(clock, this::font, this::face);
    }

    /** A document, whose it is, and what was written out last, until it's known to be saved. */
    private static final class Opened {
        private final Held held;
        private final String place;
        private final Map<String, PictureData> pictures = new HashMap<>();
        private Doc written;

        Opened(Held held, String place) {
            this.held = held;
            this.place = place;
        }
    }

    private record Copied(String id, Doc doc) {
    }

    /** A request that can't be done, and why. */
    static final class Refused extends Exception {

        private static final long serialVersionUID = 1L;
        private final int status;

        Refused(int status, String why) {
            super(why);
            this.status = status;
        }
    }

    /** In hosted mode, what isn't begun when the server's memory is nearly full. */
    static boolean needsRoom(String path) {
        return List.of("start", "open", "look", "paste", "picture", "pdf", "file").contains(path.substring(path.lastIndexOf('/') + 1));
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
            } catch (DocException | SheetException | ExportException e) {
                send(exchange, 422, Map.of("error", e.getMessage()));
            } catch (OutOfMemoryError e) {
                send(exchange, 507, Map.of("error", "There isn't enough memory for a file this large."));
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
        Map<String, String> query = query(exchange.getRequestURI().getRawQuery());
        if (exchange.getRequestMethod().equals("GET")) {
            get(exchange, route, query, caller);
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
        // Whose documents they may have. With no login, anyone at this computer may have any, by its id.
        Optional<Who> who = login.enter(caller, !route.equals("here"));
        letGo();
        String place = who.map(Who::place).orElse("");
        boolean any = who.isEmpty();
        if (route.startsWith(NumeriApi.PATH)) {
            books.post(exchange, route.substring(NumeriApi.PATH.length()), query, place, any);
            return;
        }
        switch (route) {
            case "start" -> {
                body(exchange, MOST_TEXT);
                roomFor(place);
                add(exchange, Held.blank(query.getOrDefault("name", "Untitled")), place);
                return;
            }
            case "open" -> {
                roomFor(place);
                add(exchange, Held.open(body(exchange, DocFile.MOST_BYTES), query.getOrDefault("name", "Untitled")), place);
                return;
            }
            case "export" -> {
                offered();
                body(exchange, MOST_TEXT);
                export.send(exchange.getRequestURI().getQuery(), zip -> {
                    exchange.getResponseHeaders().set("Content-Type", "application/zip");
                    exchange.sendResponseHeaders(200, Files.size(zip));
                    Files.copy(zip, exchange.getResponseBody());
                });
                return;
            }
            default -> { }
        }
        String id = query.getOrDefault("id", "");
        if (route.equals("close")) {
            if (mine(id, place, any) != null) {
                open.remove(id);
                heard.remove(id);
            }
            send(exchange, 200, Map.of());
            return;
        }
        Opened opened = theirs(id, place, any);
        // Read before the document is held, so that a slow request can't hold up the others.
        byte[] body = body(exchange, route.equals("picture") ? PictureData.MOST_BYTES : route.equals("paste") ? MOST_PASTED : MOST_TEXT);
        Held held = opened.held;
        switch (route) {
            case "file", "pdf" -> {
                List<String> notes = new ArrayList<>();
                byte[] file;
                synchronized (opened) {
                    DocFile.Kind as = route.equals("pdf") ? null : one(DocFile.Kind.values(), query, "as");
                    file = as == null ? held.pdf(notes) : held.file(as);
                    if (as != null) {
                        opened.written = held.editor().doc();
                    }
                }
                exchange.getResponseHeaders().set("X-Notes", URLEncoder.encode(String.join(" ", notes), StandardCharsets.UTF_8).replace("+", "%20"));
                bytes(exchange, 200, route.equals("pdf") ? "application/pdf" : "application/octet-stream", file);
            }
            case "questions" -> {
                DocFile.Kind as = one(DocFile.Kind.values(), query, "as");
                List<Map<String, String>> asked;
                synchronized (opened) {
                    asked = held.questions(as, "yes".equals(query.get("over"))).stream().map(each -> Map.of("id", each.id(), "title", each.title(),
                            "words", each.words(), "yes", each.yes(), "other", each.other())).toList();
                }
                send(exchange, 200, Map.of("questions", asked));
            }
            case "copied" -> {
                Doc doc;
                synchronized (opened) {
                    doc = held.editor().selected() ? held.editor().copied() : null;
                }
                Map<String, Object> copied = new LinkedHashMap<>();
                if (doc != null) {
                    Copied now = new Copied(UUID.randomUUID().toString(), doc);
                    copies.put(opened.place, now);
                    copied.put("own", now.id());
                    copied.put("text", Clipped.text(doc));
                    String html = Clipped.html(doc);
                    copied.put("html", html == null ? "" : html);
                }
                send(exchange, 200, copied);
            }
            default -> {
                Map<String, Object> state;
                synchronized (opened) {
                    Map<?, ?> asked = route.equals("picture") ? query : json(body);
                    String note = "";
                    switch (route) {
                        case "do" -> {
                            for (Object action : asked.get("actions") instanceof List<?> list ? list : List.of()) {
                                note = action instanceof Map<?, ?> map ? act(held, map, note) : note;
                            }
                        }
                        case "picture" -> held.editor().insert(PictureData.of(body));
                        case "paste" -> note = paste(held, opened.place, asked);
                        case "saved" -> {
                            if (opened.written != null) {
                                held.saved(text(asked, "name"), opened.written);
                                opened.written = null;
                            }
                        }
                        case "here" -> { }
                        default -> throw new Refused(404, "There's nothing at " + route + ".");
                    }
                    state = state(opened, id, asked, note);
                }
                send(exchange, 200, state);
            }
        }
    }

    private void get(HttpExchange exchange, String route, Map<String, String> query, WebLogin.Caller caller)
            throws IOException, Refused, LoginException {
        if (route.equals("login")) {
            logIn(exchange, login.screen(caller));
            return;
        }
        Optional<Who> who = OPEN.contains(route) ? Optional.empty() : login.enter(caller);
        switch (route) {
            case "info" -> {
                Map<String, Object> info = info();
                info.put("mayExport", login.hosting().isEmpty());
                send(exchange, 200, info);
            }
            case "fonts" -> send(exchange, 200, Map.of("fonts", Typefaces.here().families()));
            case "font" -> {
                Typeface face;
                synchronized (fonts) {   // only those that a page here has used
                    int n = whole(numbers(query), "n");
                    if (n < 0 || n >= faces.size()) {
                        throw new Refused(404, "There's no such font.");
                    }
                    face = faces.get(n);
                }
                try (InputStream in = face.stream()) {
                    bytes(exchange, 200, "font/ttf", in.readAllBytes());
                }
            }
            case "picture" -> {
                Opened opened = theirs(query.getOrDefault("id", ""), who.map(Who::place).orElse(""), who.isEmpty());
                PictureData data;
                synchronized (opened) {
                    data = opened.pictures.get(query.get("n"));
                }
                if (data == null) {
                    throw new Refused(404, "That picture isn't in the document any more.");
                }
                bytes(exchange, 200, data.kind() == PictureData.Kind.PNG ? "image/png" : "image/jpeg", data.bytes());
            }
            case "export" -> {
                offered();
                send(exchange, 200, export.describe());
            }
            case "help" -> send(exchange, 200, com.dframework.office.Help.DECK.pages());
            case "logo.png" -> logo(exchange);
            default -> throw new Refused(404, "There's nothing at " + route + ".");
        }
    }

    // ---- whose they are ---------------------------------------------------------------------

    /** This document, if it's theirs. Someone else's is as if it weren't there. */
    private Opened mine(String id, String place, boolean any) {
        Opened opened = open.get(id);
        return opened == null || !any && !opened.place.equals(place) ? null : opened;
    }

    private Opened theirs(String id, String place, boolean any) throws Refused {
        Opened opened = mine(id, place, any);
        if (opened == null) {
            throw new Refused(410, "Office's server no longer has this document: it was started again, or the document was left too long. Reload the page to go on.");
        }
        heard.put(id, clock.instant());
        return opened;
    }

    private long count(String place) {
        return open.values().stream().filter(each -> each.place.equals(place)).count();
    }

    private void roomFor(String place) throws Refused {
        if (count(place) >= MOST_OPEN) {
            letGo(GONE);
        }
        if (count(place) >= MOST_OPEN) {
            throw new Refused(409, "Office has " + MOST_OPEN + " documents open already. Close one first.");
        }
    }

    private void add(HttpExchange exchange, Held held, String place) throws IOException, Refused {
        String id = UUID.randomUUID().toString();
        Opened opened = new Opened(held, place);
        Map<String, Object> state;
        synchronized (opened) {
            heard.put(id, clock.instant());
            open.put(id, opened);
            state = state(opened, id, Map.of("first", 0, "last", 1), "");
        }
        state.put("cantKeep", held.cantKeep());
        send(exchange, 200, state);
    }

    /** Lets go of documents whose pages haven't been heard from for this long: one that crashed never said it was closing. */
    private void letGo(Duration after) {
        Instant gone = clock.instant().minus(after);
        heard.entrySet().removeIf(each -> each.getValue().isBefore(gone) && open.remove(each.getKey()) != null);
    }

    /** On a cloud host, a document is let go once its page has been shut out, for being left, for as long again. */
    private void letGo() {
        login.hosting().ifPresent(hosting -> {
            letGo(hosting.idle());
            books.letGo(hosting.idle());
        });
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

    // ---- what's done to them ----------------------------------------------------------------

    private String paste(Held held, String place, Map<?, ?> asked) throws DocException {
        Copied copied = copies.get(place);
        if (copied != null && copied.id().equals(asked.get("own"))) {
            return held.paste(new Clipped(copied.doc(), null, null, null, null, null));
        }
        return held.paste(new Clipped(null, asked.get("rtf") instanceof String rtf ? rtf.getBytes(StandardCharsets.ISO_8859_1) : null,
                asked.get("html") instanceof String html && !html.isBlank() ? html : null, null, null, asked.get("text") instanceof String text ? text : null));
    }

    /** Does one thing, and answers what to say about it: what there was to say before, unless there's something new. */
    private static String act(Held held, Map<?, ?> asked, String note) throws Refused, DocException {
        Editor editor = held.editor();
        String what = text(asked, "do");
        switch (what) {
            case "type" -> editor.type(text(asked, "text"));
            case "plain" -> editor.putPlain(text(asked, "text"));
            case "enter" -> editor.enter();
            case "line" -> editor.line();
            case "tab" -> editor.tab(yes(asked, "back"));
            case "delete" -> editor.delete(yes(asked, "forward"), yes(asked, "word"));
            case "cut" -> {
                if (editor.selected()) {
                    editor.delete(true, false);
                }
            }
            case "undo" -> editor.undo();
            case "redo" -> editor.redo();
            case "move" -> editor.move(one(Editor.Move.values(), asked, "to"), yes(asked, "extend"), Math.clamp(number(asked, "height"), 1, 100_000));
            case "click" -> editor.click(page(editor, asked), number(asked, "x"), number(asked, "y"), yes(asked, "extend"));
            case "menu" -> {
                int at = editor.layout().at(page(editor, asked), number(asked, "x"), number(asked, "y"));
                if (at < editor.from() || at > editor.to() || !editor.selected()) {
                    editor.click(page(editor, asked), number(asked, "x"), number(asked, "y"), false);
                }
            }
            case "word" -> editor.selectWord(page(editor, asked), number(asked, "x"), number(asked, "y"));
            case "paragraph" -> editor.selectParagraph(page(editor, asked), number(asked, "x"), number(asked, "y"));
            case "all" -> editor.selectAll();
            case "toggle" -> editor.toggle(one(Editor.Effect.values(), asked, "effect"));
            case "clear" -> editor.plain();
            case "font" -> editor.look(with(look -> look.withFont(name(asked))));
            case "size" -> {
                double size = number(asked, "size");
                editor.look(look -> look.withSize(size));
            }
            case "colour" -> {
                int colour = whole(asked, "colour") & 0xFFFFFF;
                editor.look(look -> look.withColour(colour));
            }
            case "highlight" -> {
                Integer colour = asked.get("colour") == null ? null : whole(asked, "colour") & 0xFFFFFF;
                editor.look(look -> look.withHighlight(colour));
            }
            case "style" -> editor.style(one(Style.values(), asked, "style"));
            case "align" -> {
                ParaFormat.Align align = one(ParaFormat.Align.values(), asked, "align");
                editor.setOut(format -> format.withAlign(align));
            }
            case "spacing" -> {
                double lines = number(asked, "lines");
                editor.setOut(format -> format.withSpacing(ParaFormat.Spacing.times(lines)));
            }
            case "list" -> editor.list(yes(asked, "numbered") ? ParaFormat.Mark.NUMBER : ParaFormat.Mark.BULLET);
            case "indent" -> editor.indent(yes(asked, "back") ? -1 : 1);
            case "page" -> editor.page(setup(editor.doc().page(), asked));
            case "resize" -> editor.resize(number(asked, "width"));
            case "selectLink" -> editor.selectLink();
            case "link" -> editor.link(text(asked, "words"), text(asked, "address"));
            case "find" -> {
                return editor.find(finder(asked), !yes(asked, "back")) ? "" : "Not found.";
            }
            case "replace" -> {
                return editor.replace(finder(asked), text(asked, "with")) ? "" : "There are no more.";
            }
            case "replaceAll" -> {
                int many = editor.replaceAll(finder(asked), text(asked, "with"));
                return many == 0 ? "Not found." : many == 1 ? "Replaced 1." : "Replaced " + many + ".";
            }
            default -> throw new Refused(400, "DVerba can't do " + what + ".");
        }
        return note;
    }

    private static UnaryOperator<Look> with(UnaryOperator<Look> change) {
        return change;
    }

    private static String name(Map<?, ?> asked) {
        String font = String.valueOf(asked.get("font")).strip();
        return font.substring(0, Math.min(font.length(), 100));
    }

    private static int page(Editor editor, Map<?, ?> asked) throws Refused {
        return Math.clamp(whole(asked, "page"), 0, editor.layout().pages() - 1);
    }

    private static Finder finder(Map<?, ?> asked) throws Refused {
        return new Finder(text(asked, "words"), yes(asked, "matchCase"), yes(asked, "wholeWords"));
    }

    static PageSetup setup(PageSetup now, Map<?, ?> asked) throws Refused {
        PageSetup.Paper paper = Arrays.stream(PageSetup.Paper.values()).filter(each -> each.name().equals(asked.get("paper"))).findFirst().orElse(null);
        List<Double> margins = new ArrayList<>();
        for (Object each : asked.get("margins") instanceof List<?> list ? list : List.of()) {
            margins.add(each instanceof Number number ? number.doubleValue() : 72.0);
        }
        if (margins.size() != 4) {
            throw new Refused(400, "A page has four margins.");
        }
        return (paper == null ? now : now.on(paper, yes(asked, "sideways"))).margins(margins);
    }

    // ---- answers ----------------------------------------------------------------------------

    private int font(Typeface face) {
        synchronized (fonts) {
            return fonts.computeIfAbsent(face, each -> {
                faces.add(each);
                return faces.size() - 1;
            });
        }
    }

    private Map<String, Object> face(int n) {
        Typeface face;
        synchronized (fonts) {
            face = faces.get(n);
        }
        return Map.of("n", n, "family", face.family(), "thicken", face.thicken(), "lean", face.lean(), "index", face.index());
    }

    private static Map<String, Object> info() {
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("name", OfficeInfo.NAME);
        info.put("version", DFramework.version());
        info.put("about", OfficeInfo.about());
        info.put("sizes", Commands.SIZES);
        info.put("spacings", Commands.SPACINGS);
        info.put("colours", Commands.COLOURS);
        info.put("highlights", Commands.HIGHLIGHTS);
        Commands commands = new Commands(new Desk(null, null), new NoScreen());   // only for what they're called and look like
        info.put("effects", commands.effects.stream().map(VerbaApi::command).toList());
        info.put("aligns", commands.aligns.stream().map(VerbaApi::command).toList());
        info.put("lists", commands.lists.stream().map(VerbaApi::command).toList());
        info.put("glyphs", Map.of("colour", Commands.COLOUR, "highlight", Commands.HIGHLIGHT, "spacing", Commands.SPACING));
        info.put("styles", Arrays.stream(Style.values()).map(style -> Map.of("id", style.name(), "label", style.label())).toList());
        info.put("papers", Arrays.stream(PageSetup.Paper.values()).map(paper -> Map.of("id", paper.name(), "label", paper.label())).toList());
        info.put("numeri", NumeriApi.info());
        return info;
    }

    private static Map<String, Object> command(Commands.Command command) {
        return Map.of("label", command.words(), "keys", command.keys(), "glyph", command.glyph());
    }

    private static final class NoScreen implements Commands.Screen {
        @Override
        public void cut() { }

        @Override
        public void copy() { }

        @Override
        public void paste() { }

        @Override
        public void pastePlain() { }

        @Override
        public void find() { }

        @Override
        public void findNext(boolean forward) { }

        @Override
        public void print() { }

        @Override
        public void zoom(int step) { }
    }

    /** The document as the browser shows it, with the pages that show and that it hasn't drawn already. */
    private Map<String, Object> state(Opened opened, String id, Map<?, ?> asked, String note) throws Refused {
        Held held = opened.held;
        Editor editor = held.editor();
        PageLayout layout = editor.layout();
        Editor.Now now = editor.now();
        Map<String, Object> state = new LinkedHashMap<>();
        state.put("id", id);
        state.put("name", held.name());
        state.put("named", held.named());
        state.put("kind", held.kind().name());
        state.put("unsaved", editor.unsaved());
        PageSetup setup = layout.doc().page();
        Map<String, Object> page = new LinkedHashMap<>();
        page.put("width", setup.width());
        page.put("height", setup.height());
        page.put("paper", setup.paper() == null ? "" : setup.paper().name());
        page.put("sideways", setup.sideways());
        page.put("margins", setup.margins());
        state.put("page", page);
        state.put("pages", layout.pages());
        PageLayout.Place caret = editor.cursor();
        state.put("caret", Map.of("page", caret.page(), "x", Drawn.fine(caret.x()), "y", Drawn.fine(caret.top()), "height", Drawn.fine(caret.height())));
        state.put("selected", now.selected());
        Look look = now.look();
        Map<String, Object> shown = new LinkedHashMap<>();
        shown.put("style", now.style().name());
        shown.put("font", look.font());
        shown.put("size", look.size());
        shown.put("colour", look.colour());
        shown.put("effects", Arrays.stream(Editor.Effect.values()).filter(effect -> effect.on(look)).map(Enum::name).toList());
        shown.put("align", now.format().align().name());
        shown.put("spacing", now.format().spacing().rule() == ParaFormat.Rule.TIMES ? now.format().spacing().amount() : 0);
        shown.put("list", now.format().list() == null ? "" : now.format().list().mark().count() == ParaFormat.Count.BULLET ? "BULLET" : "NUMBER");
        shown.put("undo", now.canUndo());
        shown.put("redo", now.canRedo());
        shown.put("link", editor.link().orElse(""));
        state.put("now", shown);
        Counts counts = editor.counts();
        state.put("status", String.format("Page %d of %d  \u00b7  %,d %s%s  \u00b7  %s", caret.page() + 1, layout.pages(), counts.words(),
                counts.words() == 1 ? "word" : "words", editor.selected() ? " selected" : "", held.kindInWords()));
        state.put("counted", Commands.counted(counts));
        int first = Math.clamp(asked.get("first") instanceof Number number ? number.intValue() : 0, 0, layout.pages() - 1);
        int last = Math.clamp(asked.get("last") instanceof Number number ? number.intValue() : first, first, Math.min(layout.pages(), first + MOST_PAGES) - 1);
        // Where the cursor went is wanted too, as the browser is about to show it.
        List<Integer> wanted = new ArrayList<>();
        for (int n = first; n <= last; n++) {
            wanted.add(n);
        }
        if (!wanted.contains(caret.page())) {
            wanted.add(caret.page());
        }
        Map<?, ?> have = asked.get("have") instanceof Map<?, ?> map ? map : Map.of();
        List<Map<String, Object>> pages = new ArrayList<>();
        Set<Integer> used = new java.util.TreeSet<>();
        boolean picture = editor.picture().isPresent();
        List<Map<String, Object>> marked = new ArrayList<>();
        for (int n : wanted) {
            List<List<Object>> ops = Drawn.page(layout, n, this::font);
            String key = Integer.toHexString(ops.hashCode()) + "-" + ops.size();
            if (!key.equals(have.get(String.valueOf(n)))) {
                pages.add(Map.of("n", n, "key", key, "ops", ops));
                ops.stream().filter(op -> op.getFirst().equals("w")).forEach(op -> used.add((Integer) op.get(1)));
            }
            if (editor.selected() && !picture) {
                List<List<Double>> boxes = layout.selected(n, editor.from(), editor.to()).stream().map(VerbaApi::box).toList();
                if (!boxes.isEmpty()) {
                    marked.add(Map.of("page", n, "boxes", boxes));
                }
            }
            layout.pictures(n, n).forEach(data -> opened.pictures.put(Drawn.id(data), data));
        }
        state.put("drawn", pages);
        state.put("fonts", used.stream().map(this::face).toList());
        state.put("marked", marked);
        if (picture) {
            layout.picture(editor.from()).ifPresent(box -> state.put("picture", Map.of("page", layout.page(editor.from()), "box", box(box))));
        }
        state.put("note", note);
        state.put("full", held.full());
        return state;
    }

    private static List<Double> box(Box box) {
        return List.of(Drawn.fine(box.x()), Drawn.fine(box.y()), Drawn.fine(box.width()), Drawn.fine(box.height()));
    }

    // ---- requests ---------------------------------------------------------------------------

    private static Map<String, String> query(String raw) {
        Map<String, String> query = new HashMap<>();
        for (String each : raw == null ? new String[0] : raw.split("&")) {
            int at = each.indexOf('=');
            if (at > 0) {
                query.put(each.substring(0, at), URLDecoder.decode(each.substring(at + 1), StandardCharsets.UTF_8));
            }
        }
        return query;
    }

    private static Map<String, Object> numbers(Map<String, String> query) {
        Map<String, Object> numbers = new HashMap<>();
        query.forEach((key, value) -> {
            if (value.matches("\\d{1,9}")) {
                numbers.put(key, Integer.valueOf(value));
            }
        });
        return numbers;
    }

    static boolean yes(Map<?, ?> asked, String key) {
        return Boolean.TRUE.equals(asked.get(key));
    }

    static <E extends Enum<E>> E one(E[] all, Map<?, ?> asked, String key) throws Refused {
        return Arrays.stream(all).filter(each -> each.name().equals(asked.get(key))).findFirst()
                .orElseThrow(() -> new Refused(400, "The request has no such " + key + "."));
    }

    static String text(Map<?, ?> asked, String key) throws Refused {
        if (asked.get(key) instanceof String text) {
            return text;
        }
        throw new Refused(400, "The request has no " + key + ".");
    }

    static double number(Map<?, ?> asked, String key) throws Refused {
        if (asked.get(key) instanceof Number number) {
            return number.doubleValue();
        }
        throw new Refused(400, "The request has no " + key + ".");
    }

    static int whole(Map<?, ?> asked, String key) throws Refused {
        return (int) Math.round(Math.clamp(number(asked, key), Integer.MIN_VALUE, Integer.MAX_VALUE));
    }

    static byte[] body(HttpExchange exchange, int most) throws IOException, Refused {
        byte[] data = exchange.getRequestBody().readNBytes(most + 1);
        if (data.length > most) {
            throw new Refused(413, "That is too large. The most is " + (most >> 20) + " MB.");
        }
        return data;
    }

    static Map<?, ?> json(byte[] data) throws Refused {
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
        try (InputStream in = OfficeInfo.class.getResourceAsStream(OfficeInfo.LOGO)) {
            if (in == null) {
                throw new IOException("The logo is missing.");
            }
            bytes(exchange, 200, "image/png", in.readAllBytes());
        }
    }

    static void send(HttpExchange exchange, int status, Map<String, ?> answer) throws IOException {
        bytes(exchange, status, "application/json; charset=utf-8", Json.write(answer).getBytes(StandardCharsets.UTF_8));
    }

    static void bytes(HttpExchange exchange, int status, String type, byte[] data) throws IOException {
        exchange.getResponseHeaders().set("Content-Type", type);
        exchange.sendResponseHeaders(status, data.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(data);
        }
    }
}
