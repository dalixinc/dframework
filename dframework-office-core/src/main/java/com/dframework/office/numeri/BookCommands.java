package com.dframework.office.numeri;

import com.dframework.office.numeri.BookEditor.Lines;
import com.dframework.office.numeri.CellFormat.Align;
import com.dframework.office.numeri.CellFormat.Edge;
import com.dframework.office.numeri.CellFormat.Weight;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** What the buttons, the menus and the keys do, with the same names, hints and keys in every version. */
public final class BookCommands {

    /** What only a screen can do. */
    public interface Screen {
        void cut();

        void copy();

        void paste(Workbook.Paste what);

        void find();

        void findNext(boolean forward);

        void print();

        /** One step larger or smaller, or 0 for the usual size. */
        void zoom(int step);

        /** Starts typing over what's in the cell. */
        void edit();

        /** Makes the columns that are selected as wide as what's in them. */
        void fit();
    }

    /**
     * One of them.
     *
     * @param icon   one of DFramework's, or null
     * @param glyph  a drawing 20 across, as an SVG path of M, L, C and Z, or null
     * @param keys   such as Shortcut+B, where Shortcut is Ctrl, or Cmd on a Mac. It's empty if there are none
     * @param inGrid whether the keys are only for the cells, as they also mean something in a box of text
     * @param on     whether it's on, for one that can be, or null
     */
    public record Command(String words, String hint, String icon, String glyph, String keys, boolean inGrid, Runnable run, Predicate<CellFormat> on) {

        /** What to show when the pointer is on it. */
        public String tip() {
            return hint + (keys.isEmpty() ? "" : " (" + keys.replace("Shortcut", MAC ? "Cmd" : "Ctrl") + ")");
        }
    }

    /** A way to show numbers, for the list to choose from. */
    public record Shape(String words, NumberFormat format) {
    }

    private static final boolean MAC = System.getProperty("os.name", "").startsWith("Mac");

    public static final List<Shape> SHAPES = shapes();
    public static final List<Integer> COLOURS = List.of(0x000000, 0x595959, 0xA6A6A6, 0xC00000, 0xE36C09, 0xBF9000, 0x00802B, 0x00808A, 0x1F5FBF, 0x7030A0, 0xC2185B, 0xFFFFFF);
    public static final List<Integer> FILLS = List.of(0xFFF2CC, 0xD9EAD3, 0xD0E0E3, 0xCFE2F3, 0xD9D2E9, 0xF4CCCC, 0xFCE5CD, 0xEDEDED, 0xFFFF00, 0x92D050, 0x1F5FBF, 0x404040);
    public static final List<Integer> ZOOMS = List.of(50, 75, 90, 100, 110, 125, 150, 175, 200, 300);

    public static final String COLOUR = "M5 14 L10 3 L15 14 M7 10 L13 10 M4 17.5 L16 17.5";
    public static final String FILL = "M9 3 L16 10 L9.5 16.5 L3 10 Z M3.5 10 L15.5 10 M17 13 C19 16 15 16 17 13";
    public static final String BORDERS = "M3 3 L17 3 L17 17 L3 17 Z M10 3 L10 17 M3 10 L17 10";
    private static final Edge THIN = new Edge(Weight.THIN, 0);

    public final Command startNew;
    public final Command open;
    public final Command save;
    public final Command saveAs;
    public final Command savePdf;
    public final Command print;
    public final Command pageSetup;
    public final Command close;
    public final Command undo;
    public final Command redo;
    public final Command cut;
    public final Command copy;
    public final Command paste;
    public final Command pasteValues;
    public final Command find;
    public final Command sort;
    public final Command freeze;
    public final Command zoomIn;
    public final Command zoomOut;
    /** Bold and italic. */
    public final List<Command> effects;
    public final List<Command> aligns;
    /** Fewer and more decimal places. */
    public final List<Command> decimals;
    public final List<Command> borders;
    /** Rows, columns and filling. */
    public final List<Command> cells;
    /** For a sheet's tab. */
    public final List<Command> sheets;

