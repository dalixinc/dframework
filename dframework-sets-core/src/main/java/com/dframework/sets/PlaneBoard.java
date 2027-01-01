package com.dframework.sets;

import com.dframework.learning.Fraction;
import com.dframework.learning.Practice.Verdict;
import com.dframework.learning.Shapes;
import com.dframework.relativity.Pen;
import com.dframework.relativity.Pen.Ink;
import com.dframework.sets.NumberMap.Kind;
import java.util.List;

/** Part 7: complex numbers as points on a plane, and what adding and multiplying do to them. */
public final class PlaneBoard extends ViewBoard {

    /** A complex number whose two parts are whole. */
    record Point(int re, int im) {

        Point plus(Point other) {
            return new Point(re + other.re, im + other.im);
        }

        Point times(Point other) {
            return new Point(re * other.re - im * other.im, re * other.im + im * other.re);
        }

        boolean real() {
            return im == 0;
        }

        /** Such as 3 − 2i. */
        @Override
        public String toString() {
            String part = (Math.abs(im) == 1 ? "" : String.valueOf(Math.abs(im))) + "i";
            return im == 0 ? Fraction.of(re).toString() : re == 0 ? (im < 0 ? "−" : "") + part : Fraction.of(re) + (im < 0 ? " − " : " + ") + part;
        }

        /** In brackets, if it needs them to be multiplied. */
        String inside() {
            return re != 0 && im != 0 || re < 0 || re == 0 && im < 0 ? "(" + this + ")" : toString();
        }

        /** Its distance from 0, exactly. */
        String length() {
            int square = re * re + im * im;
            List<Equation.Solution> solutions = new Equation(1, 0, -square).solutions();
            return solutions.get(solutions.size() - 1).name();
        }
    }

    static final int EDGE = 4;
    private static final Point I = new Point(0, 1);

    private Point z;
    private Point w;
    private boolean second;
    /** Where the point was before it was last turned, and how many quarter turns that was. */
    private Point before;
    private int quarters;

    private boolean held;
    private double cx;
    private double cy;
    private double unit;

    PlaneBoard() {
        super(7, "point", "add", "times", "map");
        sorts(Kind.NATURALS, Kind.INTEGERS, Kind.RATIONALS, Kind.REALS, Kind.COMPLEX);
        reset();
    }

    @Override
    protected void start() {
        z = new Point(3, 2);
        w = I;
        second = false;
        before = null;
        held = false;
    }

    @Override
    void setOwn(String what, String[] with) {
        switch (what) {
            case "z" -> z = new Point(whole(with)[0], whole(with)[1]);
            case "w" -> w = new Point(whole(with)[0], whole(with)[1]);
            case "turn" -> turn(Integer.parseInt(with[0]));
            default -> throw new IllegalArgumentException(what);
        }
    }

    Point z() {
        return z;
    }

    Point w() {
        return w;
    }

    private boolean two() {
        return !view().equals("point");
    }

    private Point result() {
        return view().equals("add") ? z.plus(w) : z.times(w);
    }

    void turn(int how) {
        before = z;
        quarters = how;
        for (int i = 0; i < how; i++) {
            z = z.times(I);
        }
        changed();
    }

    /** Moves the chosen point, as far as the edge. */
    void go(int re, int im) {
        Point to = new Point(Math.max(-EDGE, Math.min(EDGE, re)), Math.max(-EDGE, Math.min(EDGE, im)));
        Point from = two() && second ? w : z;
        if (to.equals(from)) {
            return;
        }
        if (two() && second) {
            w = to;
        } else {
            z = to;
        }
        before = null;
        changed();
    }

    void pick(boolean other) {
        second = other;
    }

    @Override
    protected Verdict judge(String kind, String[] wanted) {
        return switch (kind) {
            case "at" -> verdict(z.equals(new Point(whole(wanted)[0], whole(wanted)[1])), WORDS.say("your z", z));
            case "square" -> verdict(z.times(z).equals(new Point(whole(wanted)[0], whole(wanted)[1])), WORDS.say("your square", z, z.times(z)));
            case "product" -> verdict(!z.real() && !w.real() && z.times(w).real(),
                    z.real() || w.real() ? WORDS.say("your real", z.real() ? z : w) : WORDS.say("your product", z.times(w)));
            default -> throw new IllegalArgumentException(kind);
        };
    }

