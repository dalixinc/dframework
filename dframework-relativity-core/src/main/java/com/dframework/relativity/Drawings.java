package com.dframework.relativity;

import java.util.ArrayList;
import java.util.List;

import com.dframework.relativity.Pen.Ink;

/**
 * Special Relativity's four pictures, drawn with a {@link Pen} into a box from (0, 0) to (width, height): the
 * rocket at rest beside the same rocket moving, the clock at rest beside the moving clock, and the two graphs.
 * Each keeps inside its box at any size, and says what it shows in words underneath.
 */
public final class Drawings {

    private static final double GAP = 6;

    private Drawings() {
    }

    // ---------------------------------------------------------------- length

    /** The rocket at rest, and below it the same rocket moving, shorter along its direction of motion. */
    public static void length(Pen pen, double width, double height, Relativity at) {
        double top = heading(pen, RelativityText.LENGTH_HEADING, width);
        double bottom = caption(pen, RelativityText.length(at), width, height);
        double line = pen.lineHeight();
        double rocketHeight = Math.max(8, Math.min(40, (bottom - top - 2 * line - 3 * GAP) / 2));
        double full = Math.max(20, width - 2 * GAP);
        double x = GAP;

        double y = top + GAP;
        pen.ink(Ink.MUTED);
        pen.text(RelativityText.AT_REST, x, y + pen.ascent(), false);
        double restTop = y + line;
        rocket(pen, x, restTop, full, rocketHeight);

        y = restTop + rocketHeight + GAP;
        pen.ink(Ink.MUTED);
        pen.text(RelativityText.MOVING, x, y + pen.ascent(), false);
        arrow(pen, width, y + pen.ascent());
        double movingTop = y + line;
        rocket(pen, x, movingTop, full * at.lengthRatio(), rocketHeight);

        // Guides from the ends of the rocket at rest, so the difference shows.
        pen.ink(Ink.GRID);
        pen.line(x, restTop, x, movingTop + rocketHeight, 1, true);
        pen.line(x + full, restTop, x + full, movingTop + rocketHeight, 1, true);
    }

    /** "Direction of motion →", at the right of the Moving line, if there's room. */
    private static void arrow(Pen pen, double width, double baseline) {
        String words = RelativityText.DIRECTION;
        double arrowLength = 24;
        double wordsWidth = pen.textWidth(words, false);
        double start = width - GAP - arrowLength - GAP - wordsWidth;
        if (start < pen.textWidth(RelativityText.MOVING, false) + 3 * GAP) {
            return;
        }
        pen.ink(Ink.MUTED);
        pen.text(words, start, baseline, false);
        double y = baseline - pen.ascent() / 3;
        double from = start + wordsWidth + GAP;
        double to = from + arrowLength;
        pen.line(from, y, to, y, 1.5, false);
        pen.polygon(new double[] {to, to - 6, to - 6}, new double[] {y, y - 4, y + 4}, true);
    }

    /** A rocket pointing right, filling the box: body, nose, two fins and a window. */
    static void rocket(Pen pen, double x, double y, double length, double height) {
        double bodyEnd = x + length * 0.78;
        double nose = x + length;
        double middle = y + height / 2;
        double finLength = length * 0.16;
        double[] outlineX = {x, bodyEnd, nose, bodyEnd, x};
        double[] outlineY = {y + height * 0.2, y + height * 0.2, middle, y + height * 0.8, y + height * 0.8};
        double[] topFinX = {x, x + finLength, x};
        double[] topFinY = {y, y + height * 0.2, y + height * 0.2};
        double[] bottomFinX = {x, x + finLength, x};
        double[] bottomFinY = {y + height, y + height * 0.8, y + height * 0.8};
        for (boolean fill : new boolean[] {true, false}) {
            pen.ink(fill ? Ink.ACCENT_FILL : Ink.ACCENT);
            pen.polygon(outlineX, outlineY, fill);
            pen.polygon(topFinX, topFinY, fill);
            pen.polygon(bottomFinX, bottomFinY, fill);
        }
        // The window is round at rest, as long as it is tall, and shortens with the rocket.
        double window = height * 0.3;
        double windowLength = Math.max(1, Math.min(window, length * 0.08));
        pen.oval(x + length * 0.6 - windowLength / 2, middle - window / 2, windowLength, window, false);
    }

