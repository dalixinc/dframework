package com.dframework.learning;

import com.dframework.learning.Shapes.Box;
import com.dframework.relativity.Pen;
import com.dframework.relativity.Pen.Ink;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Two or three rings that cross, in a box, at one size, and where names go in each part. A part is the rings that a place is in: 1 for the
 * first, 2 for the second and 4 for the third, added up.
 */
public final class Rings {

    private final double width;
    private final double height;
    private final double line;
    private final double tokenWidth;
    private final double tokenHeight;
    private final double[] cx;
    private final double[] cy;
    private final double radius;
    private final List<Box> labels;
    private final Map<Integer, List<Box>> slots = new HashMap<>();

    /**
     * @param names   what each ring is called, which goes in a corner
     * @param outside what everything is called, which goes in another, or empty
     * @param people  the names to leave room for
     */
    public Rings(Pen pen, double width, double height, List<String> names, String outside, List<String> people) {
        int circles = names.size();
        this.width = width;
        this.height = height;
        line = pen.lineHeight();
        tokenWidth = people.stream().mapToDouble(each -> pen.textWidth(each, true)).max().orElse(0) + line * 0.6;
        tokenHeight = line * 1.15;
        double top = line + 4;
        if (circles == 2) {
            radius = Math.min((height - top - 8) / 2, width * 0.27);
            double middle = top + (height - top) / 2;
            cx = new double[] {width / 2 - radius * 0.56, width / 2 + radius * 0.56};
            cy = new double[] {middle, middle};
        } else {
            radius = Math.min((height - 8) / 3, width * 0.23);
            double above = 4 + radius;
            cx = new double[] {width / 2 - radius * 0.58, width / 2 + radius * 0.58, width / 2};
            cy = new double[] {above, above, above + radius};
        }
        labels = new ArrayList<>();
        for (int i = 0; i < circles; i++) {
            double wide = pen.textWidth(names.get(i), true) + 8;
            labels.add(i == 2 ? new Box(width - wide - 6, height - line - 6, wide, line) : new Box(i == 0 ? 6 : width - wide - 6, 5, wide, line));
        }
        double wide = pen.textWidth(outside, false) + 8;
        labels.add(new Box(6, height - line - 6, wide, line));
    }

    /** Which part a point is in. */
    public int part(double x, double y) {
        int part = 0;
        for (int i = 0; i < cx.length; i++) {
            if (Math.hypot(x - cx[i], y - cy[i]) < radius) {
                part |= 1 << i;
            }
        }
        return part;
    }

    private boolean fits(Box box, int part, double inset) {
        if (box.x() < 9 || box.y() < 9 || box.x() + box.width() > width - 9 || box.y() + box.height() > height - 9 || labels.stream().anyMatch(each -> each.meets(box, 2))) {
            return false;
        }
        for (int i = 0; i <= 4; i++) {
            double x = box.x() + inset + (box.width() - 2 * inset) * i / 4;
            if (part(x, box.y() + inset / 2) != part || part(x, box.y() + box.height() - inset / 2) != part) {
                return false;
            }
        }
        return true;
    }

    /** Places for this many people in a part: inside it and apart if there's room, and closer together if there isn't. */
    public List<Box> slots(int part, int many) {
        return slots.computeIfAbsent(part * 10 + many, key -> findSlots(part, many));
    }

