package com.dframework.towers;

import com.dframework.learning.Practice.Verdict;
import com.dframework.learning.Shapes;
import com.dframework.relativity.Pen;
import com.dframework.relativity.Pen.Ink;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Part 2: multiplying, as rows of dots that are all the same length, which can be turned round and cut in two. */
public final class MultiplyBoard extends TowersBoard {

    /** The most rows, and the most in each. */
    static final int MOST = 7;
    private static final double LEFT = 14;

    private int rows;
    private int columns;
    /** How many of each row are before the cut. */
    private int cut;
    /** Whether the rectangle has just been turned on its side. */
    private boolean turned;

    private double cell;
    private double top;
    /** What's being dragged: 1 for the corner, 2 for the cut, or 0. */
    private int held;

    MultiplyBoard() {
        super(2, "rows", "cut");
        reset();
    }

    @Override
    protected void start() {
        rows = 3;
        columns = 4;
        cut = 2;
        turned = false;
        held = 0;
    }

    @Override
    protected void set(String what, String[] with) {
        switch (what) {
            case "size" -> {
                rows = Integer.parseInt(with[0]);
                columns = Integer.parseInt(with[1]);
            }
            case "cut" -> cut = Integer.parseInt(with[0]);
            case "turned" -> turned = true;
            default -> throw new IllegalArgumentException(what);
        }
    }

    private boolean cutting() {
        return view().equals("cut");
    }

    /** A cut needs a dot on each side of it, so there are at least two in a row to cut. */
    private int length() {
        return cutting() ? Math.max(2, columns) : columns;
    }

    private int cut() {
        return within(1, cut, length() - 1);
    }

    void size(int down, int across) {
        rows = within(0, down, MOST);
        columns = within(cutting() ? 2 : 0, across, MOST);
        turned = false;
        changed();
    }

    void cutAfter(int many) {
        cut = within(1, many, length() - 1);
        changed();
    }

    private void turn() {
        int was = rows;
        rows = columns;
        columns = was;
        turned = true;
        changed();
    }

    private void moveCut() {
        cutAfter(cut() % (length() - 1) + 1);
    }

    @Override
    protected Verdict judge(String kind, String[] wanted) {
        int[] want = whole(wanted);
        String shown = rows + " × " + length();
        return switch (kind) {
            case "size" -> verdict(rows == want[0] && columns == want[1], WORDS.say("your size", shown));
            case "cut" -> verdict(rows == want[0] && cut() == want[1] && length() - cut() == want[2], WORDS.say("your cut", split()));
            // This many dots, but not in this rectangle, either way round.
            case "dots" -> verdict(rows * columns == want[0] && rows != want[1] && rows != want[2],
                    WORDS.say("your size", shown + " = " + rows * columns));
            default -> throw new IllegalArgumentException(kind);
        };
    }

    // ---- in words ---------------------------------------------------------------------------

    /** Such as "3 × (4 + 2)". */
    private String split() {
        return rows + " × (" + cut() + " + " + (length() - cut()) + ")";
    }

    @Override
    protected void say(List<Line> lines) {
        int across = length();
        int total = rows * across;
        if (cutting()) {
            int before = cut();
            int after = across - before;
            lines.add(strong(split() + " = " + total));
            lines.add(plain("cut is", rows + " × " + before, rows + " × " + after, rows * before, rows * after, total));
            lines.add(rows == 0 ? plain("no rows") : plain("cut rows", count("rows", rows, across), before, after));
            return;
        }
        lines.add(strong(rows + " × " + across + " = " + total));
        if (rows == 0) {
            lines.add(plain("no rows"));
        } else if (across == 0) {
            lines.add(plain("empty rows"));
        } else if (rows == 1) {
            lines.add(plain("one row", across));
        } else {
            lines.add(plain("adds", count("rows", rows, across), String.join(" + ", Collections.nCopies(rows, String.valueOf(across))) + " = " + total));
        }
        if (turned) {
            lines.add(plain("turned", count("rows", across, rows), across + " × " + rows, total));
        } else if (total > 0 && (rows == 1 || across == 1)) {
            lines.add(plain("changes nothing"));
        }
    }

    @Override
    protected List<Command> more() {
        List<Command> more = new ArrayList<>();
        more.add(cutting() ? button("move cut", this::moveCut) : button("turn round", this::turn));
        more.add(button("less rows", () -> size(rows - 1, length())));
        more.add(button("more rows", () -> size(rows + 1, length())));
        more.add(button("less columns", () -> size(rows, length() - 1)));
        more.add(button("more columns", () -> size(rows, length() + 1)));
        return more;
    }

