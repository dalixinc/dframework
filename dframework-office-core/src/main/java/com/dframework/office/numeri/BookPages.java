package com.dframework.office.numeri;

import com.dframework.office.verba.Look;
import com.dframework.office.verba.PageSetup;
import com.dframework.office.verba.Pages;
import com.dframework.office.verba.Pen;
import com.dframework.office.verba.PictureData;
import com.dframework.office.verba.Typeface;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/** Sheets set out on pages: down a sheet first, and then across. */
public final class BookPages implements Pages {

    /** More than this is a mistake, such as something typed in the last row. */
    public static final int MOST_PAGES = 5000;
    private static final double SMALLEST = 0.25;

    /**
     * How it's printed.
     *
     * @param fit   whether to make it smaller, so that every column fits across one page
     * @param lines whether to print the thin lines between the cells
     */
    public record Setup(PageSetup page, boolean fit, boolean lines) {
        public static final Setup USUAL = new Setup(new PageSetup(595.3, 841.9, 42, 42, 42, 42), true, false);
    }

    private record Page(GridDraw draw, Area area, double scale) {
    }

    private final Setup setup;
    private final List<Page> pages = new ArrayList<>();
    private final Set<GridDraw> drawn = new java.util.LinkedHashSet<>();

    /** @param sheets which ones, in order. Those with nothing in them are left out */
    public BookPages(Workbook book, List<Integer> sheets, Setup setup, Marks marks) throws SheetException {
        this.setup = setup;
        for (int sheet : sheets) {
            Area used = used(book.book().sheet(sheet));
            if (used != null) {
                GridDraw draw = new GridDraw(book, sheet, marks);
                drawn.add(draw);
                cut(draw, new Area(0, 0, used.bottom(), used.right()));
            }
        }
        if (pages.isEmpty()) {
            throw new SheetException("There's nothing to print. The sheet is empty.");
        }
    }

    /** What has something to see in it: a value, a colour or a line. */
    private static Area used(Sheet sheet) {
        int[] far = {-1, -1};
        sheet.grid().each((row, column, cell) -> {
            if (!cell.blank() || cell.format().fill() != null || !cell.format().borders().equals(CellFormat.Borders.NONE)) {
                far[0] = Math.max(far[0], row);
                far[1] = Math.max(far[1], column);
            }
        });
        return far[0] < 0 ? null : new Area(0, 0, far[0], far[1]);
    }

    private void cut(GridDraw draw, Area area) throws SheetException {
        double wide = setup.page.textWidth();
        double high = setup.page.textHeight();
        double scale = setup.fit ? Math.clamp(wide / draw.columns().end(area.right()), SMALLEST, 1) : 1;
        List<int[]> across = cuts(draw.columns(), area.right(), wide / scale);
        List<int[]> down = cuts(draw.rows(), area.bottom(), high / scale);
        if (pages.size() + (long) across.size() * down.size() > MOST_PAGES) {
            throw new SheetException("That would be more than " + MOST_PAGES + " pages. Look for something in a cell a long way from the rest.");
        }
        for (int[] columns : across) {
            for (int[] rows : down) {
                pages.add(new Page(draw, new Area(rows[0], columns[0], rows[1], columns[1]), scale));
            }
        }
    }

    /** As many as fit on each page. One that's larger than a page has a page to itself. */
    private static List<int[]> cuts(Places places, int last, double room) {
        List<int[]> cuts = new ArrayList<>();
        int from = 0;
        while (from <= last) {
            int to = Math.min(last, places.at(places.start(from) + room + 0.001));
            while (to > from && places.end(to) - places.start(from) > room + 0.001) {
                to--;
            }
            cuts.add(new int[] {from, to});
            from = to + 1;
        }
        return cuts;
    }

    @Override
    public int pages() {
        return pages.size();
    }

    @Override
    public PageSetup paper() {
        return setup.page;
    }

    @Override
    public void draw(int page, Pen pen) {
        Page on = pages.get(page);
        double left = setup.page.left() - on.draw.columns().start(on.area.left()) * on.scale;
        double top = setup.page.top() - on.draw.rows().start(on.area.top()) * on.scale;
        Pen placed = new Placed(pen, left, top, on.scale);
        if (setup.lines) {   // each cell has the lines below it and to its right, so these are the two that are left
            double x = on.draw.columns().start(on.area.left());
            double y = on.draw.rows().start(on.area.top());
            placed.box(x - 0.5, y - 0.5, on.draw.columns().end(on.area.right()) - x + 0.5, 0.5, GridDraw.LINE);
            placed.box(x - 0.5, y - 0.5, 0.5, on.draw.rows().end(on.area.bottom()) - y + 0.5, GridDraw.LINE);
        }
        on.draw.draw(on.area, setup.lines, placed);
    }

    /** Only what's been drawn is known. */
    @Override
    public Set<String> missing() {
        Set<String> all = new TreeSet<>();
        drawn.forEach(each -> all.addAll(each.missing()));
        return all;
    }

    /** Draws somewhere else on the paper, and smaller. */
    private record Placed(Pen pen, double left, double top, double scale) implements Pen {

        @Override
        public void words(List<Word> words, Typeface face, Look look, double base) {
            pen.words(words.stream().map(each -> new Word(each.text(), left + each.x() * scale, each.width() * scale)).toList(), face,
                    look.withSize(look.size() * scale), top + base * scale);
        }

        @Override
        public void box(double x, double y, double wide, double high, int colour) {
            pen.box(left + x * scale, top + y * scale, wide * scale, high * scale, colour);
        }

        @Override
        public boolean picture(PictureData data, double x, double y, double wide, double high) {
            return pen.picture(data, left + x * scale, top + y * scale, wide * scale, high * scale);
        }
    }
}
