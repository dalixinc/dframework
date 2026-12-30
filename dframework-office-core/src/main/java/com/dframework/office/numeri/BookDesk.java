package com.dframework.office.numeri;

import com.dframework.core.applet.Recent;
import com.dframework.office.numeri.BookFile.Kind;
import com.dframework.office.verba.DocFile;
import com.dframework.office.verba.PdfFile;
import java.io.IOException;
import java.nio.file.AccessDeniedException;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * The workbooks that are open, each in a tab, and what the File menu does with them. It asks before anything would be lost. A
 * screen shows it, and answers as {@link Asks}.
 */
public final class BookDesk {

    /** What has to be asked or said. Tests answer in place of a person. */
    public interface Asks {

        /** The workbook to open, or null. */
        Path open();

        /** Where to save it, having asked about any file that's there already, or null. A name with no ending gets its kind's. */
        Path saveAs(String name, Kind kind, Path folder);

        /** Where to save a PDF, in the same way. */
        Path saveAsPdf(String name, Path folder);

        /** How to read a CSV file, with a preview, starting from this, or null not to open it. */
        Csv.Form csv(String name, byte[] file, Csv.Form guess);

        /** Which of these it's to be, counting from 0, or -1 for none of them. */
        int choose(String title, String words, String... choices);

        /** A sheet's new name, given the one it has, or null. */
        String sheetName(String now);

        /** The paper and how it's printed, given what it is now, or null. */
        BookPages.Setup pageSetup(BookPages.Setup now);

        /** What to sort by, or null. */
        Sorting sort(Area area, List<String> headings);

        void problem(String title, String words);

        /** Something that needs no answer, for the bottom of the screen. */
        void note(String words);
    }

    /** How to sort, and whether the first row is a heading, which stays. */
    public record Sorting(List<Workbook.Order> by, boolean heading) {
    }

    /** One open workbook. */
    public static final class Tab {
        private final BookEditor editor;
        private final String untitled;
        private Path file;
        private Kind kind;
        private Csv.Form form;
        private List<NotKept> lost;
        private FileTime when;
        private BookPages.Setup setup = BookPages.Setup.USUAL;
        /** The sheet whose values are all that the CSV file has, once that's been agreed, or null. */
        private String onlyValues;
        /** The risky cells that have been answered about, and the answer. */
        private List<Area> risky = List.of();
        private Csv.Guard guard = Csv.Guard.AS_IS;

        private Tab(Opened opened, Path file, String untitled) {
            this.editor = new BookEditor(new Workbook(opened.book()));
            this.kind = opened.kind();
            this.form = opened.form();
            this.lost = opened.lost();
            this.file = file;
            this.untitled = untitled;
            this.when = when(file);
        }

        public BookEditor editor() {
            return editor;
        }

        /** The file's name, or what it's called until it has one. */
        public String name() {
            return file == null ? untitled : file.getFileName().toString();
        }

        /** Where it is, or null. */
        public Path file() {
            return file;
        }

        public boolean unsaved() {
            return editor.book().changed();
        }

        /** Such as CSV, UTF-8. */
        public String kind() {
            return kind == Kind.ODS ? kind.label() : kind.label() + ", " + form.encoding().displayName();
        }

        private String plainName() {
            String name = name();
            int dot = name.lastIndexOf('.');
            return file != null && dot > 0 ? name.substring(0, dot) : name;
        }

        private static FileTime when(Path file) {
            try {
                return file == null ? null : Files.getLastModifiedTime(file);
            } catch (IOException e) {
                return null;
            }
        }
    }

    private static final String CANCEL = "Cancel";
    private static final int MOST_NAMED = 20;

    private final Asks asks;
    private final Recent recent;
    private final List<Tab> tabs = new ArrayList<>();
    private final List<Runnable> watchers = new ArrayList<>();
    private Tab shown;
    private int made;

    public BookDesk(Asks asks, Recent recent) {
        this.asks = asks;
        this.recent = recent;
        startNew();
    }

    /** Runs this when a workbook is opened, closed, saved or shown. What changes inside one is its {@link BookEditor}'s to say. */
    public void onChange(Runnable watcher) {
        watchers.add(watcher);
    }

    private void changed() {
        watchers.forEach(Runnable::run);
    }

    public List<Tab> tabs() {
        return List.copyOf(tabs);
    }

    public Tab shown() {
        return shown;
    }

    public Recent recent() {
        return recent;
    }

    public void show(Tab tab) {
        if (tabs.contains(tab) && tab != shown) {
            shown = tab;
            changed();
        }
    }

