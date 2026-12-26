package com.dframework.escape;

import java.util.ArrayList;
import java.util.List;

import com.dframework.relativity.Drawings;
import com.dframework.relativity.Pen;
import com.dframework.relativity.Pen.Ink;

/**
 * Escape Velocity's two pictures, drawn with Special Relativity's {@link Pen} into a box from (0, 0) to
 * (width, height): the planet with the rocket's path after its engines stop, and a graph of its height against
 * time with escape velocity marked. Each keeps inside its box at any size, and says what it shows in words.
 */
public final class EscapeDrawings {

    private static final double GAP = 6;

    /** How far above the surface the path picture reaches, in the planet's radii. */
    public static final double PICTURE_RADII = 3;

    private EscapeDrawings() {
    }

    // ---------------------------------------------------------------- the path

    /**
     * The planet at the bottom, to scale, with the heights above it in its own radii up to {@link #PICTURE_RADII},
     * and the rocket's path: up and back down below escape velocity, up and away at or above it.
     */
    public static void path(Pen pen, double width, double height, Launch launch) {
        double top = heading(pen, EscapeText.PATH_HEADING, width);
        double bottom = caption(pen, EscapeText.path(launch), width, height) - GAP;
        double plotTop = top + GAP + pen.lineHeight();
        double radiusPx = Math.min((bottom - plotTop) / (PICTURE_RADII + 1), width / 2 - GAP);
        if (radiusPx < 6) {
            return;
        }
        double cx = width / 2;
        double surface = bottom - radiusPx;
        double perRadius = radiusPx;
        Planet planet = launch.planet();

        // Heights at each radius, faint, with the kilometres at the left.
        for (int i = 1; i <= PICTURE_RADII; i++) {
            double y = surface - i * perRadius;
            pen.ink(Ink.GRID);
            pen.line(0, y, width, y, 1, true);
            pen.ink(Ink.MUTED);
            pen.text(EscapeText.distance(i * planet.radius()), 0, y - 3, false);
        }

        // The planet: the top of it, as a dome on the bottom edge.
        int steps = 48;
        double[] xs = new double[steps + 1];
        double[] ys = new double[steps + 1];
        for (int i = 0; i <= steps; i++) {
            double a = Math.PI * i / steps;
            xs[i] = cx - Math.cos(a) * radiusPx;
            ys[i] = bottom - Math.sin(a) * radiusPx;
        }
        pen.ink(Ink.ACCENT_FILL);
        pen.polygon(xs, ys, true);
        pen.ink(Ink.ACCENT);
        pen.polyline(xs, ys, 1.5);
        pen.line(cx - radiusPx, bottom, cx + radiusPx, bottom, 1.5, false);
        pen.ink(Ink.TEXT);
        String name = planet.label();
        pen.text(name, cx - pen.textWidth(name, true) / 2, bottom - radiusPx / 3 + pen.ascent() / 2, true);

        double rocketHeight = Math.max(10, Math.min(22, perRadius * 0.6));
        pen.ink(Ink.TEXT);
        if (launch.escapes()) {
            double end = plotTop;
            pen.line(cx, surface, cx, end + 8, 2, false);
            arrowUp(pen, cx, end);
            rocketUp(pen, cx + 14, end + rocketHeight + 4, rocketHeight);
            pen.ink(Ink.TEXT);
            label(pen, EscapeText.KEEPS_GOING, cx + 26, end + pen.ascent() + 2, width);
        } else if (launch.speed() == 0) {
            rocketUp(pen, cx, surface, rocketHeight);
        } else {
            double rise = launch.highestPoint() / planet.radius() * perRadius;
            boolean offTop = rise > PICTURE_RADII * perRadius;
            double peak = offTop ? plotTop : surface - Math.max(rise, 4);
            double left = cx - 6;
            double right = cx + 6;
            // Up on the left, round the top, and down on the right.
            pen.line(left, surface, left, peak + 6, 2, false);
            pen.line(right, peak + 6, right, surface, 2, false);
            int turn = 12;
            double[] tx = new double[turn + 1];
            double[] ty = new double[turn + 1];
            for (int i = 0; i <= turn; i++) {
                double a = Math.PI * i / turn;
                tx[i] = cx - Math.cos(a) * 6;
                ty[i] = peak + 6 - Math.sin(a) * 6;
            }
            if (!offTop) {
                pen.polyline(tx, ty, 2);
            }
            double middle = (surface + peak) / 2;
            if (surface - peak > 30) {
                arrowUp(pen, left, middle - 4);
                arrowDown(pen, right, middle + 4);
            }
            if (offTop) {
                label(pen, EscapeText.HIGHER, cx + 16, peak + pen.ascent() + 2, width);
            } else {
                pen.ink(Ink.GRID);
                pen.line(cx + 10, peak, width, peak, 1, true);
                pen.ink(Ink.TEXT);
                rocketUp(pen, cx - 22, Math.min(peak + rocketHeight, surface), rocketHeight);
                label(pen, EscapeText.highest(launch), cx + 14, Math.max(plotTop + pen.ascent(), peak - 4), width);
            }
        }
    }

