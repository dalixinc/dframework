package com.dframework.towers;

import com.dframework.learning.Practice.Verdict;
import com.dframework.learning.Shapes;
import com.dframework.learning.Shapes.Box;
import com.dframework.relativity.Pen;
import com.dframework.relativity.Pen.Ink;
import java.math.BigInteger;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/** Part 4: powers, as dots copied again and again, as two powers put together, and as a list that goes down to the power 0. */
public final class PowerBoard extends TowersBoard {

    /** The highest power there's room for, for each number from 0. Any of them can be swapped round. */
    static final int[] HIGHEST = {6, 6, 6, 4, 3, 2, 2};
    /** The biggest number, and the highest power in the list. */
    static final int BIGGEST = 6;
    static final int LISTED = 5;
    /** The highest of two powers to be put together. */
    static final int JOINED = 4;

    private int number;
    private int power;
    private int base;
    private int first;
    private int second;

    private final Rows rows = new Rows();
    private double stop;
    private double stopsTop;
    private double slot;
    private double secondLeft;
    /** What's being dragged: 1 for the stops or the first power, 2 for the second, or 0. */
    private int held;

    PowerBoard() {
        super(4, "grow", "join", "list");
        reset();
    }

    @Override
    protected void start() {
        number = 2;
        power = 3;
        base = 2;
        first = 3;
        second = 2;
        held = 0;
    }

    @Override
    protected void set(String what, String[] with) {
        int[] to = whole(with);
        switch (what) {
            case "power" -> {
                number = to[0];
                power = to[1];
            }
            case "join" -> {
                base = to[0];
                first = to[1];
                second = to[2];
            }
            default -> throw new IllegalArgumentException(what);
        }
    }

    // ---- what there is ----------------------------------------------------------------------

    void raise(int to, int by) {
        boolean list = view().equals("list");
        int next = within(list ? 1 : 0, to, BIGGEST);
        int up = within(0, by, list ? LISTED : HIGHEST[next]);
        // 0 to the power 0 is left to How it works.
        if (next > 0 || up > 0) {
            number = next;
            power = up;
        }
        changed();
    }

    /** The list goes further than there's room for in dots, and the dots have 0, which the list hasn't. */
    private int number() {
        return view().equals("list") ? Math.max(1, number) : number;
    }

    private int power() {
        return view().equals("list") ? Math.min(LISTED, power) : Math.min(HIGHEST[number], power);
    }

    void join(int of, int one, int two) {
        base = within(2, of, BIGGEST);
        first = within(0, one, JOINED);
        second = within(0, two, JOINED);
        changed();
    }

    private void nextBase() {
        join(base == BIGGEST ? 2 : base + 1, first, second);
    }

    static BigInteger value(int number, int power) {
        return BigInteger.valueOf(number).pow(power);
    }

    @Override
    protected Verdict judge(String kind, String[] wanted) {
        int[] want = whole(wanted);
        String shown = WORDS.say("your power", written(number(), power()) + " = " + value(number(), power()));
        return switch (kind) {
            case "power" -> verdict(number() == want[0] && power() == want[1], shown);
            // This many, but not as a power of this number.
            case "another" -> verdict(value(number(), power()).intValue() == want[0] && number() != want[1], shown);
            case "joined" -> verdict(base == want[1] && first > 0 && second > 0 && value(base, first + second).intValue() == want[0],
                    WORDS.say("your power", joined() + " = " + commas(value(base, first + second))));
            default -> throw new IllegalArgumentException(kind);
        };
    }

    // ---- in words ---------------------------------------------------------------------------

    private static String written(int number, int power) {
        return number + raised(power);
    }

    private String joined() {
        return written(base, first) + " × " + written(base, second);
    }

    private static String times(int number, int many) {
        return String.join(" × ", Collections.nCopies(many, String.valueOf(number)));
    }

    @Override
    protected void say(List<Line> lines) {
        if (view().equals("join")) {
            int all = first + second;
            lines.add(strong(joined() + " = " + written(base, all)));
            lines.add(plain("join count", WORDS.say("lots " + first, base), WORDS.say("lots " + second, base), WORDS.say("lots " + all, base)));
            lines.add(plain("join is", value(base, first), commas(value(base, second)), commas(value(base, all))));
            if (first == 0 || second == 0) {
                lines.add(plain("join nothing", written(base, 0)));
            }
            return;
        }
        int of = number();
        int to = power();
        String value = commas(value(of, to));
        lines.add(strong(written(of, to) + (to > 1 ? " = " + times(of, to) : "") + " = " + value));
        if (to == 0) {
            lines.add(plain("power none", of));
        } else {
            lines.add(plain("power start", of, WORDS.say("power times " + to),
                    IntStream.rangeClosed(0, to).mapToObj(i -> commas(value(of, i))).collect(Collectors.joining(", "))));
        }
        if (view().equals("list")) {
            lines.add(plain("list up", of));
        } else if (of != to) {
            boolean same = value(of, to).equals(value(to, of));
            lines.add(plain(same ? "swap same" : "swap other", written(to, of) + " = " + value(to, of)));
        }
    }

