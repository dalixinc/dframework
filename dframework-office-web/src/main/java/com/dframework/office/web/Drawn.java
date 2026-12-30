package com.dframework.office.web;

import com.dframework.office.verba.Look;
import com.dframework.office.verba.PageLayout;
import com.dframework.office.verba.Pen;
import com.dframework.office.verba.PictureData;
import com.dframework.office.verba.Typeface;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

/**
 * A page as a list of what to draw, for the browser, which only draws it. So its lines end where they do on the desktop and in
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

    private Drawn(Function<Typeface, Integer> fonts) {
        this.fonts = fonts;
    }

    static List<List<Object>> page(PageLayout layout, int page, Function<Typeface, Integer> fonts) {
        Drawn drawn = new Drawn(fonts);
        layout.draw(page, drawn);
        return drawn.all;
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
        List<Object> op = new ArrayList<>(List.of("w", fonts.apply(face), look.size(), look.colour(), fine(base)));
        for (Word word : words) {
            if (!word.text().isBlank()) {
                op.add(fine(word.x()));
                op.add(word.text());
            }
        }
        if (op.size() > 5) {
            all.add(op);
        }
    }

    @Override
    public void box(double x, double y, double width, double height, int colour) {
        all.add(List.of("b", fine(x), fine(y), fine(width), fine(height), colour));
    }

    @Override
    public boolean picture(PictureData data, double x, double y, double width, double height) {
        if (data.damaged()) {
            return false;
        }
        all.add(List.of("p", id(data), fine(x), fine(y), fine(width), fine(height)));
        return true;
    }
}
