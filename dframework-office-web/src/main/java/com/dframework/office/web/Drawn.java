package com.dframework.office.web;

import com.dframework.office.numeri.Area;
import com.dframework.office.numeri.GridDraw;
import com.dframework.office.verba.Look;
import com.dframework.office.verba.PageLayout;
import com.dframework.office.verba.Pen;
import com.dframework.office.verba.PictureData;
import com.dframework.office.verba.Typeface;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * A page, or some cells, as a list of what to draw, for the browser, which only draws it. So its lines end where they do on the desktop and in
 * a PDF. Everything is in points from the paper's top left corner:
 *
 * <ul>
 *   <li>{@code ["w", font, size, colour, base, x, words, x, words, …]}: words that look alike, on one line;</li>
 *   <li>{@code ["b", x, y, width, height, colour]}: a box;</li>
 *   <li>{@code ["p", picture, x, y, width, height]}.</li>
 * </ul>
 */
final class Drawn implements Pen {

    private final List<List<Object>> all = new ArrayList<>();
    private final Function<Typeface, Integer> fonts;
    /** What everything is measured from. */
    private final double left;
    private final double top;

    private Drawn(Function<Typeface, Integer> fonts, double left, double top) {
        this.fonts = fonts;
        this.left = left;
        this.top = top;
    }

    static List<List<Object>> page(PageLayout layout, int page, Function<Typeface, Integer> fonts) {
        Drawn drawn = new Drawn(fonts, 0, 0);
        layout.draw(page, drawn);
        return drawn.all;
    }

    /** Some of a sheet's cells, from their own top left corner, as a browser can't draw finely a long way from where it starts. */
    static List<List<Object>> cells(GridDraw draw, Area area, Function<Typeface, Integer> fonts) {
        Drawn drawn = new Drawn(fonts, draw.columns().start(area.left()), draw.rows().start(area.top()));
        draw.draw(area, true, drawn);
        return joined(drawn.all);
    }

    /** The same, with thin lines that go on from one cell to the next as one, as there are two for each cell. */
    private static List<List<Object>> joined(List<List<Object>> ops) {
        Map<String, double[]> open = new HashMap<>();
        List<List<Object>> lines = new ArrayList<>();
        List<List<Object>> rest = new ArrayList<>();
        for (List<Object> op : ops) {
            if (!op.getFirst().equals("b") || !op.get(5).equals(GridDraw.LINE)) {
                rest.add(op);
                continue;
            }
            double x = (Double) op.get(1);
            double y = (Double) op.get(2);
            double wide = (Double) op.get(3);
            double high = (Double) op.get(4);
            boolean across = wide > high;
            String key = across ? "y" + y + " " + high : "x" + x + " " + wide;
            double[] line = open.get(key);
            if (line != null && Math.abs(line[1] - (across ? x : y)) < 0.02) {
                line[1] = (across ? x + wide : y + high);
                continue;
            }
            if (line != null) {
                lines.add(line(key, line));
            }
            open.put(key, new double[] {across ? x : y, across ? x + wide : y + high, across ? y : x, across ? high : wide});
        }
        open.forEach((key, line) -> lines.add(line(key, line)));
        lines.sort(java.util.Comparator.comparing(Object::toString));   // the same cells are always the same list
        lines.addAll(rest);
        return lines;
    }

    private static List<Object> line(String key, double[] line) {
        double length = fine(line[1] - line[0]);
        return key.charAt(0) == 'y' ? List.of("b", line[0], line[2], length, line[3], GridDraw.LINE) : List.of("b", line[2], line[0], line[3], length, GridDraw.LINE);
    }

    /** To a hundredth of a point, which is finer than any screen. */
    static double fine(double points) {
        return Math.round(points * 100) / 100.0;
    }

    static String id(PictureData data) {
        return Integer.toHexString(data.hashCode()) + "-" + data.width() + "-" + data.height();
    }

    @Override
    public void words(List<Word> words, Typeface face, Look look, double base) {
        List<Object> op = new ArrayList<>(List.of("w", fonts.apply(face), look.size(), look.colour(), fine(base - top)));
        for (Word word : words) {
            if (!word.text().isBlank()) {
                op.add(fine(word.x() - left));
                op.add(word.text());
            }
        }
        if (op.size() > 5) {
            all.add(op);
        }
    }

    @Override
    public void box(double x, double y, double width, double height, int colour) {
        all.add(List.of("b", fine(x - left), fine(y - top), fine(width), fine(height), colour));
    }

    @Override
    public boolean picture(PictureData data, double x, double y, double width, double height) {
        if (data.damaged()) {
            return false;
        }
        all.add(List.of("p", id(data), fine(x - left), fine(y - top), fine(width), fine(height)));
        return true;
    }
}
