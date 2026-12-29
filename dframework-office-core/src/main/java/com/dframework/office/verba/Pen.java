package com.dframework.office.verba;

import java.util.List;

/** What draws a page: a screen, a printer or a PDF. Everything is in points from the paper's top left corner, and down. */
public interface Pen {

    /** Some letters, and where they start. Spaces are in them, though a justified line's are wider than they say. */
    record Word(String text, double x, double width) {
    }

    /** Words that all look alike, on one line. Their colour is the look's, but its lines and highlight are drawn as boxes. */
    void words(List<Word> words, Typeface face, Look look, double base);

    void box(double x, double y, double width, double height, int colour);

    /** Answers whether it could, as a picture can be damaged. If not, a box that says so is drawn in its place. */
    boolean picture(PictureData data, double x, double y, double width, double height);

    /** Where a link is. It's drawn already. */
    default void link(String to, double x, double y, double width, double height) {
    }
}
