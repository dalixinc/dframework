package com.dframework.office.verba;

import com.dframework.office.verba.ParaFormat.Align;
import com.dframework.office.verba.ParaFormat.Rule;
import java.text.BreakIterator;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/**
 * A document set out on its pages. Every screen, the printer and a PDF are drawn from this, so a line ends in the same place
 * in each. It never changes. One for a document that's a little different shares every paragraph that's the same, so that a
 * long one is quick to type in.
 *
 * <p>Text that has to be shaped as it's written, such as Arabic, isn't.
 */
public final class PageLayout implements Pages {

    /** Where the cursor is, in points from the top left of its page. */
    public record Place(int page, double x, double top, double height) {
    }

    /** Part of a page. */
    public record Box(double x, double y, double width, double height) {

        public boolean has(double atX, double atY) {
            return atX >= x && atX < x + width && atY >= y && atY < y + height;
        }
    }

    /** How some of a paragraph's characters are drawn. */
    private record Ink(Look look, Typeface face, Run.Picture picture) {
    }

    /** One line of a paragraph: its glyphs from one to another, how wide what shows is, and how high the line is. */
    private record Line(int from, int to, double width, double ascent, double height, boolean last) {
    }

    private static final double TAB = 36;
    private static final String DAMAGED = "Damaged picture";
    /** How far from an exact fit is still a fit. */
    private static final double SLACK = 0.01;

    /** Characters, measured. They're in arrays, as a long document has millions. */
    private static final class Strip {
        int count;
        int[] shown = new int[16];
        /** Where each is in the paragraph's text. */
        int[] at = new int[17];
        float[] width = new float[16];
        int[] ink = new int[16];
        final List<Ink> inks = new ArrayList<>();
        final Set<String> missing = new TreeSet<>();

        void add(int character, int where, double wide, Ink how) {
            if (count == shown.length) {
                int more = count * 2;
                shown = Arrays.copyOf(shown, more);
                at = Arrays.copyOf(at, more + 1);
                width = Arrays.copyOf(width, more);
                ink = Arrays.copyOf(ink, more);
            }
            if (inks.isEmpty() || inks.getLast() != how) {
                inks.add(how);
            }
            ink[count] = inks.size() - 1;
            shown[count] = character;
            at[count] = where;
            width[count++] = (float) wide;
        }

        void end(int length) {
            shown = Arrays.copyOf(shown, count);
            width = Arrays.copyOf(width, count);
            ink = Arrays.copyOf(ink, count);
            at = Arrays.copyOf(at, count + 1);
            at[count] = length;
        }

        Ink ink(int glyph) {
            return inks.get(ink[glyph]);
        }

        boolean space(int glyph) {
            return shown[glyph] == ' ';
        }

        boolean tab(int glyph) {
            return shown[glyph] == '\t';
        }

        /** The first glyph that's at a place in the text, or after it. */
        int glyph(int where) {
            int found = Arrays.binarySearch(at, 0, count + 1, where);
            if (found < 0) {
                return Math.min(count, -found - 1);
            }
            while (found > 0 && at[found - 1] == where) {
                found--;
            }
            return found;
        }
    }

    /** A paragraph in lines. */
    private record Laid(Paragraph paragraph, String marked, Strip text, List<Line> lines, Strip mark, double start) {

        double height(int from, int to) {
            double height = 0;
            for (int i = from; i < to; i++) {
                height += lines.get(i).height();
            }
            return height;
        }
    }

    private final Doc doc;
    private final PageSetup setup;
    private final Typefaces fonts = Typefaces.here();
    private final List<Laid> laid;
    /** Each row is a line on a page: which paragraph, which of its lines, which page, and how far down the paper. */
    private int rows;
    private int[] rowParagraph = new int[64];
    private int[] rowLine = new int[64];
    private int[] rowPage = new int[64];
    private double[] rowTop = new double[64];
    /** Each paragraph's first row. */
    private final int[] firstRow;
    private int pages;
    private double down;
    private boolean fresh;

