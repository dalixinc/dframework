package com.dframework.office.numeri;

/** What's in a cell, and how it looks. */
public record Cell(Content content, CellFormat format) {

    public static Cell of(Content content) {
        return new Cell(content, CellFormat.USUAL);
    }

    public boolean blank() {
        return content == Value.EMPTY;
    }

    public Cell with(Content other) {
        return new Cell(other, format);
    }

    public Cell with(CellFormat other) {
        return other.equals(format) ? this : new Cell(content, other);
    }
}
