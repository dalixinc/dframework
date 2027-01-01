package com.dframework.towers;

import com.dframework.learning.Fraction;
import com.dframework.learning.NumberLine;
import com.dframework.learning.Practice.Verdict;
import com.dframework.learning.Shapes;
import com.dframework.learning.Shapes.Box;
import com.dframework.relativity.Pen;
import com.dframework.relativity.Pen.Ink;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Part 3: multiplying fractions, as part of a part of one whole, and negative numbers, as turning round on the number line. */
public final class BeyondBoard extends TowersBoard {

    /** The biggest bottom of a fraction. */
    static final int PIECES = 6;
    /** How many wholes there's room for, each way. */
    static final int WHOLES = 2;
    /** How far the first number goes from 0, and how far the second does. */
    static final int TIMES = 3;
    static final int NUMBER = 4;

    /** The first number's top and bottom, then the second's. */
    private final int[] sides = new int[4];
    private int chosen;
    private int times;
    private int number;

    private double left;
    private double top;
    private double across;
    private double down;
    private final Box[] numbers = new Box[4];
    private NumberLine line;
    private int firstRow;
    private double rowHeight;
    private boolean held;

    BeyondBoard() {
        super(3, "part", "turn", "pattern");
        reset();
    }

    @Override
    protected void start() {
        set("sides", "1 2 1 3".split(" "));
        set("times", "-3 -2".split(" "));
        chosen = 0;
        held = false;
    }

    @Override
    protected void set(String what, String[] with) {
        switch (what) {
            case "sides" -> System.arraycopy(whole(with), 0, sides, 0, sides.length);
            case "times" -> {
                times = Integer.parseInt(with[0]);
                number = Integer.parseInt(with[1]);
            }
            default -> throw new IllegalArgumentException(what);
        }
    }

    // ---- what there is ----------------------------------------------------------------------

    Fraction first() {
        return Fraction.of(sides[0], sides[1]);
    }

    Fraction second() {
        return Fraction.of(sides[2], sides[3]);
    }

    private void tops(int one, int two) {
        sides[0] = within(0, one, WHOLES * sides[1]);
        sides[2] = within(0, two, WHOLES * sides[3]);
        changed();
    }

    /** Changes the chosen number. A new bottom keeps the top, unless there isn't room for that many. */
    private void change(int by) {
        if (chosen % 2 == 1) {
            sides[chosen] = within(1, sides[chosen] + by, PIECES);
            by = 0;
        }
        tops(sides[0] + (chosen == 0 ? by : 0), sides[2] + (chosen == 2 ? by : 0));
    }

    private void turnPicture() {
        int[] was = sides.clone();
        for (int i = 0; i < 4; i++) {
            sides[i] = was[(i + 2) % 4];
        }
        changed();
    }

    void multiply(int one, int two) {
        times = within(-TIMES, one, TIMES);
        number = within(-NUMBER, two, NUMBER);
        changed();
    }

    @Override
    protected Verdict judge(String kind, String[] wanted) {
        return switch (kind) {
            // 2/4 is as good as 1/2.
            case "sides" -> verdict(first().equals(read(wanted[0])) && second().equals(read(wanted[1])), WORDS.say("your sides", sides()));
            case "makes" -> {
                boolean small = first().compareTo(Fraction.of(1)) < 0 && second().compareTo(Fraction.of(1)) < 0;
                Fraction product = first().times(second());
                yield verdict(small && product.equals(read(wanted[0])), product.equals(read(wanted[0])) ? WORDS.say("your product size") : WORDS.say("your product", product));
            }
            case "negatives" -> verdict(times < 0 && number < 0 && times * number == Integer.parseInt(wanted[0]), WORDS.say("your turn", product(times)));
            default -> throw new IllegalArgumentException(kind);
        };
    }

    private static Fraction read(String number) {
        return Fraction.read(number).orElseThrow();
    }

    // ---- in words ---------------------------------------------------------------------------

    /** As it's shown: 2/4 stays 2/4, but a bottom of 1 needn't be said. */
    private static String written(int top, int bottom) {
        return bottom == 1 ? String.valueOf(top) : top + "/" + bottom;
    }

    private String sides() {
        return written(sides[0], sides[1]) + " × " + written(sides[2], sides[3]);
    }

    /** Such as "−3 × −2 = 6". */
    private String product(int by) {
        return signed(by) + " × " + signed(number) + " = " + signed(by * number);
    }

    @Override
    protected void say(List<Line> lines) {
        switch (view()) {
            case "part" -> sayPart(lines);
            case "turn" -> sayTurn(lines);
            default -> {
                lines.add(strong(product(times)));
                int by = Math.abs(number);
                lines.add(number == 0 ? plain("pattern same") : plain(number < 0 ? "pattern more" : "pattern less", signed(number), by));
                lines.add(signs());
            }
        }
    }

