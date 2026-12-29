package com.dframework.office.verba;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * How some text differs from its paragraph's style. Null means as the style has it.
 *
 * @param size      in points
 * @param colour    as 0xRRGGBB
 * @param highlight as 0xRRGGBB, or null for none
 * @param link      where it goes, or null. Only what {@link #allowed} lets through
 */
public record CharFormat(String font, Double size, Boolean bold, Boolean italic, boolean underline, boolean strike,
        Integer colour, Integer highlight, String link) {

    /** Just as the style has it. */
    public static final CharFormat PLAIN = new CharFormat(null, null, null, null, false, false, null, null, null);

    /** The smallest and largest text, in points. */
    public static final double SMALLEST = 1;
    public static final double LARGEST = 400;

    private static final int LONGEST_LINK = 4000;
    private static final Set<String> SCHEMES = Set.of("http", "https", "mailto");

    public CharFormat {
        if (size != null) {
            size = Math.round(Math.clamp(size, SMALLEST, LARGEST) * 2) / 2.0;   // files keep half points
        }
        if (link != null) {
            link = allowed(link).orElse(null);
        }
    }

    /** A link as it can be kept: an ordinary web or email address. Anything else, such as a file or a script, is nothing. */
    public static Optional<String> allowed(String link) {
        String tidy = link.strip();
        if (tidy.isEmpty() || tidy.length() > LONGEST_LINK || tidy.chars().anyMatch(c -> c <= ' ' || c == '"' || c == '<' || c == '>' || c == '\\' || c == 0x7F)) {
            return Optional.empty();
        }
        try {
            URI uri = new URI(tidy);
            String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
            boolean somewhere = scheme.equals("mailto") ? uri.getSchemeSpecificPart().contains("@") : uri.getRawAuthority() != null;
            return SCHEMES.contains(scheme) && somewhere ? Optional.of(tidy) : Optional.empty();
        } catch (URISyntaxException e) {
            return Optional.empty();
        }
    }

    public CharFormat withFont(String now) {
        return new CharFormat(now, size, bold, italic, underline, strike, colour, highlight, link);
    }

    public CharFormat withSize(Double now) {
        return new CharFormat(font, now, bold, italic, underline, strike, colour, highlight, link);
    }

    public CharFormat withBold(Boolean now) {
        return new CharFormat(font, size, now, italic, underline, strike, colour, highlight, link);
    }

    public CharFormat withItalic(Boolean now) {
        return new CharFormat(font, size, bold, now, underline, strike, colour, highlight, link);
    }

    public CharFormat withUnderline(boolean now) {
        return new CharFormat(font, size, bold, italic, now, strike, colour, highlight, link);
    }

    public CharFormat withStrike(boolean now) {
        return new CharFormat(font, size, bold, italic, underline, now, colour, highlight, link);
    }

    public CharFormat withColour(Integer now) {
        return new CharFormat(font, size, bold, italic, underline, strike, now, highlight, link);
    }

    public CharFormat withHighlight(Integer now) {
        return new CharFormat(font, size, bold, italic, underline, strike, colour, now, link);
    }

    public CharFormat withLink(String now) {
        return new CharFormat(font, size, bold, italic, underline, strike, colour, highlight, now);
    }
}
