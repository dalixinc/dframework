package com.dframework.office.numeri;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.dframework.office.verba.Look;
import com.dframework.office.verba.PageSetup;
import com.dframework.office.verba.PdfFile;
import com.dframework.office.verba.Pen;
import com.dframework.office.verba.PictureData;
import com.dframework.office.verba.Typeface;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;

/** How cells are drawn, and sheets on pages. */
class BookPagesTest {

    private final BookEditor editor = new BookEditor(new Workbook(Book.blank()));

    /** Keeps what's drawn. */
    private static final class Kept implements Pen {
        private final List<String> words = new ArrayList<>();
        private final List<Word> placed = new ArrayList<>();
        private int boxes;

        @Override
        public void words(List<Word> all, Typeface face, Look look, double base) {
            all.forEach(each -> words.add(each.text()));
            placed.addAll(all);
        }

        @Override
        public void box(double x, double y, double width, double height, int colour) {
            boxes++;
        }

        @Override
        public boolean picture(PictureData data, double x, double y, double width, double height) {
            throw new AssertionError("There are no pictures.");
        }
    }

    private void put(String place, String text) {
        editor.goTo(place);
        assertThat(editor.type(text)).isNotNull();
    }

    private Kept draw(String place) {
        editor.goTo(place);
        Kept kept = new Kept();
        new GridDraw(editor.book(), 0, Marks.POINT).draw(editor.area(), false, kept);
        return kept;
    }

    @Test
    void longTextGoesOverEmptyCellsAndStopsAtAFullOne() {
        String words = "The quick brown fox jumps over the lazy dog";
        put("A1", words);
        assertThat(draw("A1:J1").words).containsExactly(words);
        put("C1", "x");
        String cut = draw("A1:J1").words.getFirst();
        assertThat(words).startsWith(cut);
        assertThat(cut.length()).isBetween(15, 30);
        put("C1", "");
        // It's seen from further along too, in the same place.
        Kept later = draw("B1:J1");
        assertThat(words).endsWith(later.words.getFirst());
        assertThat(later.placed.getFirst().x()).isBetween(64.0, 72.0);
    }

    @Test
    void aNumberIsNeverCutShort() {
        put("A1", "1234567.25");
        assertThat(draw("A1").words).containsExactly("1234567.25");
        editor.width(0, 0, 30.0);
        assertThat(draw("A1:B1").words.getFirst()).matches("#+");
        Double wide = new GridDraw(editor.book(), 0, Marks.POINT).fitting(0, Area.columns(0, 0));
        editor.width(0, 0, wide);
        assertThat(draw("A1:B1").words).containsExactly("1234567.25");
    }

    @Test
    void sheetsAreCutIntoPages() throws Exception {
        for (int row = 1; row <= 120; row++) {
            put("A" + row, "row " + row);
        }
        put("L1", "far");
        PageSetup page = BookPages.Setup.USUAL.page();
        BookPages fitted = new BookPages(editor.book(), List.of(0), BookPages.Setup.USUAL, Marks.POINT);
        BookPages full = new BookPages(editor.book(), List.of(0), new BookPages.Setup(page, false, true), Marks.POINT);
        assertThat(fitted.pages()).isEqualTo(2);
        assertThat(full.pages()).isEqualTo(6);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        PdfFile.write(full, "numbers", "DNumeri", out);
        try (var pdf = Loader.loadPDF(out.toByteArray())) {
            assertThat(pdf.getNumberOfPages()).isEqualTo(6);
            String text = new PDFTextStripper().getText(pdf);
            assertThat(text).contains("row 1", "row 120", "far");
            assertThat(text.lines().filter(line -> line.startsWith("row ")).count()).isEqualTo(120);
        }
    }

    @Test
    void anEmptySheetAndOneThatsFarTooLong() {
        assertThatThrownBy(() -> new BookPages(editor.book(), List.of(0), BookPages.Setup.USUAL, Marks.POINT)).isInstanceOf(SheetException.class)
                .hasMessageContaining("empty");
        put("A1048576", "x");
        assertThatThrownBy(() -> new BookPages(editor.book(), List.of(0), BookPages.Setup.USUAL, Marks.POINT)).isInstanceOf(SheetException.class)
                .hasMessageContaining("5000");
    }
}
