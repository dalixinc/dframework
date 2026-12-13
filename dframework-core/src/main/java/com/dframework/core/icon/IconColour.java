package com.dframework.core.icon;

/**
 * The accent colour of one of Erin's icons. Every Spectrum jewel and flat icon
 * comes in four, as well as its own home colour, which is {@link #DEFAULT}.
 *
 * <p>Colour is separate from the theme: a ruby flat icon has a light and a dark
 * version like any other. Status icons ({@link DIcons#STATUS_IDS}) mean
 * something by their home colours, so leave those at {@code DEFAULT} unless
 * you have a reason not to.
 */
public enum IconColour {

    /** The icon's home colour, the one Erin chose for it. What you get if you don't ask for a colour. */
    DEFAULT("Default", ""),
    CYAN("Cyan", "-cyan"),
    AMBER("Amber", "-amber"),
    EMERALD("Emerald", "-emerald"),
    RUBY("Ruby", "-ruby");

    private final String displayName;
    private final String suffix;

    IconColour(String displayName, String suffix) {
        this.displayName = displayName;
        this.suffix = suffix;
    }

    /** The name to show in a menu, such as "Ruby". */
    public String displayName() {
        return displayName;
    }

    /** What follows the icon's id in its file name: {@code "-ruby"}, or nothing for {@link #DEFAULT}. */
    String suffix() {
        return suffix;
    }

    @Override
    public String toString() {
        return displayName;
    }
}
