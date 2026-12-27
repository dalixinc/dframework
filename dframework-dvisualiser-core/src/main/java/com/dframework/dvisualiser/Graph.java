package com.dframework.dvisualiser;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.DoubleUnaryOperator;

/**
 * Some equations' curves with their ranges: the points to plot, and how to draw them with a {@link GraphPen}. The points
 * are in the graph's own units, so the same ones suit any size and any toolkit.
 */
public final class Graph {

    /** How many places along x each curve is worked out at. */
    private static final int COLUMNS = 1600;
    private static final double MARGIN = 10;

    /** An equation to plot, in this colour of the {@link Palette}. */
    public record Plot(Equation equation, int colour) {
    }

    /**
     * Any function of x to plot.
     *
     * @param text what the legend calls it, or empty to leave it out of the legend
     */
    record Trace(String text, int colour, double width, DoubleUnaryOperator value) {
    }

    /** How thick an equation's curve is. */
    private static final double USUAL_WIDTH = 2;

    private final Range x;
    private final Range y;
    private final List<Curve> curves;

    private Graph(Range x, Range y, List<Curve> curves) {
        this.x = x;
        this.y = y;
        this.curves = List.copyOf(curves);
    }

    /**
     * Works out a graph.
     *
     * @param letters the value of each letter in the equations
     * @param givenX the range of x, or {@code null} to choose one that shows the curves
     * @param givenY the range of y, or {@code null} to choose one. A curve that goes outside it is cut off at the edge
     */
    public static Graph of(List<Plot> plots, Map<String, Double> letters, Range givenX, Range givenY) {
        Map<String, Double> given = Map.copyOf(letters);
        return of(plots.stream().map(plot -> new Trace(plot.equation().text(), plot.colour(), USUAL_WIDTH,
                at -> plot.equation().at(at, given))).toList(), givenX, givenY);
    }

    /** Works out a graph of any functions, with these ranges, or {@code null} for either to choose it. */
    static Graph of(List<Trace> traces, Range givenX, Range givenY) {
        List<DoubleUnaryOperator> values = traces.stream().map(Trace::value).toList();
        Range x = givenX != null ? givenX : Ranges.ofX(values);
        List<double[]> ys = new ArrayList<>();
        for (DoubleUnaryOperator value : values) {
            double[] at = new double[COLUMNS + 1];
            for (int i = 0; i <= COLUMNS; i++) {
                at[i] = value.applyAsDouble(place(x, i));
            }
            ys.add(at);
        }
        Range fits = Ranges.ofY(ys);
        Range y = givenY != null ? givenY : fits;
        // Steeper than this, a step might be a jump. Measured against the curves too, or a tall range would hide one.
        double steep = Math.min(y.span(), fits.span()) / 4;
        List<Curve> curves = new ArrayList<>();
        for (int i = 0; i < traces.size(); i++) {
            Trace trace = traces.get(i);
            curves.add(new Curve(trace.text(), trace.colour(), trace.width(),
                    pieces(values.get(i), ys.get(i), x, steep)));
        }
        return new Graph(x, y, curves);
    }

    private static double place(Range x, int column) {
        return column == COLUMNS ? x.to() : x.from() + x.span() * column / COLUMNS;
    }

    /** Joins the points up, except across a gap or a jump. */
    private static List<Curve.Piece> pieces(DoubleUnaryOperator value, double[] ys, Range x, double steep) {
        List<Curve.Piece> pieces = new ArrayList<>();
        List<double[]> line = new ArrayList<>();
        for (int i = 0; i <= COLUMNS; i++) {
            double at = place(x, i);
            double[] here = {at, ys[i]};
            boolean there = !Double.isNaN(ys[i]);
            boolean was = i > 0 && !Double.isNaN(ys[i - 1]);
            if (there && i > 0 && !was) {
                line.add(edge(value, here, place(x, i - 1)));
            } else if (!there && was) {
                line.add(edge(value, line.get(line.size() - 1), at));
                end(line, pieces);
            } else if (there && was && Math.abs(ys[i] - ys[i - 1]) > steep) {
                double[][] sides = jump(value, line.get(line.size() - 1), here);
                if (sides != null) {
                    // Drawn right up to the jump on each side, or 1/x would stop short of the edge of the graph.
                    line.add(sides[0]);
                    end(line, pieces);
                    line.add(sides[1]);
                }
            }
            if (there) {
                line.add(here);
            }
        }
        end(line, pieces);
        return pieces;
    }