    @Override
    List<Command> moreOwn() {
        return two() ? List.of(button("swap", () -> pick(!second))) : List.of(button("times i", () -> turn(1)), button("times minus", () -> turn(2)));
    }

    @Override
    protected void say(List<Line> lines) {
        if (!two()) {
            lines.add(strong(before == null ? "z = " + z : before.inside() + " × " + (quarters == 1 ? "i" : "(−1)") + " = " + z));
            if (before != null) {
                lines.add(before.equals(z) ? plain("turned none") : plain("turned " + quarters));
            }
            lines.add(z.real() ? plain("point real", z) : z.re() == 0 ? plain("point imaginary", z)
                    : plain("point both", Fraction.of(z.re()), Fraction.of(z.im())));
            lines.add(plain("point length", z.length()));
            return;
        }
        boolean add = view().equals("add");
        lines.add(strong((add ? "(" + z + ") + (" + w + ")" : z.inside() + " × " + w.inside()) + " = " + result()));
        lines.add(new Line("z = " + z + ", w = " + w, false));
        if (add) {
            lines.add(plain("adding"));
        } else if (Math.abs(w.re()) + Math.abs(w.im()) == 1) {
            lines.add(plain("by " + (w.im() == 1 ? "i" : w.im() == -1 ? "minus i" : w.re() == 1 ? "one" : "minus one")));
        } else if (w.re() == 0 && w.im() == 0) {
            lines.add(plain("by nothing"));
        } else {
            lines.add(plain("by other", w.length()));
        }
        if (!seen(result())) {
            lines.add(plain("off the picture", result()));
        }
    }

    // ---- the picture ------------------------------------------------------------------------

    private boolean seen(Point point) {
        return Math.abs(point.im()) <= EDGE && (unit == 0 || Math.abs(point.re()) * unit <= cx - 8);
    }

    private double x(double re) {
        return cx + unit * re;
    }

    private double y(double im) {
        return cy - unit * im;
    }

    @Override
    protected void draw(Pen pen, double width, double height) {
        unit = Math.min(height / 9.2, width / 9.6);
        cx = width / 2;
        cy = height / 2;
        int across = (int) ((cx - 8) / unit);
        pen.ink(Ink.GRID);
        for (int i = -across; i <= across; i++) {
            pen.line(x(i), y(EDGE), x(i), y(-EDGE), 1, false);
        }
        for (int i = -EDGE; i <= EDGE; i++) {
            pen.line(x(-across), y(i), x(across), y(i), 1, false);
        }
        pen.ink(Ink.TEXT);
        pen.line(4, cy, width - 4, cy, Shapes.THICK, false);
        pen.line(cx, y(EDGE) - 4, cx, y(-EDGE) + 4, Shapes.THICK, false);
        pen.ink(Ink.MUTED);
        for (int i = -EDGE; i <= EDGE; i += 2) {
            if (i != 0) {
                Shapes.label(pen, Fraction.of(i).toString(), x(i), cy + 3 + pen.ascent(), width, false);
                String name = new Point(0, i).toString();
                pen.text(name, cx - pen.textWidth(name, false) - 6, Math.min(height - 3, Math.max(pen.ascent() + 1, y(i) + pen.ascent() / 2)), false);
            }
        }
        if (two()) {
            Point result = result();
            if (view().equals("add")) {
                pen.ink(Ink.MUTED);
                shaft(pen, z, result, width, true);
                shaft(pen, w, result, width, true);
            }
            arrow(pen, result, width, false);
            arrow(pen, z, width, true);
            arrow(pen, w, width, true);
            name(pen, z.equals(w) ? "z, w" : "z", z, width, height, !second);
            if (!z.equals(w)) {
                name(pen, "w", w, width, height, second);
            }
            if (seen(result) && !result.equals(z) && !result.equals(w)) {
                name(pen, view().equals("add") ? "z + w" : "z × w", result, width, height, true);
            }
            return;
        }
        if (before != null && !before.equals(z)) {
            pen.ink(Ink.MUTED);
            shaft(pen, new Point(0, 0), before, width, true);
            arc(pen);
        } else {
            // How far along, and how far up.
            pen.ink(Ink.ACCENT);
            pen.line(cx, cy, x(z.re()), cy, 4, false);
            pen.line(x(z.re()), cy, x(z.re()), y(z.im()), 2.5, true);
        }
        arrow(pen, z, width, true);
        name(pen, z.toString(), z, width, height, true);
    }