    // ---- the picture ------------------------------------------------------------------------

    @Override
    protected void draw(Pen pen, double width, double height) {
        double text = pen.lineHeight();
        top = 20;
        // Always room for the most rows, so the dots never change size.
        cell = Math.min((height - top - text - 6) / MOST, (width - LEFT - pen.textWidth("+ 7 = 49", true) - 30) / MOST);
        int across = length();
        double right = LEFT + across * cell;
        double low = top + rows * cell;
        int before = cutting() ? cut() : across;

        pen.ink(Ink.ACCENT_FILL);
        pen.polygon(new double[] {LEFT, right, right, LEFT}, new double[] {top, top, low, low}, true);
        pen.ink(Ink.TEXT);
        pen.polyline(new double[] {LEFT, right, right, LEFT, LEFT}, new double[] {top, top, low, low, top}, 2);
        double size = cell * 0.66;
        double edge = (cell - size) / 2;
        pen.ink(Ink.ACCENT);
        for (int i = 0; i < rows; i++) {
            for (int j = 0; j < across; j++) {
                double x = LEFT + j * cell + edge;
                double y = top + i * cell + edge;
                if (j < before) {
                    pen.oval(x, y, size, size, true);
                } else {
                    pen.polyline(new double[] {x, x + size, x + size, x, x}, new double[] {y, y, y + size, y + size, y}, 2.5);
                }
            }
        }
        pen.ink(Ink.TEXT);
        if (cutting()) {
            double x = LEFT + before * cell;
            pen.line(x, top - 6, x, low + 4, Shapes.THICK, true);
            handle(pen, x, 9);
            pen.ink(Ink.TEXT);
            // Under each piece. In a small window they're pushed along, so they never touch.
            String first = rows + " × " + before;
            String second = rows + " × " + (across - before);
            double firstWide = pen.textWidth(first, true);
            double from = Math.max(2, LEFT + (before * cell - firstWide) / 2);
            double baseline = low + 5 + pen.ascent();
            pen.text(first, from, baseline, true);
            pen.text(second, Math.max(from + firstWide + 12, (x + right - pen.textWidth(second, true)) / 2), baseline, true);
        } else if (across > 0) {
            totals(pen, right, across);
        }
        handle(pen, right, low);
    }

    /** What the rows come to, so far, beside each one. If they're too close together for that, only the last. */
    private void totals(Pen pen, double right, int across) {
        boolean every = cell >= pen.lineHeight() * 0.95;
        for (int i = every ? 0 : rows - 1; i >= 0 && i < rows; i++) {
            boolean last = i == rows - 1;
            String total = String.valueOf(across * (i + 1));
            // The last one goes up a little, to leave room for the corner.
            pen.text(i == 0 ? total : every ? "+ " + across + " = " + total : "= " + total, right + 14,
                    Math.max(1, top + i * cell + (cell - pen.lineHeight()) / 2 - (last ? 2 : 0)) + pen.ascent(), last);
        }
    }

    /** Something to take hold of. */
    static void handle(Pen pen, double x, double y) {
        pen.ink(Ink.ACCENT);
        pen.oval(x - 7, y - 7, 14, 14, true);
    }

    @Override
    protected void down(double x, double y) {
        held = cutting() && (y < top - 2 || Math.abs(x - LEFT - cut() * cell) < 9 && y < top + rows * cell - 9) ? 2 : 1;
        move(x, y);
    }

    @Override
    protected void move(double x, double y) {
        if (cell <= 0) {
            return;
        }
        int across = (int) Math.round((x - LEFT) / cell);
        if (held == 2) {
            cutAfter(across);
        } else if (held == 1) {
            int down = (int) Math.round((y - top) / cell);
            if (down != rows || across != columns) {
                size(down, across);
            }
        }
    }

    @Override
    protected void up() {
        held = 0;
    }

    @Override
    protected void tap(Key key) {
        switch (key) {
            case LEFT -> size(rows, length() - 1);
            case RIGHT -> size(rows, length() + 1);
            case UP -> size(rows - 1, length());
            case DOWN -> size(rows + 1, length());
            default -> {
                if (cutting()) {
                    moveCut();
                } else {
                    turn();
                }
            }
        }
    }

    // ---- for the tests

    public double[] corner(int down, int across) {
        return new double[] {LEFT + across * cell, top + down * cell};
    }

    int[] shown() {
        return new int[] {rows, length(), cut()};
    }
}