    private static void end(List<double[]> line, List<Curve.Piece> pieces) {
        if (line.size() > 1) {
            pieces.add(new Curve.Piece(line.stream().mapToDouble(p -> p[0]).toArray(),
                    line.stream().mapToDouble(p -> p[1]).toArray()));
        }
        line.clear();
    }

    /** The last point with a value between one that has it and a place that hasn't, so sqrt(x) starts at zero. */
    private static double[] edge(DoubleUnaryOperator value, double[] there, double gone) {
        double[] last = there;
        double none = gone;
        for (int i = 0; i < 50; i++) {
            double middle = (last[0] + none) / 2;
            double y = value.applyAsDouble(middle);
            if (Double.isNaN(y)) {
                none = middle;
            } else {
                last = new double[] {middle, y};
            }
        }
        return last;
    }

    /**
     * The points just before and just after a jump, such as tan(x) has, or {@code null} if it's only steep. Looked at
     * more and more closely, a curve's step shrinks and a jump's doesn't.
     */
    private static double[][] jump(DoubleUnaryOperator value, double[] from, double[] to) {
        double[] a = from;
        double[] b = to;
        double first = Math.abs(b[1] - a[1]);
        for (int i = 0; i < 30; i++) {
            double middle = (a[0] + b[0]) / 2;
            double y = value.applyAsDouble(middle);
            if (Double.isNaN(y)) {
                return new double[][] {a, b};
            }
            double[] m = {middle, y};
            if (Math.abs(y - a[1]) > Math.abs(b[1] - y)) {
                b = m;
            } else {
                a = m;
            }
        }
        return Math.abs(b[1] - a[1]) > first / 2 ? new double[][] {a, b} : null;
    }

    public Range x() {
        return x;
    }

    public Range y() {
        return y;
    }

    /** The curves, in the order the equations were given. */
    public List<Curve> curves() {
        return curves;
    }

    /** Draws it all at this size: the legend at the top, then the graph with its axes and their numbers. */
    public void draw(GraphPen pen, double width, double height) {
        double top = legend(pen, width, height);
        Frame f = new Frame(MARGIN, top, width - 2 * MARGIN, height - top - MARGIN);
        if (f.width < 40 || f.height < 40) {
            return;
        }
        double xStep = Ticks.step(x.span(), (int) (f.width / 45));
        double yStep = Ticks.step(y.span(), (int) (f.height / 40));
        pen.ink(GraphPen.Ink.GRID);
        for (double at : Ticks.in(x, xStep)) {
            pen.line(f.x(at), f.top, f.x(at), f.top + f.height, 1);
        }
        for (double at : Ticks.in(y, yStep)) {
            pen.line(f.left, f.y(at), f.left + f.width, f.y(at), 1);
        }
        // An axis that's out of the range is drawn along the nearest edge, so its numbers can still be read.
        double axisY = f.y(Math.clamp(0.0, y.from(), y.to()));
        double axisX = f.x(Math.clamp(0.0, x.from(), x.to()));
        pen.ink(GraphPen.Ink.TEXT);
        pen.line(f.left, axisY, f.left + f.width, axisY, 1.5);
        pen.line(axisX, f.top, axisX, f.top + f.height, 1.5);

        pen.clip(f.left, f.top, f.width, f.height);
        for (Curve curve : curves) {
            pen.colour(Palette.rgb(curve.colour(), pen.dark()));
            for (Curve.Piece piece : curve.pieces()) {
                double[] xs = new double[piece.xs().length];
                double[] ys = new double[xs.length];
                for (int i = 0; i < xs.length; i++) {
                    xs[i] = f.x(piece.xs()[i]);
                    ys[i] = Math.clamp(f.y(piece.ys()[i]), f.top - 20 * f.height, f.top + 21 * f.height);
                }
                pen.polyline(xs, ys, curve.width());
            }
        }
        pen.unclip();
        numbers(pen, f, axisX, axisY, xStep, yStep);
    }

