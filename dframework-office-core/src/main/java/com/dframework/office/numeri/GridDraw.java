package com.dframework.office.numeri;

import com.dframework.office.numeri.CellFormat.Align;
import com.dframework.office.numeri.CellFormat.Borders;
import com.dframework.office.numeri.CellFormat.Edge;
import com.dframework.office.verba.Letters;
import com.dframework.office.verba.Look;
import com.dframework.office.verba.Pen;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * Draws a sheet's cells, the same on a screen, on paper and in a PDF. Everything is in points from the top left corner of A1.
 * Text that's too wide goes on over empty cells beside it. A number never does, as half of one would mislead: it's ### instead.
 */
public final class GridDraw {

    public static final String FONT = "Liberation Sans";
    public static final double SIZE = 10;
    /** The thin lines between the cells. */
    public static final int LINE = 0xD9D9D9;
    /** Between a cell's side and its text. */
    private static final double PAD = 2;
    /** How far the letters stand above the bottom of the cell. */
    private static final double RISE = 3.5;
    /** How many columns away a text can start and still reach here. */
    private static final int REACH = 60;

    private final Workbook book;
    private final int sheet;
    private final Sheet shown;
    private final Marks marks;
    private final Places rows;
    private final Places columns;
    private final Set<String> missing = new TreeSet<>();

    public GridDraw(Workbook book, int sheet, Marks marks) {
        this.book = book;
        this.sheet = sheet;
        this.shown = book.book().sheet(sheet);
        this.marks = marks;
        this.rows = Places.rows(shown);
        this.columns = Places.columns(shown);
    }

    public Places rows() {
        return rows;
    }

    public Places columns() {
        return columns;
    }

    Set<String> missing() {
        return missing;
    }

    /** Some text, and the columns that it goes over. */
    private record Written(int row, int from, int to, Runnable draw) {
    }

    /** @param lines whether to draw the thin lines between the cells */
    public void draw(Area area, boolean lines, Pen pen) {
        double left = columns.start(area.left());
        double right = columns.end(area.right());
        List<Written> written = new ArrayList<>();
        Set<Long> covered = new HashSet<>();
        for (int row = area.top(); row <= area.bottom(); row++) {
            for (Written each : row(row, area, left, right, pen)) {
                written.add(each);
                for (int column = each.from; column < each.to; column++) {
                    covered.add(key(row, column));
                }
            }
        }
        for (int row = area.top(); row <= area.bottom(); row++) {
            double y = rows.start(row);
            double high = rows.size(row);
            for (int column = area.left(); column <= area.right(); column++) {
                Integer fill = shown.format(row, column).fill();
                double x = columns.start(column);
                double wide = columns.size(column);
                if (fill != null) {
                    pen.box(x, y, wide, high, fill);
                } else if (lines) {
                    if (!covered.contains(key(row, column))) {
                        pen.box(x + wide - 0.5, y, 0.5, high, LINE);
                    }
                    pen.box(x, y + high - 0.5, wide, 0.5, LINE);
                }
            }
        }
        written.forEach(each -> each.draw.run());
        for (int row = area.top(); row <= area.bottom(); row++) {
            for (int column = area.left(); column <= area.right(); column++) {
                borders(row, column, pen);
            }
        }
    }

    private static long key(int row, int column) {
        return (long) row * Area.COLUMNS + column;
    }

    private void borders(int row, int column, Pen pen) {
        Borders borders = shown.format(row, column).borders();
        if (borders.equals(Borders.NONE)) {
            return;
        }
        double x = columns.start(column);
        double y = rows.start(row);
        double wide = columns.size(column);
        double high = rows.size(row);
        across(borders.top(), x, y, wide, pen);
        across(borders.bottom(), x, y + high, wide, pen);
        down(borders.left(), x, y, high, pen);
        down(borders.right(), x + wide, y, high, pen);
    }

    private static void across(Edge edge, double x, double y, double wide, Pen pen) {
        if (edge != null) {
            double thick = edge.weight().points();
            pen.box(x - thick / 2, y - thick / 2, wide + thick, thick, edge.colour());
        }
    }

