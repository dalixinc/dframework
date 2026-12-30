package com.dframework.office.numeri;

import java.util.ArrayList;
import java.util.List;

/**
 * What a screen shows of a sheet: the letters and numbers along its edges, the rows and columns that stay, and the rest as far
 * as it's been scrolled. It says where everything is and what's under the pointer, in the screen's own units.
 *
 * @param scale how many of the screen's units a point is
 * @param left  how far it's been scrolled, in points, past what stays
 */
public record Sight(Sheet sheet, Places rows, Places columns, double scale, double wide, double high, double left, double top) {

    /** The heading over the columns is this high, and the one beside the rows this wide, in points. */
    private static final double HEAD_HIGH = 16;
    private static final double HEAD_WIDE = 38;
    /** How near an edge has to be, to be dragged. */
    private static final double NEAR = 4;

    /** Somewhere on the screen. */
    public record Box(double x, double y, double wide, double high) {

        public boolean contains(double px, double py) {
            return px >= x && py >= y && px < x + wide && py < y + high;
        }
    }

    /**
     * One part of the sheet, of up to four.
     *
     * @param box where it is. Nothing of it is drawn outside
     * @param x   where the sheet's first column would start
     * @param y   where its first row would
     */
    public record Pane(Area area, Box box, double x, double y) {
    }

    /** What's under the pointer. An edge is the end of its row or column, to be dragged. */
    public enum On {
        CELL, COLUMN, ROW, CORNER, COLUMN_EDGE, ROW_EDGE
    }

    /** What's here. */
    public record Hit(On on, int row, int column) {
    }

    public static Sight of(Sheet sheet, double scale, double wide, double high, double left, double top) {
        return new Sight(sheet, Places.rows(sheet), Places.columns(sheet), scale, wide, high, left, top);
    }

    public double headWide() {
        return HEAD_WIDE * scale;
    }

    public double headHigh() {
        return HEAD_HIGH * scale;
    }

    /** Where what stays ends, and the rest starts. It never takes the whole screen, or nothing else could be seen. */
    private double keptRight() {
        return headWide() + Math.min(columns.start(sheet.frozenColumns()) * scale, Math.max(0, wide - headWide()) * 0.8);
    }

    private double keptBottom() {
        return headHigh() + Math.min(rows.start(sheet.frozenRows()) * scale, Math.max(0, high - headHigh()) * 0.8);
    }

    /** Where the first column would start, among those that scroll. */
    private double originX() {
        return keptRight() - (columns.start(sheet.frozenColumns()) + left) * scale;
    }

    private double originY() {
        return keptBottom() - (rows.start(sheet.frozenRows()) + top) * scale;
    }

    /** The parts to draw. */
    public List<Pane> panes() {
        List<Pane> panes = new ArrayList<>();
        double right = keptRight();
        double bottom = keptBottom();
        boolean across = sheet.frozenColumns() > 0;
        boolean down = sheet.frozenRows() > 0;
        if (across && down) {
            pane(panes, new Box(headWide(), headHigh(), right - headWide(), bottom - headHigh()), headWide(), headHigh());
        }
        if (down) {
            pane(panes, new Box(right, headHigh(), wide - right, bottom - headHigh()), originX(), headHigh());
        }
        if (across) {
            pane(panes, new Box(headWide(), bottom, right - headWide(), high - bottom), headWide(), originY());
        }
        pane(panes, new Box(right, bottom, wide - right, high - bottom), originX(), originY());
        return panes;
    }

    private void pane(List<Pane> panes, Box box, double x, double y) {
        if (box.wide > 0 && box.high > 0) {
            Area area = Area.between(rows.at((box.y - y) / scale), columns.at((box.x - x) / scale), rows.at((box.y + box.high - y) / scale - 0.001),
                    columns.at((box.x + box.wide - x) / scale - 0.001));
            panes.add(new Pane(area, box, x, y));
        }
    }

    /** Where some cells are in a pane, whether or not they're seen. */
    public Box box(Pane pane, Area area) {
        double x = pane.x + columns.start(area.left()) * scale;
        double y = pane.y + rows.start(area.top()) * scale;
        return new Box(x, y, pane.x + columns.end(area.right()) * scale - x, pane.y + rows.end(area.bottom()) * scale - y);
    }

    /** Where a cell is on the screen, or null if it's out of sight. */
    public Box cell(int row, int column) {
        for (Pane pane : panes()) {
            if (pane.area.contains(row, column)) {
                return box(pane, Area.of(row, column));
            }
        }
        return null;
    }

