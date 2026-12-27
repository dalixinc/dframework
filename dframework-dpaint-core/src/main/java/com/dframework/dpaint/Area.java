package com.dframework.dpaint;

/** Part of a picture, in whole pixels. */
public record Area(int x, int y, int width, int height) {

    /** No part of it. */
    public static final Area NONE = new Area(0, 0, 0, 0);

    public boolean isEmpty() {
        return width <= 0 || height <= 0;
    }

    /** The smallest area that holds both. */
    public Area and(Area other) {
        if (isEmpty()) {
            return other;
        }
        if (other.isEmpty()) {
            return this;
        }
        int left = Math.min(x, other.x);
        int top = Math.min(y, other.y);
        return new Area(left, top, Math.max(x + width, other.x + other.width) - left,
                Math.max(y + height, other.y + other.height) - top);
    }

    /** The part of this inside a picture this wide and high. */
    public Area within(int wide, int high) {
        int left = Math.max(0, x);
        int top = Math.max(0, y);
        Area part = new Area(left, top, Math.min(wide, x + width) - left, Math.min(high, y + height) - top);
        return part.isEmpty() ? NONE : part;
    }

    /** Every pixel from one corner's to the other's, whichever way round they are. */
    static Area between(double x1, double y1, double x2, double y2) {
        int left = (int) Math.floor(Math.min(x1, x2));
        int top = (int) Math.floor(Math.min(y1, y2));
        return new Area(left, top, (int) Math.floor(Math.max(x1, x2)) - left + 1, (int) Math.floor(Math.max(y1, y2)) - top + 1);
    }
}
