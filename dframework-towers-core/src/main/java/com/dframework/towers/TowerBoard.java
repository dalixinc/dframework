package com.dframework.towers;

import com.dframework.learning.Practice.Verdict;
import com.dframework.learning.Shapes;
import com.dframework.relativity.Pen;
import com.dframework.relativity.Pen.Ink;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;

/** Part 5: towers of powers, worked out from the top down, and every digit of what they come to. */
public final class TowerBoard extends TowersBoard {

    /** The highest tower of each number, from 1. The highest of 2s and up is too big to write. */
    static final int[] HIGHEST = {0, 6, 6, 4, 4, 4};
    /** Nothing bigger than this is used as a power, since what it makes would be too big to write. */
    private static final BigInteger LIMIT = BigInteger.valueOf(65536);
    /** A number with more digits than this is described, and not written. */
    private static final int SHORT = 20;
    private static final int GROUP = 10;

    private int number;
    private int height;
    /** How many times the top two have been worked out. */
    private int worked;
    /** The first digit that's showing, from 0. */
    private int from;

    /** What each tower of this number comes to, from 1 high: null if it's too big. */
    private final List<BigInteger> values = new ArrayList<>();
    private int valuesOf;
    private String digits = "";

    private double topX;
    private double topY;
    /** How many digits there's room for. */
    private int page;
    private double barX;
    private double barHeight;
    private boolean held;

    TowerBoard() {
        super(5, "tower", "digits");
        reset();
    }

    @Override
    protected void start() {
        number = 2;
        height = 3;
        worked = 0;
        from = 0;
        held = false;
        workOut();
    }

    @Override
    protected void set(String what, String[] with) {
        switch (what) {
            case "tower" -> {
                number = Integer.parseInt(with[0]);
                height = Integer.parseInt(with[1]);
                workOut();
            }
            case "worked" -> worked = height - 1;
            default -> throw new IllegalArgumentException(what);
        }
    }

    // ---- what there is ----------------------------------------------------------------------

    void build(int of, int high) {
        number = within(1, of, HIGHEST.length - 1);
        height = within(1, high, HIGHEST[number]);
        worked = 0;
        from = 0;
        workOut();
        changed();
    }

    private void workOut() {
        if (valuesOf != number) {
            valuesOf = number;
            values.clear();
            BigInteger value = BigInteger.valueOf(number);
            for (int i = 0; i < HIGHEST[number]; i++) {
                values.add(value);
                value = value == null || value.compareTo(LIMIT) > 0 ? null : BigInteger.valueOf(number).pow(value.intValue());
            }
        }
        BigInteger all = values.get(height - 1);
        digits = all == null ? "" : all.toString();
    }

    private boolean finished() {
        return worked == height - 1;
    }

    /** Works out the top two, or if there's only one left, starts again. */
    private void work() {
        worked = finished() ? 0 : worked + 1;
        changed();
    }

    private void turnTo(int digit) {
        from = within(0, digit, Math.max(0, digits.length() - page()));
    }

    private int page() {
        return page > 0 ? page : 100;
    }

    @Override
    protected Verdict judge(String kind, String[] wanted) {
        int[] want = whole(wanted);
        return verdict(number == want[0] && height == want[1], WORDS.say("your tower", WORDS.say("tower", number, height)));
    }

    // ---- in words ---------------------------------------------------------------------------

    /** The number itself if it's short enough, or how long it is. */
    private static String named(BigInteger value) {
        if (value == null) {
            return WORDS.say("too big");
        }
        int long_ = value.toString().length();
        return long_ > SHORT ? WORDS.say("has digits", commas(BigInteger.valueOf(long_))) : commas(value);
    }

    /** Such as "2⁴", or in words if the power is too long to write small. */
    private String power(BigInteger by) {
        return by.compareTo(LIMIT) > 0 ? WORDS.say("to the power", number, named(by)) : number + raised(by);
    }

    /** What it would be if it were worked out from the bottom up. */
    private BigInteger fromBottom() {
        BigInteger value = BigInteger.valueOf(number);
        for (int i = 1; i < height; i++) {
            value = value.pow(number);
        }
        return value;
    }

    @Override
    protected void say(List<Line> lines) {
        String tower = WORDS.say("tower", number, height);
        BigInteger all = values.get(height - 1);
        if (view().equals("digits")) {
            lines.add(strong(tower));
            if (all == null) {
                lines.add(plain("too big why", power(values.get(height - 2))));
            } else {
                lines.add(digits.length() == 1 ? plain("digits one") : plain("digits all", commas(BigInteger.valueOf(digits.length()))));
                lines.add(plain("digits from", commas(BigInteger.valueOf(from + 1))));
            }
            return;
        }
        lines.add(strong(tower + (finished() && digits.length() <= SHORT && all != null ? " = " + commas(all) : "")));
        List<String> done = new ArrayList<>();
        for (int i = 0; i < worked; i++) {
            BigInteger value = values.get(i + 1);
            String power = power(values.get(i));
            done.add(value == null ? WORDS.say("is too big", power)
                    : value.toString().length() > SHORT ? WORDS.say("is long", power, named(value)) : power + " = " + commas(value));
        }
        if (!done.isEmpty()) {
            lines.add(plain("from the top", String.join(", ", done)));
        }
        if (!finished()) {
            lines.add(plain("work next", power(values.get(worked))));
        } else if (height == 1) {
            lines.add(plain("one high"));
        } else if (number == 1) {
            lines.add(plain("all ones"));
        } else if (height > 2) {
            BigInteger wrong = fromBottom();
            lines.add(wrong.equals(all) ? plain("bottom same", commas(wrong)) : plain("bottom other", named(wrong)));
        }
    }