    /** The next tab, or the one before. */
    public void showBeside(int step) {
        show(tabs.get(Math.floorMod(tabs.indexOf(shown) + step, tabs.size())));
    }

    public void startNew() {
        made++;
        add(new Tab(new Opened(Book.blank(), Kind.ODS, Csv.Form.USUAL, List.of(), List.of()), null, made == 1 ? "Untitled" : "Untitled " + made));
    }

    private void add(Tab tab) {
        tab.editor.whenItCannot(why -> asks.problem("That Can't Be Done", why));
        if (shown != null) {   // how this person writes numbers and dates is the same in all of them
            tab.editor.entry(shown.editor.entry());
        }
        tabs.add(tab);
        shown = tab;
        changed();
    }

    // Opening

    public void open() {
        Path file = asks.open();
        if (file != null) {
            open(file);
        }
    }

    /** Opens a file in a tab of its own, or shows the one it's in already. */
    public void open(Path file) {
        Path whole = file.toAbsolutePath().normalize();
        for (Tab each : tabs) {
            if (whole.equals(each.file)) {
                show(each);
                return;
            }
        }
        String name = whole.getFileName().toString();
        Opened opened;
        try {
            byte[] bytes = BookFile.bytes(whole);
            if (BookFile.kind(bytes, name) == Kind.CSV) {
                Csv.Form form = asks.csv(name, bytes, Csv.guess(bytes));
                if (form == null) {
                    return;
                }
                opened = BookFile.readCsv(bytes, form, name);
            } else {
                opened = BookFile.read(bytes);
            }
        } catch (IOException e) {
            if (e instanceof NoSuchFileException) {
                recent.remove(whole);
            }
            asks.problem("Can't Open " + name, why(e));
            return;
        }
        recent.add(whole);
        // A blank one that was never touched makes way.
        Tab blank = shown.file == null && !shown.unsaved() && !shown.editor.book().canUndo() ? shown : null;
        Tab tab = new Tab(opened, whole, null);
        if (blank != null) {
            tabs.remove(blank);
        }
        add(tab);
        if (!opened.message().isEmpty()) {
            asks.problem(opened.lost().isEmpty() ? "Some Formulas in " + name + " Can't Be Worked Out" : "Some of " + name + " Can't Be Kept", opened.message());
        }
    }

    /** What to tell someone about it. Java's own messages often say only the file's name. */
    private static String why(IOException e) {
        return switch (e) {
            case NoSuchFileException gone -> "It isn't there any more.";
            case AccessDeniedException denied -> "You don't have permission.";
            case FileSystemException system when system.getReason() != null -> system.getReason() + ".";
            default -> e.getMessage() == null ? "It can't be read or written." : e.getMessage();
        };
    }

    // Typing

    /** Puts what was typed in the cell, and asks what was meant if it could be read in two ways. Answers whether it's in. */
    public boolean type(String text) {
        BookEditor editor = shown.editor;
        Entry.Typed typed = editor.type(text);
        while (typed != null && typed.ask() != null) {
            Entry now = editor.entry();
            boolean date = typed.ask() == Entry.Ask.DATE_ORDER;
            int chosen = asks.choose(date ? "Which Date Is It?" : "Which Number Is It?", typed.ask().question(text) + " DNumeri remembers the answer until it closes.",
                    date ? "Day First" : "Decimal Mark", date ? "Month First" : "Sets Thousands Apart", "Leave It as Text");
            if (chosen != 0 && chosen != 1) {
                return true;
            }
            Entry known = date ? new Entry(now.marks(), chosen == 0 ? Entry.Order.DAY_FIRST : Entry.Order.MONTH_FIRST)
                    : new Entry(chosen == 0 ? Marks.COMMA : Marks.POINT, now.order());
            tabs.forEach(each -> each.editor.entry(known));
            typed = editor.type(text);
        }
        return typed != null;
    }

    /** @param clipboard the clipboard's text, or null if it has none */
    public void paste(String clipboard, Workbook.Paste what) {
        int asked = shown.editor.paste(clipboard, what);
        if (clipboard == null || clipboard.isEmpty()) {
            asks.note("There's nothing on the clipboard that can be pasted here.");
        } else if (asked > 0) {
            asks.note(asked + (asked == 1 ? " value could be" : " values could each be") + " read in two ways, such as 3/4/2026, so " + (asked == 1 ? "it's" : "they're")
                    + " kept as text. Type one again to say which is meant.");
        }
    }

    public void renameSheet() {
        String name = asks.sheetName(shown.editor.shown().name());
        if (name != null) {
            shown.editor.renameSheet(name.strip());
        }
    }

