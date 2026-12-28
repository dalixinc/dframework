package com.dframework.dpaint;

import java.util.List;

/** The colours beside the picture, as 0xRRGGBB: a dark row and a light row. Any other can be chosen too. */
public final class Colours {

    /** How many are in a row. */
    public static final int ROW = 6;

    /** The colours, row by row. */
    public static final List<Integer> ALL = List.of(
            0x000000, 0x5F6368, 0xC62828, 0xEF6C00, 0xF9A825, 0x2E7D32,
            0xFFFFFF, 0xBDC1C6, 0xF48FB1, 0xFFCC80, 0xFFF59D, 0xA5D6A7,
            0x00838F, 0x1565C0, 0x283593, 0x6A1B9A, 0xAD1457, 0x5D4037,
            0x80DEEA, 0x90CAF9, 0x9FA8DA, 0xCE93D8, 0xF06292, 0xBCAAA4);

    private Colours() {
    }

    /** What to say once this has been picked from the picture, or -1 if nothing was there. */
    public static String picked(int colour) {
        return colour < 0 ? "There's no colour there" : "Picked " + hex(colour);
    }

    /** Such as #C62828. */
    public static String hex(int colour) {
        return String.format("#%06X", colour & 0xFFFFFF);
    }
}
