package com.dframework.sets;

import com.dframework.learning.Fraction;
import com.dframework.learning.Shapes;
import com.dframework.learning.Shapes.Box;
import com.dframework.relativity.Pen;
import com.dframework.relativity.Pen.Ink;
import java.util.ArrayList;
import java.util.List;

/**
 * The map of the number sets, each drawn inside the next. It grows as the lesson does. A number is shown in the smallest set it belongs
 * to. The irrational numbers have no box of their own: they're the real numbers outside the box of rational ones.
 */
final class NumberMap {

    /** The sets, from the smallest. */
    enum Kind {
        NATURALS("ℕ"), INTEGERS("ℤ"), RATIONALS("ℚ"),
        /** The algebraic numbers that are on the line. It has no sign, because books don't agree on one. */
        ALGEBRAIC(""), REALS("ℝ"), COMPLEX("ℂ");

        final String sign;

        Kind(String sign) {
            this.sign = sign;
        }

        boolean has(Fraction number) {
            return switch (this) {
                case NATURALS -> number.isWhole() && number.top().signum() > 0;
                case INTEGERS -> number.isWhole();
                default -> true;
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
    private static final double[][] STARTS = {{0}, {0.5, 0}, {0.67, 0.34, 0}, {0.8, 0.6, 0.33, 0}, {0.87, 0.74, 0.56, 0.3, 0},
            {0.87, 0.75, 0.63, 0.43, 0.21, 0}};
    /** How each set's line is drawn: how much of it, and then how far to the next piece. 0 is a whole line. */
    private static final int[][] PIECES = {{0, 1}, {14, 21}, {3, 9}, {7, 12}, {26, 32}, {0, 1}};

    private List<Kind> kinds = List.of();

    private final List<Box> boxes = new ArrayList<>();

    /** Draws the sets up to {@code widest}, and the number in its own, if it's in any of them. */
    void draw(Pen pen, Box in, Kind widest, Fraction number, Kind chosen) {
        Kind home = number == null || !widest.has(number) ? null : Kind.smallest(number);
        draw(pen, in, List.of(Kind.values()).subList(0, widest.ordinal() + 1), home, home == null ? "" : number.toString(), chosen);
    }

    /** Draws these sets, from the smallest, and a number in its home, unless that's null. */
    void draw(Pen pen, Box in, List<Kind> these, Kind home, String name, Kind chosen) {
        boxes.clear();
        kinds = these;
        int many = kinds.size();
        double line = pen.lineHeight();
        for (int i = 0; i < many; i++) {
            double depth = many - 1 - i;
            double x = in.x() + in.width() * STARTS[many - 1][i];
            boxes.add(new Box(x + 1, in.y() + depth * 5 + 1, in.x() + in.width() - depth * 6 - x - 2, in.height() - depth * 10 - 2));
        }
        for (int i = many - 1; i >= 0; i--) {
            Kind kind = kinds.get(i);
            Box box = boxes.get(i);
            pen.ink(kind == chosen ? Ink.ACCENT : Ink.TEXT);
            outline(pen, box, kind.ordinal(), kind == chosen);
            double x = box.x() + 8;
            double y = in.y() + (many - 1) * 5 + 4;
            pen.ink(Ink.TEXT);
            double room = (i == 0 ? box.x() + box.width() : boxes.get(i - 1).x()) - box.x() - 14;
            String heading = Board.WORDS.say("map " + kind.key(), kind.sign);
            pen.text(kind.sign.isEmpty() || pen.textWidth(heading, true) <= room ? heading : kind.sign, x, y + pen.ascent(), true);
            pen.ink(Ink.MUTED);
            // What's outside the box inside this one has a name too, such as irrational.
            String examples = Board.WORDS.say(kind == Kind.REALS ? "some reals " + kinds.get(i - 1).key() : "some " + kind.key());
            // Not where the number has to go, if there isn't room for both.
            double under = kind == home ? 2 * line + 10 + line * 1.15 : 2 * line;
            if (y + under < box.y() + box.height() && pen.textWidth(examples, false) <= room) {
                pen.text(examples, x, y + line + pen.ascent(), false);
            }
            if (kind == home) {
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
        double on = PIECES[which][0];
        double step = PIECES[which][1];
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
                return kinds.get(i);
            }
        }
        return null;
    }
}
