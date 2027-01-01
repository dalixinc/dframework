package com.dframework.learning;

import com.dframework.relativity.Drawings;
import com.dframework.relativity.Pen;
import com.dframework.relativity.Pen.Ink;
import java.util.Arrays;
import java.util.List;

/** The shapes that lessons draw. Their lines are thick, so they can be seen in a recording. */
public final class Shapes {

    public static final double THICK = 3;
    public static final double GAP = 8;

    public record Box(double x, double y, double width, double height) {

        public boolean has(double px, double py) {
            return px >= x && px <= x + width && py >= y && py <= y + height;
        }

        public boolean meets(Box other, double gap) {
            return x < other.x + other.width + gap && other.x < x + width + gap && y < other.y + other.height + gap && other.y < y + height + gap;
        }
    }

    private Shapes() {
    }

    /** Where something being dragged goes: under the pointer, but never past the edge. */
    public static Box under(double x, double y, double width, double height, double within, double high) {
        return new Box(Math.max(2, Math.min(within - width - 2, x - width / 2)), Math.max(2, Math.min(high - height - 2, y - height / 2)), width, height);
    }

    /** A ring: solid, or with this many steps of line and then of gap. It stops at the boxes it would run through. */
    public static void ring(Pen pen, double cx, double cy, double radius, int on, int off, List<Box> clear) {
        int steps = 360;
        double[] xs = new double[steps + 1];
        double[] ys = new double[steps + 1];
        int many = 0;
        for (int i = 0; i <= steps; i++) {
            double angle = 2 * Math.PI * i / steps;
            double x = cx + radius * Math.cos(angle);
            double y = cy + radius * Math.sin(angle);
            boolean hidden = clear.stream().anyMatch(box -> box.has(x, y));
            if (!hidden) {
                xs[many] = x;
                ys[many++] = y;
            }
            if (hidden || i == steps || off > 0 && i % (on + off) == on) {
                if (many > 1) {
                    pen.polyline(Arrays.copyOf(xs, many), Arrays.copyOf(ys, many), THICK);
                }
                many = 0;
            }
            if (off > 0 && i % (on + off) >= on && (i + 1) % (on + off) != 0) {
                many = 0;
            }
        }
    }

    /** A thing with its name on it. The chosen one has a thick outline. */
    public static void token(Pen pen, Box box, String name, boolean chosen) {
        double r = box.height / 2;
        int steps = 12;
        double[] xs = new double[2 * steps + 3];
        double[] ys = new double[2 * steps + 3];
        for (int i = 0; i <= steps; i++) {
            double angle = Math.PI * i / steps;
            xs[i] = box.x + box.width - r + r * Math.sin(angle);
            ys[i] = box.y + r - r * Math.cos(angle);
            xs[steps + 1 + i] = box.x + r - r * Math.sin(angle);
            ys[steps + 1 + i] = box.y + r + r * Math.cos(angle);
        }
        xs[2 * steps + 2] = xs[0];
        ys[2 * steps + 2] = ys[0];
        pen.ink(Ink.ACCENT_FILL);
        pen.polygon(xs, ys, true);
        pen.ink(chosen ? Ink.ACCENT : Ink.MUTED);
        pen.polyline(xs, ys, chosen ? THICK : 1.5);
        pen.ink(Ink.TEXT);
        pen.text(name, box.x + (box.width - pen.textWidth(name, true)) / 2, box.y + (box.height - pen.lineHeight()) / 2 + pen.ascent(), true);
    }

    /** A name with its middle at {@code x}, but never past the edge. */
    public static void label(Pen pen, String name, double x, double baseline, double within, boolean bold) {
        double wide = pen.textWidth(name, bold);
        pen.text(name, Math.max(2, Math.min(within - wide - 2, x - wide / 2)), baseline, bold);
    }

    /** An arrowhead at the end of a line: pointing right if {@code way} is 1, and left if it's −1. */
    public static void arrow(Pen pen, double x, double y, int way) {
        pen.polygon(new double[] {x, x - way * 9, x - way * 9}, new double[] {y, y - 6, y + 6}, true);
    }

    /** A hop along a line, from one place to another, which rises this high above it. It's solid, or broken. */
    public static void hop(Pen pen, double from, double to, double y, double high, boolean broken) {
        double[] xs = new double[13];
        double[] ys = new double[13];
        for (int i = 0; i <= 12; i++) {
            double angle = Math.PI * i / 12;
            xs[i] = (from + to) / 2 - (to - from) / 2 * Math.cos(angle);
            ys[i] = y - high * Math.sin(angle);
        }
        if (!broken) {
            pen.polyline(xs, ys, 2.5);
            return;
        }
        for (int i = 0; i < 12; i += 2) {
            pen.line(xs[i], ys[i], xs[i + 1], ys[i + 1], 2.5, false);
        }
    }

    /** Words down the side, wrapped to fit. */
    public static final class Column {

        private final Pen pen;
        private final double width;
        private double y;

        public Column(Pen pen, double width) {
            this.pen = pen;
            this.width = width;
        }

        public Column say(String text, Ink ink, boolean bold) {
            pen.ink(ink);
            for (String each : text.split("\n")) {
                for (String line : wrap(pen, each, width, bold)) {
                    pen.text(line, 0, y + pen.ascent(), bold);
                    y += pen.lineHeight();
                }
            }
            return this;
        }

        public double needs(String text, boolean bold) {
            double lines = 0;
            for (String each : text.split("\n")) {
                lines += wrap(pen, each, width, bold).size();
            }
            return lines * pen.lineHeight();
        }

        public Column gap() {
            y += GAP;
            return this;
        }

        public double height() {
            return y;
        }
    }

    public static List<String> wrap(Pen pen, String text, double width, boolean bold) {
        // Bold is wider, so it wraps as though there were less room.
        double narrower = bold ? width * Math.min(1, pen.textWidth(text, false) / Math.max(1, pen.textWidth(text, true))) - 2 : width;
        return Drawings.wrap(pen, text, Math.max(40, narrower));
    }
}
