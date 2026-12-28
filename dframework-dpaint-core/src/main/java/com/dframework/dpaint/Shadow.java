package com.dframework.dpaint;

import java.awt.image.BufferedImage;
import java.util.EnumMap;
import java.util.Map;

/** A shadow below the shape of something, as if it stood a little above the picture. */
public record Shadow(Map<Shadow.Kind, Integer> amounts, int colour) {

    /** What's offered first. */
    public static final Shadow USUAL = new Shadow(Map.of(), 0);

    /** Something about a shadow that can be chosen. */
    public enum Kind implements Amount {
        /** In pixels to the right, or to the left if it's less than 0. */
        ACROSS("Across", -100, 100, 8),
        /** In pixels, or up if it's less than 0. */
        DOWN("Down", -100, 100, 8),
        /** How far its edge fades, in pixels. */
        SOFTNESS("Softness", 0, 50, 5),
        STRENGTH("Strength", 5, 100, 50);

        private final String label;
        private final int least;
        private final int most;
        private final int first;

        Kind(String label, int least, int most, int first) {
            this.label = label;
            this.least = least;
            this.most = most;
            this.first = first;
        }

        @Override
        public String label() {
            return label;
        }

        @Override
        public int least() {
            return least;
        }

        @Override
        public int most() {
            return most;
        }

        @Override
        public int first() {
            return first;
        }
    }

    /** Something with its shadow, and how much further left and up that begins than the thing alone. */
    record Cast(BufferedImage image, int left, int up) {
    }

    public Shadow {
        Map<Kind, Integer> all = new EnumMap<>(Kind.class);
        for (Kind kind : Kind.values()) {
            all.put(kind, Math.clamp(amounts.getOrDefault(kind, kind.first()), kind.least(), kind.most()));
        }
        amounts = Map.copyOf(all);
        colour &= 0xFFFFFF;
    }

    public int amount(Kind kind) {
        return amounts.get(kind);
    }

    public Shadow with(Kind kind, int amount) {
        Map<Kind, Integer> now = new EnumMap<>(amounts);
        now.put(kind, amount);
        return new Shadow(now, colour);
    }

    public Shadow withColour(int chosen) {
        return new Shadow(amounts, chosen);
    }

    /** This with its shadow below it, in an image large enough for both. */
    Cast under(BufferedImage thing) {
        int reach = 3 * amount(Kind.SOFTNESS);   // as far as the blur goes
        int left = Math.max(0, reach - amount(Kind.ACROSS));
        int up = Math.max(0, reach - amount(Kind.DOWN));
        int width = thing.getWidth() + left + Math.max(0, reach + amount(Kind.ACROSS));
        int height = thing.getHeight() + up + Math.max(0, reach + amount(Kind.DOWN));
        BufferedImage both = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        int[] to = Picture.pixels(both);
        for (int y = 0; y < thing.getHeight(); y++) {
            System.arraycopy(Picture.pixels(thing), y * thing.getWidth(), to, (y + up) * width + left, thing.getWidth());
        }
        apply(to, width, height);
        return new Cast(both, left, up);
    }

    /** Puts a shadow below everything that's drawn here. What would be past the edge is left out. */
    void apply(int[] pixels, int width, int height) {
        int across = amount(Kind.ACROSS);
        int down = amount(Kind.DOWN);
        int strength = amount(Kind.STRENGTH);
        Area all = new Area(0, 0, width, height);
        int[] shadow = new int[pixels.length];
        Picture.rows(all, y -> {
            int from = y - down;
            for (int x = Math.max(0, across); from >= 0 && from < height && x < Math.min(width, width + across); x++) {
                int alpha = ((pixels[from * width + x - across] >>> 24) * strength + 50) / 100;
                shadow[y * width + x] = alpha == 0 ? 0 : alpha << 24 | colour;
            }
        });
        int[] soft = amount(Kind.SOFTNESS) == 0 ? shadow
                : Filters.blurred(shadow, width, height, all, amount(Kind.SOFTNESS));
        Picture.rows(all, y -> {
            for (int at = y * width; at < (y + 1) * width; at++) {
                pixels[at] = Ink.over(soft[at], pixels[at], pixels[at] >>> 24);
            }
        });
    }
}
