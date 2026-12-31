package com.dframework.sets;

import com.dframework.relativity.Drawings;
import com.dframework.relativity.Pen;
import com.dframework.relativity.Pen.Ink;
import java.util.Arrays;
import java.util.List;

/** The shapes that both parts draw. Their lines are thick, so they can be seen in a recording. */
final class Shapes {

    static final double THICK = 3;
    static final double GAP = 8;

    record Box(double x, double y, double width, double height) {

        boolean has(double px, double py) {
            return px >= x && px <= x + width && py >= y && py <= y + height;
        }

        boolean meets(Box other, double gap) {
            return x < other.x + other.width + gap && other.x < x + width + gap && y < other.y + other.height + gap && other.y < y + height + gap;
        }
    }

    private Shapes() {
    }

    /** Where something being dragged goes: under the pointer, but never past the edge. */
    static Box under(double x, double y, double width, double height, double within, double high) {
        return new Box(Math.max(2, Math.min(within - width - 2, x - width / 2)), Math.max(2, Math.min(high - height - 2, y - height / 2)), width, height);
    }

    /** A ring: solid, or with this many steps of line and then of gap. It stops at the boxes it would run through. */
    static void ring(Pen pen, double cx, double cy, double radius, int on, int off, List<Box> clear) {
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
    static void token(Pen pen, Box box, String name, boolean chosen) {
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
    static void label(Pen pen, String name, double x, double baseline, double within, boolean bold) {
        double wide = pen.textWidth(name, bold);
        pen.text(name, Math.max(2, Math.min(within - wide - 2, x - wide / 2)), baseline, bold);
    }

    /** Words down the side, wrapped to fit. */
    static final class Column {

        private final Pen pen;
        private final double width;
        private double y;

        Column(Pen pen, double width) {
            this.pen = pen;
            this.width = width;
        }

        Column say(String text, Ink ink, boolean bold) {
            pen.ink(ink);
            for (String each : text.split("\n")) {
                for (String line : wrap(pen, each, width, bold)) {
                    pen.text(line, 0, y + pen.ascent(), bold);
                    y += pen.lineHeight();
                }
            }
            return this;
        }

        double needs(String text, boolean bold) {
            double lines = 0;
            for (String each : text.split("\n")) {
                lines += wrap(pen, each, width, bold).size();
            }
            return lines * pen.lineHeight();
        }

        Column gap() {
            y += GAP;
            return this;
        }

        double height() {
            return y;
        }
    }

    static List<String> wrap(Pen pen, String text, double width, boolean bold) {
        // Bold is wider, so it wraps as though there were less room.
        double narrower = bold ? width * Math.min(1, pen.textWidth(text, false) / Math.max(1, pen.textWidth(text, true))) - 2 : width;
        return Drawings.wrap(pen, text, Math.max(40, narrower));
    }
}