    private void sayPart(List<Line> lines) {
        int pieces = sides[1] * sides[3];
        int coloured = sides[0] * sides[2];
        String raw = written(coloured, pieces);
        String least = Fraction.of(coloured, pieces).toString();
        lines.add(strong(sides() + " = " + raw + (least.equals(raw) ? "" : " = " + least)));
        lines.add(plain("pieces", pieces, count("pieces is", coloured)));
        String other = written(sides[2], sides[3]);
        if (sides[1] == 1 && sides[0] > 1 && sides[2] > 0) {
            lines.add(plain("again", sides(), String.join(" + ", Collections.nCopies(sides[0], other))));
        }
        int size = first().compareTo(Fraction.of(1));
        if (coloured == 0) {
            lines.add(plain("part none"));
        } else {
            lines.add(size == 0 ? plain("part same", other) : plain(size < 0 ? "part smaller" : "part bigger", other, written(sides[0], sides[1])));
        }
        lines.add(plain("changing", WORDS.say("number " + (chosen + 1))));
    }

    private void sayTurn(List<Line> lines) {
        lines.add(strong(product(times)));
        int many = Math.abs(times);
        if (many == 0) {
            lines.add(plain("turn none"));
        } else if (number == 0) {
            lines.add(plain("turn nowhere"));
        } else {
            lines.add(plain("turn steps", count("steps", many), signed(number), signed(many * number)));
            if (times < 0) {
                lines.add(plain("turn then", signed(times * number)));
            }
        }
        lines.add(signs());
    }

    private Line signs() {
        return plain("signs " + (times * number == 0 ? 0 : 1 + (times < 0 ? 1 : 0) + (number < 0 ? 1 : 0)));
    }

    @Override
    protected List<Command> more() {
        return switch (view()) {
            case "part" -> List.of(button("turn round", this::turnPicture), button("next number", () -> chosen = (chosen + 1) % 4),
                    button("fewer", () -> change(-1)), button("more", () -> change(1)));
            case "turn" -> List.of(button("turn sign", () -> multiply(-times, number)),
                    button("less times", () -> multiply(times - 1, number)), button("more times", () -> multiply(times + 1, number)),
                    button("less number", () -> multiply(times, number - 1)), button("more number", () -> multiply(times, number + 1)));
            default -> List.of(button("less number", () -> multiply(times, number - 1)), button("more number", () -> multiply(times, number + 1)));
        };
    }

    // ---- the picture ------------------------------------------------------------------------

    @Override
    protected void draw(Pen pen, double width, double height) {
        switch (view()) {
            case "part" -> drawPart(pen, width, height);
            case "turn" -> drawTurn(pen, width, height);
            default -> drawPattern(pen, width, height);
        }
    }

    private void drawPart(Pen pen, double width, double height) {
        double text = pen.lineHeight();
        double digits = pen.textWidth("36", true) + 10;
        double signs = pen.textWidth(" × ", true);
        double sum = 3 * digits + 2 * signs;
        left = pen.textWidth("12/6", true) + 10;
        top = text + 6;
        across = (width - left - sum - 24) / WHOLES;
        down = (height - top - 9) / WHOLES;
        double wide = across * sides[2] / sides[3];
        double high = down * sides[0] / sides[1];

        pen.ink(Ink.ACCENT_FILL);
        pen.polygon(new double[] {left, left + wide, left + wide, left}, new double[] {top, top, top + high, top + high}, true);
        // The pieces of one whole, and of anything coloured beyond it.
        pen.ink(Ink.MUTED);
        double farAcross = Math.max(across, wide);
        double farDown = Math.max(down, high);
        for (int i = 1; i < WHOLES * sides[1]; i++) {
            double y = top + down * i / sides[1];
            if (y < top + farDown - 0.5) {
                pen.line(left, y, left + farAcross, y, 1, false);
            }
        }
        for (int i = 1; i < WHOLES * sides[3]; i++) {
            double x = left + across * i / sides[3];
            if (x < left + farAcross - 0.5) {
                pen.line(x, top, x, top + farDown, 1, false);
            }
        }
        pen.ink(Ink.TEXT);
        pen.polyline(new double[] {left, left + across, left + across, left, left}, new double[] {top, top, top + down, top + down, top}, 4);
        if (high <= down && text + 6 < down) {
            pen.text(WORDS.say("whole"), left, top + down + 6 + pen.ascent(), false);
        }
        pen.ink(Ink.ACCENT);
        pen.polyline(new double[] {left, left + wide, left + wide, left, left}, new double[] {top, top, top + high, top + high, top}, Shapes.THICK);
        pen.ink(Ink.TEXT);
        Shapes.label(pen, written(sides[2], sides[3]), left + wide / 2, 2 + pen.ascent(), width, true);
        String tall = written(sides[0], sides[1]);
        pen.text(tall, left - 6 - pen.textWidth(tall, true), top + Math.max(0, (high - text) / 2) + pen.ascent(), true);
        MultiplyBoard.handle(pen, left + wide, top + high);

        // The same thing in numbers, where each can be chosen.
        double x = width - sum - 2;
        double y = Math.max(text + 2, height / 2 - 1);
        fraction(pen, x, y, digits, sides[0], sides[1], 0);
        between(pen, " × ", x + digits, y);
        fraction(pen, x + digits + signs, y, digits, sides[2], sides[3], 2);
        between(pen, " = ", x + 2 * digits + signs, y);
        fraction(pen, x + 2 * (digits + signs), y, digits, sides[0] * sides[2], sides[1] * sides[3], -1);
    }

