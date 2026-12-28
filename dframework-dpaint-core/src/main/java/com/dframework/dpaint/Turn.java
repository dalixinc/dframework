package com.dframework.dpaint;

import java.awt.image.BufferedImage;

/** A way to turn a picture round, or over. Every pixel stays just as it is, somewhere else. */
public enum Turn {
    /** A quarter turn, anticlockwise. */
    LEFT("Rotate Left"),
    /** A quarter turn, clockwise. */
    RIGHT("Rotate Right"),
    /** Half a turn. */
    HALF("Turn by 180\u00b0"),
    /** Its left side becomes its right, as in a mirror. */
    ACROSS("Flip Left to Right"),
    /** Its top becomes its bottom. */
    OVER("Flip Top to Bottom");

    /** What is turned. */
    public enum What {
        /** Every layer, in every frame. */
        PICTURE("The Whole Picture"),
        /** The chosen layer, in every frame it's different in. */
        LAYER("This Layer"),
        /** The part that's marked to move. */
        PART("The Selected Part");

        private final String label;

        What(String label) {
            this.label = label;
        }

        /** Its name on the screen. */
        public String label() {
            return label;
        }
    }

    private final String label;

    Turn(String label) {
        this.label = label;
    }

    /** Its name on the screen. */
    public String label() {
        return label;
    }

    /** Whether the width becomes the height. */
    boolean isSideways() {
        return this == LEFT || this == RIGHT;
    }

    /** A turned copy. */
    BufferedImage of(BufferedImage argb) {
        int w = argb.getWidth();
        int h = argb.getHeight();
        BufferedImage turned = isSideways() ? new BufferedImage(h, w, BufferedImage.TYPE_INT_ARGB)
                : new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        int[] from = Picture.pixels(argb);
        int[] to = Picture.pixels(turned);
        int wide = turned.getWidth();
        Picture.rows(new Area(0, 0, wide, turned.getHeight()), y -> {
            for (int x = 0; x < wide; x++) {
                to[y * wide + x] = from[from(x, y, w, h)];
            }
        });
        return turned;
    }

    /** Which pixel, in rows, of something this wide and high comes here. */
    int from(int x, int y, int w, int h) {
        return switch (this) {
            case LEFT -> x * w + w - 1 - y;
            case RIGHT -> (h - 1 - x) * w + y;
            case HALF -> (h - 1 - y) * w + w - 1 - x;
            case ACROSS -> y * w + w - 1 - x;
            case OVER -> (h - 1 - y) * w + x;
        };
    }

    /** Where this area goes, turned about its own middle. */
    Area of(Area area) {
        int by = (area.width() - area.height()) / 2;   // towards 0, so that turning back puts it back
        return isSideways() ? new Area(area.x() + by, area.y() - by, area.height(), area.width()) : area;
    }
}
