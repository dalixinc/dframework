package com.dframework.office.verba;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import org.apache.fontbox.ttf.TrueTypeFont;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.font.PDType0Font;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.pdfbox.pdmodel.graphics.state.RenderingMode;
import org.apache.pdfbox.pdmodel.interactive.action.PDActionURI;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAnnotationLink;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDBorderStyleDictionary;
import org.apache.pdfbox.util.Matrix;

/**
 * Saves a document as a PDF. Its text is text, so it can be selected and searched, and its fonts are inside it, with only
 * the characters that are used.
 */
public final class PdfFile {

    /**
     * How it went.
     *
     * @param replaced the fonts that aren't on this computer, and what was used
     * @param missing  the characters that no font here has. There's a question mark for each
     */
    public record Printed(int pages, Map<String, String> replaced, Set<String> missing) {
    }

    private PdfFile() {
    }

    /** Saves it whole or not at all, as {@link DocFile#save} does. */
    public static Printed save(Doc doc, String title, Path file) throws IOException {
        Printed[] printed = new Printed[1];
        DocFile.save(file, out -> printed[0] = write(doc, title, out));
        return printed[0];
    }

    /** @param title what a reader shows in its title bar. It isn't on the pages */
    public static Printed write(Doc doc, String title, OutputStream to) throws IOException {
        PageLayout layout = PageLayout.of(doc, null);
        write(layout, title, "DVerba", to);
        return new Printed(layout.pages(), replaced(doc), layout.missing());
    }

    /** @param program what made it */
    public static void write(Pages all, String title, String program, OutputStream to) throws IOException {
        PageSetup paper = all.paper();
        List<TrueTypeFont> open = new ArrayList<>();
        try (PDDocument pdf = new PDDocument()) {
            pdf.getDocumentInformation().setTitle(title);
            pdf.getDocumentInformation().setCreator(program);
            Map<Typeface, PDType0Font> fonts = new HashMap<>();
            Map<PictureData, PDImageXObject> pictures = new HashMap<>();
            for (int i = 0; i < all.pages(); i++) {
                PDPage page = new PDPage(new PDRectangle((float) paper.width(), (float) paper.height()));
                pdf.addPage(page);
                try (PDPageContentStream out = new PDPageContentStream(pdf, page)) {
                    PdfPen pen = new PdfPen(pdf, page, out, paper.height(), fonts, pictures, open);
                    all.draw(i, pen);
                    if (pen.failed != null) {
                        throw pen.failed;
                    }
                }
            }
            pdf.save(to);
        } finally {
            for (TrueTypeFont each : open) {
                each.close();
            }
        }
    }

    private static Map<String, String> replaced(Doc doc) {
        Map<String, String> replaced = new TreeMap<>();
        for (Paragraph paragraph : doc.paragraphs()) {
            for (Run run : paragraph.runs()) {
                Look look = doc.styles().look(paragraph.style(), run.format());
                String used = Typefaces.here().of(look).family();
                if (!used.equalsIgnoreCase(look.font())) {
                    replaced.put(look.font(), used);
                }
            }
        }
        return replaced;
    }

    /** Draws on one page. */
    private static final class PdfPen implements Pen {
        private final PDDocument pdf;
        private final PDPage page;
        private final PDPageContentStream out;
        private final double height;
        private final Map<Typeface, PDType0Font> fonts;
        private final Map<PictureData, PDImageXObject> pictures;
        private final List<TrueTypeFont> open;
        private IOException failed;

        PdfPen(PDDocument pdf, PDPage page, PDPageContentStream out, double height, Map<Typeface, PDType0Font> fonts,
                Map<PictureData, PDImageXObject> pictures, List<TrueTypeFont> open) {
            this.pdf = pdf;
            this.page = page;
            this.out = out;
            this.height = height;
            this.fonts = fonts;
            this.pictures = pictures;
            this.open = open;
        }

        private interface Work {
            void run() throws IOException;
        }

        private void put(Work work) {
            if (failed == null) {
                try {
                    work.run();
                } catch (IOException e) {
                    failed = e;
                }
            }
        }

        private PDType0Font font(Typeface face) throws IOException {
            PDType0Font font = fonts.get(face);
            if (font == null) {
                TrueTypeFont file = face.load();
                open.add(file);
                file.setEnableGsub(false);   // it would change some letters' widths after they've been measured
                font = PDType0Font.load(pdf, file, true);
                fonts.put(face, font);
            }
            return font;
        }

        private void colour(int colour) throws IOException {
            java.awt.Color now = new java.awt.Color(colour);
            out.setNonStrokingColor(now);
            out.setStrokingColor(now);
        }

        @Override
        public void words(List<Word> words, Typeface face, Look look, double base) {
            put(() -> {
                List<Object> pieces = new ArrayList<>();
                StringBuilder piece = new StringBuilder();
                double end = words.getFirst().x();
                for (Word word : words) {
                    double wider = word.x() - end;
                    if (wider > 0.001) {   // a justified line's space
                        pieces.add(piece.toString());
                        piece.setLength(0);
                        pieces.add((float) (-wider * 1000 / look.size()));
                    }
                    piece.append(word.text());
                    end = word.x() + word.width();
                }
                pieces.add(piece.toString());
                out.beginText();
                out.setFont(font(face), (float) look.size());
                colour(look.colour());
                if (face.thicken()) {
                    out.setRenderingMode(RenderingMode.FILL_STROKE);
                    out.setLineWidth((float) (look.size() / 30));
                }
                out.setTextMatrix(new Matrix(1, 0, face.lean() ? 0.2f : 0, 1, (float) words.getFirst().x(), (float) (height - base)));
                out.showTextWithPositioning(pieces.toArray());
                if (face.thicken()) {
                    out.setRenderingMode(RenderingMode.FILL);
                }
                out.endText();
            });
        }

        @Override
        public void box(double x, double y, double wide, double high, int colour) {
            put(() -> {
                colour(colour);
                out.addRect((float) x, (float) (height - y - high), (float) wide, (float) high);
                out.fill();
            });
        }

        @Override
        public boolean picture(PictureData data, double x, double y, double wide, double high) {
            PDImageXObject image = data.damaged() ? null : pictures.computeIfAbsent(data, this::image);
            if (image == null) {
                return false;
            }
            put(() -> {
                out.drawImage(image, (float) x, (float) (height - y - high), (float) wide, (float) high);
            });
            return true;
        }

        /** Null if it can't be put in a PDF. */
        private PDImageXObject image(PictureData data) {
            try {
                return PDImageXObject.createFromByteArray(pdf, data.shared(), "picture");
            } catch (IOException | RuntimeException e) {
                return null;
            }
        }

        @Override
        public void link(String to, double x, double y, double wide, double high) {
            put(() -> {
                PDAnnotationLink link = new PDAnnotationLink();
                PDActionURI goes = new PDActionURI();
                goes.setURI(to);
                link.setAction(goes);
                PDBorderStyleDictionary none = new PDBorderStyleDictionary();
                none.setWidth(0);
                link.setBorderStyle(none);
                link.setRectangle(new PDRectangle((float) x, (float) (height - y - high), (float) wide, (float) high));
                page.getAnnotations().add(link);
            });
        }
    }
}
