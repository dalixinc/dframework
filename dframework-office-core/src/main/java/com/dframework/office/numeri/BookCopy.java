package com.dframework.office.numeri;

import com.dframework.office.numeri.BookFile.Kind;
import com.dframework.office.recovery.Copy;
import com.dframework.office.recovery.Found;
import com.dframework.office.verba.PageSetup;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A workbook's recovery copy. It's an OpenDocument spreadsheet whatever its own file is, as that keeps everything, and what kind
 * of file that is goes beside it.
 */
final class BookCopy {

    /** What's remembered about its file, and about how it's worked on. */
    record About(Kind kind, Csv.Form form, List<NotKept> lost, String onlyValues, Csv.Guard guard, BookPages.Setup setup, Entry entry) {
    }

    /** What's in one. */
    record Back(Book book, About about) {
    }

    private BookCopy() {
    }

    static Copy of(Book book, String name, Path file, FileTime when, About about) {
        // The one on the screen isn't for another thread, so this works the formulas out again in one of its own.
        return new Copy(BookDesk.PROGRAM, name, file, when, book, () -> details(about), out -> BookFile.write(new Workbook(book), out));
    }

    private static Map<String, Object> details(About about) {
        Map<String, Object> all = new LinkedHashMap<>();
        Csv.Form form = about.form;
        all.put("kind", about.kind.name());
        all.put("separator", form.separator().name());
        all.put("charset", form.encoding().name());
        all.put("mark", form.mark());
        all.put("lines", form.lines());
        all.put("decimal", form.decimal().name());
        all.put("numbers", form.numbers());
        all.put("dates", name(form.order()));
        all.put("lost", about.lost.stream().map(NotKept::name).toList());
        all.put("onlyValues", about.onlyValues);
        all.put("guard", about.guard.name());
        PageSetup page = about.setup.page();
        all.put("page", List.of(page.width(), page.height(), page.top(), page.right(), page.bottom(), page.left()));
        all.put("fit", about.setup.fit());
        all.put("gridLines", about.setup.lines());
        all.put("typedMarks", name(about.entry.marks()));
        all.put("typedDates", name(about.entry.order()));
        return all;
    }

    private static String name(Enum<?> value) {
        return value == null ? null : value.name();
    }

    private static <E extends Enum<E>> E one(Class<E> kind, Object name) {
        return name == null ? null : Enum.valueOf(kind, (String) name);
    }

    /** Reads one, which anyone can have written, so it has the same limits as any other file. */
    static Back read(byte[] work, Found found) throws IOException {
        Map<?, ?> all = found.details();
        try {
            Csv.Form form = new Csv.Form(Csv.Separator.valueOf((String) all.get("separator")), Charset.forName((String) all.get("charset")), (Boolean) all.get("mark"),
                    lines(all.get("lines")), Marks.valueOf((String) all.get("decimal")), (Boolean) all.get("numbers"), one(Entry.Order.class, all.get("dates")));
            List<NotKept> lost = ((List<?>) all.get("lost")).stream().map(each -> NotKept.valueOf((String) each)).toList();
            double[] page = ((List<?>) all.get("page")).stream().mapToDouble(each -> ((Number) each).doubleValue()).toArray();
            if (page.length != 6) {
                throw new IllegalArgumentException("page");
            }
            About about = new About(Kind.valueOf((String) all.get("kind")), form, lost, (String) all.get("onlyValues"), Csv.Guard.valueOf((String) all.get("guard")),
                    new BookPages.Setup(new PageSetup(page[0], page[1], page[2], page[3], page[4], page[5]), (Boolean) all.get("fit"), (Boolean) all.get("gridLines")),
                    new Entry(one(Marks.class, all.get("typedMarks")), one(Entry.Order.class, all.get("typedDates"))));
            return new Back(BookFile.read(work).book(), about);
        } catch (ClassCastException | NullPointerException | IllegalArgumentException e) {
            throw new SheetException("This recovery copy is damaged, so it can't be opened.");
        }
    }

    private static String lines(Object ends) {
        if (!List.of("\n", "\r\n", "\r").contains(ends)) {
            throw new IllegalArgumentException(String.valueOf(ends));
        }
        return (String) ends;
    }
}