    private PageLayout(Doc doc, List<Laid> laid) {
        this.doc = doc;
        this.setup = doc.page();
        this.laid = laid;
        this.firstRow = new int[laid.size()];
    }

    /** Sets a document out, with what's the same as in this one, or null. */
    public static PageLayout of(Doc doc, PageLayout before) {
        List<Paragraph> paragraphs = doc.paragraphs();
        Map<Paragraph, Laid> known = new IdentityHashMap<>();
        boolean same = before != null && before.doc.styles().equals(doc.styles()) && before.setup.textWidth() == doc.page().textWidth()
                && before.setup.textHeight() == doc.page().textHeight();
        if (same) {
            before.laid.forEach(each -> known.putIfAbsent(each.paragraph(), each));
        }
        List<Laid> laid = new ArrayList<>(paragraphs.size());
        PageLayout ruler = new PageLayout(doc, laid);   // measures paragraphs. Their rows come once they're all there
        // How each paragraph is set out only depends on itself and its mark.
        List<String> marks = doc.marks();
        for (int i = 0; i < paragraphs.size(); i++) {
            Laid old = known.get(paragraphs.get(i));
            laid.add(old != null && old.marked().equals(marks.get(i)) ? old : ruler.set(paragraphs.get(i), marks.get(i)));
        }
        PageLayout made = new PageLayout(doc, laid);
        made.put();
        return made;
    }

    public Doc doc() {
        return doc;
    }

    @Override
    public int pages() {
        return pages;
    }

    @Override
    public PageSetup paper() {
        return setup;
    }

    /** The characters that no font here has. There's a question mark for each. */
    @Override
    public Set<String> missing() {
        Set<String> all = new TreeSet<>();
        laid.forEach(each -> all.addAll(each.text().missing));
        return all;
    }

    // ---- setting out a paragraph ------------------------------------------------------------

    private double right(ParaFormat format) {
        // Indents that leave no room are ignored, as far as they have to be.
        return Math.min(format.right(), Math.max(0, setup.textWidth() - format.left() - TAB));
    }

    private double left(ParaFormat format) {
        return Math.min(format.left(), setup.textWidth() - TAB);
    }

    private Laid set(Paragraph paragraph, String marked) {
        ParaFormat format = paragraph.format();
        Strip strip = new Strip();
        int at = 0;
        for (Run run : paragraph.runs()) {
            Look look = doc.styles().look(paragraph.style(), run.format());
            switch (run) {
                case Run.Text text -> measure(strip, text.text(), at, look);
                case Run.Picture picture -> {
                    double most = Math.min(setup.textWidth() - left(format) - right(format), picture.width() * setup.textHeight() / picture.height());
                    Run.Picture fits = picture.width() <= most ? picture
                            : new Run.Picture(picture.data(), most, picture.height() * most / picture.width(), picture.format());
                    strip.add(Run.PICTURE, at, fits.width(), new Ink(look, fonts.of(look), fits));
                }
            }
            at += run.length();
        }
        strip.end(at);
        Look usual = usual(paragraph);
        Strip mark = new Strip();
        double start = left(format) + Math.max(format.first(), -left(format));
        if (!marked.isEmpty()) {
            measure(mark, marked, 0, new Look(usual.font(), usual.size(), usual.bold(), usual.italic(), false, false,
                    usual.link() == null ? usual.colour() : doc.styles().look(paragraph.style()).colour(), null, null));
            double end = start;
            for (int i = 0; i < mark.count; i++) {
                end += mark.width[i];
            }
            start = end <= left(format) ? left(format) : end + usual.size() / 2;
        }
        mark.end(marked.length());
        return new Laid(paragraph, marked, strip, lines(strip, paragraph.text(), format, start, usual), mark, start);
    }

    private Look usual(Paragraph paragraph) {
        return doc.styles().look(paragraph.style(), paragraph.runs().isEmpty() ? paragraph.mark() : paragraph.runs().getFirst().format());
    }

