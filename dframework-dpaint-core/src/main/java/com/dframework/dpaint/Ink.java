package com.dframework.dpaint;

/** What a brush does to a pixel, covering this much of it, from 0 to 255. */
@FunctionalInterface
interface Ink {

    /** How far apart two colours' blueness and redness can be, squared, for them to be alike. */
    int ALIKE = 34 * 34;
    /** How much lighter or darker they can be. */
    int AS_LIGHT = 100;

    int on(int under, int amount);

    /** An opaque colour. */
    static Ink paint(int colour) {
        return (under, amount) -> over(under, colour, amount);
    }

    /** Takes the pixel away, so that what's below it shows. */
    static Ink clear() {
        return (under, amount) -> {
            int alpha = ((under >>> 24) * (255 - amount) + 127) / 255;
            return alpha == 0 ? 0 : alpha << 24 | under & 0xFFFFFF;
        };
    }

    /** Changes the colour but keeps the light and shade. If {@code like} isn't null, it changes only colours like that one. */
    static Ink recolour(int colour, Integer like) {
        return (under, amount) -> {
            if (under >>> 24 == 0 || like != null && !alike(under, like)) {
                return under;
            }
            int now = tint(under, colour);
            int mixed = under >>> 24;
            for (int shift = 16; shift >= 0; shift -= 8) {
                mixed = mixed << 8 | ((under >> shift & 0xFF) * (255 - amount) + (now >> shift & 0xFF) * amount + 127) / 255;
            }
            return mixed;
        };
    }

    /** An opaque colour over a pixel, which can be partly see-through. */
    static int over(int under, int colour, int amount) {
        if (amount == 0) {
            return under;
        }
        int alpha = under >>> 24;
        int left = alpha * (255 - amount);   // what still shows of the pixel, out of 255 * 255
        int all = 255 * amount + left;
        int red = ((colour >> 16 & 0xFF) * 255 * amount + (under >> 16 & 0xFF) * left + all / 2) / all;
        int green = ((colour >> 8 & 0xFF) * 255 * amount + (under >> 8 & 0xFF) * left + all / 2) / all;
        int blue = ((colour & 0xFF) * 255 * amount + (under & 0xFF) * left + all / 2) / all;
        return (all + 127) / 255 << 24 | red << 16 | green << 8 | blue;
    }

    /** How light a colour looks, from 0 to 255. */
    static double light(int rgb) {
        return 0.299 * (rgb >> 16 & 0xFF) + 0.587 * (rgb >> 8 & 0xFF) + 0.114 * (rgb & 0xFF);
    }

    /** The colour, made as light or as dark as this pixel: so black stays black, and white stays white. */
    private static int tint(int pixel, int colour) {
        double wanted = light(pixel);
        double has = light(colour);
        int tinted = 0;
        for (int shift = 16; shift >= 0; shift -= 8) {
            int one = colour >> shift & 0xFF;
            double now = wanted <= has ? one * wanted / Math.max(has, 1e-9) : one + (255 - one) * (wanted - has) / (255 - has);
            tinted = tinted << 8 | Math.clamp(Math.round(now), 0, 255);
        }
        return tinted;
    }

    /** Whether two pixels are the same sort of colour, perhaps in a different light. */
    private static boolean alike(int one, int other) {
        double lighter = light(one) - light(other);
        double blue = 0.564 * ((one & 0xFF) - (other & 0xFF) - lighter);
        double red = 0.713 * ((one >> 16 & 0xFF) - (other >> 16 & 0xFF) - lighter);
        return Math.abs(lighter) <= AS_LIGHT && blue * blue + red * red <= ALIKE;
    }
}
