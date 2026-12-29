package com.dframework.office.verba;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.function.UnaryOperator;

/**
 * A document. It never changes: each of these makes another, which shares every paragraph that's the same, so keeping the
 * old ones for undo costs little.
 *
 * <p>A place in it is a number, as in {@link #text}: each character is one, each picture is one, and so is the end of each
 * paragraph but the last.
 */
public final class Doc {

    /** The most text and the most paragraphs. More wouldn't be comfortable to write in. */
    public static final int MOST_TEXT = 10_000_000;
    public static final int MOST_PARAGRAPHS = 200_000;

    private final PageSetup page;
    private final Styles styles;
    private final List<Paragraph> paragraphs;
    /** Where each paragraph starts, and where the next one would. Worked out once, when it's first wanted. */
    private int[] starts;

    public Doc(PageSetup page, Styles styles, List<Paragraph> paragraphs) {
        this.page = page;
        this.styles = styles;
        this.paragraphs = paragraphs.isEmpty() ? List.of(Paragraph.EMPTY) : List.copyOf(paragraphs);
    }

    /** A new one, with an empty paragraph. */
    public static Doc empty() {
        return new Doc(PageSetup.A4, Styles.USUAL, List.of());
    }

    /** One with this text, with a paragraph for each line. */
    public static Doc of(String text) {
        List<Paragraph> paragraphs = new ArrayList<>();
        for (String line : text.split("\n", -1)) {
            paragraphs.add(Paragraph.of(line));
        }
        return new Doc(PageSetup.A4, Styles.USUAL, paragraphs);
    }

    public PageSetup page() {
        return page;
    }

    public Styles styles() {
        return styles;
    }

    public List<Paragraph> paragraphs() {
        return paragraphs;
    }

    private int[] starts() {
        if (starts == null) {
            int[] all = new int[paragraphs.size() + 1];
            for (int i = 0; i < paragraphs.size(); i++) {
                all[i + 1] = all[i] + paragraphs.get(i).length() + 1;
            }
            starts = all;
        }
        return starts;
    }

    /** The last place in it. */
    public int length() {
        return starts()[paragraphs.size()] - 1;
    }

    /** Where a paragraph starts. */
    public int start(int paragraph) {
        return starts()[paragraph];
    }

    /** Which paragraph a place is in. */
    public int paragraphAt(int place) {
        int found = Arrays.binarySearch(starts(), 0, paragraphs.size(), Math.clamp(place, 0, length()));
        return found >= 0 ? found : -found - 2;
    }

    /** All of its text, with a new line between paragraphs. */
    public String text() {
        StringBuilder text = new StringBuilder(length());
        for (int i = 0; i < paragraphs.size(); i++) {
            text.append(i == 0 ? "" : "\n").append(paragraphs.get(i).text());
        }
        return text.toString();
    }

    /** The text between two places. */
    public String text(int from, int to) {
        check(from, to);
        int first = paragraphAt(from);
        int last = paragraphAt(to);
        StringBuilder text = new StringBuilder(to - from);
        for (int i = first; i <= last; i++) {
            String each = paragraphs.get(i).text();
            text.append(i == first ? "" : "\n").append(each, i == first ? from - start(i) : 0, i == last ? to - start(i) : each.length());
        }
        return text.toString();
    }

    /** How text typed at a place would be formatted. */
    public CharFormat formatAt(int place) {
        int paragraph = paragraphAt(place);
        return paragraphs.get(paragraph).formatAt(place - start(paragraph));
    }

    public Doc withPage(PageSetup now) {
        return new Doc(now, styles, paragraphs);
    }

    private Doc withParagraphs(List<Paragraph> now) {
        return new Doc(page, styles, now);
    }

    /** The part between two places, for copying. */
    public Doc part(int from, int to) {
        check(from, to);
        int first = paragraphAt(from);
        int last = paragraphAt(to);
        List<Paragraph> some = new ArrayList<>(paragraphs.subList(first, last + 1));
        Paragraph end = some.getLast();
        some.set(some.size() - 1, end.withRuns(end.between(first == last ? from - start(first) : 0, to - start(last))));
        if (first != last) {
            Paragraph start = some.getFirst();
            some.set(0, start.withRuns(start.between(from - start(first), start.length())));
        }
        return withParagraphs(some);
    }

    private void check(int from, int to) {
        if (from < 0 || to < from || to > length()) {
            throw new IndexOutOfBoundsException(from + " to " + to + " of " + length());
        }
    }