    private void measure(Strip strip, String text, int from, Look look) {
        Typeface own = fonts.of(look);
        Ink ink = new Ink(look, own, null);
        Ink other = null;
        int next;
        for (int i = 0; i < text.length(); i = next) {
            int c = text.codePointAt(i);
            next = i + Character.charCount(c);
            if (c == '\t' || c == Run.LINE) {
                strip.add(c, from + i, 0, ink);
                continue;
            }
            if (c >= 0x300) {
                int type = Character.getType(c);
                if (type == Character.FORMAT || c >= 0xFE00 && c <= 0xFE0F) {
                    continue;   // it has nothing to show, and goes with what's before it
                }
                if (type == Character.SPACE_SEPARATOR && !own.has(c)) {
                    c = 0xA0;
                }
                c = c == 0x2011 ? '-' : c;
            } else if (Character.isISOControl(c) || c == 0xAD) {
                continue;
            }
            if (next < text.length() && text.charAt(next) >= 0x300 && Character.getType(text.codePointAt(next)) == Character.NON_SPACING_MARK) {
                // A letter and its accent, in one if there is one.
                String both = Normalizer.normalize(text.substring(i, next + Character.charCount(text.codePointAt(next))), Normalizer.Form.NFC);
                if (both.codePointCount(0, both.length()) == 1) {
                    c = both.codePointAt(0);
                    next += Character.charCount(text.codePointAt(next));
                }
            }
            if (own.has(c)) {
                strip.add(c, from + i, own.width(c) * look.size(), ink);
                continue;
            }
            Typeface face = other != null && other.face().has(c) ? other.face() : fonts.other(look, c);
            if (face == null) {
                strip.missing.add(Character.toString(c));
                strip.add('?', from + i, own.width('?') * look.size(), ink);
                continue;
            }
            if (other == null || other.face() != face) {
                other = new Ink(look, face, null);
            }
            strip.add(c, from + i, face.width(c) * look.size(), other);
        }
    }

    private List<Line> lines(Strip strip, String text, ParaFormat format, double start, Look usual) {
        List<Line> lines = new ArrayList<>();
        double end = setup.textWidth() - right(format);
        double left = left(format);
        BreakIterator breaks = null;
        double x = start;
        int from = 0;
        for (int i = 0; i < strip.count; i++) {
            if (strip.shown[i] == Run.LINE) {
                lines.add(line(strip, from, i + 1, lines.isEmpty() ? start : left, true, format, usual));
                from = i + 1;
                x = left;
                continue;
            }
            double width = strip.tab(i) ? tab(x, end) : strip.width[i];
            if (!strip.space(i) && i > from && x + width > end + SLACK) {
                if (breaks == null) {
                    breaks = BreakIterator.getLineInstance(Locale.ROOT);
                    breaks.setText(text);
                }
                int where = strip.at[i];
                int fits = where < text.length() && breaks.isBoundary(where) ? where : breaks.preceding(Math.min(where, text.length()));
                int word = fits > strip.at[from] ? strip.glyph(fits) : i;
                int stop = word > from ? Math.min(word, i) : i;
                lines.add(line(strip, from, stop, lines.isEmpty() ? start : left, false, format, usual));
                from = stop;
                x = left;
                i = stop - 1;   // the rest of the word is measured again, on its new line
                continue;
            }
            x += width;
        }
        if (from < strip.count || lines.isEmpty() || strip.shown[strip.count - 1] == Run.LINE) {
            lines.add(line(strip, from, strip.count, lines.isEmpty() ? start : left, true, format, usual));
        }
        return lines;
    }

    private static double tab(double x, double end) {
        double next = (Math.floor((x + SLACK) / TAB) + 1) * TAB;
        return Math.max(0, Math.min(next, Math.max(end, x)) - x);
    }

