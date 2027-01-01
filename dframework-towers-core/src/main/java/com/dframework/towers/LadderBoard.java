package com.dframework.towers;

import com.dframework.learning.Practice.Verdict;
import com.dframework.relativity.Pen;
import com.dframework.relativity.Pen.Ink;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Part 6: every operation so far as the steps of a ladder, in Donald Knuth's arrows, and how each one unfolds into the one below. */
public final class LadderBoard extends TowersBoard {

    /** The top step that's shown, and the biggest first and second numbers. */
    static final int STEPS = 5;
    static final int FIRST = 3;
    static final int SECOND = 4;
    private static final String[] SIGNS = {"", " + ", " × ", " ↑ ", " ↑↑ ", " ↑↑↑ "};

    private int first;
    private int second;
    private int step;
    /** How many lines of the unfolding are showing. */
    private int open;
    private final Rows rows = new Rows();

    LadderBoard() {
        super(6, "ladder", "unfold");
        reset();
    }

    @Override
    protected void start() {
        first = 2;
        second = 3;
        step = 1;
        open = 1;
    }

    @Override
    protected void set(String what, String[] with) {
        int[] to = whole(with);
        switch (what) {
            case "numbers" -> {
                first = to[0];
                second = to[1];
            }
            case "step" -> step = to[0];
            default -> throw new IllegalArgumentException(what);
        }
    }

    // ---- what there is ----------------------------------------------------------------------

    void climb(int one, int two, int to) {
        first = within(1, one, FIRST);
        second = within(1, two, SECOND);
        step = within(1, to, STEPS);
        open = 1;
        changed();
    }

    /** What a step makes of two numbers, or null if that's too big to write. */
    static BigInteger value(int step, int one, BigInteger two) {
        BigInteger of = BigInteger.valueOf(one);
        if (step == 1) {
            return of.add(two);
        }
        if (step == 2) {
            return of.multiply(two);
        }
        if (one == 1) {
            return BigInteger.ONE;
        }
        if (two.compareTo(BigInteger.valueOf(step == 3 ? 64 : 6)) > 0) {
            return null;
        }
        if (step == 3) {
            return of.pow(two.intValue());
        }
        BigInteger value = of;
        for (int i = 1; i < two.intValue() && value != null; i++) {
            value = value(step - 1, one, value);
        }
        return value;
    }

    private BigInteger value(int which) {
        return value(which, first, BigInteger.valueOf(second));
    }

    /** Every line of the unfolding: the sum, then the step below again and again, then that worked out from the right. */
    List<String> unfolding() {
        List<String> lines = new ArrayList<>();
        lines.add(sum(step));
        if (step == 1) {
            lines.add("= " + first + " + " + String.join(" + ", Collections.nCopies(second, "1")));
            lines.add("= " + value(1));
            return lines;
        }
        BigInteger right = BigInteger.valueOf(first);
        for (int left = second - 1; left >= 0 && right != null; left--) {
            lines.add("= " + nest(left, commas(right)));
            right = left == 0 ? right : value(step - 1, first, right);
        }
        if (right == null) {
            lines.add("= " + WORDS.say("too big"));
        }
        return lines;
    }

    /** The step below, with this many of the first number before what's been worked out so far. */
    private String nest(int many, String right) {
        String text = right;
        for (int i = 0; i < many; i++) {
            text = first + SIGNS[step - 1] + (i == 0 ? text : "(" + text + ")");
        }
        return text;
    }

    private void unfold() {
        open = open >= unfolding().size() ? 1 : open + 1;
        changed();
    }

    @Override
    protected Verdict judge(String kind, String[] wanted) {
        int[] want = whole(wanted);
        String shown = WORDS.say("your step", equation(step));
        return switch (kind) {
            case "climb" -> verdict(first == want[0] && second == want[1] && step == want[2], shown);
            case "reach" -> verdict(step == want[1] && BigInteger.valueOf(want[0]).equals(value(step)), shown);
            default -> throw new IllegalArgumentException(kind);
        };
    }