    private final BookDesk desk;
    private final Command clear;
    private final List<Command> all = new ArrayList<>();

    public BookCommands(BookDesk desk, Screen screen) {
        this.desk = desk;
        startNew = file("New", "Start a new workbook", "new", "Shortcut+N", desk::startNew);
        open = file("Open\u2026", "Open a workbook or a CSV file", "open", "Shortcut+O", desk::open);
        save = file("Save", "Save this workbook", "save", "Shortcut+S", desk::save);
        saveAs = file("Save As\u2026", "Save it with another name, or as another kind of file", "save", "Shortcut+Shift+S", desk::saveAs);
        savePdf = file("Save as PDF\u2026", "Save a copy that looks the same everywhere", "export", "Shortcut+Shift+E", desk::savePdf);
        print = file("Print\u2026", "Print this sheet, or all of them", "print", "Shortcut+P", screen::print);
        pageSetup = file("Page Setup\u2026", "Choose the paper, the margins, and how the sheet fits", "file", "", desk::pageSetup);
        close = file("Close", "Close this workbook", "close", "Shortcut+W", () -> desk.close(desk.shown()));
        undo = grid("Undo", "Undo the last change", "undo", "Shortcut+Z", BookEditor::undo);
        redo = grid("Redo", "Make it again", "redo", "Shortcut+Y", BookEditor::redo);
        cut = own("Cut", "Cut what's selected, to move it", "Shortcut+X", screen::cut);
        copy = own("Copy", "Copy what's selected", "Shortcut+C", screen::copy);
        paste = own("Paste", "Paste, with formulas and formatting", "Shortcut+V", () -> screen.paste(Workbook.Paste.ALL));
        pasteValues = own("Paste Only Values", "Paste what the cells came to, without formulas or formatting", "Shortcut+Shift+V", () -> screen.paste(Workbook.Paste.VALUES));
        clear = own("Clear", "Take out what's in the cells", "DELETE", () -> editor().clear());
        find = file("Find and Replace", "Find something, and replace it if you like", "search", "Shortcut+F", screen::find);
        sort = file("Sort\u2026", "Put rows in order", "sort", "", desk::sort);
        freeze = grid("Freeze", "Keep the rows above this cell, and the columns to its left, in sight. Press it again to let them go", null, "", BookEditor::freeze);
        zoomIn = file("Zoom In", "Show it larger", "expand", "Shortcut+EQUALS", () -> screen.zoom(1));
        zoomOut = file("Zoom Out", "Show it smaller", "collapse", "Shortcut+MINUS", () -> screen.zoom(-1));
        effects = List.of(
                drawn("Bold", "Shortcut+B", "M6 4 L6 16 L11 16 C15 16 15 10 11 10 L6 10 M6 4 L10.5 4 C14 4 14 10 10.5 10 M7 4 L7 16", BookEditor::bold, CellFormat::bold),
                drawn("Italic", "Shortcut+I", "M8 4 L14 4 M11 4 L9 16 M6 16 L12 16", BookEditor::italic, CellFormat::italic));
        aligns = List.of(
                align("Left", "Shortcut+L", Align.LEFT, "M3 4 L17 4 M3 8 L12 8 M3 12 L17 12 M3 16 L11 16"),
                align("Centre", "Shortcut+E", Align.CENTRE, "M3 4 L17 4 M6 8 L14 8 M3 12 L17 12 M6 16 L14 16"),
                align("Right", "Shortcut+R", Align.RIGHT, "M3 4 L17 4 M8 8 L17 8 M3 12 L17 12 M9 16 L17 16"));
        decimals = List.of(
                drawn("Fewer Decimal Places", "", "M3 15 L3.1 15 M6 9 C6 5 10 5 10 9 L10 12 C10 16 6 16 6 12 Z M18 10.5 L13 10.5 M15 8 L12.5 10.5 L15 13", e -> e.decimals(-1), null),
                drawn("More Decimal Places", "", "M3 15 L3.1 15 M6 9 C6 5 10 5 10 9 L10 12 C10 16 6 16 6 12 Z M12.5 10.5 L18 10.5 M15.5 8 L18 10.5 L15.5 13", e -> e.decimals(1), null));
        borders = List.of(
                grid("All Lines", "", null, "", e -> e.lines(Lines.ALL, THIN)),
                grid("Round the Outside", "", null, "", e -> e.lines(Lines.OUTSIDE, THIN)),
                grid("Thick, Round the Outside", "", null, "", e -> e.lines(Lines.OUTSIDE, new Edge(Weight.THICK, 0))),
                grid("Along the Top", "", null, "", e -> e.lines(Lines.TOP, THIN)),
                grid("Along the Bottom", "", null, "", e -> e.lines(Lines.BOTTOM, THIN)),
                grid("No Lines", "", null, "", e -> e.lines(Lines.NONE, THIN)));
        cells = List.of(
                grid("Insert Rows Above", "As many as are selected", null, "", BookEditor::insertRows),
                grid("Insert Columns Before", "As many as are selected", null, "", BookEditor::insertColumns),
                grid("Delete Rows", "Take out the rows that are selected", null, "", BookEditor::deleteRows),
                grid("Delete Columns", "Take out the columns that are selected", null, "", BookEditor::deleteColumns),
                grid("Fill Down", "Copy the top row of what's selected down over the rest", null, "Shortcut+D", BookEditor::fillDown),
                grid("Fill Right", "Copy the first column of what's selected over the rest", null, "Shortcut+Shift+D", BookEditor::fillRight),
                own("Fit Columns", "Make the columns as wide as what's in them", "", screen::fit));
        sheets = List.of(
                file("Add a Sheet", "Add a sheet after this one", null, "Shift+F11", () -> editor().addSheet()),
                file("Rename Sheet\u2026", "Give this sheet another name", null, "", desk::renameSheet),
                grid("Move Sheet Left", "Move this sheet's tab left", null, "", e -> e.moveSheet(-1)),
                grid("Move Sheet Right", "Move this sheet's tab right", null, "", e -> e.moveSheet(1)),
                file("Delete Sheet", "Delete this sheet and all that's on it", null, "", desk::deleteSheet));
        own("Edit", "Type over part of what's in the cell", "F2", screen::edit);
        hidden("Shortcut+Shift+Z", true, () -> editor().redo());
        hidden("Shortcut+A", true, () -> editor().selectAll());
        hidden("BACK_SPACE", true, () -> editor().clear());
        hidden("F3", false, () -> screen.findNext(true));
        hidden("Shift+F3", false, () -> screen.findNext(false));
        hidden("Shortcut+0", false, () -> screen.zoom(0));
        hidden("Ctrl+Tab", false, () -> desk.showBeside(1));
        hidden("Ctrl+Shift+Tab", false, () -> desk.showBeside(-1));
        hidden("Shortcut+PAGE_DOWN", false, () -> editor().showSheet(editor().sheet() + 1));
        hidden("Shortcut+PAGE_UP", false, () -> editor().showSheet(editor().sheet() - 1));
    }

