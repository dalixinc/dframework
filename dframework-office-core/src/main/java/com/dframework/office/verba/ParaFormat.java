package com.dframework.office.verba;

/**
 * How a paragraph is set out. Every measurement is in points.
 *
 * @param before  the space above it
 * @param after   the space below it
 * @param left    how far in from the margin it starts
 * @param right   how far in from the right margin it ends
 * @param first   how much further in its first line starts. In a list it's less than nothing, and the mark goes there
 * @param list    its place in a list, or null
 * @param newPage whether it starts a page
 */
public record ParaFormat(Align align, Spacing spacing, double before, double after, double left, double right, double first,
        ListItem list, boolean newPage) {

    public enum Align { LEFT, CENTRE, RIGHT, JUSTIFIED }

    /** How a {@link Spacing} is measured. */
    public enum Rule { TIMES, AT_LEAST, EXACTLY }

    /** How far apart lines are: a number of times their usual height, or in points. */
    public record Spacing(Rule rule, double amount) {

        public static final Spacing SINGLE = new Spacing(Rule.TIMES, 1);

        public Spacing {
            amount = rule == Rule.TIMES ? Math.round(Math.clamp(amount, 0.1, 20) * 240) / 240.0 : points(amount, 0, MOST);
        }

        public static Spacing times(double amount) {
            return new Spacing(Rule.TIMES, amount);
        }
    }

    /** How a list counts. */
    public enum Count { BULLET, DECIMAL, LOWER_LETTER, UPPER_LETTER, LOWER_ROMAN, UPPER_ROMAN }

    /** What's in front of each item: 1. or (a), or a bullet. */
    public record Mark(Count count, String before, String after, int start) {

        public static final Mark BULLET = new Mark(Count.BULLET, "", "", 1);
        public static final Mark NUMBER = new Mark(Count.DECIMAL, "", ".", 1);

        public Mark {
            if (count == Count.BULLET) {
                before = "";
                after = "";
                start = 1;
            }
            before = before.substring(0, Math.min(before.length(), 8));
            after = after.substring(0, Math.min(after.length(), 8));
            start = Math.clamp(start, 0, 30_000);
        }
    }

    /**
     * A place in a list.
     *
     * @param list  which one. Two lists beside each other count separately
     * @param level how deep, from 0
     */
    public record ListItem(int list, int level, Mark mark) {

        public static final int DEEPEST = 8;

        public ListItem {
            level = Math.clamp(level, 0, DEEPEST);
        }
    }

    /** The largest measurement, which is more than any page. */
    static final double MOST = 1500;
    /** How far in each level of a list is, and how far back from that its mark is. */
    public static final double STEP = 36;
    public static final double HANG = 18;

    public static final ParaFormat PLAIN = new ParaFormat(Align.LEFT, Spacing.SINGLE, 0, 0, 0, 0, 0, null, false);
    /** A new document's. */
    public static final ParaFormat USUAL = PLAIN.withSpacing(Spacing.times(1.15)).withAround(0, Styles.USUAL.look(Style.NORMAL).after());

    public ParaFormat {
        before = points(before, 0, MOST);
        after = points(after, 0, MOST);
        left = points(left, 0, MOST);
        right = points(right, 0, MOST);
        first = points(first, -left, MOST);
    }

    /** Files keep twentieths of a point. */
    static double points(double value, double least, double most) {
        return Math.round(Math.clamp(value, least, most) * 20) / 20.0;
    }

    public ParaFormat withAlign(Align now) {
        return new ParaFormat(now, spacing, before, after, left, right, first, list, newPage);
    }

    public ParaFormat withSpacing(Spacing now) {
        return new ParaFormat(align, now, before, after, left, right, first, list, newPage);
    }

    public ParaFormat withAround(double above, double below) {
        return new ParaFormat(align, spacing, above, below, left, right, first, list, newPage);
    }

    public ParaFormat withIndents(double newLeft, double newRight, double newFirst) {
        return new ParaFormat(align, spacing, before, after, newLeft, newRight, newFirst, list, newPage);
    }

    public ParaFormat withNewPage(boolean now) {
        return new ParaFormat(align, spacing, before, after, left, right, first, list, now);
    }

    /** In a list, set in as far as its level is, or in none and back at the margin. */
    public ParaFormat inList(ListItem now) {
        return new ParaFormat(align, spacing, before, after, now == null ? 0 : STEP * (now.level() + 1), right, now == null ? 0 : -HANG,
                now, newPage);
    }

    ParaFormat withList(ListItem now) {
        return new ParaFormat(align, spacing, before, after, left, right, first, now, newPage);
    }
}
