package com.dframework.sets;

import com.dframework.learning.Exercise;
import com.dframework.learning.Fraction;
import com.dframework.learning.NumberLine;
import com.dframework.learning.Practice.Verdict;
import com.dframework.relativity.Pen;
import com.dframework.relativity.Pen.Ink;
import com.dframework.sets.NumberMap.Kind;
import com.dframework.sets.Shapes.Box;
import java.util.ArrayList;
import java.util.List;

/** Part 3: walks along a line of numbers, which run out until zero and the negative numbers are there. */
public final class CountBoard extends Board {

    static final int LEAST = -6;
    static final int MOST = 10;

    /** How many of the numbers there are: 1 for the counting numbers, 2 with zero, and 3 for the integers. */
    private int numbers;
    private int start;
    private int end;
    private Kind chosen;

    private final NumberMap map = new NumberMap();
    private NumberLine line;
    private double split;
    /** Which end is being dragged: 1 for the start, 2 for the end, or 0. */
    private int held;

    CountBoard() {
        super(3);
        reset();
    }

    @Override
    void arrange(String setup) {
        numbers = 3;
        start = 1;
        end = 1;
        chosen = null;
        held = 0;
        for (String each : setup.split("\\|")) {
            String[] words = each.strip().split(" ");
            switch (words[0]) {
                case "numbers" -> numbers = Integer.parseInt(words[1]);
                case "walk" -> {
                    start = Integer.parseInt(words[1]);
                    end = start + Integer.parseInt(words[2]);
                }
                case "map" -> chosen = Kind.valueOf(words[1].toUpperCase(java.util.Locale.ROOT));
                default -> throw new IllegalArgumentException(setup);
            }
        }
    }

    private int least() {
        return numbers == 1 ? 1 : numbers == 2 ? 0 : LEAST;
    }

    /** Whether there's such a number yet. */
    boolean exists(int number) {
        return number >= least();
    }

    int start() {
        return start;
    }

    int end() {
        return end;
    }

    void walk(int from, int to) {
        start = Math.max(least(), Math.min(MOST, from));
        end = Math.max(LEAST, Math.min(MOST, to));
        changed();
    }

    private void use(int which) {
        numbers = which;
        if (which < 3 && chosen == Kind.INTEGERS) {
            chosen = null;
        }
        walk(start, end);
    }

    @Override
    Verdict judge(Exercise exercise) {
        String[] wanted = exercise.wanted().split(" ");
        boolean right = switch (exercise.kind()) {
            case "walk" -> start == Integer.parseInt(wanted[0]) && end - start == Integer.parseInt(wanted[1]);
            // An answer that only zero gives: it starts at a counting number, and lands on 0.
            case "zero" -> start >= 1 && end == 0;
            default -> throw new IllegalArgumentException(exercise.answer());
        };
        return right ? Verdict.RIGHT : Verdict.wrong(WORDS.say("your walk", sum()));
    }

    @Override
    public List<Command> commands() {
        List<Command> commands = new ArrayList<>();
        for (int i = 1; i <= 3; i++) {
            int which = i;
            commands.add(new Command(WORDS.say("numbers " + i), WORDS.say("numbers help"), numbers == i, () -> use(which)));
        }
        commands.add(new Command(WORDS.say("step left"), WORDS.say("step help"), false, () -> walk(start, end - 1)));
        commands.add(new Command(WORDS.say("step right"), WORDS.say("step help"), false, () -> walk(start, end + 1)));
        return commands;
    }

    static String signed(int number) {
        return Fraction.of(number).toString();
    }

    /** Such as "3 − 5". */
    private String sum() {
        return signed(start) + (end < start ? " − " + (start - end) : " + " + (end - start));
    }

    @Override
    List<Line> lines() {
        List<Line> lines = new ArrayList<>();
        int steps = Math.abs(end - start);
        lines.add(new Line(sum() + " = " + (exists(end) ? signed(end) : "?"), true));
        lines.add(new Line(steps == 0 ? WORDS.say("walk none", signed(start))
                : WORDS.say((steps == 1 ? "walk one " : "walk ") + (end < start ? "left" : "right"), signed(start), steps), false));
        lines.add(new Line(exists(end) ? WORDS.say(end > 0 ? "lands natural" : end == 0 ? "lands zero" : "lands negative", signed(end))
                : WORDS.say("lands nowhere " + numbers), false));
        if (chosen != null) {
            lines.add(new Line(WORDS.say("about " + chosen.key(), chosen.sign), false));
        }
        return lines;
    }

    // ---- the picture ------------------------------------------------------------------------