    /** With text in place of what's between two places. Its new lines end paragraphs, and those after are like the first. */
    public Doc replace(int from, int to, String text, CharFormat format) {
        Paragraph like = paragraphs.get(paragraphAt(from));
        List<Paragraph> added = new ArrayList<>();
        for (String line : text.split("\n", -1)) {
            ParaFormat set = added.isEmpty() ? like.format() : like.format().withNewPage(false);
            added.add(new Paragraph(like.style(), set, List.of(new Run.Text(line, format)), format));
        }
        return put(from, to, added, true);
    }

    /**
     * With another document in place of what's between two places, such as what's being pasted. Its text looks as it did, but
     * its headings become this document's.
     */
    public Doc replace(int from, int to, Doc other) {
        return put(from, to, other.inStylesOf(this), false);
    }

    private List<Paragraph> inStylesOf(Doc host) {
        int lists = 1 + host.paragraphs.stream().map(each -> each.format().list()).filter(Objects::nonNull)
                .mapToInt(ParaFormat.ListItem::list).max().orElse(0);
        return paragraphs.stream().map(each -> {
            ParaFormat.ListItem item = each.format().list();
            Paragraph now = item == null ? each : each.withFormat(each.format().withList(new ParaFormat.ListItem(lists + item.list(), item.level(), item.mark())));
            if (each.style().heading() || styles.equals(host.styles)) {
                return now;
            }
            UnaryOperator<CharFormat> same = format -> host.styles.format(each.style(), styles.look(each.style(), format));
            return new Paragraph(now.style(), now.format(), now.runs().stream().map(run -> run.withFormat(same.apply(run.format()))).toList(), same.apply(now.mark()));
        }).toList();
    }

    /** @param continues whether the last paragraph that's added is one with what comes after, in the way it's set out */
    private Doc put(int from, int to, List<Paragraph> added, boolean continues) {
        check(from, to);
        int first = paragraphAt(from);
        int last = paragraphAt(to);
        Paragraph head = paragraphs.get(first);
        Paragraph tail = paragraphs.get(last);
        List<Run> before = head.between(0, from - start(first));
        List<Run> after = tail.between(to - start(last), tail.length());
        List<Paragraph> now = new ArrayList<>(paragraphs.size() + added.size());
        now.addAll(paragraphs.subList(0, first));
        if (added.size() == 1) {
            // Into an empty paragraph, a heading or an item that's pasted is still one.
            Paragraph only = added.getFirst();
            boolean special = only.style().heading() || only.format().list() != null;
            Paragraph like = !continues && special && before.isEmpty() && after.isEmpty() && first == last ? only : head;
            List<Run> runs = new ArrayList<>(before);
            runs.addAll(only.runs());
            runs.addAll(after);
            now.add(new Paragraph(like.style(), like.format(), runs, only.mark()));
        } else {
            Paragraph start = added.getFirst();
            List<Run> runs = new ArrayList<>(before);
            runs.addAll(start.runs());
            Paragraph like = before.isEmpty() && !continues ? start : head;
            now.add(new Paragraph(like.style(), like.format(), runs, start.mark()));
            now.addAll(added.subList(1, added.size() - 1));
            Paragraph end = added.getLast();
            runs = new ArrayList<>(end.runs());
            runs.addAll(after);
            like = after.isEmpty() || continues ? end : tail;
            now.add(new Paragraph(like.style(), like.format(), runs, end.mark()));
        }
        now.addAll(paragraphs.subList(last + 1, paragraphs.size()));
        return withParagraphs(now);
    }

    /** With the text and pictures between two places formatted differently. An empty paragraph there changes too. */
    public Doc format(int from, int to, UnaryOperator<CharFormat> change) {
        return each(from, to, (paragraph, start) -> {
            int a = Math.max(0, from - start);
            int b = Math.min(paragraph.length(), to - start);
            if (paragraph.runs().isEmpty()) {
                return paragraph.withMark(change.apply(paragraph.mark()));
            }
            if (a >= b) {
                return paragraph;
            }
            return paragraph.formatted(a, b, change);
        });
    }

    /** The same, given how it looks, whatever its paragraph's style. What it then has in common with the style isn't kept twice. */
    public Doc relook(int from, int to, UnaryOperator<Look> change) {
        return each(from, to, (paragraph, start) -> {
            UnaryOperator<CharFormat> now = format -> styles.format(paragraph.style(), change.apply(styles.look(paragraph.style(), format)));
            int a = Math.max(0, from - start);
            int b = Math.min(paragraph.length(), to - start);
            if (paragraph.runs().isEmpty()) {
                return paragraph.withMark(now.apply(paragraph.mark()));
            }
            return a >= b ? paragraph : paragraph.formatted(a, b, now);
        });
    }

