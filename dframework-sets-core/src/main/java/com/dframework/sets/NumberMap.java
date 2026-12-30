package com.dframework.sets;

import com.dframework.learning.Fraction;
import com.dframework.relativity.Pen;
import com.dframework.relativity.Pen.Ink;
import com.dframework.sets.Shapes.Box;
import java.util.ArrayList;
import java.util.List;

/**
 * The map of the number sets, each drawn inside the next: the counting numbers, the integers, and the rational numbers. It grows as the
 * lesson does. A number is shown in the smallest set it belongs to.
 */
final class NumberMap {

    /** The sets, from the smallest. */
    enum Kind {
        NATURALS("ℕ"), INTEGERS("ℤ"), RATIONALS("ℚ");

        final String sign;

        Kind(String sign) {
            this.sign = sign;
        }

        boolean has(Fraction number) {
            return switch (this) {
                case NATURALS -> number.isWhole() && number.top().signum() > 0;
                case INTEGERS -> number.isWhole();
                case RATIONALS -> true;
            };
        }

        String key() {
            return name().toLowerCase(java.util.Locale.ROOT);
        }

        static Kind smallest(Fraction number) {
            return NATURALS.has(number) ? NATURALS : INTEGERS.has(number) ? INTEGERS : RATIONALS;
        }
    }

    /** Where each set's box starts, as a part of the width, by how many sets are shown. */
    private static final double[][] STARTS = {{0}, {0.5, 0}, {0.67, 0.34, 0}};

    private final List<Box> boxes = new ArrayList<>();

    /** Draws the sets up to {@code widest}, and the number in its own, if it's in any of them. */
    void draw(Pen pen, Box in, Kind widest, Fraction number, Kind chosen) {
        boxes.clear();
        int many = widest.ordinal() + 1;
        double line = pen.lineHeight();
        for (int i = 0; i < many; i++) {
            double depth = many - 1 - i;
            double x = in.x() + in.width() * STARTS[many - 1][i];
            boxes.add(new Box(x + 1, in.y() + depth * 5 + 1, in.x() + in.width() - depth * 6 - x - 2, in.height() - depth * 10 - 2));
        }
        Kind home = number == null || !widest.has(number) ? null : Kind.smallest(number);
        for (int i = many - 1; i >= 0; i--) {
            Kind kind = Kind.values()[i];
            Box box = boxes.get(i);
            pen.ink(kind == chosen ? Ink.ACCENT : Ink.TEXT);
            outline(pen, box, i, kind == chosen);
            double x = box.x() + 8;
            double y = in.y() + (many - 1) * 5 + 4;
            pen.ink(Ink.TEXT);
            pen.text(Board.WORDS.say("map " + kind.key(), kind.sign), x, y + pen.ascent(), true);
            double room = (i == 0 ? box.x() + box.width() : boxes.get(i - 1).x()) - box.x() - 14;
            pen.ink(Ink.MUTED);
            String examples = Board.WORDS.say("some " + kind.key());
            // Not where the number has to go, if there isn't room for both.
            double under = kind == home ? 2 * line + 10 + line * 1.15 : 2 * line;
            if (y + under < box.y() + box.height() && pen.textWidth(examples, false) <= room) {
                pen.text(examples, x, y + line + pen.ascent(), false);
            }
            if (kind == home) {
                String name = number.toString();
                double wide = Math.min(room, pen.textWidth(name, true) + line);
                double high = line * 1.15;
                Shapes.token(pen, new Box(x, Math.min(y + 2 * line + 6, box.y() + box.height() - high - 4), wide, high), name, true);
            }
        }
    }

    /** Each set has its own kind of line, as the rings do. */
    private static void outline(Pen pen, Box box, int which, boolean chosen) {
        double thick = chosen ? 4 : 2.5;
        double right = box.x() + box.width();
        double low = box.y() + box.height();
        double[][] sides = {{box.x(), box.y(), right, box.y()}, {right, box.y(), right, low}, {right, low, box.x(), low}, {box.x(), low, box.x(), box.y()}};
        double on = which == 0 ? 0 : which == 1 ? 14 : 3;
        double step = which == 1 ? 21 : 9;
        for (double[] side : sides) {
            if (on == 0) {
                pen.line(side[0], side[1], side[2], side[3], thick, false);
                continue;
            }
            double length = Math.abs(side[2] - side[0]) + Math.abs(side[3] - side[1]);
            for (double at = 0; at < length; at += step) {
                double a = at / length;
                double b = Math.min(1, (at + on) / length);
                pen.line(side[0] + (side[2] - side[0]) * a, side[1] + (side[3] - side[1]) * a, side[0] + (side[2] - side[0]) * b, side[1] + (side[3] - side[1]) * b, thick, false);
            }
        }
    }

    /** The set at a place, the smallest if there are several, or null. */
    Kind at(double x, double y) {
        for (int i = 0; i < boxes.size(); i++) {
            if (boxes.get(i).has(x, y)) {
                return Kind.values()[i];
            }
        }
        return null;
    }
}
