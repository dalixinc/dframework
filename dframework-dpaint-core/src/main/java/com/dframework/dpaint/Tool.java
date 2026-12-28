package com.dframework.dpaint;

/** What the pointer does on the picture. */
public enum Tool {
    /** Draws freehand. */
    PENCIL("Pencil", "Draw freehand", "M3 17 L4 13 L13 4 L16 7 L7 16 Z M11 6 L14 9"),
    /** Draws freehand, with edges that fade. */
    SOFT("Soft brush", "Draw freehand, with soft edges. Strength makes the paint see-through",
            "M10 7 C6 7 6 13 10 13 C14 13 14 7 10 7 Z M10 3 L10 4 M10 16 L10 17 M3 10 L4 10 M16 10 L17 10 M5 5 L5.7 5.7 M15 5 L14.3 5.7 M5 15 L5.7 14.3 M15 15 L14.3 14.3"),
    /** Scatters dots. */
    SPRAY("Spray", "Spray dots of paint. Go over it again for more",
            "M9 8 L16 8 L16 17 L9 17 Z M11 8 L11 5 L14 5 L14 8 M8 5 L8 5.1 M5 3 L5 3.1 M5 7 L5 7.1 M2 5 L2 5.1 M3 9 L3 9.1 M2 1.5 L2 1.6"),
    /** Paints white, or takes away what is on a layer above. */
    ERASER("Eraser", "Rub out, back to white, or to the layer below", "M3 12 L11 4 L17 10 L10 17 L8 17 Z M7 8 L13 14 M8 17 L17 17"),
    /** Draws one straight line. */
    LINE("Line", "Draw a straight line", "M4 16 L16 4"),
    /** Draws a line with a head where it ends. */
    ARROW("Arrow", "Draw an arrow, from its tail to its point", "M4 16 L16 4 M9 4 L16 4 L16 11"),
    /** Draws a rectangle from corner to corner. */
    RECTANGLE("Rectangle", "Draw a rectangle, from corner to corner", "M3 5 L17 5 L17 15 L3 15 Z"),
    /** Draws a rectangle whose corners are round. */
    ROUNDED("Rounded", "Draw a rectangle with rounded corners",
            "M6 5 L14 5 C16 5 17 6 17 8 L17 12 C17 14 16 15 14 15 L6 15 C4 15 3 14 3 12 L3 8 C3 6 4 5 6 5 Z"),
    /** Draws an ellipse inside a rectangle. */
    ELLIPSE("Ellipse", "Draw an ellipse, from corner to corner of the space it fits",
            "M3 10 C3 3.5 17 3.5 17 10 C17 16.5 3 16.5 3 10 Z"),
    /** Fills an area of one colour. */
    FILL("Fill", "Fill an area of one colour with the chosen colour",
            "M4 10 L10 4 L15 9 L8 16 Z M8 2 L11 5 M17 12 C15 15 15.5 17 17 17 C18.5 17 19 15 17 12 Z"),
    /** Takes a colour from the picture. */
    PICK("Picker", "Click the picture to draw with a colour that's already there",
            "M3 17 L4 13 L11 6 L14 9 L7 16 Z M9.5 4.5 L15.5 10.5 M12.5 7.5 L15 5 C16 4 17 3.5 17.5 4 C18 4.5 16.5 6 15.5 7 L14 8.5"),
    /** Puts words on the picture. */
    TEXT("Text", "Click where the words go. Drag them to move them",
            "M4 6.5 L4 4 L16 4 L16 6.5 M10 4 L10 16 M7.5 16 L12.5 16"),
    /** Changes colours but keeps their light and shade. */
    RECOLOUR("Recolour", "Paint a new colour, and keep the light and shade",
            "M10 3 C6 8 4.5 10 4.5 12.5 C4.5 15.5 7 17 10 17 C13 17 15.5 15.5 15.5 12.5 C15.5 10 14 8 10 3 Z M7 12.5 C7 14 8.3 15 10 15"),
    /** Marks a part, and moves it. */
    SELECT("Select", "Mark a part, then drag it to move it, or press Delete",
            "M3 7 L3 5 L5 5 M8 5 L12 5 M15 5 L17 5 L17 7 M17 9 L17 11 M17 13 L17 15 L15 15 M12 15 L8 15 M5 15 L3 15 L3 13 M3 11 L3 9"),
    /** Marks what a line is drawn round, and moves it. */
    LASSO("Lasso", "Draw round something to select it, then drag it to move it",
            "M7 13 C2 12 2 4 10 4 C18 4 18 13 10 13 C9 13 8 13 7 13 C5 12 4 15 6 15 C8 15 8 13 7 13 M6 15 C6 17 5 17 4 18"),
    /** Marks an area of one colour, and moves it. */
    WAND("Wand", "Magic wand: click a colour to select the area of it, then drag it to move it",
            "M3 17 L11 9 M13 3 L13 6 M13 10 L13 12 M8 7 L10 7 M15 7 L18 7 M16 4 L15 5 M16 10 L15 9"),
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
        return this != FILL && this != PICK && this != TEXT && this != CROP && !canSelect();
    }

    /** Whether its shape can be filled in. */
    public boolean canBeFilled() {
        return this == RECTANGLE || this == ROUNDED || this == ELLIPSE;
    }

    /** Whether it can keep to colours like the one where it starts. */
    public boolean canMatch() {
        return this == RECOLOUR;
    }

    /** Whether its paint can be see-through. */
    public boolean hasStrength() {
        return this == SOFT || this == SPRAY;
    }

    /** Whether it has to be told how different a colour can be. */
    public boolean hasTolerance() {
        return this == WAND;
    }

    /** Whether it marks a part to move or change. */
    boolean canSelect() {
        return this == SELECT || this == LASSO || this == WAND;
    }

    /** Whether it goes through every place the pointer does, rather than straight to the last. */
    boolean isFreehand() {
        return this == PENCIL || this == SOFT || this == SPRAY || this == ERASER || this == RECOLOUR || this == LASSO;
    }

    /** Whether it takes a colour, and draws nothing. */
    public boolean canPick() {
        return this == PICK;
    }

    /** Whether it moves a part that's marked. */
    public boolean canMove() {
        return canSelect() || this == TEXT;
    }
}