    // ---------------------------------------------------------------- time

    /** The clock at rest beside the moving clock, after {@code restSeconds} at rest. */
    public static void clocks(Pen pen, double width, double height, Relativity at, double restSeconds) {
        double top = heading(pen, RelativityText.TIME_HEADING, width);
        double bottom = caption(pen, RelativityText.time(at), width, height);
        double line = pen.lineHeight();
        double half = width / 2;
        double radius = Math.max(6, Math.min((half - 2 * GAP) / 2, (bottom - top - 2 * line - 3 * GAP) / 2));
        double centreY = top + GAP + radius;
        double movingSeconds = restSeconds * at.timeRatio();
        clock(pen, half / 2, centreY, radius, restSeconds);
        clock(pen, half + half / 2, centreY, radius, movingSeconds);
        // Each clock's name, then what it shows, under it: two short lines fit beside each other.
        double labelY = centreY + radius + GAP + pen.ascent();
        pen.ink(Ink.MUTED);
        centred(pen, RelativityText.CLOCK_AT_REST, half / 2, labelY, 0, half);
        centred(pen, RelativityText.MOVING_CLOCK, half + half / 2, labelY, half, width);
        pen.ink(Ink.TEXT);
        centred(pen, RelativityText.seconds(restSeconds), half / 2, labelY + line, 0, half);
        centred(pen, RelativityText.seconds(movingSeconds), half + half / 2, labelY + line, half, width);
    }

    /** A clock face whose hand goes round once a minute. */
    static void clock(Pen pen, double cx, double cy, double r, double seconds) {
        pen.ink(Ink.ACCENT_FILL);
        pen.oval(cx - r, cy - r, 2 * r, 2 * r, true);
        pen.ink(Ink.ACCENT);
        pen.oval(cx - r, cy - r, 2 * r, 2 * r, false);
        pen.ink(Ink.MUTED);
        for (int i = 0; i < 12; i++) {
            double a = Math.toRadians(i * 30);
            double inner = i % 3 == 0 ? 0.78 : 0.86;
            pen.line(cx + Math.sin(a) * r * inner, cy - Math.cos(a) * r * inner, cx + Math.sin(a) * r * 0.95,
                    cy - Math.cos(a) * r * 0.95, 1, false);
        }
        double a = Math.toRadians(seconds % 60 * 6);
        pen.ink(Ink.TEXT);
        pen.line(cx, cy, cx + Math.sin(a) * r * 0.8, cy - Math.cos(a) * r * 0.8, 2, false);
        pen.oval(cx - 2.5, cy - 2.5, 5, 5, true);
    }

    // ---------------------------------------------------------------- graphs

    /** Length compared with at rest, against speed, with the chosen speed marked. */
    public static void lengthGraph(Pen pen, double width, double height, Relativity at) {
        graph(pen, width, height, RelativityText.LENGTH_GRAPH, at);
    }

    /** The moving clock's time compared with at rest, against speed, with the chosen speed marked. */
    public static void timeGraph(Pen pen, double width, double height, Relativity at) {
        graph(pen, width, height, RelativityText.TIME_GRAPH, at);
    }

