package com.dframework.orbits;

import java.util.ArrayList;
import java.util.List;

import com.dframework.escape.EscapeDrawings;
import com.dframework.escape.EscapeText;
import com.dframework.relativity.Drawings;
import com.dframework.relativity.Pen;
import com.dframework.relativity.Pen.Ink;

/**
 * Orbits' two pictures, drawn with Special Relativity's {@link Pen} into a box from (0, 0) to (width, height): the
 * planet, to scale, with the rocket's path after its engines stop, and a graph of its height against time with the
 * circular orbital speed and escape velocity marked. Each keeps inside its box at any size, and says what it shows in
 * words.
 */
public final class OrbitDrawings {

    private static final double GAP = 6;

    /** How far from the planet's centre a path that leaves is drawn: 3 times the starting distance. */
    public static final double REACH = 3;

    /** The furthest from the planet's centre the path picture shows: 5 times the starting distance. */
    public static final double VIEW = 5;

    private OrbitDrawings() {
    }

    // ---------------------------------------------------------------- the path

    /**
     * The planet and, dashed, a circular orbit at the height the engines stop; the rocket there, moving to the right,
     * and its path: down to the ground, round the planet, or away from it.
     */
    public static void path(Pen pen, double width, double height, Orbit orbit) {
        double top = heading(pen, OrbitText.PATH_HEADING, width) + GAP;
        double bottom = caption(pen, OrbitText.path(orbit), width, height) - GAP;
        if (bottom - top < 40 || width < 60) {
            return;
        }
        double r0 = orbit.distance();
        double radius = orbit.planet().radius();
        List<double[]> path = orbit.path(360, REACH * r0);

        // What to fit: the planet, the dashed circle and the path, no further out than VIEW times the start.
        double limit = VIEW * r0;
        double minX = -r0;
        double maxX = r0;
        double minY = -r0;
        double maxY = r0;
        for (double[] p : path) {
            minX = Math.min(minX, Math.max(-limit, p[0]));
            maxX = Math.max(maxX, Math.min(limit, p[0]));
            minY = Math.min(minY, Math.max(-limit, p[1]));
            maxY = Math.max(maxY, Math.min(limit, p[1]));
        }
        // Room above the start for its label, and going round, under the far side for its.
        double labelRoom = pen.lineHeight() + 4;
        double areaTop = top + labelRoom;
        boolean farLabel = orbit.kind() == Orbit.Kind.ELLIPSE || orbit.kind() == Orbit.Kind.LOW_ELLIPSE;
        double areaBottom = farLabel ? bottom - labelRoom : bottom;
        double scale = Math.min(width / (maxX - minX), (areaBottom - areaTop) / (maxY - minY)) * 0.96;
        double cx = width / 2 - (minX + maxX) / 2 * scale;
        double cy = (areaTop + areaBottom) / 2 + (minY + maxY) / 2 * scale;
        Frame frame = new Frame(cx, cy, scale, 0, top, width, bottom);

        // The circular orbit at this height, dashed.
        int round = 96;
        double[] cxs = new double[round + 1];
        double[] cys = new double[round + 1];
        for (int i = 0; i <= round; i++) {
            double a = 2 * Math.PI * i / round;
            cxs[i] = frame.x(r0 * Math.sin(a));
            cys[i] = frame.y(r0 * Math.cos(a));
        }
        pen.ink(Ink.MUTED);
        EscapeDrawings.dashed(pen, cxs, cys, 1);

        // The planet.
        double[] pxs = new double[round + 1];
        double[] pys = new double[round + 1];
        for (int i = 0; i <= round; i++) {
            double a = 2 * Math.PI * i / round;
            pxs[i] = frame.x(radius * Math.sin(a));
            pys[i] = frame.y(radius * Math.cos(a));
        }
        pen.ink(Ink.ACCENT_FILL);
        pen.polygon(pxs, pys, true);
        pen.ink(Ink.ACCENT);
        pen.polyline(pxs, pys, 1.5);
        String name = orbit.planet().label();
        double radiusPx = radius * scale;
        pen.ink(Ink.TEXT);
        if (pen.textWidth(name, true) < 1.6 * radiusPx) {
            pen.text(name, frame.x(0) - pen.textWidth(name, true) / 2, frame.y(0) + pen.ascent() / 2, true);
        }

        // The path, cut where it leaves the picture.
        pen.ink(Ink.TEXT);
        double[] end = runs(pen, frame, path, 2);

        double startX = frame.x(0);
        double startY = frame.y(r0);
        Orbit.Kind kind = orbit.kind();
        switch (kind) {
            case FALLS_BACK -> {
                if (path.size() > 1 && orbit.timeToLand() >= 1) {
                    double[] landed = path.getLast();
                    double lx = frame.x(landed[0]);
                    double ly = frame.y(landed[1]);
                    pen.ink(Ink.TEXT);
                    pen.line(lx - 5, ly - 5, lx + 5, ly + 5, 2, false);
                    pen.line(lx - 5, ly + 5, lx + 5, ly - 5, 2, false);
                    label(pen, OrbitText.LANDS, lx + 8, ly + pen.ascent() / 2, frame);
                }
            }
            case LOW_ELLIPSE, ELLIPSE -> {
                double[] far = orbit.position(kind == Orbit.Kind.LOW_ELLIPSE ? 2 * Math.PI : Math.PI);
                double fx = frame.x(far[0]);
                double fy = frame.y(far[1]);
                if (frame.inside(fx, fy)) {
                    pen.ink(Ink.TEXT);
                    pen.oval(fx - 4, fy - 4, 8, 8, true);
                    String words = OrbitText.farSide(orbit);
                    label(pen, words, fx - pen.textWidth(words, false) / 2, fy + pen.ascent() + 6, frame);
                }
            }
            case PARABOLA, HYPERBOLA -> {
                if (end != null) {
                    arrow(pen, end[0], end[1], end[2], end[3]);
                    String words = OrbitText.LEAVES;
                    double w = pen.textWidth(words, false);
                    // On the side the path doesn't come from: below it going down, above it going up.
                    label(pen, words, end[0] - w, end[3] > 0 ? end[1] + pen.ascent() + 8 : end[1] - 10, frame);
                }
            }
            default -> {
            }
        }

        rocket(pen, startX, startY, Math.max(12, Math.min(22, radiusPx * 0.25)));
        pen.ink(Ink.TEXT);
        String stop = OrbitText.ENGINES_STOP;
        double w = pen.textWidth(stop, false);
        pen.text(stop, Math.max(0, Math.min(startX - w / 2, width - w)), Math.max(top + pen.ascent(), startY - 14),
                false);
    }

