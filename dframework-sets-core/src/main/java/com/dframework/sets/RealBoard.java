package com.dframework.sets;

import com.dframework.learning.Practice.Verdict;
import com.dframework.learning.Shapes;
import com.dframework.relativity.Pen;
import com.dframework.relativity.Pen.Ink;
import com.dframework.sets.NumberMap.Kind;
import java.util.List;

/** Part 5: the diagonal of a unit square, the hunt for a fraction that's as long, and the real numbers. */
public final class RealBoard extends ViewBoard {

    /** How many steps the diagonal takes to swing down to the line. */
    static final int DOWN = 9;
    static final int BIGGEST = 5741;

    private int swing;
    private int bottom;
    /** Whether the fraction above the square root of 2 is chosen, rather than the one below. */
    private boolean above;

    private boolean held;
    private double left;
    private double axis;
    private double unit;
    private double[] ends = new double[2];

    RealBoard() {
        super(5, "square", "hunt", "map");
        sorts(Kind.NATURALS, Kind.INTEGERS, Kind.RATIONALS, Kind.REALS);
        reset();
    }

    @Override
    protected void start() {
        swing = 0;
        held = false;
        hunt(5);
    }

    @Override
    void setOwn(String what, String[] with) {
        switch (what) {
            case "swing" -> swing = Integer.parseInt(with[0]);
            case "bottom" -> hunt(Integer.parseInt(with[0]));
            default -> throw new IllegalArgumentException(what);
        }
    }

    // ---- the hunt ---------------------------------------------------------------------------

    /** The biggest top whose square is less than twice the square of the bottom. */
    private static long below(long bottom) {
        long top = (long) Math.sqrt(2.0 * bottom * bottom);
        while (top * top > 2 * bottom * bottom) {
            top--;
        }
        while ((top + 1) * (top + 1) <= 2 * bottom * bottom) {
            top++;
        }
        return top;
    }

    /** Uses this bottom, with the top that gets nearest. */
    void hunt(int newBottom) {
        bottom = Math.max(1, Math.min(BIGGEST, newBottom));
        long twice = 2 * below(bottom) + 1;
        above = twice * twice < 8L * bottom * bottom;
    }

    long top() {
        return below(bottom) + (above ? 1 : 0);
    }

    int bottom() {
        return bottom;
    }

    /** How much the top's square is more than twice the bottom's. It's never 0. */
    long miss() {
        return top() * top() - 2L * bottom * bottom;
    }

    /** The next bottom that misses by only 1. */
    void closer() {
        int next = bottom;
        do {
            next++;
            if (next > BIGGEST) {
                return;
            }
            hunt(next);
        } while (Math.abs(miss()) != 1);
        changed();
    }

    private void use(int newBottom) {
        hunt(newBottom);
        changed();
    }

    private void swing(int to) {
        swing = Math.max(0, Math.min(DOWN, to));
        changed();
    }

    @Override
    protected Verdict judge(String kind, String[] wanted) {
        if (!kind.equals("hunt")) {
            throw new IllegalArgumentException(kind);
        }
        return verdict(Math.abs(miss()) == 1 && bottom > Integer.parseInt(wanted[0]), WORDS.say("your hunt", top() + "/" + bottom, Math.abs(miss())));
    }

    @Override
    List<Command> moreOwn() {
        return view().equals("square") ? List.of(button("swing up", () -> swing(swing - 1)), button("swing down", () -> swing(swing + 1)))
                : List.of(button("less bottom", () -> use(bottom - 1)), button("more bottom", () -> use(bottom + 1)), button("closer", this::closer));
    }

    @Override
    protected void say(List<Line> lines) {
        if (view().equals("square")) {
            lines.add(strong(WORDS.say(swing == DOWN ? "swung title" : "square title")));
            lines.add(plain("square area"));
            lines.add(plain(swing == DOWN ? "swung" : "square swing"));
            return;
        }
        long miss = miss();
        lines.add(strong(top() + "/" + bottom + (miss < 0 ? " < √2" : " > √2")));
        lines.add(plain("hunt squares", String.format("%,d", top()), String.format("%,d", top() * top()), String.format("%,d", bottom), String.format("%,d", 2L * bottom * bottom)));
        lines.add(plain(miss < 0 ? "hunt under" : "hunt over", String.format("%,d", Math.abs(miss))));
        if (Math.abs(miss) == 1) {
            lines.add(plain("hunt best"));
        }
    }

    // ---- the picture ------------------------------------------------------------------------

    @Override
    protected void draw(Pen pen, double width, double height) {
        if (view().equals("square")) {
            drawSquare(pen, width, height);
        } else {
            drawHunt(pen, width, height);
        }
    }

