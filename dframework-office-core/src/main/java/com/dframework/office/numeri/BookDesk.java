package com.dframework.office.numeri;

import com.dframework.core.applet.Recent;
import com.dframework.office.numeri.BookFile.Kind;
import com.dframework.office.recovery.Found;
import com.dframework.office.recovery.Recovery;
import com.dframework.office.recovery.Recovery.Kept;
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

    /**
     * What's been agreed about a CSV file.
     *
     * @param onlyValues the sheet whose values are all that the file has, or null
     * @param risky      the risky cells that have been answered about
     * @param guard      and the answer
     */
    private record Agreed(String onlyValues, List<Area> risky, Csv.Guard guard) {
        static final Agreed NOTHING = new Agreed(null, List.of(), Csv.Guard.AS_IS);
        /** To save it as a spreadsheet instead. */
        static final Agreed SPREADSHEET = new Agreed(null, List.of(), Csv.Guard.AS_IS);
    }

    /** One open workbook. Nothing about its file changes until a file has been written. */
    public static final class Tab {
        private final BookEditor editor;
        private final String untitled;
        private Path file;
        private Kind kind;
        private Csv.Form form;
        private List<NotKept> lost;
        private FileTime when;
        private BookPages.Setup setup = BookPages.Setup.USUAL;
        private Agreed agreed = Agreed.NOTHING;
        /** From a recovery copy, and not saved since. */
        private boolean recovered;
        private Kept kept;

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

        /** Its name for a tab, with a dot if it isn't saved. */
        public String title() {
            return (unsaved() ? "\u2022 " : "") + name() + (recovered ? " (recovered)" : "");
        }

        /** Whether it's from a recovery copy, and hasn't been saved since. */
        public boolean recovered() {
            return recovered;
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
            return BookFile.inWords(kind, form);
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

    /** What a recovery copy says can open it. */
    public static final String PROGRAM = "numeri";
    private static final String CANCEL = "Cancel";
    public static final String NOTHING_TO_SORT = "There's nothing here to sort.";

    private final Asks asks;
    private final Recent recent;
    private final Recovery recovery;
    private final List<Tab> tabs = new ArrayList<>();
    private final List<Runnable> watchers = new ArrayList<>();
    private Tab shown;
    private int made;

    public BookDesk(Asks asks, Recent recent) {
        this(asks, recent, null);
    }

    /** @param recovery keeps copies of what isn't saved, or null if nothing does */
    public BookDesk(Asks asks, Recent recent, Recovery recovery) {
        this.asks = asks;
        this.recent = recent;
        this.recovery = recovery;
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

    /** What keeps copies of what isn't saved, or null if nothing does. */
    public Recovery recovery() {
        return recovery;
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

    private int ask(Question question) {
        return asks.choose(question.title(), question.words(), question.choices().toArray(String[]::new));
    }

    private void add(Tab tab) {
        tab.editor.whenItCannot(why -> asks.problem("That Can't Be Done", why));
        if (shown != null) {   // how this person writes numbers and dates is the same in all of them
            tab.editor.entry(shown.editor.entry());
        }
        if (recovery != null) {
            if (tab.kept == null) {
                tab.kept = recovery.keep();
            }
            tab.editor.onChange(() -> keep(tab));
            keep(tab);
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
            if (whole.equals(each.file) && !each.recovered) {   // the original can be looked at beside one that's recovered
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
        inPlaceOfBlank(new Tab(opened, whole, null));
        if (!opened.message().isEmpty()) {
            asks.problem(Question.aboutOpened(opened, name), opened.message());
        }
    }

    /** Adds it. A blank one that was never touched makes way. */
    private void inPlaceOfBlank(Tab tab) {
        if (shown.file == null && !shown.unsaved() && !shown.editor.book().canUndo()) {
            tabs.remove(shown);
            discard(shown);
        }
        add(tab);
    }

    // Recovery copies

    /** Says how a workbook is now, for its recovery copy. */
    private void keep(Tab tab) {
        if (tab.kept != null) {
            tab.kept.changed(!tab.unsaved() ? null : BookCopy.of(tab.editor.book().book(), tab.name(), tab.file, tab.when,
                    new BookCopy.About(tab.kind, tab.form, tab.lost, tab.agreed.onlyValues, tab.agreed.guard, tab.setup, tab.editor.entry())));
        }
    }

    private static void discard(Tab tab) {
        if (tab.kept != null) {
            tab.kept.discard();
        }
    }

    /** Opens a recovery copy in a tab, not saved. Its own file isn't touched. Answers whether it's open. */
    public boolean recover(Found found) {
        BookCopy.Back back;
        Kept kept;
        try {
            back = BookCopy.read(recovery.read(found), found);
            kept = recovery.take(found);
        } catch (IOException e) {
            asks.problem("Can't Recover " + found.name(), why(e));
            return false;
        }
        BookCopy.About about = back.about();
        Tab tab = new Tab(new Opened(back.book(), about.kind(), about.form(), about.lost(), List.of()), found.original(), found.name());
        tab.when = found.when();
        tab.setup = about.setup();
        // It asks again about text that looks like a formula, as there can be more of it by now.
        tab.agreed = new Agreed(about.onlyValues(), List.of(), about.guard());
        tab.recovered = true;
        tab.kept = kept;
        tab.editor.book().saved(null);
        if (shown.editor.entry().equals(Entry.UNSAID)) {
            tabs.forEach(each -> each.editor.entry(about.entry()));
        }
        inPlaceOfBlank(tab);
        asks.note("Recovered " + tab.name() + ". It isn't saved yet.");
        String differs = found.differs();
        if (!differs.isEmpty()) {
            asks.problem("About the Original of " + tab.name(), differs);
        }
        return true;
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
            Entry known = Question.known(editor.entry(), typed.ask(), ask(Question.meant(typed.ask(), text)));
            if (known == null) {
                return true;
            }
            tabs.forEach(each -> each.editor.entry(known));
            typed = editor.type(text);
        }
        return typed != null;
    }

    /** @param clipboard the clipboard's text, or null if it has none */
    public void paste(String clipboard, Workbook.Paste what) {
        String said = Question.pasted(clipboard, shown.editor.paste(clipboard, what));
        if (!said.isEmpty()) {
            asks.note(said);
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
        if (editor.shown().grid().size() == 0 || ask(Question.deleteSheet(editor.shown().name())) == 0) {
            editor.deleteSheet();
        }
    }

    /** Sorts what's selected, or everything round the cell if it's only one. */
    public void sort() {
        BookEditor editor = shown.editor;
        Area all = editor.sortable();
        if (all == null) {
            asks.note(NOTHING_TO_SORT);
            return;
        }
        Sorting by = asks.sort(all, editor.headings(all));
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
            int chosen = ask(Question.over(tab.name(), tab.lost));
            if (chosen != 1) {
                return chosen == 0 && saveAs();
            }
        }
        if (tab.recovered && tabs.stream().anyMatch(each -> each != tab && tab.file.equals(each.file))) {
            return asks.choose("Save " + tab.name() + "?", Found.OPEN_TOO, "Save As\u2026", CANCEL) == 0 && saveAs();
        }
        FileTime now = Tab.when(tab.file);
        if (tab.recovered && now != null && !now.equals(tab.when)) {
            int chosen = asks.choose("Replace " + tab.name() + "?", Found.CHANGED, "Save As\u2026", "Replace It", CANCEL);
            if (chosen != 1) {
                return chosen == 0 && saveAs();
            }
        } else if (now != null && tab.when != null && !now.equals(tab.when) && ask(Question.changed(tab.name())) != 0) {
            return false;
        }
        return save(tab, tab.file, tab.kind, tab.agreed);
    }

    public boolean saveAs() {
        return saveAs(shown.kind);
    }

    /** @param suggested the kind to suggest, which the name that's chosen can change */
    private boolean saveAs(Kind suggested) {
        Tab tab = shown;
        Path folder = tab.file == null ? null : tab.file.getParent();
        String name = tab.lost.isEmpty() ? tab.plainName() : tab.plainName() + " copy";
        Path file = asks.saveAs(name + suggested.ending(), suggested, folder);
        if (file == null) {
            return false;
        }
        Path whole = file.toAbsolutePath().normalize();
        if (tabs.stream().anyMatch(each -> each != tab && whole.equals(each.file))) {
            asks.problem("Can't Save It There", whole.getFileName() + " is open in another tab. Close that first, or choose another name.");
            return false;
        }
        return save(tab, whole, BookFile.of(whole.getFileName().toString()), whole.equals(tab.file) ? tab.agreed : Agreed.NOTHING);
    }

    /** If this is cancelled or fails, the file that was there and all that's known about it stay as they were. */
    private boolean save(Tab tab, Path file, Kind kind, Agreed before) {
        Agreed agreed = before;
        Csv.Form form = tab.form;
        Workbook book = tab.editor.book();
        Book as = book.book();
        try {
            if (kind == Kind.ODS) {
                BookFile.save(book, file);
            } else {
                int sheet = tab.editor.sheet();
                agreed = agreeCsv(book, sheet, before);
                if (agreed == Agreed.SPREADSHEET) {
                    return saveAs(Kind.ODS);
                }
                form = agreed == null ? null : encoding(book, sheet, form);
                if (form == null) {
                    return false;
                }
                BookFile.saveCsv(book, sheet, file, form, agreed.guard);
            }
        } catch (IOException e) {
            asks.problem("Can't Save " + file.getFileName(), why(e));
            return false;
        }
        tab.file = file;
        tab.kind = kind;
        tab.form = form;
        tab.agreed = agreed;
        tab.lost = List.of();
        tab.when = Tab.when(file);
        tab.recovered = false;
        recent.add(file);
        book.saved(as);
        keep(tab);
        asks.note("Saved " + file.getFileName() + ".");
        changed();
        return true;
    }

    /** Asks about what CSV can't keep, and what another program could run. Null is not to save it. */
    private Agreed agreeCsv(Workbook book, int sheet, Agreed before) {
        String name = book.book().sheet(sheet).name();
        String onlyValues = before.onlyValues;
        if (!name.equals(before.onlyValues)) {
            String loses = BookFile.losesAsCsv(book, sheet).orElse(null);
            if (loses != null) {
                int chosen = ask(Question.onlyValues(loses));
                if (chosen != 1) {
                    return chosen == 0 ? Agreed.SPREADSHEET : null;
                }
                onlyValues = name;
            }
        }
        List<Area> risky = BookFile.risky(book, sheet);
        if (risky.isEmpty() || risky.equals(before.risky)) {
            return new Agreed(onlyValues, before.risky, before.guard);
        }
        int chosen = ask(Question.risky(risky));
        return chosen == 0 || chosen == 1 ? new Agreed(onlyValues, risky, chosen == 0 ? Csv.Guard.AS_IS : Csv.Guard.QUOTE) : null;
    }

    /** The same form, or one in UTF-8 if its encoding hasn't got every character and that's agreed, or else null. */
    private Csv.Form encoding(Workbook book, int sheet, Csv.Form form) throws SheetException {
        String cannot = Csv.cannotKeep(book, sheet, form);
        if (cannot == null) {
            return form;
        }
        return ask(Question.unicode(cannot)) == 0 ? form.with(java.nio.charset.StandardCharsets.UTF_8) : null;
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
            int chosen = ask(Question.whichSheets(editor.shown().name()));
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
                asks.problem("Some Characters Are Missing", Question.missing(pages.missing()));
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
        discard(tab);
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