    /** Where the path picture's metres go on the screen, and the box it keeps inside. */
    private record Frame(double cx, double cy, double scale, double left, double top, double right, double bottom) {

        double x(double metres) {
            return cx + metres * scale;
        }

        double y(double metres) {
            return cy - metres * scale;
        }

        boolean inside(double x, double y) {
            return x >= left && x <= right && y >= top && y <= bottom;
        }
    }

    /**
     * The path as lines, only where it's inside the frame; returns its last point inside and the direction it was
     * going there, {x, y, dx, dy}, or null if none of it is.
     */
    private static double[] runs(Pen pen, Frame frame, List<double[]> path, double lineWidth) {
        List<Double> xs = new ArrayList<>();
        List<Double> ys = new ArrayList<>();
        double[] last = null;
        double px = Double.NaN;
        double py = Double.NaN;
        for (double[] p : path) {
            double x = frame.x(p[0]);
            double y = frame.y(p[1]);
            if (frame.inside(x, y)) {
                xs.add(x);
                ys.add(y);
                if (!Double.isNaN(px)) {
                    last = new double[] {x, y, x - px, y - py};
                }
            } else {
                flush(pen, xs, ys, lineWidth);
            }
            px = x;
            py = y;
        }
        flush(pen, xs, ys, lineWidth);
        return last;
    }

    private static void flush(Pen pen, List<Double> xs, List<Double> ys, double lineWidth) {
        if (xs.size() > 1) {
            double[] x = new double[xs.size()];
            double[] y = new double[ys.size()];
            for (int i = 0; i < x.length; i++) {
                x[i] = xs.get(i);
                y[i] = ys.get(i);
            }
            pen.polyline(x, y, lineWidth);
        }
        xs.clear();
        ys.clear();
    }

    /** A rocket pointing right, its middle at ({@code x}, {@code y}): body, nose, two fins and a window. */
    static void rocket(Pen pen, double x, double y, double length) {
        double half = length / 2;
        double body = length * 0.18;
        double[] bodyX = {x - half, x + half * 0.4, x + half, x + half * 0.4, x - half};
        double[] bodyY = {y - body, y - body, y, y + body, y + body};
        double[] upperFinX = {x - half * 0.4, x - half, x - half};
        double[] upperFinY = {y - body, y - body * 2.4, y - body};
        double[] lowerFinX = {x - half * 0.4, x - half, x - half};
        double[] lowerFinY = {y + body, y + body * 2.4, y + body};
        for (boolean fill : new boolean[] {true, false}) {
            pen.ink(fill ? Ink.ACCENT_FILL : Ink.ACCENT);
            pen.polygon(bodyX, bodyY, fill);
            pen.polygon(upperFinX, upperFinY, fill);
            pen.polygon(lowerFinX, lowerFinY, fill);
        }
        double window = body;
        pen.oval(x + half * 0.05 - window / 2, y - window / 2, window, window, false);
    }