    private Line line(Strip strip, int from, int to, double start, boolean last, ParaFormat format, Look usual) {
        double end = setup.textWidth() - right(format);
        double x = start;
        double solid = start;   // where the last thing that shows ends
        double ascent = 0;
        double descent = 0;
        double gap = 0;
        double picture = 0;
        Ink before = null;
        for (int i = from; i < to; i++) {
            Ink ink = strip.ink(i);
            x += strip.tab(i) ? tab(x, end) : strip.width[i];
            solid = strip.space(i) || strip.shown[i] == Run.LINE ? solid : x;
            if (ink == before) {
                continue;
            }
            before = ink;
            if (ink.picture() != null) {
                picture = Math.max(picture, ink.picture().height());
            } else {
                double size = ink.look().size();
                ascent = Math.max(ascent, ink.face().ascent() * size);
                descent = Math.max(descent, ink.face().descent() * size);
                gap = Math.max(gap, ink.face().gap() * size);
            }
        }
        if (ascent == 0) {
            Typeface font = fonts.of(usual);
            ascent = font.ascent() * usual.size();
            descent = font.descent() * usual.size();
            gap = font.gap() * usual.size();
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

    // ---- putting lines on pages -------------------------------------------------------------

    private void newPage() {
        pages++;
        down = 0;
        fresh = true;
    }

    private void put() {
        newPage();
        for (int i = 0; i < laid.size(); i++) {
            firstRow[i] = rows;
            put(i, laid.get(i), i + 1 < laid.size() ? laid.get(i + 1) : null);
        }
    }

    private void put(int index, Laid now, Laid next) {
        ParaFormat format = now.paragraph().format();
        double room = setup.textHeight();
        List<Line> lines = now.lines();
        if (format.newPage() && !fresh) {
            newPage();
        }
        double before = fresh && pages > 1 && !format.newPage() ? 0 : format.before();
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
                row(index, done);
                down += lines.get(done).height();
                fresh = false;
            }
            if (done < lines.size()) {
                newPage();
            }
        }
        down += format.after();
    }

    private void row(int paragraph, int line) {
        if (rows == rowTop.length) {
            rowParagraph = Arrays.copyOf(rowParagraph, rows * 2);
            rowLine = Arrays.copyOf(rowLine, rows * 2);
            rowPage = Arrays.copyOf(rowPage, rows * 2);
            rowTop = Arrays.copyOf(rowTop, rows * 2);
        }
        rowParagraph[rows] = paragraph;
        rowLine[rows] = line;
        rowPage[rows] = pages - 1;
        rowTop[rows++] = setup.top() + down;
    }

    // ---- finding places ---------------------------------------------------------------------

    private Laid laid(int row) {
        return laid.get(rowParagraph[row]);
    }

    private Line line(int row) {
        return laid(row).lines().get(rowLine[row]);
    }

    /** Where a row's first character is in the document. */
    private int start(int row) {
        return doc.start(rowParagraph[row]) + (rowLine[row] == 0 ? 0 : laid(row).text().at[line(row).from()]);
    }

    /** The last place the cursor can be on a row. On one that goes on to the next, it's before the space that ends it. */
    private int end(int row) {
        Laid in = laid(row);
        Line line = line(row);
        int first = doc.start(rowParagraph[row]);
        boolean lastRow = rowLine[row] == in.lines().size() - 1;
        if (lastRow) {
            return first + in.text().at[in.text().count];
        }
        return Math.max(start(row), first + in.text().at[Math.max(line.from(), line.to() - 1)]);
    }

    private int row(int place) {
        int paragraph = doc.paragraphAt(place);
        int within = place - doc.start(paragraph);
        Laid in = laid.get(paragraph);
        int line = in.lines().size() - 1;
        while (line > 0 && in.text().at[in.lines().get(line).from()] > within) {
            line--;
        }
        return firstRow[paragraph] + line;
    }

    /** Where a row's first glyph is drawn, from the paper's left. */
    private double begin(int row) {
        Laid in = laid(row);
        Line line = line(row);
        ParaFormat format = in.paragraph().format();
        double start = rowLine[row] == 0 ? in.start() : left(format);
        double spare = setup.textWidth() - right(format) - start - line.width();
        return setup.left() + start + switch (format.align()) {
            case CENTRE -> spare / 2;
            case RIGHT -> spare;
            default -> 0;
        };
    }

    /** What's added to each space from a glyph on, in a justified line. */
    private record Stretch(int from, double extra) {
    }

