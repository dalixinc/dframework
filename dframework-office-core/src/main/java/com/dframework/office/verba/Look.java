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

    public Look withFont(String now) {
        return new Look(now, size, bold, italic, underline, strike, colour, highlight, link);
    }

    public Look withSize(double now) {
        return new Look(font, now, bold, italic, underline, strike, colour, highlight, link);
    }

    public Look withBold(boolean now) {
        return new Look(font, size, now, italic, underline, strike, colour, highlight, link);
    }

    public Look withItalic(boolean now) {
        return new Look(font, size, bold, now, underline, strike, colour, highlight, link);
    }

    public Look withUnderline(boolean now) {
        return new Look(font, size, bold, italic, now, strike, colour, highlight, link);
    }

    public Look withStrike(boolean now) {
        return new Look(font, size, bold, italic, underline, now, colour, highlight, link);
    }

    public Look withColour(int now) {
        return new Look(font, size, bold, italic, underline, strike, now, highlight, link);
    }

    public Look withHighlight(Integer now) {
        return new Look(font, size, bold, italic, underline, strike, colour, now, link);
    }
}
