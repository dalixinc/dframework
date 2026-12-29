package com.dframework.office.verba;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

/** How each {@link Style} looks in one document. A run of text says only how it differs. */
public record Styles(Map<Style, StyleLook> looks) {

    /**
     * How one style looks.
     *
     * @param size   in points
     * @param colour as 0xRRGGBB
     * @param before the space above a paragraph that's given this style, in points
     * @param after  the space below it
     */
    public record StyleLook(String font, double size, boolean bold, boolean italic, int colour, double before, double after) {
    }

    /** A new document's. Every system has this font, or one that takes up the same room. */
    public static final Styles USUAL = new Styles(Map.of(
            Style.NORMAL, new StyleLook("Arial", 11, false, false, 0, 0, 6),
            Style.HEADING_1, new StyleLook("Arial", 20, true, false, 0, 18, 6),
            Style.HEADING_2, new StyleLook("Arial", 15, true, false, 0, 14, 4),
            Style.HEADING_3, new StyleLook("Arial", 12, true, false, 0, 12, 4)));

    public Styles {
        EnumMap<Style, StyleLook> all = new EnumMap<>(Style.class);
        all.putAll(looks);
        for (Style style : Style.values()) {
            if (!all.containsKey(style)) {
                all.put(style, USUAL.look(style));
            }
        }
        looks = Collections.unmodifiableMap(all);
    }

    public StyleLook look(Style style) {
        return looks.get(style);
    }

    /** How text with this format looks in a paragraph of this style. */
    public Look look(Style style, CharFormat format) {
        StyleLook base = look(style);
        boolean link = format.link() != null;
        return new Look(format.font() == null ? base.font() : format.font(), format.size() == null ? base.size() : format.size(),
                format.bold() == null ? base.bold() : format.bold(), format.italic() == null ? base.italic() : format.italic(),
                format.underline() || link, format.strike(),
                format.colour() != null ? format.colour() : link ? Look.LINK : base.colour(), format.highlight(), format.link());
    }

    /** The format that gives this look in a paragraph of this style, with nothing in it that the style says already. */
    public CharFormat format(Style style, Look look) {
        StyleLook base = look(style);
        boolean link = look.link() != null;
        return new CharFormat(look.font().equals(base.font()) ? null : look.font(), look.size() == base.size() ? null : look.size(),
                look.bold() == base.bold() ? null : look.bold(), look.italic() == base.italic() ? null : look.italic(),
                look.underline() && !link, look.strike(), look.colour() == (link ? Look.LINK : base.colour()) ? null : look.colour(),
                look.highlight(), look.link());
    }
}