    /** An arrowhead at ({@code x}, {@code y}), pointing along ({@code dx}, {@code dy}). */
    private static void arrow(Pen pen, double x, double y, double dx, double dy) {
        double length = Math.hypot(dx, dy);
        if (length == 0) {
            return;
        }
        double ux = dx / length;
        double uy = dy / length;
        double[] xs = {x + ux * 4, x - ux * 6 - uy * 5, x - ux * 6 + uy * 5};
        double[] ys = {y + uy * 4, y - uy * 6 + ux * 5, y - uy * 6 - ux * 5};
        pen.ink(Ink.TEXT);
        pen.polygon(xs, ys, true);
    }

    /** Words starting at {@code x}, moved if need be to stay inside the frame. */
    private static void label(Pen pen, String words, double x, double baseline, Frame frame) {
        double w = pen.textWidth(words, false);
        pen.ink(Ink.TEXT);
        pen.text(words, Math.max(frame.left(), Math.min(x, frame.right() - w)),
                Math.max(frame.top() + pen.ascent(), Math.min(baseline, frame.bottom())), false);
    }

    // ---------------------------------------------------------------- the graph

    /**
     * Height against time after the engines stop, for the speed chosen, with the height at the circular orbital
     * speed and the curve at escape velocity dashed beside it, all three named in a key above the graph.
     */
    public static void heightGraph(Pen pen, double width, double height, Orbit orbit) {
        double top = heading(pen, OrbitText.GRAPH_HEADING, width);
        double line = pen.lineHeight();

        // The key: a short line for each curve, and its name.
        double keyY = top + GAP + pen.ascent();
        double tick = keyY - pen.ascent() / 3;
        pen.ink(Ink.ACCENT);
        pen.line(0, tick, 20, tick, 2.5, false);
        pen.ink(Ink.TEXT);
        pen.text(fit(pen, OrbitText.yourSpeed(orbit), OrbitText.YOUR_SPEED, width - 26), 26, keyY, false);
        double keyY2 = keyY + line;
        pen.ink(Ink.MUTED);
        pen.line(0, keyY2 - pen.ascent() / 3, 20, keyY2 - pen.ascent() / 3, 1.5, true);
        pen.ink(Ink.TEXT);
        pen.text(fit(pen, OrbitText.atCircular(orbit), OrbitText.AT_CIRCULAR, width - 26), 26, keyY2, false);
        double keyY3 = keyY2 + line;
        pen.ink(Ink.TEXT);
        EscapeDrawings.dashed(pen, new double[] {0, 20},
                new double[] {keyY3 - pen.ascent() / 3, keyY3 - pen.ascent() / 3}, 1.5);
        pen.text(fit(pen, OrbitText.atEscape(orbit), OrbitText.AT_ESCAPE, width - 26), 26, keyY3, false);

        double span = orbit.graphSeconds();
        EscapeText.TimeUnit unit = EscapeText.TimeUnit.forSpan(span);
        List<double[]> curve = orbit.curve(360);
        List<double[]> escape = orbit.escapeCurve(360);
        double highest = orbit.height();
        for (double[] p : curve) {
            highest = Math.max(highest, p[1]);
        }
        double maxKm = Math.max(highest * 1.12, 1000) / 1000;
        double yStep = EscapeText.step(maxKm);
        double yMax = Math.ceil(maxKm / yStep) * yStep;
        double xMaxUnits = span / unit.seconds();
        double xStep = EscapeText.step(xMaxUnits);

        double widest = 0;
        for (double v = 0; v <= yMax + yStep / 2; v += yStep) {
            widest = Math.max(widest, pen.textWidth(EscapeText.tick(v), false));
        }
        double left = widest + GAP;
        double right = width - pen.textWidth(EscapeText.tick(xStep * Math.floor(xMaxUnits / xStep)), false) / 2 - 2;
        double titleY = keyY3 + line;
        double plotTop = titleY + pen.ascent();
        double plotBottom = height - 2 * line - 2;
        if (plotBottom - plotTop < 30 || right - left < 60) {
            return;
        }
        double plotWidth = right - left;
        double plotHeight = plotBottom - plotTop;

        pen.ink(Ink.MUTED);
        pen.text(OrbitText.HEIGHT_AXIS, 0, titleY, false);
        for (double v = 0; v <= yMax + yStep / 2; v += yStep) {
            double y = plotBottom - plotHeight * v / yMax;
            pen.ink(Ink.GRID);
            pen.line(left, y, right, y, 1, false);
            pen.ink(Ink.MUTED);
            String label = EscapeText.tick(v);
            pen.text(label, left - GAP - pen.textWidth(label, false), y + pen.ascent() / 2 - 1, false);
        }
        for (double v = 0; v <= xMaxUnits + 1e-9; v += xStep) {
            double x = left + plotWidth * v / xMaxUnits;
            pen.ink(Ink.GRID);
            pen.line(x, plotTop, x, plotBottom, 1, false);
            pen.ink(Ink.MUTED);
            centred(pen, EscapeText.tick(v), x, plotBottom + pen.ascent() + 2, width);
        }
        pen.ink(Ink.MUTED);
        centred(pen, EscapeText.timeAxis(unit), left + plotWidth / 2, plotBottom + line + pen.ascent() + 2, width);

        double maxMetres = yMax * 1000;
        double circleY = plotBottom - plotHeight * orbit.height() / maxMetres;
        pen.ink(Ink.MUTED);
        pen.line(left, circleY, right, circleY, 1.5, true);
        double[][] escapeXy = toPlot(escape, span, maxMetres, left, plotWidth, plotBottom, plotHeight);
        pen.ink(Ink.TEXT);
        EscapeDrawings.dashed(pen, escapeXy[0], escapeXy[1], 1.5);
        double[][] yours = toPlot(curve, span, maxMetres, left, plotWidth, plotBottom, plotHeight);
        pen.ink(Ink.ACCENT);
        pen.polyline(yours[0], yours[1], 2.5);

        Orbit.Kind kind = orbit.kind();
        if (kind == Orbit.Kind.ELLIPSE || kind == Orbit.Kind.LOW_ELLIPSE) {
            // The far side, half an orbit after the engines stop.
            double x = left + plotWidth * (orbit.period() / 2) / span;
            double farHeight = kind == Orbit.Kind.ELLIPSE ? orbit.highestPoint() : orbit.lowestPoint();
            double y = plotBottom - plotHeight * farHeight / maxMetres;
            pen.ink(Ink.TEXT);
            pen.oval(x - 4, y - 4, 8, 8, true);
            if (kind == Orbit.Kind.ELLIPSE) {
                // Above the top of the curve. A dip has no room for words beside it: the path picture names it.
                String mark = OrbitText.farSide(orbit);
                double w = pen.textWidth(mark, true);
                pen.text(mark, Math.max(left + 2, Math.min(x - w / 2, right - w)), Math.max(plotTop + pen.ascent(),
                        y - 8), true);
            }
        }
    }

