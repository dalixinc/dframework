package com.dframework.office.numeri;

import com.dframework.office.numeri.BookFile.Kind;
import com.dframework.office.verba.PdfFile;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

/**
 * An open workbook whose file is somewhere this program can't reach, as a browser's is: the page reads the file, and saves what
 * it's given. {@link BookDesk} is for a program that has the files itself. Both ask the same {@link Question}s.
 */
public final class HeldBook {

    /** Something typed that could be read in two ways, and the cell it's in. */
    public record Asked(Entry.Ask ask, String text, int sheet, int row, int column) {
    }

    /** The cell that's being typed in, which can be on another sheet than the one that's shown. */
    public record Home(int sheet, int row, int column) {
    }

    /** What was written out last, until it's known to be saved. */
    private record Written(Book book, Kind kind, Csv.Form form, Csv.Guard guard, String sheet, List<Area> risky) {
    }

    private final BookEditor editor;
    private String name;
    private boolean named;
    private Kind kind;
    private Csv.Form form;
    private List<NotKept> lost;
    private BookPages.Setup setup = BookPages.Setup.USUAL;
    private String onlyValues;
    private List<Area> risky = List.of();
    private Csv.Guard guard = Csv.Guard.AS_IS;
    private Written written;
    private Home home;
    private String problem = "";

    private HeldBook(Opened opened, String name, boolean named, Entry entry) {
        this.editor = new BookEditor(new Workbook(opened.book()));
        this.name = name;
        this.named = named;
        this.kind = opened.kind();
        this.form = opened.form();
        this.lost = opened.lost();
        editor.entry(entry);
        editor.whenItCannot(why -> problem = why);
    }

    /** @param entry how this person writes numbers and dates, from another of their workbooks, or {@link Entry#UNSAID} */
    public static HeldBook blank(String name, Entry entry) {
        return new HeldBook(new Opened(Book.blank(), Kind.ODS, Csv.Form.USUAL, List.of(), List.of()), name, false, entry);
    }

    public static HeldBook of(Opened opened, String name, Entry entry) {
        return new HeldBook(opened, name, true, entry);
    }

    /** What to call the message about what a file had, which is {@link Opened#message}. */
    public static String aboutOpened(Opened opened, String name) {
        return Question.aboutOpened(opened, name);
    }

    public BookEditor editor() {
        return editor;
    }

    public String name() {
        return name;
    }

    /** Whether it has a file of its own yet. */
    public boolean named() {
        return named;
    }

    public Kind kind() {
        return kind;
    }

    /** Such as CSV, UTF-8. */
    public String kindInWords() {
        return BookFile.inWords(kind, form);
    }

    public BookPages.Setup setup() {
        return setup;
    }

    public void setup(BookPages.Setup now) {
        setup = now;
    }

    /** Why something couldn't be done, once, or nothing. */
    public String problem() {
        String why = problem;
        problem = "";
        return why;
    }

    // Typing

    /** Someone has started typing in the cell. Until it's done, another sheet can be looked at, to point at its cells. */
    public void begin() {
        home = new Home(editor.sheet(), editor.row(), editor.column());
    }

    /** Where it's being typed, or null. */
    public Home home() {
        return home;
    }

    private void goHome() {
        if (home != null) {
            editor.showSheet(home.sheet);
            if (editor.row() != home.row || editor.column() != home.column) {
                editor.select(home.row, home.column, false);
            }
        }
    }

    /** Leaves the cell as it was. */
    public void cancel() {
        goHome();
        home = null;
    }

    /** Puts what was typed in its cell. If it couldn't be, that's a {@link #problem}, and it's still being typed. */
    public boolean type(String text, List<Asked> asked) {
        goHome();
        Entry.Typed typed = editor.type(text);
        if (typed == null) {
            begin();
            return false;
        }
        home = null;
        if (typed.ask() != null) {
            asked.add(new Asked(typed.ask(), text, editor.sheet(), editor.row(), editor.column()));
        }
        return true;
    }

    /** Types it again, now that it's known what was meant. The editor's {@link Entry} says so by now. */
    public void again(Asked was, List<Asked> asked) {
        Entry.Typed typed = editor.typeAt(was.sheet, was.row, was.column, was.text);
        if (typed != null && typed.ask() != null) {
            asked.add(new Asked(typed.ask(), was.text, was.sheet, was.row, was.column));
        }
    }

    // Saving

    /** What has to be asked before it's saved as this kind, in order. {@code over} is whether its own file is what's saved over. */
    public List<Question> questions(Kind as, boolean over) throws SheetException {
        List<Question> all = new ArrayList<>();
        if (over && !lost.isEmpty()) {
            all.add(Question.over(name, lost));
        }
        if (as == Kind.CSV) {
            int sheet = editor.sheet();
            if (!(over && editor.shown().name().equals(onlyValues))) {
                BookFile.losesAsCsv(editor.book(), sheet).ifPresent(loses -> all.add(Question.onlyValues(loses)));
            }
            List<Area> now = BookFile.risky(editor.book(), sheet);
            if (!now.isEmpty() && !(over && now.equals(risky))) {
                all.add(Question.risky(now));
            }
            String cannot = Csv.cannotKeep(editor.book(), sheet, form);
            if (cannot != null) {
                all.add(Question.unicode(cannot));
            }
        }
        return all;
    }

    /**
     * Its file's contents. Whoever asks has asked the {@link #questions} already.
     *
     * @param how what was chosen about text that looks like a formula, or null if that wasn't asked
     */
    public byte[] file(Kind as, Csv.Guard how) throws IOException {
        Workbook book = editor.book();
        if (as == Kind.ODS) {
            byte[] file = BookFile.write(book);
            written = new Written(book.book(), as, Csv.Form.USUAL, Csv.Guard.AS_IS, null, List.of());
            return file;
        }
        int sheet = editor.sheet();
        Csv.Form use = Csv.cannotKeep(book, sheet, form) == null ? form : form.with(java.nio.charset.StandardCharsets.UTF_8);
        Csv.Guard with = how == null ? guard : how;
        byte[] file = BookFile.writeCsv(book, sheet, use, with);
        written = new Written(book.book(), as, use, with, editor.shown().name(), BookFile.risky(book, sheet));
        return file;
    }

    /** Says that what was written out last is now in a file with this name. */
    public void saved(String as) {
        if (written == null) {
            return;
        }
        name = as;
        named = true;
        kind = written.kind;
        form = written.form;
        guard = written.guard;
        onlyValues = written.sheet;
        risky = written.risky;
        lost = List.of();
        editor.book().saved(written.book);
        written = null;
    }

    /** Whether to ask which sheets to print: more than one has something in it. */
    public boolean manySheets() {
        return editor.book().book().sheets().stream().filter(each -> each.grid().size() > 0).count() > 1;
    }

    /** The pages as a PDF, and what to say about it goes in {@code notes}. */
    public byte[] pdf(boolean all, List<String> notes) throws IOException {
        List<Integer> which = all ? IntStream.range(0, editor.book().book().sheets().size()).boxed().toList() : List.of(editor.sheet());
        BookPages pages = new BookPages(editor.book(), which, setup, editor.marks());
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        PdfFile.write(pages, name, "DNumeri", out);
        if (!pages.missing().isEmpty()) {
            notes.add(Question.missing(pages.missing()));
        }
        return out.toByteArray();
    }
}
