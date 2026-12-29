package com.dframework.office.verba;

import com.dframework.office.verba.ParaFormat.Align;
import com.dframework.office.verba.ParaFormat.Rule;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Path;
import java.text.BreakIterator;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.common.PDRectangle;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.pdfbox.pdmodel.graphics.state.RenderingMode;
import org.apache.pdfbox.pdmodel.interactive.action.PDActionURI;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDAnnotationLink;
import org.apache.pdfbox.pdmodel.interactive.annotation.PDBorderStyleDictionary;
import org.apache.pdfbox.util.Matrix;

/**
 * Sets a document out on pages, and saves them as a PDF. Its text is text, so it can be selected and searched, and its
 * fonts are inside it. Text that has to be shaped as it's written, such as Arabic, isn't.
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

    /** One character, or a picture, measured. */
    private record Glyph(int character, Look look, PdfFonts.Used font, double width, Run.Picture picture) {

        boolean space() {
            return character == ' ';
        }
    }

    /** One line: its glyphs from one to another, and where the line is up to when it's drawn. */
    private record Line(int from, int to, double width, double ascent, double height, boolean last) {
    }

    private static final double TAB = 36;
    /** How far from an exact fit is still a fit. */
    private static final double SLACK = 0.01;

    private final Doc doc;
    private final PageSetup setup;
    private final PDDocument pdf;
    private final PdfFonts fonts;
    private final Map<PictureData, PDImageXObject> pictures = new HashMap<>();
    private PDPage page;
    private PDPageContentStream out;
    /** How far down the text's part of the page it's got. */
    private double down;
    private boolean fresh;

    private PdfFile(Doc doc, PDDocument pdf, PdfFonts fonts) {
        this.doc = doc;
        this.setup = doc.page();
        this.pdf = pdf;
        this.fonts = fonts;
    }

    /** Saves it whole or not at all, as {@link DocFile#save} does. */
    public static Printed save(Doc doc, String title, Path file) throws IOException {
        Printed[] printed = new Printed[1];
        DocFile.save(file, out -> printed[0] = write(doc, title, out));
        return printed[0];
    }

    /** @param title what a reader shows in its title bar. It isn't on the pages */
    public static Printed write(Doc doc, String title, OutputStream to) throws IOException {
        try (PDDocument pdf = new PDDocument(); PdfFonts fonts = new PdfFonts(pdf)) {
            pdf.getDocumentInformation().setTitle(title);
            pdf.getDocumentInformation().setCreator("DVerba");
            PdfFile made = new PdfFile(doc, pdf, fonts);
            made.all();
            pdf.save(to);
            return new Printed(pdf.getNumberOfPages(), new TreeMap<>(fonts.replaced()), new TreeSet<>(fonts.missing()));
        }
    }

    private void all() throws IOException {
        newPage();
        List<String> marks = doc.marks();
        List<Paragraph> paragraphs = doc.paragraphs();
        Laid next = paragraphs.isEmpty() ? null : set(0, marks);
        for (int i = 0; i < paragraphs.size(); i++) {
            Laid now = next;
            next = i + 1 < paragraphs.size() ? set(i + 1, marks) : null;
            draw(now, next);
        }
        out.close();
    }

    private void newPage() throws IOException {
        if (out != null) {
            out.close();
        }
        page = new PDPage(new PDRectangle((float) setup.width(), (float) setup.height()));
        pdf.addPage(page);
        out = new PDPageContentStream(pdf, page);
        down = 0;
        fresh = true;
    }

    // Setting out a paragraph.

    /** A paragraph in lines. */
    private record Laid(Paragraph paragraph, List<Glyph> glyphs, List<Line> lines, List<Glyph> mark, double start) {

        double height(int from, int to) {
            return lines.subList(from, to).stream().mapToDouble(Line::height).sum();
        }
    }

    private double right(ParaFormat format) {
        // Indents that leave no room are ignored, as far as they have to be.
        return Math.min(format.right(), Math.max(0, setup.textWidth() - format.left() - TAB));
    }

    private double left(ParaFormat format) {
        return Math.min(format.left(), setup.textWidth() - TAB);
    }

    private Laid set(int index, List<String> marks) throws IOException {
        Paragraph paragraph = doc.paragraphs().get(index);
        ParaFormat format = paragraph.format();
        List<Glyph> glyphs = new ArrayList<>();
        for (Run run : paragraph.runs()) {
            Look look = doc.styles().look(paragraph.style(), run.format());
            switch (run) {
                case Run.Text text -> measure(glyphs, text.text(), look);
                case Run.Picture picture -> {
                    double most = Math.min(setup.textWidth() - left(format) - right(format), picture.width() * setup.textHeight() / picture.height());
                    Run.Picture fits = picture.width() <= most ? picture
                            : new Run.Picture(picture.data(), most, picture.height() * most / picture.width(), picture.format());
                    glyphs.add(new Glyph(Run.PICTURE, look, null, fits.width(), fits));
                }
            }
        }
        Look usual = doc.styles().look(paragraph.style(), paragraph.runs().isEmpty() ? paragraph.mark() : paragraph.runs().getFirst().format());
        List<Glyph> mark = new ArrayList<>();
        double start = left(format) + Math.max(format.first(), -left(format));
        if (!marks.get(index).isEmpty()) {
            measure(mark, marks.get(index), new Look(usual.font(), usual.size(), usual.bold(), usual.italic(), false, false,
                    usual.link() == null ? usual.colour() : doc.styles().look(paragraph.style()).colour(), null, null));
            double end = start + mark.stream().mapToDouble(Glyph::width).sum();
            start = end <= left(format) ? left(format) : end + usual.size() / 2;
        }
        return new Laid(paragraph, glyphs, lines(glyphs, format, start, usual), mark, start);
    }

    private void measure(List<Glyph> glyphs, String text, Look look) throws IOException {
        String whole = Normalizer.normalize(text, Normalizer.Form.NFC);   // a letter and its accent in one, where there is one
        for (int i = 0; i < whole.length(); i += Character.charCount(whole.codePointAt(i))) {
            int c = whole.codePointAt(i);
            if (c == '\t' || c == Run.LINE) {
                glyphs.add(new Glyph(c, look, fonts.of(look), 0, null));
                continue;
            }
            int type = Character.getType(c);
            if (type == Character.FORMAT || type == Character.CONTROL || c >= 0xFE00 && c <= 0xFE0F) {
                continue;   // they've nothing to show
            }
            int shown = c == 0x2011 ? '-' : c == 0xA0 || type == Character.SPACE_SEPARATOR && !fonts.of(look).has(c) ? 0xA0 : c;
            PdfFonts.Used font = fonts.of(look, shown);
            if (font == null) {
                shown = '?';
                font = fonts.of(look, shown);
            }
            if (font != null) {
                glyphs.add(new Glyph(shown, look, font, font.width(shown) * look.size(), null));
            }
        }
    }

    private List<Line> lines(List<Glyph> glyphs, ParaFormat format, double start, Look usual) throws IOException {
        List<Line> lines = new ArrayList<>();
        StringBuilder text = new StringBuilder();
        int[] at = new int[glyphs.size() + 1];   // where each glyph is in the text, which has two places for some
        for (int i = 0; i < glyphs.size(); i++) {
            at[i] = text.length();
            text.appendCodePoint(glyphs.get(i).character());
        }
        at[glyphs.size()] = text.length();
        BreakIterator breaks = BreakIterator.getLineInstance(Locale.ROOT);
        breaks.setText(text.toString());
        double end = setup.textWidth() - right(format);
        double x = start;
        int from = 0;
        int fits = 0;   // the last place a line can end
        for (int i = 0; i < glyphs.size(); i++) {
            Glyph glyph = glyphs.get(i);
            if (i > from && breaks.isBoundary(at[i])) {
                fits = i;
            }
            if (glyph.character() == Run.LINE) {
                lines.add(line(glyphs, from, i + 1, lines.isEmpty() ? start : left(format), true, format, usual));
                from = i + 1;
                fits = from;
                x = left(format);
                continue;
            }
            double width = glyph.character() == '\t' ? tab(x, end) : glyph.width();
            if (!glyph.space() && i > from && x + width > end + SLACK) {
                int stop = fits > from ? fits : i;
                lines.add(line(glyphs, from, stop, lines.isEmpty() ? start : left(format), false, format, usual));
                from = stop;
                fits = stop;
                x = left(format);
                i = stop - 1;   // the rest of the word is measured again, on its new line
                continue;
            }
            x += width;
        }
        if (from < glyphs.size() || lines.isEmpty() || glyphs.getLast().character() == Run.LINE) {
            lines.add(line(glyphs, from, glyphs.size(), lines.isEmpty() ? start : left(format), true, format, usual));
        }
        return lines;
    }

    private static double tab(double x, double end) {
        double next = (Math.floor((x + SLACK) / TAB) + 1) * TAB;
        return Math.max(0, Math.min(next, Math.max(end, x)) - x);
    }

    private Line line(List<Glyph> glyphs, int from, int to, double start, boolean last, ParaFormat format, Look usual) throws IOException {
        double end = setup.textWidth() - right(format);
        double x = start;
        double solid = start;   // where the last thing that shows ends
        double ascent = 0;
        double descent = 0;
        double gap = 0;
        double picture = 0;
        for (int i = from; i < to; i++) {
            Glyph glyph = glyphs.get(i);
            x += glyph.character() == '\t' ? tab(x, end) : glyph.width();
            solid = glyph.space() || glyph.character() == Run.LINE ? solid : x;
            if (glyph.picture() != null) {
                picture = Math.max(picture, glyph.picture().height());
            } else {
                double size = glyph.look().size();
                ascent = Math.max(ascent, glyph.font().ascent * size);
                descent = Math.max(descent, glyph.font().descent * size);
                gap = Math.max(gap, glyph.font().gap * size);
            }
        }
        if (ascent == 0) {
            PdfFonts.Used font = fonts.of(usual);
            ascent = font.ascent * usual.size();
            descent = font.descent * usual.size();
            gap = font.gap * usual.size();
        }
        double natural = ascent + descent + gap;
        double height = switch (format.spacing().rule()) {
            case TIMES -> natural * format.spacing().amount();
            case AT_LEAST -> Math.max(natural, format.spacing().amount());
            case EXACTLY -> format.spacing().amount();
        };
        // What's added goes above the words, and a picture always has all the room it needs.
        double above = Math.max(height - descent, picture);
        return new Line(from, to, solid - start, above, Math.max(above + descent, format.spacing().rule() == Rule.EXACTLY ? height : 0), last);
    }

    // Drawing.

    private void draw(Laid now, Laid next) throws IOException {
        ParaFormat format = now.paragraph().format();
        double room = setup.textHeight();
        List<Line> lines = now.lines();
        if (format.newPage() && !fresh) {
            newPage();
        }
        double before = fresh && pdf.getNumberOfPages() > 1 && !format.newPage() ? 0 : format.before();
        if (!fresh && now.paragraph().style().heading() && next != null) {
            // A heading stays with what it's over.
            double both = before + now.height(0, lines.size()) + format.after() + next.paragraph().format().before()
                    + next.height(0, Math.min(2, next.lines().size()));
            if (down + both > room && both < room) {
                newPage();
                before = 0;
            }
        }
        down += before;
        int done = 0;
        while (done < lines.size()) {
            int fit = done;
            double used = down;
            while (fit < lines.size() && used + lines.get(fit).height() <= room + SLACK) {
                used += lines.get(fit++).height();
            }
            int left = lines.size() - fit;
            if (left == 1 && fit - done > 1) {
                fit--;   // two lines go over, not one on its own
            }
            if (left > 0 && done == 0 && fit == 1 && !fresh) {
                fit = 0;   // and one isn't left behind
            }
            if (fit == done && fresh) {
                fit++;   // it's taller than a page, so there's nowhere better
            }
            for (; done < fit; done++) {
                draw(now, done);
                down += lines.get(done).height();
                fresh = false;
            }
            if (done < lines.size()) {
                newPage();
            }
        }
        down += format.after();
    }

    private void draw(Laid set, int number) throws IOException {
        Line line = set.lines().get(number);
        ParaFormat format = set.paragraph().format();
        double start = number == 0 ? set.start() : left(format);
        double spare = setup.textWidth() - right(format) - start - line.width();
        double x = start + switch (format.align()) {
            case CENTRE -> spare / 2;
            case RIGHT -> spare;
            default -> 0;
        };
        double base = setup.height() - setup.top() - down - line.ascent();
        if (number == 0 && !set.mark().isEmpty()) {
            double at = left(format) + Math.max(format.first(), -left(format)) + x - start;
            draw(set.mark(), 0, set.mark().size(), at, base, 0, 0);
        }
        List<Glyph> glyphs = set.glyphs();
        int end = line.to();
        while (end > line.from() && (glyphs.get(end - 1).space() || glyphs.get(end - 1).character() == Run.LINE)) {
            end--;
        }
        // Only the spaces after the last tab are widened, or what's lined up wouldn't be.
        int stretchFrom = line.from();
        for (int i = line.from(); i < end; i++) {
            stretchFrom = glyphs.get(i).character() == '\t' ? i + 1 : stretchFrom;
        }
        long spaces = glyphs.subList(Math.min(stretchFrom, end), end).stream().filter(Glyph::space).count();
        double extra = format.align() == Align.JUSTIFIED && !line.last() && spaces > 0 ? Math.max(0, spare) / spaces : 0;
        draw(glyphs, line.from(), line.to(), x, base, extra, stretchFrom);
    }

    /** Draws glyphs along a line, as many at once as are alike. */
    private void draw(List<Glyph> glyphs, int from, int to, double start, double base, double extra, int stretchFrom) throws IOException {
        double x = start;
        double end = setup.textWidth();
        int i = from;
        while (i < to) {
            Glyph first = glyphs.get(i);
            if (first.character() == Run.LINE) {
                i++;
                continue;
            }
            if (first.character() == '\t') {
                double wide = tab(x, end);
                around(first, x, wide, base);
                x += wide;
                i++;
                continue;
            }
            if (first.picture() != null) {
                Run.Picture picture = first.picture();
                out.drawImage(image(picture.data()), (float) (setup.left() + x), (float) base, (float) picture.width(), (float) picture.height());
                link(first.look(), x, picture.width(), base, picture.height());
                x += picture.width();
                i++;
                continue;
            }
            List<Object> pieces = new ArrayList<>();
            StringBuilder piece = new StringBuilder();
            double wide = 0;
            int next = i;
            while (next < to && glyphs.get(next).font() == first.font() && glyphs.get(next).look().equals(first.look())
                    && glyphs.get(next).character() != '\t' && glyphs.get(next).character() != Run.LINE) {
                Glyph glyph = glyphs.get(next);
                piece.appendCodePoint(glyph.character());
                wide += glyph.width();
                if (extra > 0 && glyph.space() && next >= stretchFrom) {
                    pieces.add(piece.toString());
                    piece.setLength(0);
                    pieces.add((float) (-extra * 1000 / glyph.look().size()));
                    wide += extra;
                }
                next++;
            }
            if (!piece.isEmpty()) {
                pieces.add(piece.toString());
            }
            around(first, x, wide, base);
            words(first, pieces, x, base);
            x += wide;
            i = next;
        }
    }

    private void words(Glyph first, List<Object> pieces, double x, double base) throws IOException {
        Look look = first.look();
        out.beginText();
        out.setFont(first.font().font, (float) look.size());
        colour(look.colour());
        if (first.font().thicken) {
            out.setRenderingMode(RenderingMode.FILL_STROKE);
            out.setLineWidth((float) (look.size() / 30));
        }
        out.setTextMatrix(new Matrix(1, 0, first.font().lean ? 0.2f : 0, 1, (float) (setup.left() + x), (float) base));
        out.showTextWithPositioning(pieces.toArray());
        if (first.font().thicken) {
            out.setRenderingMode(RenderingMode.FILL);
        }
        out.endText();
    }

    private void colour(int colour) throws IOException {
        java.awt.Color now = new java.awt.Color(colour);
        out.setNonStrokingColor(now);
        out.setStrokingColor(now);
    }

    /** What goes behind, under and through some words. It's drawn before them, and the lines are the same colour. */
    private void around(Glyph glyph, double x, double wide, double base) throws IOException {
        Look look = glyph.look();
        PdfFonts.Used font = glyph.font();
        if (look.highlight() != null) {
            colour(look.highlight());
            box(x, base - font.descent * look.size(), wide, (font.ascent + font.descent) * look.size());
        }
        colour(look.colour());
        double thick = Math.max(0.4, look.size() / 18);
        if (look.underline()) {
            box(x, base - look.size() * 0.11 - thick / 2, wide, thick);
        }
        if (look.strike()) {
            box(x, base + look.size() * 0.26, wide, thick);
        }
        link(look, x, wide, base - font.descent * look.size(), (font.ascent + font.descent) * look.size());
    }

    private void box(double x, double y, double wide, double high) throws IOException {
        out.addRect((float) (setup.left() + x), (float) y, (float) wide, (float) high);
        out.fill();
    }

    private void link(Look look, double x, double wide, double y, double high) throws IOException {
        if (look.link() == null || wide <= 0) {
            return;
        }
        PDAnnotationLink link = new PDAnnotationLink();
        PDActionURI goes = new PDActionURI();
        goes.setURI(look.link());
        link.setAction(goes);
        PDBorderStyleDictionary none = new PDBorderStyleDictionary();
        none.setWidth(0);
        link.setBorderStyle(none);
        link.setRectangle(new PDRectangle((float) (setup.left() + x), (float) y, (float) wide, (float) high));
        page.getAnnotations().add(link);
    }

    private PDImageXObject image(PictureData data) throws IOException {
        PDImageXObject image = pictures.get(data);
        if (image == null) {
            image = PDImageXObject.createFromByteArray(pdf, data.shared(), "picture");
            pictures.put(data, image);
        }
        return image;
    }
}