    private static List<Shape> shapes() {
        List<Shape> all = new ArrayList<>(List.of(new Shape("General", NumberFormat.GENERAL), new Shape("Number, 1234.50", NumberFormat.number(2, false)),
                new Shape("Number, 1,234.50", NumberFormat.number(2, true)), new Shape("Pounds, \u00a31,234.50", NumberFormat.money("\u00a3", 2)),
                new Shape("Dollars, $1,234.50", NumberFormat.money("$", 2)), new Shape("Euros, \u20ac1,234.50", NumberFormat.money("\u20ac", 2)),
                new Shape("Percent, 12.5%", NumberFormat.percent(1))));
        for (DateShape each : DateShape.values()) {
            all.add(new Shape((each == DateShape.LASTING ? "Hours, " : each.hasDate() ? "Date, " : "Time, ") + each.example(), NumberFormat.date(each)));
        }
        all.add(new Shape("Text, just as it's typed", NumberFormat.TEXT));
        return List.copyOf(all);
    }

    /** Which of the shapes a cell has, or -1 if it's none of them. How many decimal places doesn't matter. */
    public static int shape(NumberFormat now) {
        for (int i = 0; i < SHAPES.size(); i++) {
            NumberFormat each = SHAPES.get(i).format();
            if (each.equals(now) || each.kind() == now.kind() && now.date() == null && now.kind() != NumberFormat.Kind.GENERAL && each.thousands() == now.thousands()
                    && java.util.Objects.equals(each.symbol(), now.symbol())) {
                return i;
            }
        }
        return -1;
    }

