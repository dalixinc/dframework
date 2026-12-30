package com.dframework.office.web;

import com.dframework.office.numeri.Area;
import com.dframework.office.numeri.Book;
import com.dframework.office.numeri.BookCommands;
import com.dframework.office.numeri.BookDesk;
import com.dframework.office.numeri.BookEditor;
import com.dframework.office.numeri.BookFile;
import com.dframework.office.numeri.BookPages;
import com.dframework.office.numeri.CellFormat;
import com.dframework.office.numeri.Csv;
import com.dframework.office.numeri.Entry;
import com.dframework.office.numeri.GridDraw;
import com.dframework.office.numeri.HeldBook;
import com.dframework.office.numeri.HeldBook.Asked;
import com.dframework.office.numeri.HeldBook.Home;
import com.dframework.office.numeri.Marks;
import com.dframework.office.numeri.Opened;
import com.dframework.office.numeri.Question;
import com.dframework.office.numeri.Seek;
import com.dframework.office.numeri.Sheet;
import com.dframework.office.numeri.SheetException;
import com.dframework.office.numeri.Workbook;
import com.dframework.office.verba.PageSetup;
import com.dframework.office.verba.Typeface;
import com.dframework.office.web.VerbaApi.Refused;
import com.sun.net.httpserver.HttpExchange;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.stream.IntStream;

/**
 * DNumeri's part of Office's API, under {@code book/}. Each open workbook is here, with the desktop's own {@link BookEditor}. The
 * browser says what was typed or chosen, and draws the cells it's given, in parts of some rows and columns each, so that only a
 * part that has changed is sent again. {@link VerbaApi} has settled who's asking before anything comes here.
 *
 * <ul>
 *   <li>{@code start}, {@code look?name=} (the start of a file, to ask how to read it), {@code open?name=} (all of it), {@code do},
 *       {@code copied}, {@code paste}, {@code sortable}, {@code questions}, {@code file}, {@code pdf}, {@code saved}, {@code here}
 *       and {@code close}, all by {@code POST}.</li>
 * </ul>
 */
final class NumeriApi {

    static final String PATH = "book/";
    /** A part has this many rows, and its columns start and end at one of these. */
    private static final int ROWS = 40;
    private static final int COLUMNS = 10;
    /** The most parts in one answer, and the most columns in one. */
    private static final int MOST_PARTS = 16;
    private static final int MOST_COLUMNS = 400;
    private static final int PREVIEW_ROWS = 12;
    private static final int PREVIEW_COLUMNS = 60;
    private static final int MOST_HEADINGS = 500;

    private final Map<String, Kept> open = new ConcurrentHashMap<>();
    private final Clock clock;
    private final Function<Typeface, Integer> fonts;
    private final Function<Integer, Map<String, Object>> face;

    NumeriApi(Clock clock, Function<Typeface, Integer> fonts, Function<Integer, Map<String, Object>> face) {
        this.clock = clock;
        this.fonts = fonts;
        this.face = face;
    }

    private record Part(String key, List<List<Object>> ops) {
    }

    /** A workbook, whose it is, and the parts that have been drawn since it last changed. */
    private static final class Kept {
        private final HeldBook held;
        private final String place;
        private final Map<String, Part> parts = new HashMap<>();
        private Instant heard;
        private int version;
        private Book book;
        private int sheet = -1;
        private Marks marks;

        Kept(HeldBook held, String place, Instant heard) {
            this.held = held;
            this.place = place;
            this.heard = heard;
        }

        /** Lets go of what was drawn if it isn't so any more. */
        void look() {
            BookEditor editor = held.editor();
            if (book != editor.book().book() || sheet != editor.sheet() || marks != editor.marks()) {
                book = editor.book().book();
                sheet = editor.sheet();
                marks = editor.marks();
                version++;
                parts.clear();
            }
        }
    }

    // ---- whose they are ---------------------------------------------------------------------

    private Kept mine(String id, String place, boolean any) {
        Kept kept = open.get(id);
        return kept == null || !any && !kept.place.equals(place) ? null : kept;
    }

