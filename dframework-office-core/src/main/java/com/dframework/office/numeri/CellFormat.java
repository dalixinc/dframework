package com.dframework.office.numeri;

/**
 * How a cell looks.
 *
 * @param colour of the text, as 0xRRGGBB, or null for the usual one
 * @param fill   behind the text, or null for none
 * @param align  or null for the usual: text to the left, numbers to the right, true and false in the middle
 */
public record CellFormat(NumberFormat number, boolean bold, boolean italic, Integer colour, Integer fill, Align align, Borders borders) {

    /** Where in the cell the text goes. */
    public enum Align {
        LEFT, CENTRE, RIGHT
    }

    /** How heavy a line is. */
    public enum Weight {
        THIN(0.75), MEDIUM(1.5), THICK(2.5);

        private final double points;

        Weight(double points) {
            this.points = points;
        }

        public double points() {
            return points;
        }
    }

    /** A line along one side of a cell. */
    public record Edge(Weight weight, int colour) {
    }

    /** A cell's lines. Each is null if there isn't one. */
    public record Borders(Edge top, Edge right, Edge bottom, Edge left) {
        public static final Borders NONE = new Borders(null, null, null, null);
    }

    public static final CellFormat USUAL = new CellFormat(NumberFormat.GENERAL, false, false, null, null, null, Borders.NONE);

    public CellFormat with(NumberFormat how) {
        return new CellFormat(how, bold, italic, colour, fill, align, borders);
    }

    public CellFormat withBold(boolean is) {
        return new CellFormat(number, is, italic, colour, fill, align, borders);
    }

    public CellFormat withItalic(boolean is) {
        return new CellFormat(number, bold, is, colour, fill, align, borders);
    }

    public CellFormat withColour(Integer to) {
        return new CellFormat(number, bold, italic, to, fill, align, borders);
    }

    public CellFormat withFill(Integer to) {
        return new CellFormat(number, bold, italic, colour, to, align, borders);
    }

    public CellFormat withAlign(Align to) {
        return new CellFormat(number, bold, italic, colour, fill, to, borders);
    }

    public CellFormat withBorders(Borders to) {
        return new CellFormat(number, bold, italic, colour, fill, align, to);
    }

    /** Where a value goes when its cell doesn't say. */
    public Align alignOf(Value value) {
        return align != null ? align : switch (value) {
            case Value.Number n -> Align.RIGHT;
            case Value.Truth t -> Align.CENTRE;
            case Value.Problem p -> Align.CENTRE;
            default -> Align.LEFT;
        };
    }
}
