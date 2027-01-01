package com.dframework.towers;

import com.dframework.relativity.Pen;
import com.dframework.relativity.Pen.Ink;
import java.util.function.IntFunction;

/** Lines one above another, with one chosen, and a note beside each. If they don't all fit, the chosen one is kept in the middle. */
final class Rows {

    private int first;
    private double high;

    void draw(Pen pen, double width, double height, int all, int chosen, double textAt, double noteAt, IntFunction<String> text, IntFunction<String> note) {
        high = Math.max(pen.lineHeight() + 3, height / all);
        int fit = Math.max(1, Math.min(all, (int) (height / high + 0.01)));
        first = TowersBoard.within(0, chosen - fit / 2, all - fit);
        for (int i = 0; i < fit; i++) {
            int row = first + i;
            double y = i * high;
            if (row == chosen) {
                double right = width - 4;
                double low = y + high - 1;
                pen.ink(Ink.ACCENT_FILL);
                pen.polygon(new double[] {4, right, right, 4}, new double[] {y + 1, y + 1, low, low}, true);
                pen.ink(Ink.ACCENT);
                pen.polyline(new double[] {4, right, right, 4, 4}, new double[] {y + 1, y + 1, low, low, y + 1}, 2.5);
            }
            double baseline = y + (high - pen.lineHeight()) / 2 + pen.ascent();
            pen.ink(Ink.TEXT);
            pen.text(text.apply(row), textAt, baseline, row == chosen);
            pen.ink(row == chosen ? Ink.TEXT : Ink.MUTED);
            pen.text(note.apply(row), noteAt, baseline, false);
        }
    }

    boolean drawn() {
        return high > 0;
    }

    /** Which line is here. */
    int at(double y) {
        return first + (int) Math.floor(y / high);
    }
}