    private Kept theirs(String id, String place, boolean any) throws Refused {
        Kept kept = mine(id, place, any);
        if (kept == null) {
            throw new Refused(410, "Office's server no longer has this workbook: it was started again, or the workbook was left too long. Reload the page to go on.");
        }
        kept.heard = clock.instant();
        return kept;
    }

    void letGo(Duration after) {
        Instant gone = clock.instant().minus(after);
        open.values().removeIf(each -> each.heard.isBefore(gone));
    }

    private long count(String place) {
        return open.values().stream().filter(each -> each.place.equals(place)).count();
    }

    private void roomFor(String place) throws Refused {
        if (count(place) >= VerbaApi.MOST_OPEN) {
            letGo(VerbaApi.GONE);
        }
        if (count(place) >= VerbaApi.MOST_OPEN) {
            throw new Refused(409, "Office has " + VerbaApi.MOST_OPEN + " workbooks open already. Close one first.");
        }
    }

    /** How this person writes numbers and dates, which is the same in all of their workbooks. */
    private Entry entry(String place) {
        return open.values().stream().filter(each -> each.place.equals(place)).map(each -> each.held.editor().entry())
                .filter(each -> !each.equals(Entry.UNSAID)).findFirst().orElse(Entry.UNSAID);
    }

    // ---- requests ---------------------------------------------------------------------------

    /** @param any whether there's no login, so that anyone here may have any of them */
    void post(HttpExchange exchange, String route, Map<String, String> query, String place, boolean any) throws IOException, Refused {
        String name = query.getOrDefault("name", "Untitled");
        switch (route) {
            case "start" -> {
                VerbaApi.body(exchange, VerbaApi.MOST_TEXT);
                roomFor(place);
                add(exchange, HeldBook.blank(name, entry(place)), place, "", "");
                return;
            }
            case "look" -> {
                VerbaApi.send(exchange, 200, look(VerbaApi.body(exchange, VerbaApi.MOST_TEXT), name, query));
                return;
            }
            case "open" -> {
                roomFor(place);
                byte[] file = VerbaApi.body(exchange, BookFile.MOST_BYTES);
                Opened opened = BookFile.kind(file, name) == BookFile.Kind.ODS ? BookFile.read(file) : BookFile.readCsv(file, form(Csv.guess(file), query), name);
                add(exchange, HeldBook.of(opened, name, entry(place)), place, HeldBook.aboutOpened(opened, name), opened.message());
                return;
            }
            default -> { }
        }
        String id = query.getOrDefault("id", "");
        if (route.equals("close")) {
            if (mine(id, place, any) != null) {
                open.remove(id);
            }
            VerbaApi.send(exchange, 200, Map.of());
            return;
        }
        Kept kept = theirs(id, place, any);
        byte[] body = VerbaApi.body(exchange, route.equals("paste") ? VerbaApi.MOST_PASTED : VerbaApi.MOST_TEXT);
        HeldBook held = kept.held;
        switch (route) {
            case "file", "pdf" -> {
                List<String> notes = new ArrayList<>();
                byte[] file;
                synchronized (kept) {
                    file = route.equals("pdf") ? held.pdf("yes".equals(query.get("all")), notes)
                            : held.file(VerbaApi.one(BookFile.Kind.values(), query, "as"), query.containsKey("guard") ? VerbaApi.one(Csv.Guard.values(), query, "guard") : null);
                }
                exchange.getResponseHeaders().set("X-Notes", URLEncoder.encode(String.join(" ", notes), StandardCharsets.UTF_8).replace("+", "%20"));
                VerbaApi.bytes(exchange, 200, route.equals("pdf") ? "application/pdf" : "application/octet-stream", file);
            }
            case "questions" -> {
                List<Map<String, Object>> asked;
                synchronized (kept) {
                    asked = held.questions(VerbaApi.one(BookFile.Kind.values(), query, "as"), "yes".equals(query.get("over"))).stream().map(NumeriApi::question).toList();
                }
                VerbaApi.send(exchange, 200, Map.of("questions", asked));
            }
            case "copied" -> {
                String text;
                synchronized (kept) {
                    text = "yes".equals(query.get("cut")) ? held.editor().cut() : held.editor().copy();
                }
                VerbaApi.send(exchange, 200, Map.of("text", text));
            }
            case "sortable" -> {
                Map<String, Object> answer = new LinkedHashMap<>();
                synchronized (kept) {
                    BookEditor editor = held.editor();
                    Area area = editor.sortable();
                    if (area == null) {
                        answer.put("note", BookDesk.NOTHING_TO_SORT);
                    } else {
                        answer.put("name", area.name());
                        answer.put("area", list(area));
                        answer.put("headings", editor.headings(new Area(area.top(), area.left(), area.bottom(), Math.min(area.right(), area.left() + MOST_HEADINGS - 1))));
                    }
                }
                VerbaApi.send(exchange, 200, answer);
            }
            default -> {
                Map<?, ?> asked = VerbaApi.json(body);
                Did did = new Did();
                Map<String, Object> state;
                synchronized (kept) {
                    switch (route) {
                        case "do" -> {
                            for (Object action : asked.get("actions") instanceof List<?> list ? list : List.of()) {
                                // What came after something that couldn't be typed was meant for the next cell.
                                if (action instanceof Map<?, ?> map && did.refused == null) {
                                    act(kept, map, did);
                                }
                            }
                        }
                        case "paste" -> {
                            String text = VerbaApi.text(asked, "text");
                            did.say(Question.pasted(text, held.editor().paste(text, VerbaApi.yes(asked, "values") ? Workbook.Paste.VALUES : Workbook.Paste.ALL)));
                            did.reveal = true;
                        }
                        case "saved" -> held.saved(VerbaApi.text(asked, "name"));
                        case "here" -> { }
                        default -> throw new Refused(404, "There's nothing at " + PATH + route + ".");
                    }
                    state = state(kept, id, asked, did);
                }
                VerbaApi.send(exchange, 200, state);
            }
        }
    }