    private void drawSquare(Pen pen, double width, double height) {
        double high = pen.lineHeight();
        axis = height - high - 14;
        unit = Math.min((axis - 6) / 2, (width - 60) / 3.8);
        left = 12;
        double right = left + unit;
        double low = axis - unit;

        // The square of side 1, standing on the line.
        pen.ink(Ink.TEXT);
        pen.line(2, axis, left + unit * 1.7, axis, Shapes.THICK, false);
        pen.polyline(new double[] {left, left, right, right}, new double[] {axis, low, low, axis}, 2.5);
        for (int i = 0; i <= 1; i++) {
            pen.line(left + unit * i, axis - 6, left + unit * i, axis + 6, 2.5, false);
            Shapes.label(pen, String.valueOf(i), left + unit * i, axis + 9 + pen.ascent(), width, false);
        }
        // The diagonal, and the way it swings.
        double[] xs = new double[DOWN + 1];
        double[] ys = new double[DOWN + 1];
        for (int i = 0; i <= DOWN; i++) {
            double angle = Math.PI / 4 * (DOWN - i) / DOWN;
            xs[i] = left + unit * Math.sqrt(2) * Math.cos(angle);
            ys[i] = axis - unit * Math.sqrt(2) * Math.sin(angle);
        }
        pen.ink(Ink.MUTED);
        for (int i = 0; i < DOWN; i++) {
            pen.line(xs[i], ys[i], xs[i + 1], ys[i + 1], 1.5, true);
        }
        pen.ink(Ink.ACCENT);
        pen.line(left, axis, xs[swing], ys[swing], 4, false);
        pen.oval(xs[swing] - 7, ys[swing] - 7, 14, 14, true);
        if (swing == DOWN) {
            pen.ink(Ink.TEXT);
            Shapes.label(pen, "√2", xs[swing], axis + 9 + pen.ascent(), width, true);
        }

        // Four of the squares, and the one that their diagonals make.
        double x = left + unit * 1.8;
        double top = axis - 2 * unit;
        double[] tiltX = {x + unit, x + 2 * unit, x + unit, x, x + unit};
        double[] tiltY = {top, top + unit, axis, top + unit, top};
        pen.ink(Ink.ACCENT_FILL);
        pen.polygon(tiltX, tiltY, true);
        pen.ink(Ink.TEXT);
        for (int i = 0; i <= 2; i++) {
            pen.line(x + unit * i, top, x + unit * i, axis, 1.5, false);
            pen.line(x, top + unit * i, x + 2 * unit, top + unit * i, 1.5, false);
        }
        pen.ink(Ink.ACCENT);
        pen.polyline(tiltX, tiltY, 4);
    }

    private void drawHunt(Pen pen, double width, double height) {
        double high = pen.lineHeight();
        axis = height * 0.5;
        long below = below(bottom);
        // Half a step past each of the two fractions, so they're always this far apart.
        double from = 16;
        double step = (width - 32) / 2;
        ends = new double[] {from + step / 2, from + step * 1.5};
        double root = ends[0] + step * (bottom * Math.sqrt(2) - below);
        pen.ink(Ink.TEXT);
        pen.line(4, axis, width - 4, axis, Shapes.THICK, false);
        for (int i = 0; i < 2; i++) {
            boolean chosen = above == (i == 1);
            pen.ink(Ink.ACCENT);
            if (chosen) {
                pen.oval(ends[i] - 8, axis - 8, 16, 16, true);
            } else {
                Shapes.ring(pen, ends[i], axis, 8, 1, 0, List.of());
            }
            pen.ink(Ink.TEXT);
            Shapes.label(pen, below + i + "/" + bottom, ends[i], axis + 14 + pen.ascent(), width, chosen);
        }
        pen.ink(Ink.TEXT);
        pen.line(root, axis - high, root, axis + 9, 3, true);
        Shapes.label(pen, "√2", root, axis - high - 8, width, true);
        pen.ink(Ink.MUTED);
        Shapes.label(pen, WORDS.say("hunt marks", bottom), width / 2, height - 6, width, false);
    }

    @Override
    protected void down(double x, double y) {
        held = true;
        move(x, y);
    }

    @Override
    protected void move(double x, double y) {
        if (!held || unit == 0 && axis == 0) {
            return;
        }
        if (view().equals("square")) {
            double angle = Math.atan2(Math.max(0, axis - y), Math.max(1, x - left));
            swing(DOWN - (int) Math.round(angle / (Math.PI / 4) * DOWN));
        } else {
            side(Math.abs(x - ends[1]) < Math.abs(x - ends[0]));
        }
    }

    private void side(boolean now) {
        if (now != above) {
            above = now;
            changed();
        }
    }

    @Override
    protected void up() {
        held = false;
    }

    @Override
    protected void tap(Key key) {
        boolean square = view().equals("square");
        switch (key) {
            case LEFT, RIGHT -> {
                if (square) {
                    swing(swing + (key == Key.RIGHT ? 1 : -1));
                } else {
                    side(key == Key.RIGHT);
                }
            }
            case UP, DOWN -> {
                if (square) {
                    swing(swing + (key == Key.DOWN ? 1 : -1));
                } else {
                    use(bottom + (key == Key.UP ? 1 : -1));
                }
            }
            default -> {
                if (square) {
                    swing(swing == DOWN ? 0 : DOWN);
                } else {
                    closer();
                }
            }
        }
    }
}