    @Override
    public void paint(Pen pen, double width, double height) {
        double high = pen.lineHeight();
        split = Math.max(high * 3.4, height * 0.5);
        double axis = split - high - 10;
        line = new NumberLine(Fraction.of(LEAST), Fraction.of(MOST), 16, width - 16);
        double step = (width - 32) / (MOST - LEAST);

        // The line itself, which stops where the numbers do, and goes on past the last one.
        double first = x(least());
        pen.ink(Ink.TEXT);
        pen.line(numbers == 3 ? 4 : first, axis, width - 4, axis, Shapes.THICK, false);
        arrow(pen, width - 2, axis, 1);
        if (numbers == 3) {
            arrow(pen, 2, axis, -1);
        }
        boolean every = pen.textWidth(signed(LEAST), true) + 4 < step;
        for (int i = LEAST; i <= MOST; i++) {
            if (exists(i)) {
                pen.ink(Ink.TEXT);
                pen.line(x(i), axis - 6, x(i), axis + 6, 2.5, false);
                boolean marked = i == start || i == end;
                if (every || marked || i % 2 == 0) {
                    String name = signed(i);
                    pen.text(name, x(i) - pen.textWidth(name, marked) / 2, axis + 9 + pen.ascent(), marked);
                }
            }
        }
        hops(pen, axis, Math.min(axis - 8, Math.max(step * 1.3, 16)));
        // The start is filled in, and the end is a ring, so they can be told apart without colour.
        pen.ink(Ink.ACCENT);
        pen.oval(x(start) - 7, axis - 7, 14, 14, true);
        Shapes.ring(pen, x(end), axis, 9, exists(end) ? 1 : 20, exists(end) ? 0 : 20, List.of());
        if (!exists(end)) {
            pen.ink(Ink.TEXT);
            pen.text("?", x(end) - pen.textWidth("?", true) / 2, axis + 9 + pen.ascent(), true);
        }

        map.draw(pen, new Box(1, split + 4, width - 2, height - split - 6), numbers == 3 ? Kind.INTEGERS : Kind.NATURALS,
                exists(end) ? Fraction.of(end) : null, chosen);
    }

    private double x(int number) {
        return line.x(Fraction.of(number));
    }

    static void arrow(Pen pen, double x, double y, int way) {
        pen.polygon(new double[] {x, x - way * 9, x - way * 9}, new double[] {y, y - 6, y + 6}, true);
    }

    /** One hop for each step. A hop to where there's no number is broken. */
    private void hops(Pen pen, double axis, double high) {
        int way = end < start ? -1 : 1;
        pen.ink(Ink.ACCENT);
        for (int at = start; at != end; at += way) {
            double from = x(at);
            double to = x(at + way);
            double[] xs = new double[13];
            double[] ys = new double[13];
            for (int i = 0; i <= 12; i++) {
                double angle = Math.PI * i / 12;
                xs[i] = (from + to) / 2 - (to - from) / 2 * Math.cos(angle);
                ys[i] = axis - 8 - (high - 8) * Math.sin(angle);
            }
            if (exists(at + way)) {
                pen.polyline(xs, ys, 2.5);
            } else {
                for (int i = 0; i < 12; i += 2) {
                    pen.line(xs[i], ys[i], xs[i + 1], ys[i + 1], 2.5, false);
                }
            }
        }
    }

    private int nearest(double x) {
        return line.nearest(x, Fraction.of(1)).top().intValue();
    }

    @Override
    public void press(double x, double y) {
        held = 0;
        if (line == null) {
            return;
        }
        if (y > split) {
            Kind kind = map.at(x, y);
            chosen = kind == chosen ? null : kind;
        } else if (start != end && Math.abs(x - x(start)) < 11) {
            held = 1;
        } else {
            held = 2;
            walk(start, nearest(x));
        }
    }

    @Override
    public void drag(double x, double y) {
        if (held == 1) {
            walk(nearest(x), end);
        } else if (held == 2) {
            walk(start, nearest(x));
        }
    }

    @Override
    public void release(double x, double y) {
        held = 0;
    }

    @Override
    public void key(Key key) {
        switch (key) {
            case LEFT -> walk(start, end - 1);
            case RIGHT -> walk(start, end + 1);
            case UP -> walk(start + 1, end);
            case DOWN -> walk(start - 1, end);
            case MOVE -> use(numbers % 3 + 1);
            case COLOUR -> chosen = chosen == null ? Kind.NATURALS : chosen == Kind.NATURALS && numbers == 3 ? Kind.INTEGERS : null;
        }
    }

    // ---- for the tests

    double[] at(int number) {
        return new double[] {x(number), split - 30};
    }
}