    private void add(HttpExchange exchange, HeldBook held, String place, String title, String message) throws IOException, Refused {
        String id = UUID.randomUUID().toString();
        Kept kept = new Kept(held, place, clock.instant());
        Map<String, Object> state;
        synchronized (kept) {
            open.put(id, kept);
            state = state(kept, id, Map.of("rows", List.of(0, 30), "columns", List.of(0, 15)), new Did());
        }
        state.put("about", title);
        state.put("message", message);
        VerbaApi.send(exchange, 200, state);
    }

    // ---- CSV --------------------------------------------------------------------------------

    /** What a file is, from its start, and for CSV how it would be read. */
    private static Map<String, Object> look(byte[] start, String name, Map<String, String> query) throws SheetException {
        Map<String, Object> answer = new LinkedHashMap<>();
        BookFile.Kind kind = BookFile.kind(start, name);
        answer.put("kind", kind.name());
        if (kind == BookFile.Kind.CSV) {
            // The file can go on after this, and a letter can be cut in half, which mustn't look like a wrong encoding.
            byte[] whole = "yes".equals(query.get("more")) ? toLineEnd(start) : start;
            Csv.Form form = form(Csv.guess(whole), query);
            Csv.Preview preview = Csv.preview(whole, form, PREVIEW_ROWS);
            answer.put("separator", form.separator().name());
            answer.put("encoding", Csv.ENCODINGS.indexOf(form.encoding()));
            answer.put("rows", preview.rows().stream().map(row -> row.subList(0, Math.min(PREVIEW_COLUMNS, row.size()))).toList());
            answer.put("damaged", preview.damaged());
        }
        return answer;
    }

    private static byte[] toLineEnd(byte[] start) {
        int end = start.length - 1;
        while (end > 0 && start[end] != '\n') {
            end--;
        }
        // In UTF-16 a letter is two bytes, and a line's end can have its nought on either side.
        return end == 0 ? start : Arrays.copyOf(start, Math.min(start.length, end + 1 + (end + 1) % 2));
    }