    private Stretch stretch(int row) {
        Laid in = laid(row);
        Line line = line(row);
        ParaFormat format = in.paragraph().format();
        if (format.align() != Align.JUSTIFIED || line.last()) {
            return new Stretch(line.to(), 0);
        }
        Strip strip = in.text();
        int end = line.to();
        while (end > line.from() && (strip.space(end - 1) || strip.shown[end - 1] == Run.LINE)) {
            end--;
        }
        // Only the spaces after the last tab are widened, or what's lined up wouldn't be.
        int from = line.from();
        int spaces = 0;
        for (int i = line.from(); i < end; i++) {
            if (strip.tab(i)) {
                from = i + 1;
                spaces = 0;
            }
            spaces += strip.space(i) ? 1 : 0;
        }
        double start = rowLine[row] == 0 ? in.start() : left(format);
        double spare = setup.textWidth() - right(format) - start - line.width();
        return new Stretch(from, spaces == 0 ? 0 : Math.max(0, spare) / spaces);
    }

    private double wide(Strip strip, int glyph, double x, Stretch stretch) {
        if (strip.tab(glyph)) {
            return tab(x - setup.left(), setup.textWidth());
        }
        return strip.width[glyph] + (strip.space(glyph) && glyph >= stretch.from() ? stretch.extra() : 0);
    }

    /** How far across a place on a row is. */
    private double across(int row, int place) {
        Strip strip = laid(row).text();
        Line line = line(row);
        int to = Math.min(line.to(), strip.glyph(place - doc.start(rowParagraph[row])));
        Stretch stretch = stretch(row);
        double x = begin(row);
        for (int i = line.from(); i < to; i++) {
            x += wide(strip, i, x, stretch);
        }
        return x;
    }

    /** Where the cursor is drawn, at a place in the document. */
    public Place caret(int place) {
        int row = row(place);
        int paragraph = rowParagraph[row];
        Look look = doc.styles().look(doc.paragraphs().get(paragraph).style(), doc.formatAt(place));
        Typeface face = fonts.of(look);
        double base = rowTop[row] + line(row).ascent();
        return new Place(rowPage[row], across(row, place), base - face.ascent() * look.size(), (face.ascent() + face.descent()) * look.size());
    }

    /** The place that's nearest to a point on a page. */
    public int at(int page, double x, double y) {
        int first = firstOf(page);
        int row = first;
        while (row + 1 < rows && rowPage[row + 1] == rowPage[first] && rowTop[row + 1] <= y) {
            row++;
        }
        return nearest(row, x);
    }

    /** The first row on a page. */
    private int firstOf(int page) {
        int low = 0;
        int high = rows - 1;
        while (low < high) {
            int middle = (low + high) / 2;
            if (rowPage[middle] < page) {
                low = middle + 1;
            } else {
                high = middle;
            }
        }
        return low;
    }

    private int nearest(int row, double x) {
        Strip strip = laid(row).text();
        Line line = line(row);
        Stretch stretch = stretch(row);
        double at = begin(row);
        int start = doc.start(rowParagraph[row]);
        for (int i = line.from(); i < line.to(); i++) {
            double wide = wide(strip, i, at, stretch);
            if (x < at + wide / 2) {
                return Math.min(end(row), start + strip.at[i]);
            }
            at += wide;
        }
        return end(row);
    }

    /** Some lines up or down, as near as it can be to being this far across. */
    public int vertical(int place, int lines, double x) {
        int row = row(place) + lines;
        return row < 0 ? 0 : row >= rows ? doc.length() : nearest(row, x);
    }

    /** About a screen up or down, given how many points high it is. */
    public int screen(int place, double height, double x) {
        int row = row(place);
        double left = Math.abs(height);
        int step = height < 0 ? -1 : 1;
        while (row + step >= 0 && row + step < rows && left > line(row).height()) {
            left -= line(row).height();
            row += step;
        }
        return row == row(place) ? vertical(place, step, x) : nearest(row, x);
    }

    public int lineStart(int place) {
        return start(row(place));
    }

