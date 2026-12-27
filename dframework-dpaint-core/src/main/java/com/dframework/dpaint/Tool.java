package com.dframework.dpaint;

/** What the pointer does on the picture. */
public enum Tool {
    /** Draws freehand. */
    PENCIL("Pencil", "Draw freehand", "M3 17 L4 13 L13 4 L16 7 L7 16 Z M11 6 L14 9"),
    /** Paints white. */
    ERASER("Eraser", "Rub out, back to white", "M3 12 L11 4 L17 10 L10 17 L8 17 Z M7 8 L13 14 M8 17 L17 17"),
    /** Draws one straight line. */
    LINE("Line", "Draw a straight line", "M4 16 L16 4"),
    /** Draws a rectangle from corner to corner. */
    RECTANGLE("Rectangle", "Draw a rectangle, from corner to corner", "M3 5 L17 5 L17 15 L3 15 Z"),
    /** Draws an ellipse inside a rectangle. */
    ELLIPSE("Ellipse", "Draw an ellipse, from corner to corner of the space it fits",
            "M3 10 C3 3.5 17 3.5 17 10 C17 16.5 3 16.5 3 10 Z"),
    /** Fills an area of one colour. */
    FILL("Fill", "Fill an area of one colour with the chosen colour",
            "M4 10 L10 4 L15 9 L8 16 Z M8 2 L11 5 M17 12 C15 15 15.5 17 17 17 C18.5 17 19 15 17 12 Z"),
    /** Marks the part to keep. */
    CROP("Crop", "Mark the part to keep, then choose Crop to it", "M6 2 L6 14 L18 14 M2 6 L14 6 L14 18");

    private final String label;
    private final String hint;
    private final String glyph;

    Tool(String label, String hint, String glyph) {
        this.label = label;
        this.hint = hint;
        this.glyph = glyph;
    }

    /** Its name on the screen. */
    public String label() {
        return label;
    }

    /** What it does, for its tooltip. */
    public String hint() {
        return hint;
    }

    /** Its picture, as lines on a 20 by 20 grid: an SVG path with only M, L, C and Z, with spaces between its numbers. */
    public String glyph() {
        return glyph;
    }

    /** Whether it uses the thickness. */
    public boolean hasThickness() {
        return this != FILL && this != CROP;
    }

    /** Whether its shape can be filled in. */
    public boolean canBeFilled() {
        return this == RECTANGLE || this == ELLIPSE;
    }
}
