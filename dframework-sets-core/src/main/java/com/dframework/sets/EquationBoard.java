package com.dframework.sets;

import com.dframework.learning.Fraction;
import com.dframework.learning.NumberLine;
import com.dframework.learning.Practice.Verdict;
import com.dframework.learning.Shapes;
import com.dframework.relativity.Pen;
import com.dframework.relativity.Pen.Ink;
import com.dframework.sets.Equation.Solution;
import com.dframework.sets.NumberMap.Kind;
import java.util.Arrays;
import java.util.List;

/** Part 6: equations with whole numbers in them, the numbers that solve them, and the numbers that never do. */
public final class EquationBoard extends ViewBoard {

    static final int MOST = 30;
    private static final int EDGE = 5;
    private static final Fraction TENTH = Fraction.of(1, 10);

    private Equation equation;
    /** Where the point is: a number of tenths, unless it's on a solution. */
    private Fraction x;
    private int solution;

    private NumberLine line;
    private double axis;
    private boolean held;
    /** Where a ring was pressed, until it's dragged away from. */
    private double pressed = Double.NaN;

    EquationBoard() {
        super(6, "equation", "map");
        sorts(Kind.NATURALS, Kind.INTEGERS, Kind.RATIONALS, Kind.ALGEBRAIC, Kind.REALS);
        reset();
    }

    @Override
    protected void start() {
        equation = new Equation(1, 0, -2);
        x = Fraction.of(1);
        solution = -1;
        held = false;
    }

    @Override
    void setOwn(String what, String[] with) {
        switch (what) {
            case "equation" -> {
                int[] parts = whole(with);
                equation = new Equation(parts[0], parts[1], parts[2]);
            }
            case "at" -> x = Fraction.read(with[0]).orElseThrow();
            case "solution" -> solution = Integer.parseInt(with[0]) - 1;
            default -> throw new IllegalArgumentException(what);
        }
    }

    Equation equation() {
        return equation;
    }

    void use(int a, int b, int c) {
        equation = new Equation(keep(a), keep(b), keep(c));
        solution = -1;
        changed();
    }

    private static int keep(int number) {
        return Math.max(-MOST, Math.min(MOST, number));
    }

    private void go(Fraction to) {
        solution = -1;
        x = to.compareTo(Fraction.of(-EDGE)) < 0 ? Fraction.of(-EDGE) : to.compareTo(Fraction.of(EDGE)) > 0 ? Fraction.of(EDGE) : to;
        changed();
    }

    @Override
    protected Verdict judge(String kind, String[] wanted) {
        List<String> names = equation.solutions().stream().map(Solution::name).toList();
        boolean right = switch (kind) {
            // Names have spaces in them, so what's wanted is put back together.
            case "solve" -> names.contains(String.join(" ", wanted));
            case "both" -> names.size() == 2 && names.containsAll(Arrays.asList(wanted));
            case "none" -> equation.a() != 0 && names.isEmpty();
            default -> throw new IllegalArgumentException(kind);
        };
        return verdict(right, WORDS.say("your equation", equation, solved()));
    }

    @Override
    List<Command> moreOwn() {
        Equation now = equation;
        return List.of(button("a less", () -> use(now.a() - 1, now.b(), now.c())), button("a more", () -> use(now.a() + 1, now.b(), now.c())),
                button("b less", () -> use(now.a(), now.b() - 1, now.c())), button("b more", () -> use(now.a(), now.b() + 1, now.c())),
                button("c less", () -> use(now.a(), now.b(), now.c() - 1)), button("c more", () -> use(now.a(), now.b(), now.c() + 1)));
    }

    private String solved() {
        List<Solution> solutions = equation.solutions();
        if (solutions.isEmpty()) {
            return WORDS.say(equation.always() ? "solved always" : equation.a() == 0 ? "solved never" : "solved none");
        }
        return WORDS.say(solutions.size() == 1 ? "solved one" : "solved two", solutions.stream().map(Solution::name).toArray());
    }

    @Override
    protected void say(List<Line> lines) {
        lines.add(strong(equation.toString()));
        lines.add(new Line(solved(), false));
        List<Solution> solutions = equation.solutions();
        if (solution >= 0 && solution < solutions.size()) {
            lines.add(plain("value nothing", solutions.get(solution).name()));
        } else {
            Fraction value = equation.at(x);
            lines.add(plain(value.top().signum() == 0 ? "value nothing" : "value", decimal(x), decimal(value)));
        }
        if (!solutions.isEmpty()) {
            lines.add(plain(!solutions.get(0).rational() ? "algebraic irrational" : solutions.size() == 1 ? "algebraic rational" : "algebraic rationals"));
        }
        if (equation.equals(new Equation(0, 7, -22))) {
            lines.add(plain("near pi"));
        }
    }

    /** Tenths and hundredths always stop. */
    private static String decimal(Fraction number) {
        return Division.of(number.top().intValue(), number.bottom().intValue()).decimal();
    }

    // ---- the picture ------------------------------------------------------------------------

