package com.dframework.dpaint;

import java.awt.Graphics2D;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Comparator;
import java.util.List;

/** Which pixels of a marked rectangle are really marked, when it isn't all of them. It never changes. */
final class Mask {

    /** The most corners its outline has. A photo's can have far more than anyone could see. */
    static final int MOST_CORNERS = 5_000;
    /** After this many corners, the smallest specks are no longer collected. */
    private static final int MANY = 200_000;

    private final int width;
    private final int height;
    private final BitSet bits;
    private List<double[]> outlines;

    private Mask(int width, int height, BitSet bits) {
        this.width = width;
        this.height = height;
        this.bits = bits;
    }

    /** The mask, or null if it would be the whole rectangle. */
    private Mask orNull() {
        return bits.cardinality() == width * height ? null : this;
    }

    /** The part of a picture this wide that's in the box. Null means all of it. */
    static Mask of(BitSet inPicture, int wide, Area box) {
        BitSet bits = new BitSet(box.width() * box.height());
        for (int y = 0; y < box.height(); y++) {
            int row = (box.y() + y) * wide + box.x();
            for (int at = inPicture.nextSetBit(row); at >= 0 && at < row + box.width();) {
                int end = Math.min(inPicture.nextClearBit(at), row + box.width());
                bits.set(y * box.width() + at - row, y * box.width() + end - row);
                at = inPicture.nextSetBit(end);
            }
        }
        return new Mask(box.width(), box.height(), bits).orNull();
    }

    /** Which of an image's pixels have something in them, or null for all of them. */
    static Mask drawn(BufferedImage image) {
        int[] from = Picture.pixels(image);
        BitSet bits = new BitSet(from.length);
        for (int i = 0; i < from.length; i++) {
            bits.set(i, from[i] >>> 24 != 0);
        }
        return new Mask(image.getWidth(), image.getHeight(), bits).orNull();
    }

    /** Every pixel whose middle is inside a line round these places, x, y, x, y, in a picture this size. */
    static BitSet inside(double[] places, int wide, int high) {
        BitSet inside = new BitSet();
        Path2D path = path(places);
        Area box = Area.between(path.getBounds2D().getMinX(), path.getBounds2D().getMinY(), path.getBounds2D().getMaxX(),
                path.getBounds2D().getMaxY()).within(wide, high);
        if (box.isEmpty()) {
            return inside;
        }
        BufferedImage drawn = new BufferedImage(box.width(), box.height(), BufferedImage.TYPE_BYTE_GRAY);
        Graphics2D g = drawn.createGraphics();
        g.translate(-box.x(), -box.y());
        g.fill(path);
        g.dispose();
        byte[] grey = ((java.awt.image.DataBufferByte) drawn.getRaster().getDataBuffer()).getData();
        for (int i = 0; i < grey.length; i++) {
            if (grey[i] != 0) {
                inside.set((box.y() + i / box.width()) * wide + box.x() + i % box.width());
            }
        }
        return inside;
    }

    private static Path2D path(double[] places) {
        Path2D path = new Path2D.Double(Path2D.WIND_NON_ZERO);
        path.moveTo(places[0], places[1]);
        for (int i = 2; i + 1 < places.length; i += 2) {
            path.lineTo(places[i], places[i + 1]);
        }
        path.closePath();
        return path;
    }

    /** The smallest area that holds all of these, in a picture this wide. */
    static Area box(BitSet inPicture, int wide) {
        int left = wide;
        int right = -1;
        for (int at = inPicture.nextSetBit(0); at >= 0;) {
            int end = Math.min(inPicture.nextClearBit(at), (at / wide + 1) * wide);
            left = Math.min(left, at % wide);
            right = Math.max(right, (end - 1) % wide);
            at = inPicture.nextSetBit(end);
        }
        if (right < 0) {
            return Area.NONE;
        }
        int top = inPicture.nextSetBit(0) / wide;
        return new Area(left, top, right - left + 1, (inPicture.length() - 1) / wide - top + 1);
    }