    @Override
    protected List<Command> more() {
        if (view().equals("digits")) {
            return List.of(button("first digits", () -> turnTo(0)), button("page back", () -> turnTo(from - page())),
                    button("page on", () -> turnTo(from + page())), button("last digits", () -> turnTo(digits.length())));
        }
        return List.of(button("work out", this::work),
                button("less of", () -> build(number - 1, height)), button("more of", () -> build(number + 1, height)),
                button("less high", () -> build(number, height - 1)), button("more high", () -> build(number, height + 1)));
    }

    // ---- the picture ------------------------------------------------------------------------

    @Override
    protected void draw(Pen pen, double width, double high) {
        if (view().equals("digits")) {
            drawDigits(pen, width, high);
        } else {
            drawTower(pen, width, high);
        }
    }

    /** Each number is higher than the one before it, and to the right, as powers are written. The two at the top are ready to work out. */
    private void drawTower(Pen pen, double width, double high) {
        double box = Math.max(pen.lineHeight() + 4, Math.min(38, (high - 6) / height - 4));
        // Always room for this tower before anything in it was worked out, so it comes down as it's worked out.
        double rise = height == 1 ? 0 : Math.min(box + 4, (high - box - 6) / (height - 1));
        int left = height - worked;
        double x = 4;
        double wide = 42;
        for (int i = 0; i < left; i++) {
            boolean top = i == left - 1;
            String name = top ? named(values.get(worked)) : String.valueOf(number);
            double size = top ? Math.max(wide, pen.textWidth(name, true) + 14) : wide;
            double y = high - box - 3 - i * rise;
            if (i >= left - 2) {
                pen.ink(Ink.ACCENT_FILL);
                pen.polygon(new double[] {x, x + size, x + size, x}, new double[] {y, y, y + box, y + box}, true);
                pen.ink(Ink.ACCENT);
            } else {
                pen.ink(Ink.MUTED);
            }
            pen.polyline(new double[] {x, x + size, x + size, x, x}, new double[] {y, y, y + box, y + box, y}, i >= left - 2 ? Shapes.THICK : 1.5);
            pen.ink(Ink.TEXT);
            pen.text(name, x + (size - pen.textWidth(name, true)) / 2, y + (box - pen.lineHeight()) / 2 + pen.ascent(), true);
            topX = x - (i > 0 ? wide : 0);
            topY = y;
            x += size + 3;
        }
    }

    private void drawDigits(Pen pen, double width, double high) {
        pen.ink(Ink.TEXT);
        if (digits.isEmpty()) {
            double y = pen.ascent();
            for (String line : Shapes.wrap(pen, WORDS.say("too big picture"), width - 8, false)) {
                pen.text(line, 4, y, false);
                y += pen.lineHeight();
            }
            page = 0;
            return;
        }
        barX = width - 22;
        barHeight = high;
        int groups = Math.max(1, (int) (barX / pen.textWidth("0".repeat(GROUP) + " ", false)));
        int lines = Math.max(1, (int) (high / pen.lineHeight()));
        page = groups * GROUP * lines;
        for (int i = 0; i < lines; i++) {
            StringBuilder line = new StringBuilder();
            for (int j = 0; j < groups; j++) {
                int start = from + (i * groups + j) * GROUP;
                if (start < digits.length()) {
                    line.append(j > 0 ? " " : "").append(digits, start, Math.min(digits.length(), start + GROUP));
                }
            }
            if (!line.isEmpty()) {
                pen.text(line.toString(), 4, i * pen.lineHeight() + pen.ascent(), false);
            }
        }
        if (digits.length() > page) {
            pen.ink(Ink.MUTED);
            pen.line(width - 10, 8, width - 10, high - 8, 2, false);
            MultiplyBoard.handle(pen, width - 10, 8 + (high - 16) * Math.min(1, from / (double) (digits.length() - page)));
        }
    }

    // ---- the mouse and the keys -------------------------------------------------------------

    @Override
    protected void down(double x, double y) {
        if (view().equals("digits")) {
            held = x >= barX && page > 0;
            move(x, y);
        } else if (x >= topX && y <= topY + 60) {
            work();
        }
    }

    @Override
    protected void move(double x, double y) {
        if (held && view().equals("digits")) {
            turnTo((int) Math.round((y - 8) / Math.max(1, barHeight - 16) * (digits.length() - page())));
        }
    }

    @Override
    protected void up() {
        held = false;
    }

    @Override
    protected void tap(Key key) {
        boolean reading = view().equals("digits");
        switch (key) {
            case LEFT -> {
                if (reading) {
                    turnTo(0);
                } else {
                    build(number - 1, height);
                }
            }
            case RIGHT -> {
                if (reading) {
                    turnTo(digits.length());
                } else {
                    build(number + 1, height);
                }
            }
            case UP -> {
                if (reading) {
                    turnTo(from - page());
                } else {
                    build(number, height + 1);
                }
            }
            case DOWN -> {
                if (reading) {
                    turnTo(from + page());
                } else {
                    build(number, height - 1);
                }
            }
            default -> {
                if (reading) {
                    turnTo(from + page() >= digits.length() ? 0 : from + page());
                } else {
                    work();
                }
            }
        }
    }

    // ---- for the tests

    double[] top() {
        return new double[] {topX + 4, topY + 6};
    }

    String digits() {
        return digits;
    }

    int[] shown() {
        return new int[] {number, height, worked, from, page};
    }
}