    /** The quarter turns, from where the point was. */
    private void arc(Pen pen) {
        double radius = Math.hypot(before.re(), before.im());
        double start = Math.atan2(before.im(), before.re());
        int steps = 12 * quarters;
        pen.ink(Ink.ACCENT);
        double[] xs = new double[steps + 1];
        double[] ys = new double[steps + 1];
        for (int i = 0; i <= steps; i++) {
            double angle = start + Math.PI / 2 * quarters * i / steps;
            xs[i] = x(radius * Math.cos(angle));
            ys[i] = y(radius * Math.sin(angle));
        }
        for (int i = 0; i < steps; i++) {
            // Not where a long one goes past the edge between two places inside it.
            if (Math.min(ys[i], ys[i + 1]) > 2 && Math.max(ys[i], ys[i + 1]) < 2 * cy - 2) {
                pen.line(xs[i], ys[i], xs[i + 1], ys[i + 1], 2.5, i % 2 == 0);
            }
        }
    }

    /** From one point to another, stopping at the edge of the picture. */
    private double shaft(Pen pen, Point from, Point to, double width, boolean dashed) {
        double fx = x(from.re());
        double fy = y(from.im());
        double dx = x(to.re()) - fx;
        double dy = y(to.im()) - fy;
        double far = 1;
        if (dx != 0) {
            far = Math.min(far, ((dx > 0 ? width - 4 : 4) - fx) / dx);
        }
        if (dy != 0) {
            far = Math.min(far, ((dy > 0 ? 2 * cy - 4 : 4) - fy) / dy);
        }
        pen.line(fx, fy, fx + dx * far, fy + dy * far, dashed ? 2 : Shapes.THICK, dashed);
        return far;
    }

    private void arrow(Pen pen, Point to, double width, boolean solid) {
        pen.ink(Ink.ACCENT);
        shaft(pen, new Point(0, 0), to, width, false);
        if (seen(to)) {
            if (solid) {
                pen.oval(x(to.re()) - 7, y(to.im()) - 7, 14, 14, true);
            } else {
                Shapes.ring(pen, x(to.re()), y(to.im()), 10, 1, 0, List.of());
            }
        }
    }

    private void name(Pen pen, String name, Point where, double width, double height, boolean bold) {
        double wide = pen.textWidth(name, bold);
        double px = where.re() < 0 ? x(where.re()) - wide - 12 : x(where.re()) + 12;
        double py = where.im() < 0 ? y(where.im()) + pen.ascent() + 6 : y(where.im()) - 8;
        pen.ink(Ink.TEXT);
        pen.text(name, Math.max(2, Math.min(width - wide - 2, px)), Math.max(pen.ascent() + 1, Math.min(height - 4, py)), bold);
    }

    @Override
    protected void down(double x, double y) {
        if (unit == 0) {
            return;
        }
        held = true;
        if (two()) {
            second = Math.hypot(x - x(w.re()), y - y(w.im())) < Math.hypot(x - x(z.re()), y - y(z.im()));
        }
        move(x, y);
    }

    @Override
    protected void move(double x, double y) {
        if (held) {
            go((int) Math.round((x - cx) / unit), (int) Math.round((cy - y) / unit));
        }
    }

    @Override
    protected void up() {
        held = false;
    }

    @Override
    protected void tap(Key key) {
        Point now = two() && second ? w : z;
        switch (key) {
            case LEFT -> go(now.re() - 1, now.im());
            case RIGHT -> go(now.re() + 1, now.im());
            case UP -> go(now.re(), now.im() + 1);
            case DOWN -> go(now.re(), now.im() - 1);
            default -> {
                if (two()) {
                    pick(!second);
                } else {
                    turn(1);
                }
            }
        }
    }

    // ---- for the tests

    double[] at(int re, int im) {
        return new double[] {x(re), y(im)};
    }
}