    /** A fraction with its line at {@code y}. The chosen number has a box round it. */
    private void fraction(Pen pen, double x, double y, double wide, int over, int under, int which) {
        double text = pen.lineHeight();
        pen.ink(Ink.TEXT);
        pen.line(x + 2, y, x + wide - 2, y, 2, false);
        for (int i = 0; i < 2; i++) {
            Box box = new Box(x, i == 0 ? y - text - 2 : y + 2, wide, text);
            String name = String.valueOf(i == 0 ? over : under);
            pen.text(name, x + (wide - pen.textWidth(name, true)) / 2, box.y() + pen.ascent(), true);
            if (which >= 0) {
                numbers[which + i] = box;
                if (which + i == chosen) {
                    double right = x + wide - 1;
                    double low = box.y() + text;
                    pen.ink(Ink.ACCENT);
                    pen.polyline(new double[] {x + 1, right, right, x + 1, x + 1}, new double[] {box.y(), box.y(), low, low, box.y()}, 2.5);
                    pen.ink(Ink.TEXT);
                }
            }
        }
    }

    private static void between(Pen pen, String sign, double x, double y) {
        pen.text(sign, x, y - pen.lineHeight() / 2 + pen.ascent(), true);
    }

    private void drawTurn(Pen pen, double width, double height) {
        int most = TIMES * NUMBER;
        double text = pen.lineHeight();
        double axis = height - text - 12;
        line = new NumberLine(Fraction.of(-most), Fraction.of(most), 20, width - 20);
        double step = x(1) - x(0);
        pen.ink(Ink.TEXT);
        pen.line(4, axis, width - 4, axis, Shapes.THICK, false);
        Shapes.arrow(pen, width - 2, axis, 1);
        Shapes.arrow(pen, 2, axis, -1);
        int end = times * number;
        int before = Math.abs(times) * number;
        for (int i = -most; i <= most; i++) {
            pen.line(x(i), axis - 5, x(i), axis + 5, i == 0 ? 4 : 2, false);
            // Every fourth has its number if there's room, and the ones that matter always do.
            boolean marked = i == end || i == before;
            boolean clear = Math.abs(i - end) * step > pen.textWidth("−12", true) && Math.abs(i - before) * step > pen.textWidth("−12", true);
            if (marked || clear && i % 4 == 0) {
                String name = signed(i);
                pen.text(name, x(i) - pen.textWidth(name, marked) / 2, axis + 9 + pen.ascent(), marked);
            }
        }
        double room = axis - 12;
        double rise = Math.min(room * 0.4, Math.max(12, Math.abs(number) * step * 0.5));
        for (int i = 0; i < Math.abs(times) && number != 0; i++) {
            if (times < 0) {
                pen.ink(Ink.TEXT);
                Shapes.hop(pen, x(i * number), x((i + 1) * number), axis - 8, rise, true);
            }
            pen.ink(Ink.ACCENT);
            int way = times < 0 ? -number : number;
            Shapes.hop(pen, x(i * way), x((i + 1) * way), axis - 8, rise, false);
        }
        if (times < 0 && number != 0) {
            swing(pen, x(before), x(end), axis - 10, room * 0.96);
        }
        pen.ink(Ink.TEXT);
        pen.oval(x(0) - 5, axis - 5, 10, 10, true);
        pen.ink(Ink.ACCENT);
        pen.oval(x(number) - 6, axis - 6, 12, 12, true);
        Shapes.ring(pen, x(end), axis, 9, 1, 0, List.of());
    }

    /** Turning round, as a big curve from one side of 0 to the other, with an arrowhead where it ends. */
    private static void swing(Pen pen, double from, double to, double y, double high) {
        double[] xs = new double[25];
        double[] ys = new double[25];
        for (int i = 0; i <= 24; i++) {
            double angle = Math.PI * i / 24;
            xs[i] = (from + to) / 2 - (to - from) / 2 * Math.cos(angle);
            ys[i] = y - high * Math.sin(angle);
        }
        pen.ink(Ink.TEXT);
        pen.polyline(xs, ys, 2);
        double way = to > from ? 1 : -1;
        pen.polygon(new double[] {to, to - 6, to + 6}, new double[] {y + 2, y - 9, y - 9}, true);
        pen.polygon(new double[] {(from + to) / 2 + way * 7, (from + to) / 2 - way * 4, (from + to) / 2 - way * 4},
                new double[] {y - high, y - high - 1.5, y - high + 6}, true);
    }

