package com.dframework.office.verba;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import org.junit.jupiter.api.Test;

/** A document of about 100 pages is still comfortable. The limits are loose, for a slow computer; the numbers are printed. */
class ComfortTest {

    private interface Work {
        void run() throws IOException;
    }

    private static double ms(int times, Work work) throws IOException {
        long start = System.nanoTime();
        for (int i = 0; i < times; i++) {
            work.run();
        }
        return (System.nanoTime() - start) / 1e6 / times;
    }

    @Test
    void aHundredPages() throws IOException {
        Doc doc = Samples.pages(100);
        Draft draft = new Draft(doc);
        draft.select(doc.length() / 2, doc.length() / 2);
        ms(200, () -> draft.type("w"));   // warms it up
        double typing = ms(1000, () -> draft.type("w"));
        double finding = ms(20, () -> new Finder("dog", false, true).all(draft.doc()));
        double counting = ms(20, () -> Counts.of(draft.doc()));
        double all = ms(5, () -> new Finder("fox", false, false).replaceAll(draft.doc(), "cat"));
        byte[][] file = new byte[1][];
        double saving = ms(5, () -> file[0] = DocFile.write(doc, DocFile.Kind.RICH, TextForm.USUAL));
        double opening = ms(5, () -> assertEquals(doc, DocFile.read(file[0], "x.rtf").doc()));
        PdfFile.write(Doc.of("x"), "", new ByteArrayOutputStream());   // finds the fonts
        int[] pages = new int[1];
        double pdf = ms(3, () -> pages[0] = PdfFile.write(doc, "", new ByteArrayOutputStream()).pages());
        System.out.printf("%d pages, %d words: a letter %.3f ms, find %.1f, count %.1f, replace all %.1f, save %.0f, open %.0f, PDF %.0f%n",
                pages[0], Counts.of(doc).words(), typing, finding, counting, all, saving, opening, pdf);
        assertTrue(pages[0] >= 95 && pages[0] <= 110, "it's " + pages[0] + " pages");
        assertTrue(typing < 16, "a letter took " + typing + " ms");
        assertTrue(finding < 500 && counting < 500 && all < 2000 && saving < 5000 && opening < 5000 && pdf < 30_000);
    }
}