    @Override
    protected void draw(Pen pen, double width, double height) {
        axis = height * 0.5;
        double tall = height / 17;
        line = new NumberLine(Fraction.of(-EDGE), Fraction.of(EDGE), 16, width - 16);
        double unit = (width - 32) / (2 * EDGE);
        double middle = width / 2;
        pen.ink(Ink.TEXT);
        pen.line(4, axis, width - 4, axis, Shapes.THICK, false);
        Shapes.arrow(pen, width - 2, axis, 1);
        Shapes.arrow(pen, 2, axis, -1);
        pen.ink(Ink.MUTED);
        pen.line(middle, 4, middle, height - 4, 1.5, false);
        for (int i = -EDGE; i <= EDGE; i++) {
            pen.ink(Ink.TEXT);
            pen.line(middle + unit * i, axis - 5, middle + unit * i, axis + 5, 2, false);
            // Not where the curve would run through it.
            double y = axis - equation.at((double) i) * tall;
            if (i != 0 && (y < axis + 4 || y > axis + 14 + pen.lineHeight())) {
                Shapes.label(pen, Fraction.of(i).toString(), middle + unit * i, axis + 8 + pen.ascent(), width, false);
            }
        }
        // The solutions' names go on the side of the line that the curve isn't on, and the two famous numbers, for seeing how near an
        // equation gets, on the other.
        boolean below = equation.a() > 0 || equation.a() == 0 && equation.b() > 0;
        double under = axis + 8 + pen.lineHeight() + pen.ascent();
        double over = axis - 12;
        for (int i = 0; i < 2; i++) {
            double at = middle + unit * (i == 0 ? Math.E : Math.PI);
            pen.ink(Ink.TEXT);
            pen.line(at, axis, at, below ? axis - 11 : axis + 8 + pen.lineHeight(), 1.5, true);
            Shapes.label(pen, i == 0 ? "e" : "π", at, below ? over : under, width, true);
        }
        curve(pen, middle, unit, axis, tall, height);

        List<Solution> solutions = equation.solutions();
        boolean on = solution >= 0 && solution < solutions.size();
        double at = on ? solutions.get(solution).roughly() : x.roughly();
        double y = axis - (on ? 0 : equation.at(at)) * tall;
        pen.ink(Ink.ACCENT);
        if (Math.abs(at) <= EDGE) {
            boolean seen = y >= 10 && y <= height - 10;
            if (seen) {
                pen.line(middle + unit * at, axis, middle + unit * at, y, 2, true);
            }
            pen.oval(middle + unit * at - 7, (seen ? y : axis) - 7, 14, 14, true);
        }
        for (int i = 0; i < solutions.size(); i++) {
            Solution each = solutions.get(i);
            if (Math.abs(each.roughly()) > EDGE) {
                continue;
            }
            double px = middle + unit * each.roughly();
            pen.ink(Ink.ACCENT);
            Shapes.ring(pen, px, axis, 9, 1, 0, List.of());
            pen.ink(Ink.TEXT);
            // Each on its own side, so two that are close don't run together.
            double wide = pen.textWidth(each.name(), true);
            Shapes.label(pen, each.name(), i == 0 && solutions.size() == 2 ? px - 12 - wide / 2 : px + 12 + wide / 2, below ? under : over, width, true);
        }
    }

    /** What the left side comes to, for every number on the line. */
    private void curve(Pen pen, double middle, double unit, double line, double tall, double height) {
        int steps = 400;
        double[] xs = new double[steps + 1];
        double[] ys = new double[steps + 1];
        int many = 0;
        pen.ink(Ink.ACCENT);
        for (int i = 0; i <= steps; i++) {
            double at = 2.0 * EDGE * i / steps - EDGE;
            double y = line - equation.at(at) * tall;
            boolean seen = y >= 3 && y <= height - 3;
            if (seen) {
                xs[many] = middle + unit * at;
                ys[many++] = y;
            }
            if (!seen || i == steps) {
                if (many > 1) {
                    pen.polyline(Arrays.copyOf(xs, many), Arrays.copyOf(ys, many), Shapes.THICK);
                }
                many = 0;
            }
        }
    }

    @Override
    protected void down(double px, double py) {
        held = true;
        pressed = Double.NaN;
        List<Solution> solutions = equation.solutions();
        for (int i = 0; line != null && i < solutions.size(); i++) {
            if (Math.abs(solutions.get(i).roughly()) <= EDGE && Math.hypot(at(solutions.get(i).roughly()) - px, axis - py) < 13) {
                solution = i;
                pressed = px;
                changed();
                return;
            }
        }
        move(px, py);
    }

    @Override
    protected void move(double px, double py) {
        if (!held || line == null || Math.abs(px - pressed) < 5) {
            return;
        }
        pressed = Double.NaN;
        go(line.nearest(px, TENTH));
    }

    @Override
    protected void up() {
        held = false;
    }

    @Override
    protected void tap(Key key) {
        switch (key) {
            case LEFT -> go(near().minus(TENTH));
            case RIGHT -> go(near().plus(TENTH));
            case UP -> use(equation.a(), equation.b(), equation.c() + 1);
            case DOWN -> use(equation.a(), equation.b(), equation.c() - 1);
            default -> {
                int many = equation.solutions().size();
                if (many > 0) {
                    solution = (solution + 1) % many;
                    changed();
                }
            }
        }
    }

    /** The point, or the tenth nearest to the solution it's on. */
    private Fraction near() {
        List<Solution> solutions = equation.solutions();
        return solution < 0 || solution >= solutions.size() ? x : Fraction.of(Math.round(solutions.get(solution).roughly() * 10), 10);
    }

    double at(double number) {
        return line.left() + (line.right() - line.left()) * (number + EDGE) / (2 * EDGE);
    }
}
