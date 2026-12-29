package com.dframework.office.verba;

/**
 * How some text looks, with the paragraph's style already in it.
 *
 * @param size      in points
 * @param colour    as 0xRRGGBB
 * @param highlight as 0xRRGGBB, or null for none
 * @param link      where it goes, or null
 */
public record Look(String font, double size, boolean bold, boolean italic, boolean underline, boolean strike, int colour,
        Integer highlight, String link) {

    /** A link's colour, unless it has one of its own. It's always underlined. */
    public static final int LINK = 0x0563C1;
}
