package com.dframework.office.verba;

import com.dframework.office.verba.Editor.Effect;
import com.dframework.office.verba.ParaFormat.Align;
import com.dframework.office.verba.ParaFormat.Mark;
import com.dframework.office.verba.ParaFormat.Spacing;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Predicate;

/** What the buttons, the menus and the keys do, with the same names, hints and keys in every version. */
public final class Commands {

    /** What only a screen can do. */
    public interface Screen {
        void cut();

        void copy();

        void paste();

        void pastePlain();

        void find();

        void findNext(boolean forward);

        void print();

        /** One step larger or smaller, or 0 for as large as fits. */
        void zoom(int step);
    }

    /**
     * One of them.
     *
     * @param icon   one of DFramework's, or null
     * @param glyph  a drawing 20 across, as an SVG path of M, L, C and Z, or null
     * @param keys   such as Shortcut+B, where Shortcut is Ctrl, or Cmd on a Mac. It's empty if there are none
     * @param inText whether the keys are only for the page, as they also mean something in any other box
     * @param on     whether it's on, for one that can be, or null
     */
    public record Command(String words, String hint, String icon, String glyph, String keys, boolean inText, Runnable run, Predicate<Editor.Now> on) {

        /** What to show when the pointer is on it. */
        public String tip() {
            String shown = keys.replace("Shortcut", MAC ? "Cmd" : "Ctrl");
            return hint + (keys.isEmpty() ? "" : " (" + shown + ")");
        }
    }

    private static final boolean MAC = System.getProperty("os.name", "").startsWith("Mac");

    /** The sizes and the line spacings to choose from. */
    public static final List<Double> SIZES = List.of(8.0, 9.0, 10.0, 11.0, 12.0, 14.0, 16.0, 18.0, 20.0, 24.0, 28.0, 36.0, 48.0, 72.0);
    public static final List<Double> SPACINGS = List.of(1.0, 1.15, 1.5, 2.0);
    /** Colours to choose from, for text and for highlighting. */
    public static final List<Integer> COLOURS = List.of(0x000000, 0x595959, 0xA6A6A6, 0xC00000, 0xE36C09, 0xBF9000, 0x00802B, 0x00808A, 0x1F5FBF, 0x7030A0, 0xC2185B, 0x7B4B2A);
    public static final List<Integer> HIGHLIGHTS = List.of(0xFFFF00, 0xB6F542, 0x7FFFD4, 0x9FE2FF, 0xFFC0E0, 0xFFD08A, 0xE0C8FF, 0xD9D9D9);

    public static final String COLOUR = "M5 14 L10 3 L15 14 M7 10 L13 10 M4 17.5 L16 17.5";
    public static final String HIGHLIGHT = "M7 11 L13 3 L17 6 L11 14 L7.5 14.5 Z M4 17.5 L16 17.5";
    public static final String SPACING = "M9 5 L17 5 M9 10 L17 10 M9 15 L17 15 M5 4 L5 16 M3 6 L5 4 L7 6 M3 14 L5 16 L7 14";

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
    public final Command pastePlain;
    public final Command selectAll;
    public final Command find;
    public final Command picture;
    public final Command link;
    public final Command plain;
    public final Command zoomIn;
    public final Command zoomOut;
    /** Bold, italic, underlined and struck through. */
    public final List<Command> effects;
    public final List<Command> aligns;
    /** The two kinds of list, and further out and in. */
    public final List<Command> lists;

    private final Desk desk;
    private final List<Command> all = new ArrayList<>();