    public void deleteSheet() {
        BookEditor editor = shown.editor;
        if (editor.shown().grid().size() == 0 || asks.choose("Delete " + editor.shown().name() + "?", "Everything on this sheet goes. Undo brings it back.", "Delete It", CANCEL) == 0) {
            editor.deleteSheet();
        }
    }

    /** Sorts what's selected, or everything round the cell if it's only one. */
    public void sort() {
        BookEditor editor = shown.editor;
        Area used = editor.shown().grid().used();
        Area area = editor.area().size() > 1 ? editor.area() : used;
        if (used == null || area == null || !area.meets(used)) {
            asks.note("There's nothing here to sort.");
            return;
        }
        Area sorted = new Area(area.top(), Math.max(area.left(), used.left()), Math.min(area.bottom(), used.bottom()), Math.min(area.right(), used.right()));
        if (area == used) {
            sorted = used;
        }
        Area all = sorted;
        List<String> headings = IntStream.rangeClosed(all.left(), all.right())
                .mapToObj(column -> editor.book().shown(editor.sheet(), all.top(), column, editor.marks())).toList();
        Sorting by = asks.sort(all, headings);
        if (by != null) {
            editor.select(all);
            editor.sort(by.by(), by.heading());
        }
    }

    // Saving

    /** Answers whether it's saved. */
    public boolean save() {
        Tab tab = shown;
        if (tab.file == null) {
            return saveAs();
        }
        if (!tab.lost.isEmpty()) {
            int chosen = asks.choose("Save Over " + tab.name() + "?", NotKept.message(tab.lost), "Save As\u2026", "Save Anyway", CANCEL);
            if (chosen != 1) {
                return chosen == 0 && saveAs();
            }
        }
        FileTime now = Tab.when(tab.file);
        if (now != null && tab.when != null && !now.equals(tab.when)
                && asks.choose("Replace " + tab.name() + "?", "Another program has changed this file since it was opened here. Saving would lose those changes.",
                        "Replace It", CANCEL) != 0) {
            return false;
        }
        return save(tab, tab.file, tab.kind);
    }

    public boolean saveAs() {
        Tab tab = shown;
        Path folder = tab.file == null ? null : tab.file.getParent();
        String name = tab.lost.isEmpty() ? tab.plainName() : tab.plainName() + " copy";
        Path file = asks.saveAs(name + tab.kind.ending(), tab.kind, folder);
        if (file == null) {
            return false;
        }
        Path whole = file.toAbsolutePath().normalize();
        if (tabs.stream().anyMatch(each -> each != tab && whole.equals(each.file))) {
            asks.problem("Can't Save It There", whole.getFileName() + " is open in another tab. Close that first, or choose another name.");
            return false;
        }
        if (!whole.equals(tab.file)) {
            tab.onlyValues = null;
            tab.risky = List.of();
        }
        return save(tab, whole, BookFile.of(whole.getFileName().toString()));
    }

    private boolean save(Tab tab, Path file, Kind kind) {
        Csv.Form form = tab.form;
        Workbook book = tab.editor.book();
        Book as = book.book();
        try {
            if (kind == Kind.ODS) {
                BookFile.save(book, file);
            } else {
                int sheet = tab.editor.sheet();
                Boolean agreed = agreeCsv(tab, sheet);
                if (agreed == null) {
                    tab.kind = Kind.ODS;
                    return saveAs();
                }
                form = agreed ? encoding(book, sheet, form, tab.guard) : null;
                if (form == null) {
                    return false;
                }
                BookFile.saveCsv(book, sheet, file, form, tab.guard);
            }
        } catch (IOException e) {
            asks.problem("Can't Save " + file.getFileName(), why(e));
            return false;
        }
        tab.file = file;
        tab.kind = kind;
        tab.form = form;
        tab.lost = List.of();
        tab.when = Tab.when(file);
        recent.add(file);
        book.saved(as);
        asks.note("Saved " + file.getFileName() + ".");
        changed();
        return true;
    }