    private static void down(Edge edge, double x, double y, double high, Pen pen) {
        if (edge != null) {
            double thick = edge.weight().points();
            pen.box(x - thick / 2, y - thick / 2, thick, high + thick, edge.colour());
        }
    }

    /** What's written in a row, with what comes into view from either side. */
    private List<Written> row(int row, Area area, double left, double right, Pen pen) {
        List<Written> all = new ArrayList<>();
        if (rows.size(row) < 4) {
            return all;   // it's hidden, or as good as
        }
        int first = Math.max(0, area.left() - REACH);
        int last = Math.min(Area.COLUMNS - 1, area.right() + REACH);
        shown.grid().each(new Area(row, first, row, last), (r, column, cell) -> {
            if (!cell.blank()) {
                Written one = cell(row, column, cell.format(), left, right, pen);
                if (one != null) {
                    all.add(one);
                }
            }
        });
        return all;
    }

    private Written cell(int row, int column, CellFormat format, double left, double right, Pen pen) {
        Value value = book.value(sheet, row, column);
        String text = format.number().show(value, marks);
        double start = columns.start(column);
        double end = columns.end(column);
        boolean inside = end > left && start < right;
        if (text.isEmpty() || !inside && !(value instanceof Value.Text)) {
            return null;
        }
        Look look = new Look(FONT, SIZE, format.bold(), format.italic(), false, false, format.colour() == null ? 0 : format.colour(), null, null);
        Letters letters = Letters.of(text, look);
        Align align = format.alignOf(value);
        double room = end - start - 2 * PAD;
        int from = column;
        int to = column;
        if (letters.width() > room && !(value instanceof Value.Text)) {
            letters = Letters.of("#".repeat(Math.max(1, (int) (room / Letters.of("#", look).width()))), look);
        } else if (letters.width() > room) {
            double over = letters.width() - room;
            double before = align == Align.LEFT ? 0 : align == Align.RIGHT ? over : over / 2;
            while (start - columns.start(from) < before && from > 0 && shown.content(row, from - 1) == Value.EMPTY) {
                from--;
            }
            while (columns.end(to) - end < over - before && to < Area.COLUMNS - 1 && shown.content(row, to + 1) == Value.EMPTY) {
                to++;
            }
        }
        double x = switch (align) {
            case LEFT -> start + PAD;
            case RIGHT -> end - PAD - letters.width();
            case CENTRE -> (start + end - letters.width()) / 2;
        };
        // Only whole letters, and only where there's room for them.
        double most = Math.min(right, columns.end(to));
        double least = Math.max(left, columns.start(from));
        if (x + letters.width() < least || x > most) {
            return null;
        }
        missing.addAll(letters.missing());
        double cut = Math.max(0, least - x);
        boolean whole = x >= least - 0.01 && x + letters.width() <= most + 0.01;
        Letters seen = whole || !(value instanceof Value.Text) ? letters : Letters.part(text, look, cut, most - x);
        double at = whole ? x : x + (cut == 0 ? 0 : letters.width() - Letters.part(text, look, cut, Double.MAX_VALUE).width());
        double base = Math.max(rows.start(row) + SIZE * 0.8, rows.end(row) - RISE);
        return new Written(row, from, to, () -> seen.draw(pen, at, base));
    }

    /** How wide a column has to be for all that's in it, or null if there's nothing. */
    public Double fitting(int column, Area within) {
        double[] most = new double[1];
        shown.grid().each(new Area(within.top(), column, within.bottom(), column), (row, c, cell) -> {
            if (!cell.blank()) {
                String text = cell.format().number().show(book.value(sheet, row, column), marks);
                Look look = new Look(FONT, SIZE, cell.format().bold(), cell.format().italic(), false, false, 0, null, null);
                most[0] = Math.max(most[0], text.length() > 1000 ? Sheet.MOST_SIZE : Letters.of(text, look).width());
            }
        });
        return most[0] == 0 ? null : Math.min(Sheet.MOST_SIZE, Math.ceil(most[0] + 2 * PAD + 1));
    }
}