    // ---- in words ---------------------------------------------------------------------------

    private String sum(int which) {
        return first + SIGNS[which] + second;
    }

    private String equation(int which) {
        BigInteger value = value(which);
        return sum(which) + " = " + (value == null ? WORDS.say("too big") : commas(value));
    }

    @Override
    protected void say(List<Line> lines) {
        lines.add(strong(view().equals("unfold") && open < unfolding().size() ? sum(step) : equation(step)));
        lines.add(plain("step is", step, WORDS.say("step name " + step)));
        if (step == 1) {
            lines.add(plain("count on", first, count("further", second)));
        } else if (second == 1) {
            lines.add(plain("only one", first));
        } else {
            lines.add(plain("step below", second, first, SIGNS[step - 1].strip()));
        }
        if (value(step) == null) {
            BigInteger height = value(step, first, BigInteger.valueOf(second - 1));
            String name = step == 4 ? "big power" : "big tower";
            lines.add(height == null ? plain("big beyond", first, first + SIGNS[step] + (second - 1)) : plain(name, first, commas(height)));
        } else if (first == 2 && second == 2) {
            lines.add(plain("always four"));
        }
    }

    @Override
    protected List<Command> more() {
        List<Command> more = new ArrayList<>();
        if (view().equals("unfold")) {
            more.add(button("unfold", this::unfold));
        }
        more.add(button("step up", () -> climb(first, second, step == STEPS ? 1 : step + 1)));
        more.add(button("less times", () -> climb(first - 1, second, step)));
        more.add(button("more times", () -> climb(first + 1, second, step)));
        more.add(button("less number", () -> climb(first, second - 1, step)));
        more.add(button("more number", () -> climb(first, second + 1, step)));
        return more;
    }

    // ---- the picture ------------------------------------------------------------------------

    @Override
    protected void draw(Pen pen, double width, double height) {
        if (view().equals("ladder")) {
            // The top line says that there are always more.
            rows.draw(pen, width, height, STEPS + 1, STEPS + 1 - step, 14, 30 + pen.textWidth("3 ↑↑ 3 = 7,625,597,484,987", true),
                    row -> row == 0 ? WORDS.say("for ever") : equation(STEPS + 1 - row), row -> row == 0 ? "" : WORDS.say("step name " + (STEPS + 1 - row)));
            return;
        }
        List<String> lines = unfolding();
        // Always room for the longest, so a line never moves once it's there.
        double high = Math.min(pen.lineHeight() * 1.8, height / (SECOND + 1));
        pen.ink(Ink.TEXT);
        for (int i = 0; i < Math.min(open, lines.size()); i++) {
            pen.text(lines.get(i), i == 0 ? 12 + pen.textWidth("= ", true) : 12, i * high + (high - pen.lineHeight()) / 2 + pen.ascent(), i == Math.min(open, lines.size()) - 1);
        }
    }

    // ---- the mouse and the keys -------------------------------------------------------------

    @Override
    protected void down(double x, double y) {
        if (view().equals("unfold")) {
            unfold();
        } else if (rows.drawn()) {
            climb(first, second, STEPS + 1 - rows.at(y));
        }
    }

    @Override
    protected void move(double x, double y) {
    }

    @Override
    protected void up() {
    }

    @Override
    protected void tap(Key key) {
        switch (key) {
            case LEFT -> climb(first, second - 1, step);
            case RIGHT -> climb(first, second + 1, step);
            case UP -> climb(first, second, step + 1);
            case DOWN -> climb(first, second, step - 1);
            default -> {
                if (view().equals("unfold")) {
                    unfold();
                } else {
                    climb(first == FIRST ? 1 : first + 1, second, step);
                }
            }
        }
    }

    int[] shown() {
        return new int[] {first, second, step, open};
    }
}