    private double x(int at) {
        return line.x(Fraction.of(at));
    }

    private void drawPattern(Pen pen, double width, double height) {
        rowHeight = Math.max(pen.lineHeight() + 3, height / (2 * TIMES + 1));
        int fit = Math.max(1, Math.min(2 * TIMES + 1, (int) (height / rowHeight + 0.01)));
        // Rows go from 3 down to -3. If they don't all fit, the chosen one is kept in the middle.
        firstRow = within(0, TIMES - times - fit / 2, 2 * TIMES + 1 - fit);
        double sums = width * 0.12;
        double more = sums + pen.textWidth("−3 × −4 = −12", true) + 30;
        for (int i = 0; i < fit; i++) {
            int by = TIMES - firstRow - i;
            double y = i * rowHeight;
            if (by == times) {
                pen.ink(Ink.ACCENT_FILL);
                pen.polygon(new double[] {4, width - 4, width - 4, 4}, new double[] {y + 1, y + 1, y + rowHeight - 1, y + rowHeight - 1}, true);
                pen.ink(Ink.ACCENT);
                pen.polyline(new double[] {4, width - 4, width - 4, 4, 4}, new double[] {y + 1, y + 1, y + rowHeight - 1, y + rowHeight - 1, y + 1}, 2.5);
            }
            double baseline = y + (rowHeight - pen.lineHeight()) / 2 + pen.ascent();
            pen.ink(Ink.TEXT);
            pen.text(product(by), sums, baseline, by == times);
            if (by < TIMES) {
                pen.ink(Ink.MUTED);
                pen.text(number == 0 ? WORDS.say("no change") : WORDS.say(number < 0 ? "more than" : "less than", Math.abs(number)), more, baseline, false);
            }
        }
    }

    // ---- the mouse and the keys -------------------------------------------------------------

    @Override
    protected void down(double x, double y) {
        held = false;
        switch (view()) {
            case "part" -> {
                for (int i = 0; i < 4; i++) {
                    if (numbers[i] != null && numbers[i].has(x, y)) {
                        chosen = i;
                        return;
                    }
                }
                held = across > 0 && x < left + WHOLES * across + 12;
                move(x, y);
            }
            case "turn" -> {
                held = line != null;
                move(x, y);
            }
            default -> {
                if (rowHeight > 0) {
                    multiply(TIMES - firstRow - (int) Math.floor(y / rowHeight), number);
                }
            }
        }
    }

    @Override
    protected void move(double x, double y) {
        if (!held) {
            return;
        }
        if (view().equals("part")) {
            tops((int) Math.round((y - top) / down * sides[1]), (int) Math.round((x - left) / across * sides[3]));
        } else if (view().equals("turn")) {
            multiply(times, line.nearest(x, Fraction.of(1)).top().intValue());
        }
    }

    @Override
    protected void up() {
        held = false;
    }

    @Override
    protected void tap(Key key) {
        switch (view()) {
            case "part" -> {
                switch (key) {
                    case LEFT -> chosen = (chosen + 3) % 4;
                    case RIGHT -> chosen = (chosen + 1) % 4;
                    case UP -> change(1);
                    case DOWN -> change(-1);
                    default -> turnPicture();
                }
            }
            case "turn" -> {
                switch (key) {
                    case LEFT -> multiply(times, number - 1);
                    case RIGHT -> multiply(times, number + 1);
                    case UP -> multiply(times + 1, number);
                    case DOWN -> multiply(times - 1, number);
                    default -> multiply(-times, number);
                }
            }
            default -> {
                switch (key) {
                    case LEFT -> multiply(times, number - 1);
                    case RIGHT -> multiply(times, number + 1);
                    case UP -> multiply(times + 1, number);
                    case DOWN -> multiply(times - 1, number);
                    default -> { }
                }
            }
        }
    }

    // ---- for the tests

    double[] corner(Fraction tall, Fraction wide) {
        return new double[] {left + across * wide.roughly(), top + down * tall.roughly()};
    }

    double at(int where) {
        return x(where);
    }

    int[] shown() {
        int[] all = Arrays.copyOf(sides, 6);
        all[4] = times;
        all[5] = number;
        return all;
    }

    void sides(int one, int oneBottom, int two, int twoBottom) {
        set("sides", new String[] {"" + one, "" + oneBottom, "" + two, "" + twoBottom});
        changed();
    }
}