    public int lineEnd(int place) {
        return end(row(place));
    }

    /** The place after this one, or before it: past a whole character, however it's made up. */
    public int beside(int place, boolean forward) {
        int paragraph = doc.paragraphAt(place);
        int start = doc.start(paragraph);
        Strip strip = laid.get(paragraph).text();
        int within = place - start;
        int glyph = strip.glyph(within);
        if (forward) {
            return glyph >= strip.count ? Math.min(doc.length(), start + strip.at[strip.count] + 1)
                    : strip.at[glyph] > within ? start + strip.at[glyph] : start + strip.at[glyph + 1];
        }
        return within == 0 ? Math.max(0, place - 1) : glyph == 0 ? start : start + strip.at[glyph - 1];
    }

    /** What's drawn over for a part that's selected, on one page. */
    public List<Box> selected(int page, int from, int to) {
        List<Box> boxes = new ArrayList<>();
        if (from >= to) {
            return boxes;
        }
        for (int row = Math.max(firstOf(page), row(from)); row < rows && rowPage[row] == page && start(row) < to; row++) {
            double left = from <= start(row) ? begin(row) : across(row, from);
            boolean goesOn = row + 1 < rows && start(row + 1) <= to;
            double right = goesOn ? across(row, doc.start(rowParagraph[row]) + laid(row).text().at[line(row).to()]) : across(row, to);
            if (goesOn && rowLine[row] == laid(row).lines().size() - 1) {
                right += 5;   // the end of the paragraph is in it too
            }
            boxes.add(new Box(left, rowTop[row], Math.max(0, right - left), line(row).height()));
        }
        return boxes;
    }

    /** Where the picture that's at a place is drawn, if there's one. */
    public Optional<Box> picture(int place) {
        if (place >= doc.length()) {
            return Optional.empty();
        }
        int row = row(place);
        Strip strip = laid(row).text();
        int glyph = strip.glyph(place - doc.start(rowParagraph[row]));
        if (glyph >= strip.count || strip.ink(glyph).picture() == null) {
            return Optional.empty();
        }
        Run.Picture picture = strip.ink(glyph).picture();
        double base = rowTop[row] + line(row).ascent();
        return Optional.of(new Box(across(row, place), base - picture.height(), picture.width(), picture.height()));
    }

    public int page(int place) {
        return rowPage[row(place)];
    }

    /** The place of what's drawn at a point, whether that's a letter or a picture, or -1 if there's nothing. */
    public int under(int page, double x, double y) {
        for (int row = firstOf(page); row < rows && rowPage[row] == page; row++) {
            if (y < rowTop[row] || y >= rowTop[row] + line(row).height()) {
                continue;
            }
            Strip strip = laid(row).text();
            Stretch stretch = stretch(row);
            double at = begin(row);
            for (int i = line(row).from(); i < line(row).to(); i++) {
                double wide = wide(strip, i, at, stretch);
                if (x >= at && x < at + wide) {
                    return doc.start(rowParagraph[row]) + strip.at[i];
                }
                at += wide;
            }
        }
        return -1;
    }

    /** The pictures on some pages. */
    public Set<PictureData> pictures(int from, int to) {
        Set<PictureData> found = new HashSet<>();
        for (int row = firstOf(from); row < rows && rowPage[row] <= to; row++) {
            Strip strip = laid(row).text();
            for (int i = line(row).from(); i < line(row).to(); i++) {
                if (strip.shown[i] == Run.PICTURE && strip.ink(i).picture() != null) {
                    found.add(strip.ink(i).picture().data());
                }
            }
        }
        return found;
    }

    // ---- drawing ----------------------------------------------------------------------------

