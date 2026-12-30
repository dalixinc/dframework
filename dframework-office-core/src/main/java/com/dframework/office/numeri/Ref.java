package com.dframework.office.numeri;

import java.util.Locale;

/**
 * Where a formula refers to: a cell, or some cells in a rectangle.
 *
 * @param sheet the sheet's name, or null for the formula's own
 * @param one   whether it's written as one cell, not as a range
 * @param fixed which of its rows and columns have a $, so that they stay when the formula is copied
 */
record Ref(String sheet, Area area, boolean one, Fixed fixed) {

    record Fixed(boolean top, boolean left, boolean bottom, boolean right) {
        static final Fixed NONE = new Fixed(false, false, false, false);
    }

    /** As it's written in a formula. */
    String text() {
        return (sheet == null ? "" : quoted(sheet) + "!") + cells();
    }

    String cells() {
        if (one) {
            return cell(area.top(), area.left(), fixed.top, fixed.left);
        }
        if (area.wholeColumns()) {
            return (fixed.left ? "$" : "") + Area.column(area.left()) + ":" + (fixed.right ? "$" : "") + Area.column(area.right());
        }
        if (area.wholeRows()) {
            return (fixed.top ? "$" : "") + (area.top() + 1) + ":" + (fixed.bottom ? "$" : "") + (area.bottom() + 1);
        }
        return cell(area.top(), area.left(), fixed.top, fixed.left) + ":" + cell(area.bottom(), area.right(), fixed.bottom, fixed.right);
    }

    static String cell(int row, int column, boolean fixedRow, boolean fixedColumn) {
        return (fixedColumn ? "$" : "") + Area.column(column) + (fixedRow ? "$" : "") + (row + 1);
    }

    /** A sheet's name, in quotes if it needs them. */
    static String quoted(String sheet) {
        boolean plain = sheet.matches("[\\p{L}_][\\p{L}\\p{N}_]*") && !looksLikeCell(sheet);
        return plain ? sheet : "'" + sheet.replace("'", "''") + "'";
    }

    private static boolean looksLikeCell(String name) {
        return name.toUpperCase(Locale.ROOT).matches("[A-Z]{1,3}\\d+|TRUE|FALSE");
    }

    Ref to(Area other) {
        return other.equals(area) ? this : new Ref(sheet, other, one, fixed);
    }

    Ref on(String otherSheet) {
        return new Ref(otherSheet, area, one, fixed);
    }

    boolean isOn(String name, String own) {
        return (sheet == null ? own : sheet).equalsIgnoreCase(name);
    }

    /** As it is after its formula is copied this far, or null if that would be off the sheet. */
    Ref copied(int down, int across) {
        // Whole columns stay whole, however far down they go.
        int top = area.top() + (fixed.top || !one && area.wholeColumns() ? 0 : down);
        int bottom = area.bottom() + (fixed.bottom || !one && area.wholeColumns() ? 0 : down);
        int left = area.left() + (fixed.left || !one && area.wholeRows() ? 0 : across);
        int right = area.right() + (fixed.right || !one && area.wholeRows() ? 0 : across);
        if (Math.min(top, bottom) < 0 || Math.max(top, bottom) >= Area.ROWS || Math.min(left, right) < 0 || Math.max(left, right) >= Area.COLUMNS) {
            return null;
        }
        // One end can pass the other if only one is fixed. Each keeps its own $.
        Fixed now = new Fixed(top > bottom ? fixed.bottom : fixed.top, left > right ? fixed.right : fixed.left,
                top > bottom ? fixed.top : fixed.bottom, left > right ? fixed.left : fixed.right);
        return new Ref(sheet, Area.between(top, left, bottom, right), one, now);
    }
}
