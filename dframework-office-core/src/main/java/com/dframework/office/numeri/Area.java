package com.dframework.office.numeri;

/** Some cells in a rectangle. Rows and columns are counted from 0, and the last ones are part of it. */
public record Area(int top, int left, int bottom, int right) {

    /** As many as other spreadsheets have. */
    public static final int ROWS = 1 << 20;
    public static final int COLUMNS = 1 << 14;

    public Area {
        if (top < 0 || left < 0 || bottom < top || right < left || bottom >= ROWS || right >= COLUMNS) {
            throw new IllegalArgumentException("area: " + top + ", " + left + " to " + bottom + ", " + right);
        }
    }

    public static Area of(int row, int column) {
        return new Area(row, column, row, column);
    }

    /** Between two corners, in any order. */
    public static Area between(int row, int column, int otherRow, int otherColumn) {
        return new Area(Math.min(row, otherRow), Math.min(column, otherColumn), Math.max(row, otherRow), Math.max(column, otherColumn));
    }

    public static Area rows(int first, int last) {
        return new Area(first, 0, last, COLUMNS - 1);
    }

    public static Area columns(int first, int last) {
        return new Area(0, first, ROWS - 1, last);
    }

    public int height() {
        return bottom - top + 1;
    }

    public int width() {
        return right - left + 1;
    }

    public long size() {
        return (long) height() * width();
    }

    public boolean contains(int row, int column) {
        return row >= top && row <= bottom && column >= left && column <= right;
    }

    public boolean contains(Area other) {
        return contains(other.top, other.left) && contains(other.bottom, other.right);
    }

    public boolean meets(Area other) {
        return other.top <= bottom && other.bottom >= top && other.left <= right && other.right >= left;
    }

    /** Whether it's whole columns, from top to bottom. */
    public boolean wholeColumns() {
        return top == 0 && bottom == ROWS - 1;
    }

    public boolean wholeRows() {
        return left == 0 && right == COLUMNS - 1;
    }

    /** A column's letters: A, and after Z comes AA. */
    public static String column(int column) {
        StringBuilder letters = new StringBuilder();
        for (int left = column + 1; left > 0; left = (left - 1) / 26) {
            letters.insert(0, (char) ('A' + (left - 1) % 26));
        }
        return letters.toString();
    }

    /** Such as B7. */
    public static String name(int row, int column) {
        return column(column) + (row + 1);
    }

    /** Such as B7:C9. */
    public String name() {
        return size() == 1 ? name(top, left) : wholeColumns() ? column(left) + ":" + column(right)
                : wholeRows() ? top + 1 + ":" + (bottom + 1) : name(top, left) + ":" + name(bottom, right);
    }
}
