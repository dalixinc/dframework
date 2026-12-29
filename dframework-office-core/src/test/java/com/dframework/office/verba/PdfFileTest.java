package com.dframework.office.verba;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.cos.COSName;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.pdfbox.pdmodel.interactive.action.PDActionURI;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAnnotationLink;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** What's in a PDF, as another program would read it. */
class PdfFileTest {

    @TempDir
    Path folder;

    private static String squeezed(String text) {
        return text.replaceAll("[\\s\u00A0]+", " ").strip();
    }

    private static byte[] pdf(Doc doc) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        PdfFile.write(doc, "Test", out);
        return out.toByteArray();
    }

    private static String text(Doc doc) throws IOException {
        try (PDDocument pdf = Loader.loadPDF(pdf(doc))) {
            return new PDFTextStripper().getText(pdf);
        }
    }

    @Test
    void itHasTheTextThePicturesTheLinksAndTheFonts() throws IOException {
        Path file = folder.resolve("all.pdf");
        PdfFile.Printed printed = PdfFile.save(Samples.everything(), "Everything", file);
        assertEquals(2, printed.pages());
        try (PDDocument pdf = Loader.loadPDF(file.toFile())) {
            assertEquals(2, pdf.getNumberOfPages());
            assertEquals("Everything", pdf.getDocumentInformation().getTitle());
            assertEquals(612, pdf.getPage(0).getMediaBox().getWidth());
            String text = squeezed(new PDFTextStripper().getText(pdf));
            assertTrue(text.contains(squeezed(Samples.WORDS)), text);
            for (String words : List.of("Heading 1", "bold italic underline", "See the site or write.", "• bullet 0", "(a) number 1", "5. number 2", "I) roman",
                    "after a tab", "A new page.")) {
                assertTrue(text.contains(words), words + " in " + text);
            }
            int pictures = 0;
            for (COSName name : pdf.getPage(0).getResources().getXObjectNames()) {
                pictures += pdf.getPage(0).getResources().getXObject(name) instanceof PDImageXObject image && image.getWidth() == 80 ? 1 : 0;
            }
            assertEquals(2, pictures);
            List<String> links = new ArrayList<>();
            for (var note : pdf.getPage(0).getAnnotations()) {
                links.add(((PDActionURI) ((PDAnnotationLink) note).getAction()).getURI());
            }
            assertEquals(Set.of("https://example.com/a?b=c&d=%20e", "mailto:someone@example.com", "https://example.com/"), Set.copyOf(links));
            for (PDPage page : pdf.getPages()) {
                for (COSName name : page.getResources().getFontNames()) {
                    assertTrue(page.getResources().getFont(name).isEmbedded(), name.getName());
                }
            }
        }
    }

    @Test
    void aLongDocumentLosesNothingBetweenPages() throws IOException {
        Doc doc = Samples.pages(12);
        assertEquals(squeezed(doc.text()), squeezed(text(doc)));
    }

    @Test
    void whatDoesntFitIsStillThere() throws IOException {
        String word = "x".repeat(700);
        assertEquals(word, text(Doc.of(word)).replaceAll("\\s", ""));
        Run.Picture tall = new Run.Picture(Samples.picture("png"), 1500, 1500, CharFormat.PLAIN);
        Doc doc = new Doc(PageSetup.A4, Styles.USUAL, List.of(Paragraph.EMPTY.withRuns(List.of(tall, new Run.Text(" after", CharFormat.PLAIN)))));
        assertTrue(text(doc).contains("after"));
        Doc narrow = Doc.of("a few words").setOut(0, 0, format -> format.withIndents(1400, 1400, 0));
        assertEquals("a few words", squeezed(text(narrow)));
    }

    @Test
    void aFontThatIsntHereIsSaidAndSoIsACharacter() throws IOException {
        Doc doc = Doc.of("a \uE123").format(0, 1, format -> format.withFont("No Such Font"));
        PdfFile.Printed printed = PdfFile.write(doc, "", new ByteArrayOutputStream());
        assertTrue(printed.replaced().containsKey("No Such Font"));
        assertEquals("a ?", squeezed(text(Doc.of("a \uDBFF\uDFF0"))));
    }

    @Test
    void anEmptyDocumentIsOnePage() throws IOException {
        assertEquals(1, PdfFile.write(Doc.empty(), "", new ByteArrayOutputStream()).pages());
    }

    @Test
    void aNewPageIsWhereItsAskedFor() throws IOException {
        Doc doc = Doc.of("a\nb\nc").setOut(2, 2, format -> format.withNewPage(true));
        assertEquals(2, PdfFile.write(doc, "", new ByteArrayOutputStream()).pages());
    }
}