    /** Asks about what CSV can't keep, and what another program could run. Null is to save it as a spreadsheet instead. */
    private Boolean agreeCsv(Tab tab, int sheet) {
        Workbook book = tab.editor.book();
        String name = book.book().sheet(sheet).name();
        if (!name.equals(tab.onlyValues)) {
            String loses = BookFile.losesAsCsv(book, sheet).orElse(null);
            if (loses != null) {
                int chosen = asks.choose("Save as CSV?", loses, "Save as a Spreadsheet\u2026", "Save as CSV", CANCEL);
                if (chosen != 1) {
                    return chosen == 0 ? null : Boolean.FALSE;
                }
                tab.onlyValues = name;
            }
        }
        List<Area> risky = BookFile.risky(book, sheet);
        if (!risky.isEmpty() && !risky.equals(tab.risky)) {
            int chosen = asks.choose("Some Text Looks Like a Formula", (risky.size() == 1 ? "This cell has" : "These cells have")
                    + " text that starts with = + - or @. Another spreadsheet could take it for a formula, and run it when it opens the file:\n"
                    + risky.stream().limit(MOST_NAMED).map(Area::name).collect(Collectors.joining(", "))
                    + (risky.size() > MOST_NAMED ? ", and " + (risky.size() - MOST_NAMED) + " more" : "")
                    + "\nA ' before each stops that, but the file then has the ' in it. Your workbook stays as it is.",
                    "Save It Unchanged", "Put a ' Before Each", CANCEL);
            if (chosen != 0 && chosen != 1) {
                return Boolean.FALSE;
            }
            tab.guard = chosen == 0 ? Csv.Guard.AS_IS : Csv.Guard.QUOTE;
            tab.risky = risky;
        }
        return Boolean.TRUE;
    }

    /** The same form, or one in UTF-8 if its encoding hasn't got every character and that's agreed, or else null. */
    private Csv.Form encoding(Workbook book, int sheet, Csv.Form form, Csv.Guard guard) throws SheetException {
        String cannot = Csv.cannotKeep(book, sheet, form);
        if (cannot == null) {
            return form;
        }
        return asks.choose("Save in UTF-8?", cannot, "Save in UTF-8", CANCEL) == 0 ? form.with(java.nio.charset.StandardCharsets.UTF_8) : null;
    }

    // Printing

    public void pageSetup() {
        BookPages.Setup now = asks.pageSetup(shown.setup);
        if (now != null) {
            shown.setup = now;
        }
    }

    /** The pages to print, having asked which sheets if there's more than one, or null. What's wrong has been said. */
    public BookPages pages() {
        BookEditor editor = shown.editor;
        List<Sheet> sheets = editor.book().book().sheets();
        List<Integer> which = List.of(editor.sheet());
        if (sheets.stream().filter(each -> each.grid().size() > 0).count() > 1) {
            int chosen = asks.choose("Which Sheets?", "This workbook has more than one sheet.", "Only " + editor.shown().name(), "All of Them", CANCEL);
            if (chosen != 0 && chosen != 1) {
                return null;
            }
            which = chosen == 0 ? which : IntStream.range(0, sheets.size()).boxed().toList();
        }
        try {
            return new BookPages(editor.book(), which, shown.setup, editor.marks());
        } catch (SheetException e) {
            asks.problem("There's Nothing to Print", e.getMessage());
            return null;
        }
    }

    public void savePdf() {
        Tab tab = shown;
        BookPages pages = pages();
        Path file = pages == null ? null : asks.saveAsPdf(tab.plainName() + ".pdf", tab.file == null ? null : tab.file.getParent());
        if (file == null) {
            return;
        }
        try {
            DocFile.save(file, out -> PdfFile.write(pages, tab.plainName(), "DNumeri", out));
            asks.note("Saved " + file.getFileName() + ", " + pages.pages() + (pages.pages() == 1 ? " page." : " pages."));
            if (!pages.missing().isEmpty()) {
                asks.problem("Some Characters Are Missing", "No font on this computer has these, so there's a question mark for each:\n"
                        + pages.missing().stream().limit(MOST_NAMED).collect(Collectors.joining(" ")));
            }
        } catch (IOException | RuntimeException e) {   // a damaged font can do anything
            asks.problem("Can't Save " + file.getFileName(), e instanceof IOException io ? why(io) : "Something in it can't be put in a PDF.");
        }
    }

    // Closing

    /** Closes a tab, having asked about what isn't saved. There's always one left, if only a blank one. */
    public boolean close(Tab tab) {
        if (!mayClose(tab)) {
            return false;
        }
        int at = tabs.indexOf(tab);
        tabs.remove(tab);
        if (tabs.isEmpty()) {
            startNew();
            return true;
        }
        if (shown == tab) {
            shown = tabs.get(Math.min(at, tabs.size() - 1));
        }
        changed();
        return true;
    }

    private boolean mayClose(Tab tab) {
        if (!tab.unsaved()) {
            return true;
        }
        show(tab);
        return switch (asks.choose("Not Saved", "Save the changes to " + tab.name() + "?", "Save", "Don\u2019t Save", CANCEL)) {
            case 0 -> save();
            case 1 -> true;
            default -> false;
        };
    }

    /** Whether the program can close: it asks about each workbook that isn't saved. */
    public boolean mayLeave() {
        return tabs().stream().allMatch(this::mayClose);
    }
}
