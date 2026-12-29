package com.dframework.office.verba;

import com.dframework.office.verba.PageLayout.Box;
import com.dframework.office.verba.PageLayout.Place;
import java.util.List;

/**
 * A document's pages one under another, as a screen shows them, and where everything is on it in pixels.
 *
 * @param scale how many pixels a point is
 * @param room  how wide the screen is
 */
public record PageStack(PageLayout layout, double scale, double room) {

    /** What's around each page. */
    public static final double GAP = 14;
    /** How many pixels a point is at 100%. */
    public static final double FULL = 96 / 72.0;
    public static final List<Integer> ZOOMS = List.of(50, 75, 100, 125, 150, 200, 300);

    /** A point on a page. */
    public record At(int page, double x, double y) {
    }

    /** The size at which a page is as wide as the screen, or 100% if that's less. */
    public static double fitting(PageSetup page, double room) {
        return Math.clamp((room - 2 * GAP) / page.width(), 0.25, FULL);
    }

    public double pageWidth() {
        return layout.doc().page().width() * scale;
    }

    public double pageHeight() {
        return layout.doc().page().height() * scale;
    }

    public double width() {
        return pageWidth() + 2 * GAP;
    }

    public double height() {
        return GAP + layout.pages() * (pageHeight() + GAP);
    }

    public double left() {
        return Math.max(GAP, (room - pageWidth()) / 2);
    }

    public double top(int page) {
        return GAP + page * (pageHeight() + GAP);
    }

    /** The page that's here, or the nearest. */
    public int page(double y) {
        return Math.clamp((long) ((y - GAP / 2) / (pageHeight() + GAP)), 0, layout.pages() - 1);
    }

    public At at(double x, double y) {
        int page = page(y);
        return new At(page, (x - left()) / scale, (y - top(page)) / scale);
    }

    /** Where part of a page is on the screen. */
    public Box shown(int page, Box box) {
        return new Box(left() + box.x() * scale, top(page) + box.y() * scale, box.width() * scale, box.height() * scale);
    }

    public Box shown(Place caret) {
        return shown(caret.page(), new Box(caret.x(), caret.top(), 1.5 / scale, caret.height()));
    }
}
