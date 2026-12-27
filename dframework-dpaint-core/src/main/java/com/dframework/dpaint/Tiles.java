package com.dframework.dpaint;

import java.util.HashMap;
import java.util.Map;

/**
 * What part of a picture was before it was drawn on, in squares. Only the squares that are drawn on are kept, so undoing
 * a small line in a large photo doesn't need a copy of the photo.
 */
final class Tiles {

    private static final int SIDE = 64;

    private final int width;
    private final int height;
    private final int across;
    private final Map<Integer, int[]> before = new HashMap<>();
    /** How much of each pixel the stroke being drawn covers, from 0 to 255. */
    private final Map<Integer, byte[]> covered = new HashMap<>();

    Tiles(int width, int height) {
        this.width = width;
        this.height = height;
        this.across = (width + SIDE - 1) / SIDE;
    }

    /** Keeps this area as it is now, unless it's kept already. The area is inside the picture. */
    void keep(int[] pixels, Area area) {
        for (int row = area.y() / SIDE; row * SIDE < area.y() + area.height(); row++) {
            for (int column = area.x() / SIDE; column * SIDE < area.x() + area.width(); column++) {
                before.computeIfAbsent(row * across + column, key -> copy(pixels, key));
            }
        }
    }

    private int[] copy(int[] pixels, int key) {
        int[] tile = new int[SIDE * SIDE];
        each(key, (at, inTile, length) -> System.arraycopy(pixels, at, tile, inTile, length));
        return tile;
    }

    /** Puts everything back as it was, and forgets what was covered. */
    void restore(int[] pixels) {
        before.forEach((key, tile) -> each(key, (at, inTile, length) -> System.arraycopy(tile, inTile, pixels, at, length)));
        covered.clear();
    }

    /** Puts back what was kept, and keeps what was there: undo, and then redo. Says which area it is. */
    Area swap(int[] pixels) {
        Area area = Area.NONE;
        for (Map.Entry<Integer, int[]> each : before.entrySet()) {
            int key = each.getKey();
            int[] now = copy(pixels, key);
            int[] was = each.getValue();
            each(key, (at, inTile, length) -> System.arraycopy(was, inTile, pixels, at, length));
            each.setValue(now);
            area = area.and(new Area(key % across * SIDE, key / across * SIDE, SIDE, SIDE));
        }
        return area.within(width, height);
    }

    /** Whether anything kept is different now. */
    boolean differs(int[] pixels) {
        for (Map.Entry<Integer, int[]> each : before.entrySet()) {
            boolean[] different = {false};
            each(each.getKey(), (at, inTile, length) -> {
                for (int i = 0; i < length; i++) {
                    different[0] |= pixels[at + i] != each.getValue()[inTile + i];
                }
            });
            if (different[0]) {
                return true;
            }
        }
        return false;
    }

    /** How many pixels it holds. */
    long size() {
        return (long) before.size() * SIDE * SIDE;
    }

    /** Frees what only drawing needs. */
    void finish() {
        covered.clear();
    }

    /**
     * Covers a pixel this much, from 0 to 255, with a colour. A stroke that crosses itself, or whose parts overlap, covers
     * a pixel only as much as its fullest part does, so that its edges stay smooth. The pixel has been kept.
     */
    void cover(int[] pixels, int x, int y, int amount, int colour) {
        int key = y / SIDE * across + x / SIDE;
        int inTile = y % SIDE * SIDE + x % SIDE;
        byte[] tile = covered.computeIfAbsent(key, missing -> new byte[SIDE * SIDE]);
        if (amount > (tile[inTile] & 0xFF)) {
            tile[inTile] = (byte) amount;
            pixels[y * width + x] = mix(before.get(key)[inTile], colour, amount);
        }
    }

    /** An opaque colour over a pixel, which can be partly see-through, covering this much of it, from 0 to 255. */
    static int mix(int under, int colour, int amount) {
        int alpha = under >>> 24;
        int left = alpha * (255 - amount);   // what still shows of the pixel, out of 255 * 255
        int all = 255 * amount + left;
        int red = ((colour >> 16 & 0xFF) * 255 * amount + (under >> 16 & 0xFF) * left + all / 2) / all;
        int green = ((colour >> 8 & 0xFF) * 255 * amount + (under >> 8 & 0xFF) * left + all / 2) / all;
        int blue = ((colour & 0xFF) * 255 * amount + (under & 0xFF) * left + all / 2) / all;
        return (all + 127) / 255 << 24 | red << 16 | green << 8 | blue;
    }

    /** Part of a row of a square: where it is in the picture, where in the square, and how long. */
    private interface Run {
        void at(int at, int inTile, int length);
    }

    private void each(int key, Run run) {
        int left = key % across * SIDE;
        int top = key / across * SIDE;
        int length = Math.min(SIDE, width - left);
        for (int y = top; y < Math.min(height, top + SIDE); y++) {
            run.at(y * width + left, (y - top) * SIDE, length);
        }
    }
}