    @Override
    protected List<Command> more() {
        return switch (view()) {
            case "join" -> List.of(button("next base", this::nextBase),
                    button("less power one", () -> join(base, first - 1, second)), button("more power one", () -> join(base, first + 1, second)),
                    button("less power two", () -> join(base, first, second - 1)), button("more power two", () -> join(base, first, second + 1)));
            case "grow" -> List.of(button("swap", () -> raise(power(), number())),
                    button("less big", () -> raise(number() - 1, power())), button("more big", () -> raise(number() + 1, power())),
                    button("less small", () -> raise(number(), power() - 1)), button("more small", () -> raise(number(), power() + 1)));
            default -> List.of(button("less big", () -> raise(number() - 1, power())), button("more big", () -> raise(number() + 1, power())),
                    button("less small", () -> raise(number(), power() - 1)), button("more small", () -> raise(number(), power() + 1)));
        };
    }

    // ---- the picture ------------------------------------------------------------------------

    @Override
    protected void draw(Pen pen, double width, double height) {
        switch (view()) {
            case "grow" -> drawGrow(pen, width, height);
            case "join" -> drawJoin(pen, width, height);
            default -> {
                double text = width * 0.12;
                rows.draw(pen, width, height, LISTED + 1, LISTED - power(), text, text + pen.textWidth("6⁵ = 7,776", true) + 30,
                        row -> written(number(), LISTED - row) + " = " + commas(value(number(), LISTED - row)),
                        row -> row == LISTED ? WORDS.say("list start") : number() + " × " + commas(value(number(), LISTED - row - 1)));
            }
        }
    }

    private void drawGrow(Pen pen, double width, double height) {
        int of = number();
        int to = power();
        double tall = pen.lineHeight() + 6;
        stopsTop = height - tall - 3;
        drawDots(pen, of, to, width - 8, stopsTop - 10);

        // Every stop on the way from 1, to press or drag along.
        int stops = HIGHEST[of] + 1;
        stop = Math.min(72, (width - 8) / stops);
        for (int i = of == 0 ? 1 : 0; i < stops; i++) {
            double x = 4 + i * stop;
            if (i > 0) {
                pen.ink(Ink.MUTED);
                Shapes.arrow(pen, x - 1, stopsTop + tall / 2, 1);
            }
            Shapes.token(pen, new Box(x + 2, stopsTop, stop - 16, tall), String.valueOf(value(of, i)), i == to);
        }
    }

    /** Each time it's multiplied, everything so far is copied: first across, then down, then across again. */
    private static void drawDots(Pen pen, int of, int to, double width, double height) {
        int many = value(of, to).intValue();
        if (many == 0) {
            return;
        }
        double[] gaps = {0.3, 0.3, 0.9, 0.9, 1.8, 1.8};
        double[] size = {1, 1};
        double[] strides = new double[to];
        double[] piece = {1, 1};
        for (int i = 0; i < to; i++) {
            piece = size.clone();
            strides[i] = size[i % 2] + gaps[i];
            size[i % 2] += (of - 1) * strides[i];
        }
        double unit = Math.min(36, Math.min(width / (size[0] + 0.6), height / (size[1] + 0.6)));
        double left = 4 + unit * 0.3;
        double top = 2 + unit * 0.3;
        // A line round each of the last copies.
        if (to > 1) {
            pen.ink(Ink.MUTED);
            for (int i = 0; i < of; i++) {
                double x = left + unit * (to % 2 == 1 ? i * strides[to - 1] : 0) - unit * 0.14;
                double y = top + unit * (to % 2 == 0 ? i * strides[to - 1] : 0) - unit * 0.14;
                double right = x + unit * (piece[0] + 0.28);
                double low = y + unit * (piece[1] + 0.28);
                pen.polyline(new double[] {x, right, right, x, x}, new double[] {y, y, low, low, y}, 1.5);
            }
        }
        pen.ink(Ink.ACCENT);
        for (int i = 0; i < many; i++) {
            double[] at = {0, 0};
            int left2 = i;
            for (int j = 0; j < to; j++) {
                at[j % 2] += left2 % of * strides[j];
                left2 /= of;
            }
            pen.oval(left + at[0] * unit, top + at[1] * unit, unit, unit, true);
        }
    }

