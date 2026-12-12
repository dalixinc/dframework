package com.dframework.core.icon;

/**
 * Which pictures DFramework shows. Applications choose one with
 * {@link DIcons#setIconSet(IconSet)}; the Swing and JavaFX libraries and the
 * plugins follow it.
 */
public enum IconSet {

    /**
     * Erin's glossy Spectrum Jewels on the Outlook bar, at 48 pixels, and the
     * flat Spectrum Collection everywhere else. The default.
     */
    JEWELS("Spectrum Jewels"),

    /** The flat Spectrum Collection everywhere, the Outlook bar included, in light and dark versions. */
    SPECTRUM("Spectrum Collection"),

    /** DFramework's original icons from 2001 to 2007: the aliens, skulls, burgers and the rest. */
    CLASSIC("Classic");

    private final String displayName;

    IconSet(String displayName) {
        this.displayName = displayName;
    }

    /** The name to show in a menu, such as "Spectrum Jewels". */
    public String displayName() {
        return displayName;
    }

    @Override
    public String toString() {
        return displayName;
    }
}