    /** A rocket pointing up, its base at ({@code cx}, {@code base}): body, nose, two fins and a window. */
    static void rocketUp(Pen pen, double cx, double base, double height) {
        double w = height * 0.36;
        double bodyTop = base - height * 0.72;
        double tip = base - height;
        double[] bodyX = {cx - w / 2, cx - w / 2, cx, cx + w / 2, cx + w / 2};
        double[] bodyY = {base, bodyTop, tip, bodyTop, base};
        double[] leftFinX = {cx - w / 2, cx - w, cx - w / 2};
        double[] leftFinY = {base - height * 0.3, base, base};
        double[] rightFinX = {cx + w / 2, cx + w, cx + w / 2};
        double[] rightFinY = {base - height * 0.3, base, base};
        for (boolean fill : new boolean[] {true, false}) {
            pen.ink(fill ? Ink.ACCENT_FILL : Ink.ACCENT);
            pen.polygon(bodyX, bodyY, fill);
            pen.polygon(leftFinX, leftFinY, fill);
            pen.polygon(rightFinX, rightFinY, fill);
        }
        double window = w * 0.5;
        pen.oval(cx - window / 2, base - height * 0.58, window, window, false);
    }

    private static void arrowUp(Pen pen, double x, double y) {
        pen.ink(Ink.TEXT);
        pen.polygon(new double[] {x, x - 5, x + 5}, new double[] {y, y + 8, y + 8}, true);
    }

    private static void arrowDown(Pen pen, double x, double y) {
        pen.ink(Ink.TEXT);
        pen.polygon(new double[] {x, x - 5, x + 5}, new double[] {y, y - 8, y - 8}, true);
    }

    /** Words starting at {@code x}, moved left if need be to stay inside the width. */
    private static void label(Pen pen, String words, double x, double baseline, double width) {
        double w = pen.textWidth(words, false);
        pen.ink(Ink.TEXT);
        pen.text(words, Math.max(0, Math.min(x, width - w)), baseline, false);
    }

    // ---------------------------------------------------------------- the graph