    /** The points of {@code curve} on the plot, up to where it leaves the top, which is cut where it crosses it. */
    private static double[][] toPlot(List<double[]> curve, double span, double maxMetres, double left, double width,
            double bottom, double height) {
        List<double[]> points = new ArrayList<>();
        double[] before = null;
        for (double[] p : curve) {
            if (p[1] > maxMetres) {
                if (before != null) {
                    double f = (maxMetres - before[1]) / (p[1] - before[1]);
                    points.add(new double[] {before[0] + f * (p[0] - before[0]), maxMetres});
                }
                break;
            }
            points.add(p);
            before = p;
        }
        double[] xs = new double[points.size()];
        double[] ys = new double[points.size()];
        for (int i = 0; i < points.size(); i++) {
            xs[i] = left + width * points.get(i)[0] / span;
            ys[i] = bottom - height * points.get(i)[1] / maxMetres;
        }
        return new double[][] {xs, ys};
    }

    // ---------------------------------------------------------------- words

    /** The heading at the top, wrapped to the width; returns where what's under it starts. */
    private static double heading(Pen pen, String heading, double width) {
        pen.ink(Ink.TEXT);
        List<String> lines = Drawings.wrap(pen, heading, width);
        for (int i = 0; i < lines.size(); i++) {
            pen.text(lines.get(i), 0, i * pen.lineHeight() + pen.ascent(), true);
        }
        return lines.size() * pen.lineHeight();
    }

    /** The words at the bottom, wrapped to the width; returns where they start. */
    private static double caption(Pen pen, String words, double width, double height) {
        List<String> lines = Drawings.wrap(pen, words, width);
        double start = height - lines.size() * pen.lineHeight();
        pen.ink(Ink.TEXT);
        for (int i = 0; i < lines.size(); i++) {
            pen.text(lines.get(i), 0, start + i * pen.lineHeight() + pen.ascent(), false);
        }
        return start;
    }

    /** {@code words}, or where they don't fit in {@code width}, {@code shorter}. */
    private static String fit(Pen pen, String words, String shorter, double width) {
        return pen.textWidth(words, false) <= width ? words : shorter;
    }

    private static void centred(Pen pen, String text, double centre, double baseline, double to) {
        double w = pen.textWidth(text, false);
        pen.text(text, Math.max(0, Math.min(centre - w / 2, to - w)), baseline, false);
    }
}
