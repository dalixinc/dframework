package com.dframework.relativity;

/**
 * What {@link Drawings} draw with: a toolkit's own drawing surface, Graphics2D in Swing and a Canvas in JavaFX,
 * with the theme's colours and font. So both toolkits draw the same pictures and graphs.
 */
public interface Pen {

    /** The colours a drawing uses, each the theme's own. */
    enum Ink {
        /** The theme's text colour. */
        TEXT,
        /** Quieter text: labels, ticks. */
        MUTED,
        /** Lines in the background of a graph. */
        GRID,
        /** The picture's outline and the graphs' curves. */
        ACCENT,
        /** The picture's fill: the accent, see-through. */
        ACCENT_FILL
    }

    void ink(Ink ink);

    void line(double x1, double y1, double x2, double y2, double width, boolean dashed);

    void polyline(double[] xs, double[] ys, double width);

    void polygon(double[] xs, double[] ys, boolean fill);

    void oval(double x, double y, double width, double height, boolean fill);

    /** Text with its baseline at {@code y}. */
    void text(String text, double x, double y, boolean bold);

    double textWidth(String text, boolean bold);

    /** The height of a line of text, from one baseline to the next. */
    double lineHeight();

    /** How far text rises above its baseline. */
    double ascent();
}