    /** What's just after a place, or null at the end of a paragraph. */
    public Run after(int place) {
        int paragraph = paragraphAt(place);
        int at = place - start(paragraph);
        List<Run> one = paragraphs.get(paragraph).between(at, at + 1);
        return one.isEmpty() ? null : one.getFirst();
    }

    /** With the picture at a place another size, or another picture. */
    public Doc withPicture(int place, Run.Picture now) {
        return each(place, place, (paragraph, start) -> {
            List<Run> runs = new ArrayList<>(paragraph.between(0, place - start));
            runs.add(now);
            runs.addAll(paragraph.between(place - start + 1, paragraph.length()));
            return paragraph.withRuns(runs);
        });
    }

    /** With every paragraph that's between two places, even in part, set out differently. */
    public Doc setOut(int from, int to, UnaryOperator<ParaFormat> change) {
        return each(from, to, (paragraph, start) -> paragraph.withFormat(change.apply(paragraph.format())));
    }

    /** With those paragraphs made this style. Their own fonts, sizes, bold and italic go, so that they look like it. */
    public Doc styled(int from, int to, Style style) {
        return each(from, to, (paragraph, start) -> {
            UnaryOperator<CharFormat> plain = format -> format.withFont(null).withSize(null).withBold(null).withItalic(null).withColour(null);
            Paragraph now = paragraph.withStyle(style, styles);
            return paragraph.style() == style ? paragraph
                    : new Paragraph(now.style(), now.format(), now.runs().stream().map(run -> run.withFormat(plain.apply(run.format()))).toList(), plain.apply(now.mark()));
        });
    }

    /**
     * With those paragraphs in a list, or taken out of one. They're all one list, and carry on the one just before them if
     * it has the same mark.
     */
    public Doc listed(int from, int to, ParaFormat.Mark mark) {
        if (mark == null) {
            return setOut(from, to, format -> format.list() == null ? format : format.inList(null));
        }
        int first = paragraphAt(from);
        ParaFormat.ListItem above = first == 0 ? null : paragraphs.get(first - 1).format().list();
        int list = above != null && above.mark().equals(mark) ? above.list() : 1 + paragraphs.stream().map(each -> each.format().list())
                .filter(Objects::nonNull).mapToInt(ParaFormat.ListItem::list).max().orElse(0);
        return setOut(from, to, format -> {
            int level = format.list() == null ? 0 : format.list().level();
            return format.inList(new ParaFormat.ListItem(list, level, mark));
        });
    }

    /** With those items one level further in, or out. Paragraphs that aren't in a list move by the same amount. */
    public Doc indented(int from, int to, int levels) {
        return setOut(from, to, format -> {
            ParaFormat.ListItem item = format.list();
            if (item != null) {
                return format.inList(new ParaFormat.ListItem(item.list(), item.level() + levels, item.mark()));
            }
            double left = Math.clamp(format.left() + levels * ParaFormat.STEP, 0, Math.max(0, page.textWidth() - ParaFormat.STEP));
            return format.withIndents(left, format.right(), format.first());
        });
    }

    /** What changes a paragraph, given where it starts. */
    private interface Change {
        Paragraph of(Paragraph paragraph, int start);
    }

    private Doc each(int from, int to, Change change) {
        check(from, to);
        List<Paragraph> now = new ArrayList<>(paragraphs);
        int last = paragraphAt(to);
        for (int i = paragraphAt(from); i <= last; i++) {
            now.set(i, change.of(now.get(i), start(i)));
        }
        return withParagraphs(now);
    }

    /** What's in front of each paragraph: 1. or a bullet, or nothing. */
    public List<String> marks() {
        Marks.Counter numbers = new Marks.Counter();
        return paragraphs.stream().map(each -> each.format().list()).map(item -> item == null ? "" : Marks.text(item, numbers.next(item))).toList();
    }

    /** Whether it's only text, so that a plain text file keeps all of it. */
    public boolean plain() {
        return page.equals(PageSetup.A4) && paragraphs.stream().allMatch(each -> each.style() == Style.NORMAL
                && each.format().equals(ParaFormat.USUAL) && each.runs().stream().allMatch(run -> run instanceof Run.Text && run.format().equals(CharFormat.PLAIN)));
    }

    @Override
    public boolean equals(Object other) {
        return this == other || other instanceof Doc doc && page.equals(doc.page) && styles.equals(doc.styles) && paragraphs.equals(doc.paragraphs);
    }

    @Override
    public int hashCode() {
        return 31 * page.hashCode() + paragraphs.hashCode();
    }

    @Override
    public String toString() {
        return paragraphs.size() + " paragraphs, " + length() + " long";
    }
}