    /** The numbers go on last, over the curves, each beside its axis and inside the graph. */
    private void numbers(GraphPen pen, Frame f, double axisX, double axisY, double xStep, double yStep) {
        pen.ink(GraphPen.Ink.MUTED);
        boolean below = axisY + pen.lineHeight() + 4 <= f.top + f.height;
        double baseline = below ? axisY + pen.ascent() + 3 : axisY - 5;
        for (double at : Ticks.in(x, xStep)) {
            String label = Ticks.label(at, xStep);
            double w = pen.textWidth(label);
            boolean origin = Math.abs(f.x(at) - axisX) < 1;
            double left = origin ? axisX - w - 4 : f.x(at) - w / 2;
            if (origin && left < f.left) {
                left = axisX + 4;
            }
            pen.text(label, Math.clamp(left, f.left, f.left + f.width - w), baseline);
        }
        double widest = Ticks.in(y, yStep).stream().mapToDouble(at -> pen.textWidth(Ticks.label(at, yStep))).max().orElse(0);
        boolean before = axisX - widest - 5 >= f.left;
        for (double at : Ticks.in(y, yStep)) {
            double middle = f.y(at) + pen.ascent() / 2 - 1;
            // The one where the axes cross is on the x axis already.
            if (Math.abs(f.y(at) - axisY) < pen.lineHeight() || middle - pen.ascent() < f.top || middle > f.top + f.height) {
                continue;
            }
            String label = Ticks.label(at, yStep);
            pen.text(label, before ? axisX - pen.textWidth(label) - 5 : axisX + 5, middle);
        }
        pen.ink(GraphPen.Ink.TEXT);
        pen.text("x", f.left + f.width - pen.textWidth("x") - 2, below ? axisY - 6 : axisY - pen.lineHeight() - 6);
        pen.text("y", before || axisX + 20 < f.left + f.width ? axisX + 6 : axisX - 12, f.top + pen.ascent());
    }

    /** The legend: each equation after a line of its colour, in rows. It leaves most of the height to the graph. */
    private double legend(GraphPen pen, double width, double height) {
        double row = pen.lineHeight() + 4;
        int rows = (int) Math.max(1, height / 4 / row);
        double left = MARGIN;
        double baseline = MARGIN + pen.ascent();
        int drawn = 0;
        List<Curve> named = curves.stream().filter(curve -> !curve.text().isEmpty()).toList();
        for (Curve curve : named) {
            String text = shortened(pen, curve.text(), width - 2 * MARGIN - 28);
            double wide = 28 + pen.textWidth(text);
            if (left > MARGIN && left + wide > width - MARGIN) {
                if (--rows == 0) {
                    break;
                }
                left = MARGIN;
                baseline += row;
            }
            pen.colour(Palette.rgb(curve.colour(), pen.dark()));
            pen.line(left, baseline - pen.ascent() / 3, left + 20, baseline - pen.ascent() / 3, 3);
            pen.ink(GraphPen.Ink.TEXT);
            pen.text(text, left + 26, baseline);
            left += wide + 18;
            drawn++;
        }
        if (drawn < named.size()) {
            baseline += row;
            pen.ink(GraphPen.Ink.MUTED);
            pen.text("and " + (named.size() - drawn) + " more", MARGIN, baseline);
        }
        return named.isEmpty() ? MARGIN : baseline + row - pen.ascent() + 2;
    }

    private static String shortened(GraphPen pen, String text, double room) {
        String shown = text;
        while (shown.length() > 5 && pen.textWidth(shown) > room) {
            shown = shown.substring(0, shown.length() - 2) + "\u2026";
        }
        return shown;
    }

    /** Where the graph is drawn, and where its units fall in it. */
    private final class Frame {

        final double left;
        final double top;
        final double width;
        final double height;

        Frame(double left, double top, double width, double height) {
            this.left = left;
            this.top = top;
            this.width = width;
            this.height = height;
        }

        double x(double at) {
            return left + (at - x.from()) / x.span() * width;
        }

        double y(double at) {
            return top + (y.to() - at) / y.span() * height;
        }
    }
}