    private int columnAt(double x) {
        return columns.at((x - (x < keptRight() ? headWide() : originX())) / scale);
    }

    private int rowAt(double y) {
        return rows.at((y - (y < keptBottom() ? headHigh() : originY())) / scale);
    }

    /** What's here. Outside the cells it's the nearest one. */
    public Hit at(double x, double y) {
        boolean head = y < headHigh();
        boolean side = x < headWide();
        if (head && side) {
            return new Hit(On.CORNER, 0, 0);
        }
        int column = columnAt(Math.max(x, headWide()));
        int row = rowAt(Math.max(y, headHigh()));
        if (head) {
            double from = x < keptRight() ? headWide() : originX();
            if (from + columns.end(column) * scale - x < NEAR) {
                return new Hit(On.COLUMN_EDGE, 0, column);
            }
            return column > 0 && x - from - columns.start(column) * scale < NEAR ? new Hit(On.COLUMN_EDGE, 0, column - 1) : new Hit(On.COLUMN, 0, column);
        }
        if (side) {
            double from = y < keptBottom() ? headHigh() : originY();
            if (from + rows.end(row) * scale - y < NEAR) {
                return new Hit(On.ROW_EDGE, row, 0);
            }
            return row > 0 && y - from - rows.start(row) * scale < NEAR / 2 ? new Hit(On.ROW_EDGE, row - 1, 0) : new Hit(On.ROW, row, 0);
        }
        return new Hit(On.CELL, row, column);
    }

    /** The cell that's nearest, for a drag that has gone past the edge. */
    public Hit nearest(double x, double y) {
        return new Hit(On.CELL, rowAt(Math.clamp(y, headHigh(), Math.max(headHigh(), high + 20))), columnAt(Math.clamp(x, headWide(), Math.max(headWide(), wide + 20))));
    }

    public Sight scrolled(double toLeft, double toTop) {
        double mostLeft = columns.start(Area.COLUMNS) - columns.start(sheet.frozenColumns()) - (wide - keptRight()) / scale;
        double mostTop = rows.start(Area.ROWS) - rows.start(sheet.frozenRows()) - (high - keptBottom()) / scale;
        return new Sight(sheet, rows, columns, scale, wide, high, Math.clamp(toLeft, 0, Math.max(0, mostLeft)), Math.clamp(toTop, 0, Math.max(0, mostTop)));
    }

    /** Scrolled no further than it takes to show this cell. */
    public Sight showing(int row, int column) {
        double toLeft = left;
        double toTop = top;
        if (column >= sheet.frozenColumns()) {
            double from = columns.start(column) - columns.start(sheet.frozenColumns());
            double room = (wide - keptRight()) / scale;
            toLeft = Math.min(from, Math.max(left, from + Math.min(columns.size(column), room) - room));
        }
        if (row >= sheet.frozenRows()) {
            double from = rows.start(row) - rows.start(sheet.frozenRows());
            double room = (high - keptBottom()) / scale;
            toTop = Math.min(from, Math.max(top, from + Math.min(rows.size(row), room) - room));
        }
        return scrolled(toLeft, toTop);
    }

    /** How many rows a screen is, to go up or down by. */
    public int screen() {
        return Math.max(1, (int) ((high - keptBottom()) / scale / Sheet.USUAL_HEIGHT) - 1);
    }

    /** How much there is to scroll in each direction, in points: what's used and a little more, or as far as it's been scrolled. */
    public double longest(boolean down) {
        Area used = sheet.grid().used();
        if (down) {
            double room = (high - keptBottom()) / scale;
            double filled = rows.end(used == null ? 0 : used.bottom()) - rows.start(sheet.frozenRows());
            return Math.min(rows.start(Area.ROWS) - rows.start(sheet.frozenRows()), Math.max(filled, top + room) + room);
        }
        double room = (wide - keptRight()) / scale;
        double filled = columns.end(used == null ? 0 : used.right()) - columns.start(sheet.frozenColumns());
        return Math.min(columns.start(Area.COLUMNS) - columns.start(sheet.frozenColumns()), Math.max(filled, left + room) + room / 2);
    }

    /** How much of that is seen at once. */
    public double seen(boolean down) {
        return Math.max(1, down ? (high - keptBottom()) / scale : (wide - keptRight()) / scale);
    }
}