    private List<Box> findSlots(int part, int many) {
        List<Box> best = List.of();
        for (double gap : new double[] {5, 1, -tokenHeight * 0.3, -tokenHeight * 0.6}) {
            for (double inset : new double[] {-3, tokenHeight * 0.3, tokenHeight * 0.7}) {
                List<Box> usable = new ArrayList<>();
                for (double y = 4; y + tokenHeight < height; y += 3) {
                    for (double x = 4; x + tokenWidth < width; x += 3) {
                        Box box = new Box(x, y, tokenWidth, tokenHeight);
                        if (fits(box, part, inset)) {
                            usable.add(box);
                        }
                    }
                }
                if (usable.isEmpty()) {
                    continue;
                }
                // From the middle of the part, except outside the rings, where the corners have the most room.
                double mx = part == 0 ? 0 : usable.stream().mapToDouble(Box::x).average().orElse(0);
                double my = part == 0 ? height / 2 : usable.stream().mapToDouble(Box::y).average().orElse(0);
                for (boolean packed : new boolean[] {false, true}) {
                    List<Box> order = new ArrayList<>(usable);
                    if (!packed) {
                        order.sort(Comparator.comparingDouble(each -> Math.hypot(each.x() - mx, each.y() - my)));
                    }
                    List<Box> found = new ArrayList<>();
                    for (Box box : order) {
                        if (found.size() < many && found.stream().noneMatch(each -> each.meets(box, gap))) {
                            found.add(box);
                        }
                    }
                    if (found.size() > best.size()) {
                        best = found;
                    }
                    if (best.size() == many) {
                        return best;
                    }
                }
            }
        }
        return best;
    }

    /** Where each person goes, given the part that each is in. */
    public Box[] places(int[] where) {
        int[] many = new int[1 << cx.length];
        int[] used = new int[many.length];
        Arrays.stream(where).forEach(part -> many[part]++);
        Box[] places = new Box[where.length];
        for (int i = 0; i < places.length; i++) {
            List<Box> slots = slots(where[i], many[where[i]]);
            places[i] = slots.isEmpty() ? new Box(0, 0, tokenWidth, tokenHeight) : slots.get(Math.min(used[where[i]]++, slots.size() - 1));
        }
        return places;
    }

    /** Where somebody being dragged goes. */
    public Box held(double x, double y) {
        return Shapes.under(x, y, tokenWidth, tokenHeight, width, height);
    }

    /** Draws the box, the rings, which go round these places, and their names. */
    public void draw(Pen pen, List<Box> clear, List<String> names, String outside) {
        pen.ink(Ink.TEXT);
        pen.polyline(new double[] {2, width - 2, width - 2, 2, 2}, new double[] {2, 2, height - 2, height - 2, 2}, 2);
        // Each ring has its own kind of line, so they can be told apart without colour.
        Shapes.ring(pen, cx[0], cy[0], radius, 1, 0, clear);
        Shapes.ring(pen, cx[1], cy[1], radius, 12, 6, clear);
        if (cx.length == 3) {
            Shapes.ring(pen, cx[2], cy[2], radius, 2, 4, clear);
        }
        for (int i = 0; i < cx.length; i++) {
            Box label = labels.get(i);
            pen.text(names.get(i), label.x() + 4, label.y() + pen.ascent(), true);
        }
        Box everyone = labels.get(cx.length);
        pen.text(outside, everyone.x() + 4, everyone.y() + pen.ascent(), false);
    }

    /** A box round the first place in a part, to show that the keys are there. */
    public void mark(Pen pen, int part) {
        if (!slots(part, 1).isEmpty()) {
            Box here = slots(part, 1).get(0);
            pen.ink(Ink.TEXT);
            pen.polyline(new double[] {here.x() - 4, here.x() + here.width() + 4, here.x() + here.width() + 4, here.x() - 4, here.x() - 4},
                    new double[] {here.y() - 4, here.y() - 4, here.y() + here.height() + 4, here.y() + here.height() + 4, here.y() - 4}, 2);
        }
    }

    /** Whether these still fit: they're for one size of picture, one font, and one number of rings. */
    public boolean fits(Pen pen, double width, double height, int circles) {
        return this.width == width && this.height == height && cx.length == circles && line == pen.lineHeight();
    }

    /** The names in the corners, which nothing should be drawn over. */
    public List<Box> labels() {
        return labels;
    }

    public double cx(int ring) {
        return cx[ring];
    }

    public double cy(int ring) {
        return cy[ring];
    }

    public double radius() {
        return radius;
    }
}