    private static Csv.Form form(Csv.Form guess, Map<String, String> query) {
        Csv.Form form = guess;
        for (Csv.Separator each : Csv.Separator.values()) {
            form = each.name().equals(query.get("separator")) ? form.with(each) : form;
        }
        for (int i = 0; i < Csv.ENCODINGS.size(); i++) {
            form = String.valueOf(i).equals(query.get("encoding")) ? form.with(Csv.ENCODINGS.get(i)) : form;
        }
        Entry.Order order = Arrays.stream(Entry.Order.values()).filter(each -> each.name().equals(query.get("dates"))).findFirst().orElse(null);
        return form.withNumbers(!"no".equals(query.get("numbers"))).with("COMMA".equals(query.get("decimal")) ? Marks.COMMA : Marks.POINT).with(order);
    }

    // ---- what's done to them ----------------------------------------------------------------

    /** What came of some actions, besides what's in the workbook. */
    private static final class Did {
        private String note = "";
        private final List<Asked> asked = new ArrayList<>();
        /** What couldn't be typed. */
        private String refused;
        /** Whether to scroll to what's selected. */
        private boolean reveal;

        void say(String words) {
            note = words.isEmpty() ? note : words;
        }
    }

    private void act(Kept kept, Map<?, ?> asked, Did did) throws Refused {
        HeldBook held = kept.held;
        BookEditor editor = held.editor();
        String what = VerbaApi.text(asked, "do");
        boolean more = VerbaApi.yes(asked, "extend");
        boolean reveal = true;
        switch (what) {
            case "begin" -> held.begin();
            case "cancel" -> held.cancel();
            case "type" -> {
                String text = VerbaApi.text(asked, "text");
                if (!held.type(text, did.asked)) {
                    did.refused = text;
                }
            }
            case "means" -> means(kept, asked, did);
            case "next" -> editor.next(VerbaApi.yes(asked, "across"), VerbaApi.yes(asked, "back"));
            case "move" -> editor.move(VerbaApi.one(BookEditor.Move.values(), asked, "to"), more);
            case "screen" -> editor.movePage(Math.clamp(VerbaApi.whole(asked, "rows"), -Area.ROWS, Area.ROWS), more);
            case "home" -> editor.home(VerbaApi.yes(asked, "all"), more);
            case "end" -> editor.end(more);
            case "select" -> editor.select(row(asked), column(asked), more);
            case "goTo" -> {
                String to = VerbaApi.text(asked, "place");
                if (!editor.goTo(to)) {
                    did.say("There's no cell called \u201c" + to.strip() + "\u201d.");
                }
            }
            case "letGo" -> {
                editor.letGo();
                reveal = false;
            }
            case "undo" -> editor.undo();
            case "redo" -> editor.redo();
            case "clear" -> editor.clear();
            case "find" -> did.say(editor.find(seek(asked), !VerbaApi.yes(asked, "back")) ? "" : BookCommands.notFound(VerbaApi.text(asked, "words")));
            case "replace" -> did.say(editor.replace(seek(asked), VerbaApi.text(asked, "with")) ? "" : BookCommands.NOT_HERE);
            case "replaceAll" -> {
                Workbook.Done done = editor.replaceAll(seek(asked), VerbaApi.text(asked, "with"));
                did.say(done == null ? "" : BookCommands.replaced(done));
            }
            default -> {
                reveal = false;
                if (!select(editor, what, asked, more) && !look(editor, what, asked) && !change(held, what, asked)) {
                    throw new Refused(400, "DNumeri can't do " + what + ".");
                }
            }
        }
        did.reveal |= reveal;
    }

    private static boolean select(BookEditor editor, String what, Map<?, ?> asked, boolean more) throws Refused {
        switch (what) {
            case "rows" -> editor.selectRows(row(asked), more);
            case "columns" -> editor.selectColumns(column(asked), more);
            case "all" -> editor.selectAll();
            case "sheet" -> editor.showSheet(VerbaApi.whole(asked, "sheet"));
            default -> {
                return false;
            }
        }
        return true;
    }