    private void drawJoin(Pen pen, double width, double height) {
        double text = pen.lineHeight();
        double sign = pen.textWidth(" × ", true);
        slot = Math.min(50, (width - 12 - sign) / (2 * JOINED));
        secondLeft = 4 + JOINED * slot + sign;
        double high = Math.max(text + 2, Math.min(36, (height - 2 * text - 16) / 2));
        double top = text + 4;
        int all = first + second;
        pen.ink(Ink.TEXT);
        pen.text(written(base, first), 6, pen.ascent(), true);
        pen.text(written(base, second), secondLeft + 2, pen.ascent(), true);
        pen.text(" × ", 4 + JOINED * slot, top + (high - text) / 2 + pen.ascent(), true);
        for (int i = 0; i < JOINED; i++) {
            chip(pen, 4 + i * slot, top, high, i < first ? 1 : 0);
            chip(pen, secondLeft + i * slot, top, high, i < second ? 2 : 0);
        }
        for (int i = 0; i < all; i++) {
            chip(pen, 4 + i * slot, top + high + 8, high, i < first ? 1 : 2);
        }
        pen.ink(Ink.TEXT);
        pen.text(written(base, all) + " = " + commas(value(base, all)), 6, top + 2 * high + 12 + pen.ascent(), true);
    }

    /** One of the numbers being multiplied: round for the first power, square for the second, and a line where there could be another. */
    private void chip(Pen pen, double x, double y, double high, int which) {
        double right = x + slot - 3;
        if (which == 0) {
            pen.ink(Ink.MUTED);
            pen.line(x + 8, y + high - 2, right - 8, y + high - 2, 2, false);
        } else if (which == 1) {
            Shapes.token(pen, new Box(x + 2, y, slot - 5, high), String.valueOf(base), true);
        } else {
            pen.ink(Ink.TEXT);
            pen.polyline(new double[] {x + 2, right, right, x + 2, x + 2}, new double[] {y, y, y + high, y + high, y}, 2.5);
            String name = String.valueOf(base);
            pen.text(name, x + 2 + (slot - 5 - pen.textWidth(name, true)) / 2, y + (high - pen.lineHeight()) / 2 + pen.ascent(), true);
        }
    }

    // ---- the mouse and the keys -------------------------------------------------------------

    @Override
    protected void down(double x, double y) {
        held = 0;
        switch (view()) {
            case "grow" -> held = stop > 0 && y > stopsTop - 4 ? 1 : 0;
            case "join" -> held = x < secondLeft - 4 ? 1 : 2;
            default -> {
                if (rows.drawn()) {
                    raise(number(), LISTED - rows.at(y));
                }
            }
        }
        move(x, y);
    }

    @Override
    protected void move(double x, double y) {
        if (held == 0 || view().equals("join") && slot <= 0) {
            return;
        }
        if (view().equals("grow")) {
            raise(number(), (int) Math.floor((x - 4) / stop));
        } else if (held == 1) {
            join(base, (int) Math.round((x - 4) / slot), second);
        } else {
            join(base, first, (int) Math.round((x - secondLeft) / slot));
        }
    }

    @Override
    protected void up() {
        held = 0;
    }

    @Override
    protected void tap(Key key) {
        switch (view()) {
            case "grow" -> {
                switch (key) {
                    case LEFT -> raise(number(), power() - 1);
                    case RIGHT -> raise(number(), power() + 1);
                    case UP -> raise(number() + 1, power());
                    case DOWN -> raise(number() - 1, power());
                    default -> raise(power(), number());
                }
            }
            case "join" -> {
                switch (key) {
                    case LEFT -> join(base, first - 1, second);
                    case RIGHT -> join(base, first + 1, second);
                    case UP -> join(base, first, second + 1);
                    case DOWN -> join(base, first, second - 1);
                    default -> nextBase();
                }
            }
            default -> {
                switch (key) {
                    case LEFT -> raise(number() - 1, power());
                    case RIGHT -> raise(number() + 1, power());
                    case UP -> raise(number(), power() + 1);
                    case DOWN -> raise(number(), power() - 1);
                    default -> { }
                }
            }
        }
    }

    // ---- for the tests

    double[] stop(int which) {
        return new double[] {4 + (which + 0.4) * stop, stopsTop + 8};
    }

    /** Where the end of the first or second power is, when it has this many. */
    double end(int which, int many) {
        return (which == 1 ? 4 : secondLeft) + many * slot;
    }

    int[] shown() {
        return new int[] {number(), power(), base, first, second};
    }
}
