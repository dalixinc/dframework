package com.dframework.dvisualiser;

/** The equations' colours, each in a shade for light themes and one for dark ones. After the last, they start again. */
public final class Palette {

    private static final int[] LIGHT = {0x1F6FD6, 0xD0342C, 0x1E8A3C, 0x8E44AD, 0xC76A00, 0x00868B, 0xC2307E, 0x7A5C2E};
    private static final int[] DARK = {0x6CB2FF, 0xFF7B72, 0x6BD487, 0xCFA0F0, 0xFFB057, 0x4FD0D4, 0xFF8AC4, 0xD8B98A};

    private Palette() {
    }

    /** How many different colours there are. */
    public static int size() {
        return LIGHT.length;
    }

    /** Colour {@code number}, from 0, as {@code 0xRRGGBB}. */
    public static int rgb(int number, boolean dark) {
        return (dark ? DARK : LIGHT)[Math.floorMod(number, LIGHT.length)];
    }
}