    /** How the cells look. */
    private static boolean look(BookEditor editor, String what, Map<?, ?> asked) throws Refused {
        switch (what) {
            case "bold" -> editor.bold();
            case "italic" -> editor.italic();
            case "align" -> {
                CellFormat.Align to = VerbaApi.one(CellFormat.Align.values(), asked, "align");
                CellFormat.Align now = editor.look().align() == to ? null : to;
                editor.format(look -> look.withAlign(now));
            }
            case "decimals" -> editor.decimals(VerbaApi.yes(asked, "fewer") ? -1 : 1);
            case "shape" -> {
                BookCommands.Shape shape = BookCommands.SHAPES.get(Math.clamp(VerbaApi.whole(asked, "shape"), 0, BookCommands.SHAPES.size() - 1));
                editor.format(look -> look.with(shape.format()));
            }
            case "colour", "fill" -> {
                Integer colour = asked.get("colour") == null ? null : VerbaApi.whole(asked, "colour") & 0xFFFFFF;
                editor.format(look -> what.equals("fill") ? look.withFill(colour) : look.withColour(colour));
            }
            case "lines" -> editor.lines(VerbaApi.one(BookEditor.Lines.values(), asked, "lines"),
                    new CellFormat.Edge(VerbaApi.yes(asked, "thick") ? CellFormat.Weight.THICK : CellFormat.Weight.THIN, 0));
            default -> {
                return false;
            }
        }
        return true;
    }

    private static boolean change(HeldBook held, String what, Map<?, ?> asked) throws Refused {
        BookEditor editor = held.editor();
        switch (what) {
            case "insertRows" -> editor.insertRows();
            case "insertColumns" -> editor.insertColumns();
            case "deleteRows" -> editor.deleteRows();
            case "deleteColumns" -> editor.deleteColumns();
            case "fillDown" -> editor.fillDown();
            case "fillRight" -> editor.fillRight();
            case "freeze" -> editor.freeze();
            case "fit" -> {
                Area area = editor.area();
                boolean one = asked.containsKey("column") && !(area.wholeColumns() && area.contains(0, column(asked)));
                editor.fit(one ? column(asked) : area.left(), one ? column(asked) : area.right());
            }
            case "width" -> {
                Area area = editor.area();
                boolean all = area.wholeColumns() && area.contains(0, column(asked));
                editor.width(all ? area.left() : column(asked), all ? area.right() : column(asked), VerbaApi.number(asked, "points"));
            }
            case "height" -> {
                Area area = editor.area();
                boolean all = area.wholeRows() && area.contains(row(asked), 0);
                editor.height(all ? area.top() : row(asked), all ? area.bottom() : row(asked), asked.get("points") == null ? null : VerbaApi.number(asked, "points"));
            }
            case "addSheet" -> editor.addSheet();
            case "renameSheet" -> editor.renameSheet(VerbaApi.text(asked, "name").strip());
            case "moveSheet" -> editor.moveSheet(VerbaApi.yes(asked, "back") ? -1 : 1);
            case "deleteSheet" -> editor.deleteSheet();
            case "sort" -> sort(editor, asked);
            case "page" -> held.setup(new BookPages.Setup(page(held.setup().page(), asked), VerbaApi.yes(asked, "fit"), VerbaApi.yes(asked, "lines")));
            default -> {
                return false;
            }
        }
        return true;
    }

    /** Someone has said how they write numbers or dates, which is then so in all of their workbooks. */
    private void means(Kept kept, Map<?, ?> asked, Did did) throws Refused {
        Asked was = new Asked(VerbaApi.one(Entry.Ask.values(), asked, "ask"), VerbaApi.text(asked, "text"),
                Math.clamp(VerbaApi.whole(asked, "sheet"), 0, kept.held.editor().book().book().sheets().size() - 1), row(asked), column(asked));
        Entry known = Question.known(kept.held.editor().entry(), was.ask(), VerbaApi.whole(asked, "chosen"));
        if (known != null) {
            kept.held.editor().entry(known);
            kept.held.again(was, did.asked);
            for (Kept each : open.values()) {
                if (each != kept && each.place.equals(kept.place)) {
                    each.held.editor().entry(known);
                }
            }
        }
    }