    /** Draws a page, and only what's between two heights on it. */
    public void draw(int page, double top, double bottom, Pen pen) {
        for (int row = firstOf(page); row < rows && rowPage[row] == page && rowTop[row] < bottom; row++) {
            Laid in = laid(row);
            Line line = line(row);
            if (rowTop[row] + line.height() * 1.5 < top) {
                continue;
            }
            double base = rowTop[row] + line.ascent();
            if (rowLine[row] == 0 && in.mark().count > 0) {
                ParaFormat format = in.paragraph().format();
                double at = begin(row) - in.start() + left(format) + Math.max(format.first(), -left(format));
                draw(in.mark(), 0, in.mark().count, at, base, new Stretch(0, 0), pen);
            }
            draw(in.text(), line.from(), line.to(), begin(row), base, stretch(row), pen);
        }
    }

    @Override
    public void draw(int page, Pen pen) {
        draw(page, 0, setup.height(), pen);
    }

    /** Draws glyphs along a line, as many at once as are alike. */
    private void draw(Strip strip, int from, int to, double start, double base, Stretch stretch, Pen pen) {
        double x = start;
        int i = from;
        while (i < to) {
            Ink ink = strip.ink(i);
            if (strip.shown[i] == Run.LINE) {
                i++;
                continue;
            }
            if (strip.tab(i)) {
                double wide = wide(strip, i, x, stretch);
                around(ink, x, wide, base, pen);
                x += wide;
                i++;
                continue;
            }
            if (ink.picture() != null) {
                Run.Picture picture = ink.picture();
                if (!pen.picture(picture.data(), x, base - picture.height(), picture.width(), picture.height())) {
                    damaged(x, base - picture.height(), picture.width(), picture.height(), pen);
                }
                if (ink.look().link() != null) {
                    pen.link(ink.look().link(), x, base - picture.height(), picture.width(), picture.height());
                }
                x += picture.width();
                i++;
                continue;
            }
            List<Pen.Word> words = new ArrayList<>();
            StringBuilder word = new StringBuilder();
            double first = x;
            double wordAt = x;
            double natural = 0;
            for (; i < to && strip.ink(i) == ink && !strip.tab(i) && strip.shown[i] != Run.LINE; i++) {
                word.appendCodePoint(strip.shown[i]);
                natural += strip.width[i];
                x += wide(strip, i, x, stretch);
                if (strip.space(i)) {
                    words.add(new Pen.Word(word.toString(), wordAt, natural));
                    word.setLength(0);
                    wordAt = x;
                    natural = 0;
                }
            }
            if (!word.isEmpty()) {
                words.add(new Pen.Word(word.toString(), wordAt, natural));
            }
            around(ink, first, x - first, base, pen);
            pen.words(words, ink.face(), ink.look(), base);
        }
    }

    /** What's drawn for a picture that can't be. */
    private void damaged(double x, double y, double wide, double high, Pen pen) {
        pen.box(x, y, wide, high, 0x9A9A9A);
        pen.box(x + 0.75, y + 0.75, Math.max(0, wide - 1.5), Math.max(0, high - 1.5), 0xEFEFEF);
        double size = Math.min(10, Math.min((wide - 6) / 7.5, high - 4));
        if (size >= 3) {
            Look look = new Look("Arial", size, false, false, false, false, 0x595959, null, null);
            Typeface face = fonts.of(look);
            double width = DAMAGED.chars().mapToDouble(face::width).sum() * size;
            pen.words(List.of(new Pen.Word(DAMAGED, x + (wide - width) / 2, width)), face, look, y + high / 2 + size * 0.35);
        }
    }

    /** What goes behind, under and through some words. It's drawn before them, and the lines are the same colour. */
    private static void around(Ink ink, double x, double wide, double base, Pen pen) {
        Look look = ink.look();
        double size = look.size();
        double top = base - ink.face().ascent() * size;
        double high = (ink.face().ascent() + ink.face().descent()) * size;
        if (look.highlight() != null) {
            pen.box(x, top, wide, high, look.highlight());
        }
        double thick = Math.max(0.4, size / 18);
        if (look.underline()) {
            pen.box(x, base + size * 0.11 - thick / 2, wide, thick, look.colour());
        }
        if (look.strike()) {
            pen.box(x, base - size * 0.26 - thick, wide, thick, look.colour());
        }
        if (look.link() != null && wide > 0) {
            pen.link(look.link(), x, top, wide, high);
        }
    }
}