    public Commands(Desk desk, Screen screen) {
        this.desk = desk;
        startNew = file("New", "Start a new document", "new", "Shortcut+N", desk::startNew);
        open = file("Open\u2026", "Open a document", "open", "Shortcut+O", desk::open);
        save = file("Save", "Save this document", "save", "Shortcut+S", desk::save);
        saveAs = file("Save As\u2026", "Save it with another name, or as another kind of file", "save", "Shortcut+Shift+S", desk::saveAs);
        savePdf = file("Save as PDF\u2026", "Save a copy that looks the same everywhere", "export", "Shortcut+Shift+E", desk::savePdf);
        print = file("Print\u2026", "Print this document", "print", "Shortcut+P", screen::print);
        pageSetup = file("Page Setup\u2026", "Choose the paper and the margins", "file", "", desk::pageSetup);
        close = file("Close", "Close this document", "close", "Shortcut+W", () -> desk.close(desk.shown()));
        undo = text("Undo", "Undo the last change", "undo", "Shortcut+Z", Editor::undo);
        redo = text("Redo", "Make it again", "redo", "Shortcut+Y", Editor::redo);
        cut = own("Cut", "Cut what's selected", "Shortcut+X", screen::cut);
        copy = own("Copy", "Copy what's selected", "Shortcut+C", screen::copy);
        paste = own("Paste", "Paste, with its formatting and pictures", "Shortcut+V", screen::paste);
        pastePlain = own("Paste as Plain Text", "Paste only the words", "Shortcut+Shift+V", screen::pastePlain);
        selectAll = own("Select All", "Select the whole document", "Shortcut+A", () -> editor().selectAll());
        find = file("Find and Replace", "Find some words, and replace them if you like", "search", "Shortcut+F", screen::find);
        picture = file("Picture\u2026", "Insert a picture from a file", "import", "", desk::insertPicture);
        link = file("Link\u2026", "Make a link, or change one", "link", "Shortcut+K", desk::link);
        plain = text("Clear Formatting", "Take the formatting off what's selected", "clear", "Shortcut+SPACE", Editor::plain);
        zoomIn = file("Zoom In", "Show it larger", "expand", "Shortcut+EQUALS", () -> screen.zoom(1));
        zoomOut = file("Zoom Out", "Show it smaller", "collapse", "Shortcut+MINUS", () -> screen.zoom(-1));
        effects = List.of(
                effect(Effect.BOLD, "Bold", "Shortcut+B", "M6 4 L6 16 L11 16 C15 16 15 10 11 10 L6 10 M6 4 L10.5 4 C14 4 14 10 10.5 10 M7 4 L7 16"),
                effect(Effect.ITALIC, "Italic", "Shortcut+I", "M8 4 L14 4 M11 4 L9 16 M6 16 L12 16"),
                effect(Effect.UNDERLINE, "Underline", "Shortcut+U", "M6 3 L6 9 C6 14 14 14 14 9 L14 3 M5 17 L15 17"),
                effect(Effect.STRIKE, "Strikethrough", "Shortcut+Shift+X",
                        "M14 6 C13 3 6 3 6.5 7 C7 10 13.5 9.5 13.5 13 C13.5 17 6.5 17 6 14 M4 10 L16 10"));
        aligns = List.of(
                align(Align.LEFT, "Left", "Shortcut+L", "M3 4 L17 4 M3 8 L12 8 M3 12 L17 12 M3 16 L11 16"),
                align(Align.CENTRE, "Centre", "Shortcut+E", "M3 4 L17 4 M6 8 L14 8 M3 12 L17 12 M6 16 L14 16"),
                align(Align.RIGHT, "Right", "Shortcut+R", "M3 4 L17 4 M8 8 L17 8 M3 12 L17 12 M9 16 L17 16"),
                align(Align.JUSTIFIED, "Justified", "Shortcut+J", "M3 4 L17 4 M3 8 L17 8 M3 12 L17 12 M3 16 L17 16"));
        lists = List.of(
                list("Bulleted List", "Shortcut+Shift+L", "M3.5 5 L3.6 5 M8 5 L17 5 M3.5 10 L3.6 10 M8 10 L17 10 M3.5 15 L3.6 15 M8 15 L17 15", Mark.BULLET),
                list("Numbered List", "Shortcut+Shift+N", "M2.5 3.5 L4 2.5 L4 7 M8 5 L17 5 M2.5 12.5 C3 10.5 6 11 4.5 13.5 L2.5 16 L5.5 16 M8 14 L17 14", Mark.NUMBER),
                add(new Command("Indent Less", "Move it out", null, "M3 4 L17 4 M9 8 L17 8 M9 12 L17 12 M3 16 L17 16 M6 7.5 L3 10 L6 12.5", "Shortcut+Shift+M", false,
                        () -> editor().indent(-1), null)),
                add(new Command("Indent More", "Move it in", null, "M3 4 L17 4 M9 8 L17 8 M9 12 L17 12 M3 16 L17 16 M3 7.5 L6 10 L3 12.5", "Shortcut+M", false,
                        () -> editor().indent(1), null)));
        for (int i = 0; i < Style.values().length; i++) {
            Style style = Style.values()[i];
            add(new Command(style.label(), "Make it " + style.label(), null, null, "Shortcut+Alt+" + i, false, () -> editor().style(style), null));
        }
        add(new Command("Redo", "", null, null, "Shortcut+Shift+Z", true, () -> editor().redo(), null));
        add(new Command("Find Next", "", null, null, "F3", false, () -> screen.findNext(true), null));
        add(new Command("Find Previous", "", null, null, "Shift+F3", false, () -> screen.findNext(false), null));
        add(new Command("Fit", "", null, null, "Shortcut+0", false, () -> screen.zoom(0), null));
        add(new Command("Next Document", "", null, null, "Ctrl+Tab", false, () -> desk.showBeside(1), null));
        add(new Command("Previous Document", "", null, null, "Ctrl+Shift+Tab", false, () -> desk.showBeside(-1), null));
    }