    private static void sort(BookEditor editor, Map<?, ?> asked) throws Refused {
        Area area = editor.sortable();
        List<Workbook.Order> by = new ArrayList<>();
        for (Object each : asked.get("by") instanceof List<?> list ? list : List.of()) {
            if (each instanceof Map<?, ?> order) {
                by.add(new Workbook.Order(column(order), VerbaApi.yes(order, "down")));
            }
        }
        if (area != null && !by.isEmpty()) {
            editor.select(area);
            editor.sort(by, VerbaApi.yes(asked, "heading"));
        }
    }

    private static PageSetup page(PageSetup now, Map<?, ?> asked) throws Refused {
        return VerbaApi.setup(now, asked);
    }

    private static Seek seek(Map<?, ?> asked) throws Refused {
        return new Seek(VerbaApi.text(asked, "words"), VerbaApi.yes(asked, "matchCase"), VerbaApi.yes(asked, "whole"));
    }

    private static int row(Map<?, ?> asked) throws Refused {
        return Math.clamp(VerbaApi.whole(asked, "row"), 0, Area.ROWS - 1);
    }

    private static int column(Map<?, ?> asked) throws Refused {
        return Math.clamp(VerbaApi.whole(asked, "column"), 0, Area.COLUMNS - 1);
    }

    // ---- answers ----------------------------------------------------------------------------

    private static List<Integer> list(Area area) {
        return List.of(area.top(), area.left(), area.bottom(), area.right());
    }

    private static Map<String, Object> question(Question each) {
        return Map.of("id", each.id(), "title", each.title(), "words", each.words(), "choices", each.choices());
    }

    /** What the page's buttons and menus have. */
    static Map<String, Object> info() {
        BookCommands commands = new BookCommands(new BookDesk(null, null), new NoScreen());   // only for what they're called and look like
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("shapes", BookCommands.SHAPES.stream().map(BookCommands.Shape::words).toList());
        info.put("colours", BookCommands.COLOURS);
        info.put("fills", BookCommands.FILLS);
        info.put("zooms", BookCommands.ZOOMS);
        info.put("glyphs", Map.of("colour", BookCommands.COLOUR, "fill", BookCommands.FILL, "borders", BookCommands.BORDERS));
        info.put("effects", commands.effects.stream().map(NumeriApi::command).toList());
        info.put("aligns", commands.aligns.stream().map(NumeriApi::command).toList());
        info.put("decimals", commands.decimals.stream().map(NumeriApi::command).toList());
        info.put("borders", commands.borders.stream().map(NumeriApi::command).toList());
        info.put("cells", commands.cells.stream().map(NumeriApi::command).toList());
        info.put("sheets", commands.sheets.stream().map(NumeriApi::command).toList());
        info.put("freeze", commands.freeze.hint());
        info.put("encodings", Csv.ENCODINGS.stream().map(java.nio.charset.Charset::displayName).toList());
        info.put("rows", Area.ROWS);
        info.put("columns", Area.COLUMNS);
        info.put("high", Sheet.USUAL_HEIGHT);
        info.put("wide", Sheet.USUAL_WIDTH);
        info.put("changed", question(Question.changed("%s")));
        info.put("deleteSheet", question(Question.deleteSheet("%s")));
        info.put("whichSheets", question(Question.whichSheets("%s")));
        return info;
    }

    private static Map<String, Object> command(BookCommands.Command command) {
        return Map.of("label", command.words(), "keys", command.keys(), "glyph", command.glyph() == null ? "" : command.glyph(), "hint", command.hint());
    }

    private static final class NoScreen implements BookCommands.Screen {
        @Override
        public void cut() { }

        @Override
        public void copy() { }

        @Override
        public void paste(Workbook.Paste what) { }

        @Override
        public void find() { }

        @Override
        public void findNext(boolean forward) { }

        @Override
        public void print() { }

