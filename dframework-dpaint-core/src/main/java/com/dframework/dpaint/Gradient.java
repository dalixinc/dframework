package com.dframework.dpaint;

import java.util.Arrays;

/**
 * A blend from one colour to another.
 *
 * @param from  the colour at the left or the top, as 0xRRGGBB
 * @param to    the colour at the right or the bottom
 * @param down  whether it goes from top to bottom, rather than from left to right
 * @param where what it fills
 */
public record Gradient(int from, int to, boolean down, Where where) {

    /** What a gradient fills. */
    public enum Where {
        /** All that's seen: it's a layer of its own on top, so that nothing is lost. */
        PICTURE("The whole picture, as a new layer"),
        /** The layer that's drawn on, from edge to edge. */
        LAYER("This layer"),
        /** The part that's marked to move. */
        PART("The selected part");

        private final String label;

        Where(String label) {
            this.label = label;
        }

        /** Its name on the screen. */
        public String label() {
            return label;
        }
    }

    /** A gradient button's picture: see {@link Tool#glyph}. */
    public static final String GLYPH = "M3 4 L17 4 L17 16 L3 16 Z M6 4 L6 16 M8.5 4 L8.5 16 M12 4 L12 16";
    /** What it does, for a tooltip. */
    public static final String HINT = "Fill the picture, a layer or the selected part with a blend of two colours";

    public Gradient {
        from &= 0xFFFFFF;
        to &= 0xFFFFFF;
    }

    /** The colour at each of this many steps. The first and the last are exactly the two that were chosen. */
    int[] steps(int many) {
        int[] steps = new int[many];
        Arrays.setAll(steps, i -> {
            double part = many == 1 ? 0 : (double) i / (many - 1);
            int mixed = 0xFF;
            for (int shift = 16; shift >= 0; shift -= 8) {
                int one = from >> shift & 0xFF;
                mixed = mixed << 8 | (int) Math.round(one + part * ((to >> shift & 0xFF) - one));
            }
            return mixed;
        });
        return steps;
    }
}