    /** All of them, for their keys. */
    public List<Command> all() {
        return List.copyOf(all);
    }

    /** For the menu that a right click opens. */
    public List<Command> menu() {
        return List.of(cut, copy, paste, pastePlain, selectAll, link, plain);
    }

    private Editor editor() {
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

    private Command text(String words, String hint, String icon, String keys, Consumer<Editor> run) {
        return add(new Command(words, hint, icon, null, keys, true, () -> run.accept(editor()), null));
    }

    private Command effect(Effect effect, String words, String keys, String glyph) {
        return add(new Command(words, words, null, glyph, keys, false, () -> editor().toggle(effect), now -> effect.on(now.look())));
    }

    private Command align(Align align, String words, String keys, String glyph) {
        return add(new Command(words, words, null, glyph, keys, false, () -> editor().setOut(format -> format.withAlign(align)), now -> now.format().align() == align));
    }

    private Command list(String words, String keys, String glyph, Mark mark) {
        return add(new Command(words, words, null, glyph, keys, false, () -> editor().list(mark),
                now -> now.format().list() != null && (now.format().list().mark().count() == ParaFormat.Count.BULLET) == (mark == Mark.BULLET)));
    }

    public void spacing(double lines) {
        editor().setOut(format -> format.withSpacing(Spacing.times(lines)));
    }

    /** A size as someone would write it: 11, or 10.5. */
    public static String size(double size) {
        return size == Math.rint(size) ? String.valueOf((int) size) : String.valueOf(Math.round(size * 10) / 10.0);
    }

    /** What's at the bottom of the screen: which page, how many words, and what kind of file. */
    public static String status(Desk.Sheet sheet) {
        Editor editor = sheet.editor();
        PageLayout layout = editor.layout();
        Counts counts = editor.counts();
        return String.format("Page %d of %d  \u00b7  %,d %s%s  \u00b7  %s", layout.page(editor.caret()) + 1, layout.pages(), counts.words(),
                counts.words() == 1 ? "word" : "words", editor.selected() ? " selected" : "", sheet.kind());
    }

    /** What the count says when the pointer is on it. */
    public static String counted(Counts counts) {
        return String.format("%,d words, %,d characters, %,d without spaces, %,d paragraphs", counts.words(), counts.characters(), counts.withoutSpaces(), counts.paragraphs());
    }
}