        @Override
        public void zoom(int step) { }

        @Override
        public void edit() { }

        @Override
        public void fit() { }
    }

    /** The workbook as the browser shows it, with the parts that show and that it hasn't drawn already. */
    private Map<String, Object> state(Kept kept, String id, Map<?, ?> asked, Did did) {
        kept.look();
        HeldBook held = kept.held;
        BookEditor editor = held.editor();
        Sheet sheet = editor.shown();
        CellFormat look = editor.look();
        Map<String, Object> state = new LinkedHashMap<>();
        state.put("id", id);
        state.put("name", held.name());
        state.put("named", held.named());
        state.put("kind", held.kind().name());
        state.put("unsaved", editor.book().changed());
        state.put("touched", editor.book().canUndo() || editor.book().canRedo());
        state.put("sheet", editor.sheet());
        state.put("sheets", editor.book().book().sheets().stream().map(each -> Map.of("name", each.name(), "quoted", each.quoted())).toList());
        state.put("empty", sheet.grid().size() == 0);
        state.put("manySheets", held.manySheets());
        state.put("row", editor.row());
        state.put("column", editor.column());
        state.put("toRow", editor.toRow());
        state.put("toColumn", editor.toColumn());
        state.put("area", list(editor.area()));
        if (editor.holding() != null) {
            state.put("holding", list(editor.holding()));
        }
        Home home = held.home();
        if (home != null) {
            state.put("home", Map.of("sheet", home.sheet(), "row", home.row(), "column", home.column()));
        }
        state.put("place", BookCommands.place(editor));
        state.put("editing", editor.editing());
        state.put("cell", editor.book().shown(editor.sheet(), editor.row(), editor.column(), editor.marks()));
        state.put("status", BookCommands.status(editor, held.kindInWords()));
        state.put("now", Map.of("shape", BookCommands.shape(look.number()), "bold", look.bold(), "italic", look.italic(), "align", look.align() == null ? "" : look.align().name(),
                "undo", editor.book().canUndo(), "redo", editor.book().canRedo()));
        PageSetup paper = held.setup().page();
        state.put("page", Map.of("paper", paper.paper() == null ? "" : paper.paper().name(), "sideways", paper.sideways(), "margins", paper.margins(),
                "fit", held.setup().fit(), "lines", held.setup().lines()));
        Area used = sheet.grid().used();
        state.put("used", used == null ? List.of(0, 0) : List.of(used.bottom(), used.right()));
        state.put("frozen", List.of(sheet.frozenRows(), sheet.frozenColumns()));
        state.put("version", kept.version);
        // Where the rows and columns are only changes with the workbook.
        if (!Integer.valueOf(kept.version).equals(asked.get("version") instanceof Number number ? number.intValue() : null)) {
            state.put("heights", sizes(sheet.heights()));
            state.put("widths", sizes(sheet.widths()));
        }
        parts(kept, asked, state);
        state.put("note", did.note);
        state.put("reveal", did.reveal);
        state.put("problem", held.problem());
        if (did.refused != null) {
            state.put("refused", did.refused);
        }
        state.put("asked", did.asked.stream().map(each -> {
            Map<String, Object> one = new LinkedHashMap<>(question(Question.meant(each.ask(), each.text())));
            one.putAll(Map.of("ask", each.ask().name(), "text", each.text(), "sheet", each.sheet(), "row", each.row(), "column", each.column()));
            return one;
        }).toList());
        return state;
    }

    /** Those that aren't the usual size, as the first, how many are the same, and the size. */
    private static List<List<Object>> sizes(Map<Integer, Double> all) {
        List<List<Object>> runs = new ArrayList<>();
        int from = 0;
        int next = -1;
        double size = 0;
        for (Map.Entry<Integer, Double> each : new TreeMap<>(all).entrySet()) {
            if (each.getKey() != next || each.getValue() != size) {
                if (next >= 0) {
                    runs.add(List.of(from, next - from, size));
                }
                from = each.getKey();
                size = each.getValue();
            }
            next = each.getKey() + 1;
        }
        if (next >= 0) {
            runs.add(List.of(from, next - from, size));
        }
        return runs;
    }

