package com.dframework.dpaint;

import java.util.ArrayDeque;
import java.util.BitSet;

/** Finds an area of one colour, and can fill it. */
final class Filler {

    /** How far each of red, green, blue and alpha can be from the colour and still count as it: a JPEG blurs a little. */
    static final int NEAR = 10;
    /** How far off a straight mix of two colours a soft edge can be, squared. */
    private static final int OFF = 1200;

    private final int[] pixels;
    private final int width;
    private final int height;
    private final int from;
    private final int near;
    private final BitSet inside = new BitSet();
    private Area area = Area.NONE;

    /** Finds the area that this pixel is in, of colours this near to its own. */
    Filler(int[] pixels, int width, int height, int x, int y, int near) {
        this.pixels = pixels;
        this.width = width;
        this.height = height;
        this.from = pixels[y * width + x];
        this.near = near;
        find(x, y);
    }

    private boolean isFree(int at) {
        if (inside.get(at)) {
            return false;
        }
        int pixel = pixels[at];
        return pixel == from || pixel >>> 24 == 0 && from >>> 24 == 0 || near(pixel >>> 24, from >>> 24) && near(pixel >> 16 & 0xFF, from >> 16 & 0xFF)
                && near(pixel >> 8 & 0xFF, from >> 8 & 0xFF) && near(pixel & 0xFF, from & 0xFF);
    }

    private boolean near(int one, int other) {
        return Math.abs(one - other) <= near;
    }

    /** Row by row: fills as far as it goes each way, then looks above and below for where to go on from. */
    private void find(int startX, int startY) {
        ArrayDeque<Integer> starts = new ArrayDeque<>();
        starts.push(startY * width + startX);
        int left = startX;
        int right = startX;
        int top = startY;
        int bottom = startY;
        while (!starts.isEmpty()) {
            int start = starts.pop();
            if (!isFree(start)) {
                continue;
            }
            int row = start / width * width;
            int first = start;
            while (first > row && isFree(first - 1)) {
                first--;
            }
            int last = start;
            while (last < row + width - 1 && isFree(last + 1)) {
                last++;
            }
            inside.set(first, last + 1);
            left = Math.min(left, first - row);
            right = Math.max(right, last - row);
            top = Math.min(top, row / width);
            bottom = Math.max(bottom, row / width);
            if (row > 0) {
                look(first - width, last - width, starts);
            }
            if (row / width < height - 1) {
                look(first + width, last + width, starts);
            }
        }
        area = new Area(left, top, right - left + 1, bottom - top + 1);
    }

    private void look(int first, int last, ArrayDeque<Integer> starts) {
        boolean was = false;
        for (int at = first; at <= last; at++) {
            boolean free = isFree(at);
            if (free && !was) {
                starts.push(at);
            }
            was = free;
        }
    }

    /** The area itself: each pixel in it, counting along the rows. */
    BitSet inside() {
        return inside;
    }

    /** Everything that filling can change: the area, and the soft edge around it. */
    Area area() {
        return new Area(area.x() - 1, area.y() - 1, area.width() + 2, area.height() + 2).within(width, height);
    }

    void fill(int colour) {
        int[] edges = new int[256];
        int[] mixed = new int[256];
        int found = 0;
        BitSet seen = new BitSet();
        for (int at = inside.nextSetBit(0); at >= 0; at = inside.nextSetBit(at + 1)) {
            int x = at % width;
            int y = at / width;
            if (x > 0 && x < width - 1 && y > 0 && y < height - 1 && inside.get(at - 1) && inside.get(at + 1)
                    && inside.get(at - width) && inside.get(at + width)) {
                continue;   // nowhere near an edge that touches it
            }
            for (int near = 0; near < 9; near++) {
                int nx = x + near % 3 - 1;
                int ny = y + near / 3 - 1;
                int next = ny * width + nx;
                if (nx < 0 || ny < 0 || nx >= width || ny >= height || inside.get(next) || seen.get(next)) {
                    continue;
                }
                seen.set(next);
                if (found == edges.length) {
                    edges = java.util.Arrays.copyOf(edges, 2 * found);
                    mixed = java.util.Arrays.copyOf(mixed, 2 * found);
                }
                edges[found] = next;
                mixed[found++] = edge(nx, ny, colour);
            }
        }
        for (int at = inside.nextSetBit(0); at >= 0; at = inside.nextSetBit(at + 1)) {
            pixels[at] = 0xFF000000 | colour;
        }
        for (int i = 0; i < found; i++) {
            pixels[edges[i]] = mixed[i];
        }
    }

    /**
     * A line's smooth edge is a mix of the line's colour and the one behind it. Where the one behind it is being filled, the
     * mix is made again with the new colour, so that no pale rim is left. Anything else beside the area is left alone.
     */
    private int edge(int x, int y, int colour) {
        int pixel = pixels[y * width + x];
        if (from >>> 24 == 0) {
            return Ink.over(0xFF000000 | colour, pixel, pixel >>> 24);   // the new colour goes behind the soft edge
        }
        if (pixel >>> 24 != 0xFF || from >>> 24 != 0xFF) {
            return pixel;
        }
        int line = pixel;
        for (int near = 0; near < 9; near++) {
            int nx = x + near % 3 - 1;
            int ny = y + near / 3 - 1;
            if (nx >= 0 && ny >= 0 && nx < width && ny < height && !inside.get(ny * width + nx)
                    && pixels[ny * width + nx] >>> 24 == 0xFF && apart(pixels[ny * width + nx], from) > apart(line, from)) {
                line = pixels[ny * width + nx];
            }
        }
        double whole = apart(line, from);
        if (line == pixel || whole == 0) {
            return pixel;
        }
        double part = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            part += (double) (one(pixel, shift) - one(from, shift)) * (one(line, shift) - one(from, shift));
        }
        part /= whole;
        double off = 0;
        int mixed = 0xFF;
        for (int shift = 16; shift >= 0; shift -= 8) {
            double straight = one(from, shift) + part * (one(line, shift) - one(from, shift));
            off += (straight - one(pixel, shift)) * (straight - one(pixel, shift));
            mixed = mixed << 8 | Math.clamp(Math.round(one(colour, shift) + part * (one(line, shift) - one(colour, shift))), 0, 255);
        }
        return part <= 0 || part >= 1 || off > OFF ? pixel : mixed;
    }

    private static int one(int pixel, int shift) {
        return pixel >> shift & 0xFF;
    }

    private static int apart(int one, int other) {
        int sum = 0;
        for (int shift = 0; shift <= 16; shift += 8) {
            int by = one(one, shift) - one(other, shift);
            sum += by * by;
        }
        return sum;
    }
}