    /**
     * Height against time after the engines stop, for the speed chosen, with the curve at exactly escape velocity
     * dashed beside it, both named in a key above the graph.
     */
    public static void heightGraph(Pen pen, double width, double height, Launch launch) {
        double top = heading(pen, EscapeText.GRAPH_HEADING, width);
        double line = pen.lineHeight();

        // The key: a short line for each curve, and its name.
        double keyY = top + GAP + pen.ascent();
        pen.ink(Ink.ACCENT);
        pen.line(0, keyY - pen.ascent() / 3, 20, keyY - pen.ascent() / 3, 2.5, false);
        pen.ink(Ink.TEXT);
        pen.text(fit(pen, EscapeText.yourSpeed(launch), EscapeText.YOUR_SPEED, width - 26), 26, keyY, false);
        double keyY2 = keyY + line;
        pen.ink(Ink.TEXT);
        dashed(pen, new double[] {0, 20}, new double[] {keyY2 - pen.ascent() / 3, keyY2 - pen.ascent() / 3}, 1.5);
        pen.text(fit(pen, EscapeText.atEscapeVelocity(launch.planet()), EscapeText.AT_ESCAPE_VELOCITY, width - 26), 26,
                keyY2, false);

        double span = launch.graphSeconds();
        EscapeText.TimeUnit unit = EscapeText.TimeUnit.forSpan(span);
        List<double[]> curve = launch.curve(240);
        List<double[]> escape = launch.escapeCurve(240);
        double highest = 0;
        for (double[] p : curve) {
            highest = Math.max(highest, p[1]);
        }
        if (launch.escapes()) {
            highest = Math.max(highest, escape.getLast()[1]);
        }
        double maxKm = Math.max(highest * 1.12, 1) / 1000;
        double yStep = EscapeText.step(maxKm);
        double yMax = Math.ceil(maxKm / yStep) * yStep;
        double xMaxUnits = span / unit.seconds();
        double xStep = EscapeText.step(xMaxUnits);

        String widest = EscapeText.tick(yMax);
        double left = pen.textWidth(widest, false) + GAP;
        double right = width - pen.textWidth(EscapeText.tick(xStep * Math.floor(xMaxUnits / xStep)), false) / 2 - 2;
        // The axis title a line under the key, and the plot far enough below it for the top tick's label.
        double titleY = keyY2 + line;
        double plotTop = titleY + pen.ascent();
        double plotBottom = height - 2 * line - 2;
        if (plotBottom - plotTop < 30 || right - left < 60) {
            return;
        }
        double plotWidth = right - left;
        double plotHeight = plotBottom - plotTop;

        pen.ink(Ink.MUTED);
        pen.text(EscapeText.HEIGHT_AXIS, 0, titleY, false);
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
            String label = EscapeText.tick(v);
            centred(pen, label, x, plotBottom + pen.ascent() + 2, 0, width);
        }
        pen.ink(Ink.MUTED);
        centred(pen, EscapeText.timeAxis(unit), left + plotWidth / 2, plotBottom + line + pen.ascent() + 2, 0, width);

        double[][] escapeXy = toPlot(escape, span, yMax * 1000, left, plotWidth, plotBottom, plotHeight);
        pen.ink(Ink.TEXT);
        dashed(pen, escapeXy[0], escapeXy[1], 1.5);
        double[][] yours = toPlot(curve, span, yMax * 1000, left, plotWidth, plotBottom, plotHeight);
        pen.ink(Ink.ACCENT);
        pen.polyline(yours[0], yours[1], 2.5);

        if (!launch.escapes() && launch.speed() > 0) {
            // The highest point, marked on the curve.
            double x = left + plotWidth * launch.timeToTop() / span;
            double y = plotBottom - plotHeight * launch.highestPoint() / (yMax * 1000);
            pen.ink(Ink.TEXT);
            pen.oval(x - 4, y - 4, 8, 8, true);
            String mark = EscapeText.highest(launch);
            double w = pen.textWidth(mark, true);
            pen.text(mark, Math.max(left + 2, Math.min(x - w / 2, right - w)), Math.max(plotTop + pen.ascent(), y - 8),
                    true);
        }
    }

    /**
     * The points of {@code curve} on the plot, up to where it leaves the top, which is cut where it crosses it.
     */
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

    /** A line through the points, drawn in dashes 6 long with gaps of 4. */
    public static void dashed(Pen pen, double[] xs, double[] ys, double lineWidth) {
        double on = 6;
        double off = 4;
        double along = 0;
        for (int i = 1; i < xs.length; i++) {
            double x0 = xs[i - 1];
            double y0 = ys[i - 1];
            double dx = xs[i] - x0;
            double dy = ys[i] - y0;
            double length = Math.hypot(dx, dy);
            double done = 0;
            while (done < length) {
                double phase = along % (on + off);
                double piece = Math.min(length - done, phase < on ? on - phase : on + off - phase);
                if (phase < on) {
                    double f0 = done / length;
                    double f1 = (done + piece) / length;
                    pen.line(x0 + dx * f0, y0 + dy * f0, x0 + dx * f1, y0 + dy * f1, lineWidth, false);
                }
                done += piece;
                along += piece;
            }
        }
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

    private static void centred(Pen pen, String text, double centre, double baseline, double from, double to) {
        double w = pen.textWidth(text, false);
        pen.text(text, Math.max(from, Math.min(centre - w / 2, to - w)), baseline, false);
    }
}