    private static int[] range(Map<?, ?> asked, String key, int most) {
        int[] range = {0, 0};
        if (asked.get(key) instanceof List<?> list && list.size() == 2 && list.get(0) instanceof Number first && list.get(1) instanceof Number last) {
            range[0] = Math.clamp(first.longValue(), 0, most - 1);
            range[1] = Math.clamp(last.longValue(), range[0], most - 1);
        }
        return range;
    }

    private void parts(Kept kept, Map<?, ?> asked, Map<String, Object> state) {
        BookEditor editor = kept.held.editor();
        Sheet sheet = editor.shown();
        GridDraw draw = new GridDraw(editor.book(), editor.sheet(), editor.marks());
        int[] rows = range(asked, "rows", Area.ROWS);
        int[] columns = range(asked, "columns", Area.COLUMNS);
        // A little more than what shows, so that there's something there when it's scrolled.
        int left = Math.max(sheet.frozenColumns(), (columns[0] / COLUMNS - 1) * COLUMNS);
        int right = Math.min(Math.min(Area.COLUMNS, left + MOST_COLUMNS) - 1, Math.max(left, (columns[1] / COLUMNS + 2) * COLUMNS - 1));
        List<int[]> across = new ArrayList<>();
        if (sheet.frozenColumns() > 0) {
            across.add(new int[] {0, Math.min(sheet.frozenColumns(), MOST_COLUMNS) - 1});
        }
        across.add(new int[] {left, right});
        List<int[]> down = new ArrayList<>();
        if (sheet.frozenRows() > 0) {
            down.add(new int[] {0, Math.min(sheet.frozenRows(), ROWS * 5) - 1});
        }
        Set<Integer> bands = new TreeSet<>();
        // What shows comes first, and then what's on either side. Rows that are all hidden don't count.
        IntStream.concat(IntStream.concat(IntStream.of(editor.toRow() / ROWS), IntStream.rangeClosed(rows[0] / ROWS, rows[1] / ROWS)),
                IntStream.of(rows[1] / ROWS + 1, rows[0] / ROWS - 1)).filter(band -> band >= 0 && band < Area.ROWS / ROWS + 1)
                .filter(band -> draw.rows().start(Math.min(Area.ROWS, (band + 1) * ROWS)) - draw.rows().start(Math.min(Area.ROWS, band * ROWS)) > 0.5)
                .distinct().limit(MOST_PARTS / across.size() - down.size()).forEach(bands::add);
        for (int band : bands) {
            int top = Math.max(sheet.frozenRows(), band * ROWS);
            int bottom = Math.min(Area.ROWS, (band + 1) * ROWS) - 1;
            if (top <= bottom) {
                down.add(new int[] {top, bottom});
            }
        }
        Map<?, ?> have = asked.get("have") instanceof Map<?, ?> map ? map : Map.of();
        List<Map<String, Object>> drawn = new ArrayList<>();
        Set<Integer> used = new TreeSet<>();
        for (int[] r : down) {
            for (int[] c : across) {
                Area area = new Area(r[0], c[0], r[1], c[1]);
                String name = r[0] + "," + c[0] + "," + r[1] + "," + c[1];
                Part part = kept.parts.computeIfAbsent(name, each -> {
                    List<List<Object>> ops = Drawn.cells(draw, area, fonts);
                    return new Part(Integer.toHexString(ops.hashCode()) + "-" + ops.size(), ops);
                });
                if (part.key.equals(have.get(name))) {
                    drawn.add(Map.of("name", name, "key", part.key));
                } else {
                    drawn.add(Map.of("name", name, "key", part.key, "ops", part.ops));
                    part.ops.stream().filter(op -> op.getFirst().equals("w")).forEach(op -> used.add((Integer) op.get(1)));
                }
            }
        }
        state.put("across", across.stream().map(each -> List.of(each[0], each[1])).toList());
        state.put("parts", drawn);
        state.put("fonts", used.stream().map(face).toList());
    }
}