    /** All of them, for their keys. */
    public List<Command> all() {
        return List.copyOf(all);
    }

    /** For the menu that a right click on the cells opens. */
    public List<Command> menu() {
        List<Command> menu = new ArrayList<>(List.of(cut, copy, paste, pasteValues, clear));
        menu.addAll(cells);
        return menu;
    }

    private BookEditor editor() {
        return desk.shown().editor();
    }

    private Command add(Command command) {
        all.add(command);
        return command;
    }

    private Command file(String words, String hint, String icon, String keys, Runnable run) {
        return add(new Command(words, hint, icon, null, keys, false, run, null));
    }

    private Command own(String words, String hint, String keys, Runnable run) {
        return add(new Command(words, hint, null, null, keys, true, run, null));
    }

    private Command grid(String words, String hint, String icon, String keys, Consumer<BookEditor> run) {
        return add(new Command(words, hint, icon, null, keys, true, () -> run.accept(editor()), null));
    }

    private Command drawn(String words, String keys, String glyph, Consumer<BookEditor> run, Predicate<CellFormat> on) {
        return add(new Command(words, words, null, glyph, keys, false, () -> run.accept(editor()), on));
    }

    /** Pressing the one that's on goes back to the usual: text to the left, and numbers to the right. */
    private Command align(String words, String keys, Align align, String glyph) {
        return drawn(words, keys, glyph, e -> {
            Align to = e.look().align() == align ? null : align;
            e.format(look -> look.withAlign(to));
        }, look -> look.align() == align);
    }

    private void hidden(String keys, boolean inGrid, Runnable run) {
        add(new Command("", "", null, null, keys, inGrid, run, null));
    }

    /** What the status line says of what's selected, or of what's wrong in the cell. */
    public static String status(BookDesk.Tab tab) {
        return status(tab.editor(), tab.kind());
    }

    /** @param kind what kind of file it's from, which is said when there's nothing else to say */
    public static String status(BookEditor editor, String kind) {
        String problem = editor.book().problem(editor.sheet(), editor.row(), editor.column());
        if (problem != null) {
            return problem;
        }
        Area area = editor.area();
        if (area.size() == 1) {
            return kind;
        }
        Summary summary = editor.book().summary(editor.sheet(), List.of(area));
        String filled = String.format("Count %,d", summary.filled());
        return summary.sum() == null ? filled : "Sum " + show(summary.sum(), editor) + "  \u00b7  Average " + show(summary.average(), editor) + "  \u00b7  " + filled;
    }

    private static String show(Value.Number number, BookEditor editor) {
        return NumberFormat.GENERAL.show(number, editor.marks());
    }

    /** What to say after trying to replace what isn't in the cell. */
    public static final String NOT_HERE = "This cell doesn't have it, so nothing was replaced here.";

    /** What to say when there's none of it. */
    public static String notFound(String words) {
        return "There's no \u201c" + words + "\u201d in this workbook.";
    }

    /** What to say after replacing every one. */
    public static String replaced(Workbook.Done done) {
        String many = done.count() == 0 ? "There are none to replace." : "Replaced it in " + done.count() + (done.count() == 1 ? " cell." : " cells.");
        boolean one = done.skipped() == 1;
        return done.skipped() == 0 ? many : many + " " + done.skipped() + " left as " + (one ? "it was" : "they were") + ", as replacing would break " + (one ? "it." : "them.");
    }

    /** What the formula bar calls what's selected, such as B7 or B7:C9. */
    public static String place(BookEditor editor) {
        return editor.area().size() == 1 ? Area.name(editor.row(), editor.column()) : editor.area().name();
    }
}