    boolean has(int x, int y) {
        return x >= 0 && y >= 0 && x < width && y < height && bits.get(y * width + x);
    }

    Mask turned(Turn how) {
        int wide = how.isSideways() ? height : width;
        int high = how.isSideways() ? width : height;
        BitSet turned = new BitSet(wide * high);
        for (int y = 0; y < high; y++) {
            for (int x = 0; x < wide; x++) {
                turned.set(y * wide + x, bits.get(how.from(x, y, width, height)));
            }
        }
        return new Mask(wide, high, turned);
    }

    /** Only this part of it. */
    Mask part(Area area) {
        BitSet part = new BitSet(area.width() * area.height());
        for (int y = 0; y < area.height(); y++) {
            for (int x = 0; x < area.width(); x++) {
                part.set(y * area.width() + x, bits.get((area.y() + y) * width + area.x() + x));
            }
        }
        return new Mask(area.width(), area.height(), part);
    }

    // ---- its outline ------------------------------------------------------------------------

    /** Closed lines round it and round any holes, each as x, y, x, y, from its own top left corner. */
    List<double[]> outlines() {
        if (outlines == null) {
            outlines = List.copyOf(trace());
        }
        return outlines;
    }

    /** Follows each edge with what's marked on its right. Every closed line has an edge that goes right, so that finds them all. */
    private List<double[]> trace() {
        List<double[]> found = new ArrayList<>();
        BitSet followed = new BitSet();
        int corners = 0;
        for (int at = bits.nextSetBit(0); at >= 0; at = bits.nextSetBit(at + 1)) {
            if (!followed.get(at) && !has(at % width, at / width - 1)) {
                double[] line = follow(at % width, at / width, followed);
                if (corners < MANY || line.length > 16) {
                    found.add(line);
                    corners += line.length / 2;
                }
            }
        }
        if (corners <= MOST_CORNERS) {
            return found;
        }
        found.sort(Comparator.comparingInt((double[] line) -> line.length).reversed());
        List<double[]> kept = new ArrayList<>();
        int room = MOST_CORNERS;
        for (double[] line : found) {
            if (line.length / 2 > room && !kept.isEmpty()) {
                break;
            }
            double[] fewer = thinned(line, room);
            kept.add(fewer);
            room -= fewer.length / 2;
        }
        return kept;
    }

    /** No more than this many of a line's places. */
    static double[] thinned(double[] line, int most) {
        int step = (line.length / 2 + most - 1) / most;
        if (step <= 1) {
            return line;
        }
        double[] fewer = new double[(line.length / 2 + step - 1) / step * 2];
        for (int i = 0; i < fewer.length; i += 2) {
            fewer[i] = line[i * step];
            fewer[i + 1] = line[i * step + 1];
        }
        return fewer;
    }

    private double[] follow(int startX, int startY, BitSet followed) {
        double[] line = new double[16];
        int size = 0;
        int x = startX;
        int y = startY;
        int way = 0;   // right, down, left, up
        int last = -1;
        do {
            if (way != last) {
                if (size == line.length) {
                    line = Arrays.copyOf(line, 2 * size);
                }
                line[size++] = x;
                line[size++] = y;
                last = way;
            }
            if (way == 0) {
                followed.set(y * width + x);
            }
            x += way == 0 ? 1 : way == 2 ? -1 : 0;
            y += way == 1 ? 1 : way == 3 ? -1 : 0;
            int next = (way + 1) % 4;   // right if it can, then straight on, then left
            while (!edge(x, y, next)) {
                next = (next + 3) % 4;
            }
            way = next;
        } while (x != startX || y != startY || way != 0);
        return Arrays.copyOf(line, size);
    }

    /** Whether there's an edge from this corner that way, with a marked pixel on its right and none on its left. */
    private boolean edge(int x, int y, int way) {
        return switch (way) {
            case 0 -> has(x, y) && !has(x, y - 1);
            case 1 -> has(x - 1, y) && !has(x, y);
            case 2 -> has(x - 1, y - 1) && !has(x - 1, y);
            default -> has(x, y - 1) && !has(x - 1, y - 1);
        };
    }
}