    private static void graph(Pen pen, double width, double height, String title, Relativity at) {
        double top = heading(pen, title, width);
        double line = pen.lineHeight();
        double left = pen.textWidth("100%", false) + GAP;
        double right = width - pen.textWidth("1.0", false) / 2 - 2;
        double plotTop = top + GAP + pen.ascent() / 2;
        double plotBottom = height - 2 * line - 2;
        if (plotBottom - plotTop < 20 || right - left < 40) {
            return;
        }
        double plotWidth = right - left;
        double plotHeight = plotBottom - plotTop;

        for (int i = 0; i <= 4; i++) {
            double y = plotBottom - plotHeight * i / 4;
            pen.ink(Ink.GRID);
            pen.line(left, y, right, y, 1, false);
            pen.ink(Ink.MUTED);
            String label = (i * 25) + "%";
            pen.text(label, left - GAP - pen.textWidth(label, false), y + pen.ascent() / 2 - 1, false);
        }
        for (int i = 0; i <= 5; i++) {
            double x = left + plotWidth * i / 5;
            pen.ink(Ink.GRID);
            pen.line(x, plotTop, x, plotBottom, 1, false);
            pen.ink(Ink.MUTED);
            centred(pen, RelativityText.fraction(i / 5.0), x, plotBottom + pen.ascent() + 2, 0, width);
        }
        pen.ink(Ink.MUTED);
        centred(pen, RelativityText.GRAPH_SPEED_AXIS, left + plotWidth / 2, plotBottom + line + pen.ascent() + 2,
                0, width);

        List<double[]> curve = Relativity.curve(160);
        double[] xs = new double[curve.size()];
        double[] ys = new double[curve.size()];
        for (int i = 0; i < curve.size(); i++) {
            xs[i] = left + curve.get(i)[0] * plotWidth;
            ys[i] = plotBottom - curve.get(i)[1] * plotHeight;
        }
        pen.ink(Ink.ACCENT);
        pen.polyline(xs, ys, 2);

        double markX = left + at.speed() * plotWidth;
        double markY = plotBottom - at.lengthRatio() * plotHeight;
        pen.ink(Ink.TEXT);
        pen.line(markX, plotTop, markX, plotBottom, 1, true);
        pen.oval(markX - 4, markY - 4, 8, 8, true);
        String mark = RelativityText.mark(at);
        double markWidth = pen.textWidth(mark, true);
        // The curve falls from left to right, so the clear side of the dot is above it to the right, and below it
        // to the left: the words go above and to the right, or, if there isn't room there, below and to the left.
        boolean toTheRight = markX + 8 + markWidth <= right;
        double textX = toTheRight ? markX + 8 : markX - 8 - markWidth;
        double textY = toTheRight ? markY - 8 : markY + 8 + pen.ascent();
        textY = Math.max(plotTop + pen.ascent(), Math.min(textY, plotBottom - 4));
        pen.text(mark, Math.max(0, textX), textY, true);
    }

    // ---------------------------------------------------------------- words

    /** The heading at the top, wrapped to the width; returns where what's under it starts. */
    private static double heading(Pen pen, String heading, double width) {
        pen.ink(Ink.TEXT);
        List<String> lines = wrap(pen, heading, width, true);
        for (int i = 0; i < lines.size(); i++) {
            pen.text(lines.get(i), 0, i * pen.lineHeight() + pen.ascent(), true);
        }
        return lines.size() * pen.lineHeight();
    }

    /** The words at the bottom, wrapped to the width; returns where they start. */
    private static double caption(Pen pen, String words, double width, double height) {
        List<String> lines = wrap(pen, words, width);
        double start = height - lines.size() * pen.lineHeight();
        pen.ink(Ink.TEXT);
        for (int i = 0; i < lines.size(); i++) {
            pen.text(lines.get(i), 0, start + i * pen.lineHeight() + pen.ascent(), false);
        }
        return start;
    }

    /** Text centred on {@code centre}, moved along if need be to keep it between {@code from} and {@code to}. */
    private static void centred(Pen pen, String text, double centre, double baseline, double from, double to) {
        double w = pen.textWidth(text, false);
        pen.text(text, Math.max(from, Math.min(centre - w / 2, to - w)), baseline, false);
    }

    /** {@code text} broken into lines no wider than {@code width}, at spaces; a word wider than that has a line of its own. */
    public static List<String> wrap(Pen pen, String text, double width) {
        return wrap(pen, text, width, false);
    }

    private static List<String> wrap(Pen pen, String text, double width, boolean bold) {
        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" ")) {
            String tried = line.isEmpty() ? word : line + " " + word;
            if (pen.textWidth(tried, bold) <= width || line.isEmpty()) {
                line.setLength(0);
                line.append(tried);
            } else {
                lines.add(line.toString());
                line.setLength(0);
                line.append(word);
            }
        }
        if (!line.isEmpty()) {
            lines.add(line.toString());
        }
        return lines;
    }
}
