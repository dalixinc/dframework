package com.dframework.office.numeri;

import com.dframework.office.numeri.CellFormat.Borders;
import com.dframework.office.numeri.CellFormat.Edge;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;
import java.util.stream.IntStream;

/**
 * A workbook on a screen: which sheet is shown, what's selected in each, and what the keys and buttons do to it. Every screen
 * shares it. What can't be done is said, and changes nothing.
 */
public final class BookEditor {

    /** Where a key goes. The last four go to the edge of what's filled, or of the sheet. */
    public enum Move {
        UP(-1, 0), DOWN(1, 0), LEFT(0, -1), RIGHT(0, 1), FAR_UP(-1, 0), FAR_DOWN(1, 0), FAR_LEFT(0, -1), FAR_RIGHT(0, 1);

        private final int down;
        private final int across;

        Move(int down, int across) {
            this.down = down;
            this.across = across;
        }

        private boolean far() {
            return ordinal() >= FAR_UP.ordinal();
        }
    }

    /** Which lines to draw round or inside what's selected. */
    public enum Lines {
        NONE, ALL, OUTSIDE, TOP, BOTTOM
    }

    /**
     * What's selected in a sheet.
     *
     * @param row  the cell that's typed in, which is in the area
     * @param toRow the corner that moves when more is selected
     */
    private record Spot(int row, int column, int toRow, int toColumn, Area area) {
        static final Spot FIRST = at(0, 0);

        static Spot at(int row, int column) {
            return new Spot(row, column, row, column, Area.of(row, column));
        }
    }

    /** What was copied or cut here, and the text that other programs got for it. */
    private record Held(Clip clip, String text, Book cutFrom) {
    }

    private final Workbook book;
    private final List<Runnable> watchers = new ArrayList<>();
    /** By the sheet's name, as its number changes when sheets move. */
    private final Map<String, Spot> spots = new HashMap<>();
    private Consumer<String> problems = why -> { };
    private Entry entry = Entry.UNSAID;
    private int sheet;
    private Held held;

    public BookEditor(Workbook book) {
        this.book = book;
    }

    /** Runs this when anything is different: a cell, what's selected, or the sheet that's shown. */
    public void onChange(Runnable watcher) {
        watchers.add(watcher);
    }

    /** Says why something couldn't be done. */
    public void whenItCannot(Consumer<String> say) {
        problems = say;
    }

    private void changed() {
        watchers.forEach(Runnable::run);
    }

    public Workbook book() {
        return book;
    }

    public Sheet shown() {
        return book.book().sheet(sheet);
    }

    public int sheet() {
        return sheet;
    }

    /** What's known of how this person writes numbers and dates. */
    public Entry entry() {
        return entry;
    }

    public void entry(Entry now) {
        entry = now;
        changed();
    }

    /** Which mark decimals are shown with. */
    public Marks marks() {
        return entry.marks() == null ? Marks.POINT : entry.marks();
    }

    // What's selected

    private Spot spot() {
        return spots.getOrDefault(shown().name(), Spot.FIRST);
    }

    /** The column that Tab started in, or -1. */
    private int tabbedFrom = -1;

    private void spot(Spot now) {
        tabbedFrom = -1;
        spots.put(shown().name(), now);
        changed();
    }

    public int row() {
        return spot().row;
    }

    public int column() {
        return spot().column;
    }

    /** The corner that moves, to keep it in sight. */
    public int toRow() {
        return spot().toRow;
    }

    public int toColumn() {
        return spot().toColumn;
    }

    public Area area() {
        return spot().area;
    }

    public void showSheet(int which) {
        if (which >= 0 && which < book.book().sheets().size() && which != sheet) {
            sheet = which;
            changed();
        }
    }

    /** @param more whether to select from where it was to here */
    public void select(int row, int column, boolean more) {
        Spot was = spot();
        spot(more ? new Spot(was.row, was.column, row, column, Area.between(was.row, was.column, row, column)) : Spot.at(row, column));
    }

    /** An area, with the cell to type in at its top left. */
    public void select(Area area) {
        spot(new Spot(area.top(), area.left(), area.bottom(), area.right(), area));
    }

    public void selectRows(int row, boolean more) {
        int from = more ? row() : row;
        spot(new Spot(from, 0, row, 0, Area.rows(Math.min(from, row), Math.max(from, row))));
    }

    public void selectColumns(int column, boolean more) {
        int from = more ? column() : column;
        spot(new Spot(0, from, 0, column, Area.columns(Math.min(from, column), Math.max(from, column))));
    }

    public void selectAll() {
        Spot was = spot();
        spot(new Spot(was.row, was.column, was.row, was.column, new Area(0, 0, Area.ROWS - 1, Area.COLUMNS - 1)));
    }

    /** Goes to a place written as B7, or B7:C9. Answers whether there is one. */
    public boolean goTo(String place) {
        String[] corners = place.strip().replace("$", "").toUpperCase(java.util.Locale.ROOT).split(":", -1);
        int[] from = cell(corners[0]);
        int[] to = corners.length == 1 ? from : corners.length == 2 ? cell(corners[1]) : null;
        if (from == null || to == null) {
            return false;
        }
        select(Area.between(from[0], from[1], to[0], to[1]));
        return true;
    }

    private static int[] cell(String name) {
        if (!name.matches("[A-Z]{1,3}[1-9][0-9]{0,6}")) {
            return null;
        }
        int column = 0;
        int at = 0;
        while (Character.isLetter(name.charAt(at))) {
            column = column * 26 + name.charAt(at++) - 'A' + 1;
        }
        int row = Integer.parseInt(name.substring(at));
        return row > Area.ROWS || column > Area.COLUMNS ? null : new int[] {row - 1, column - 1};
    }

    public void move(Move way, boolean more) {
        Spot was = spot();
        int row = more ? was.toRow : was.row;
        int column = more ? was.toColumn : was.column;
        if (way.far()) {
            int[] edge = edge(row, column, way);
            row = edge[0];
            column = edge[1];
        } else {
            row = Math.clamp(row + way.down, 0, Area.ROWS - 1);
            column = Math.clamp(column + way.across, 0, Area.COLUMNS - 1);
        }
        select(row, column, more);
    }

    /** A screen up or down. */
    public void movePage(int rows, boolean more) {
        Spot was = spot();
        select(Math.clamp((more ? was.toRow : was.row) + (long) rows, 0, Area.ROWS - 1), more ? was.toColumn : was.column, more);
    }

    /** The end of the filled cells this is in, or else the next filled one, or else the end of the sheet. */
    private int[] edge(int row, int column, Move way) {
        Area used = shown().grid().used();
        int endRow = way.down < 0 ? 0 : way.down > 0 ? Area.ROWS - 1 : row;
        int endColumn = way.across < 0 ? 0 : way.across > 0 ? Area.COLUMNS - 1 : column;
        int r = row + way.down;
        int c = column + way.across;
        boolean filled = filled(row, column) && inside(r, c) && filled(r, c);
        while (inside(r, c)) {
            boolean here = filled(r, c);
            if (filled && !here) {
                return new int[] {r - way.down, c - way.across};
            }
            if (!filled && here) {
                return new int[] {r, c};
            }
            if (used == null || way.down > 0 && r > used.bottom() || way.across > 0 && c > used.right()) {
                break;   // there's nothing further on
            }
            r += way.down;
            c += way.across;
        }
        return new int[] {endRow, endColumn};
    }

    private static boolean inside(int row, int column) {
        return row >= 0 && column >= 0 && row < Area.ROWS && column < Area.COLUMNS;
    }

    private boolean filled(int row, int column) {
        return shown().content(row, column) != Value.EMPTY;
    }

    /** Home goes to the start of the row, or of the sheet. */
    public void home(boolean ofSheet, boolean more) {
        select(ofSheet ? 0 : more ? toRow() : row(), 0, more);
    }

    /** The last cell that's used. */
    public void end(boolean more) {
        Area used = shown().grid().used();
        select(used == null ? 0 : used.bottom(), used == null ? 0 : used.right(), more);
    }

    /** The next cell after typing. It's within what's selected, if that's more than one, or else beside this one. */
    public void next(boolean across, boolean back) {
        Spot was = spot();
        Area in = was.area;
        int step = back ? -1 : 1;
        if (in.size() == 1) {
            // Tab along a row, and then Enter starts the next one below where the first Tab was.
            int from = tabbedFrom < 0 ? was.column : tabbedFrom;
            select(Math.clamp(was.row + (across ? 0 : step), 0, Area.ROWS - 1), across ? Math.clamp(was.column + step, 0, Area.COLUMNS - 1) : from, false);
            tabbedFrom = across ? from : -1;
            return;
        }
        long along = across ? in.width() : in.height();
        long at = across ? (long) (was.row - in.top()) * along + was.column - in.left() : (long) (was.column - in.left()) * along + was.row - in.top();
        long now = Math.floorMod(at + step, in.size());
        int row = in.top() + (int) (across ? now / along : now % along);
        int column = in.left() + (int) (across ? now % along : now / along);
        spot(new Spot(row, column, was.toRow, was.toColumn, in));
    }

    // Changing it

    private interface Work {
        void run() throws SheetException;
    }

    /** Answers whether it was done. */
    private boolean doing(Work work) {
        try {
            work.run();
        } catch (SheetException e) {
            problems.accept(e.getMessage());
            return false;
        }
        sheet = Math.min(sheet, book.book().sheets().size() - 1);
        changed();
        return true;
    }

    /** What to show for typing over the cell. */
    public String editing() {
        return book.editing(sheet, row(), column(), entry);
    }

    /**
     * Puts what was typed in the cell. Null if it couldn't be, which has been said. If it has to be asked what was meant, the
     * answer says so, and it's text until then.
     */
    public Entry.Typed type(String text) {
        Entry.Typed[] typed = new Entry.Typed[1];
        return text.equals(editing()) ? new Entry.Typed(shown().content(row(), column()), null, null)
                : doing(() -> typed[0] = book.type(sheet, row(), column(), text, entry)) ? typed[0] : null;
    }

    /** Puts it in a cell that needn't be the one that's selected, as {@link #type} does. */
    Entry.Typed typeAt(int in, int row, int column, String text) {
        Entry.Typed[] typed = new Entry.Typed[1];
        return doing(() -> typed[0] = book.type(in, row, column, text, entry)) ? typed[0] : null;
    }

    public void clear() {
        doing(() -> book.clear(sheet, area()));
    }

    public void format(UnaryOperator<CellFormat> how) {
        doing(() -> book.format(sheet, area(), how));
    }

    /** How the cell looks. */
    public CellFormat look() {
        return shown().format(row(), column());
    }

    public void bold() {
        boolean now = !look().bold();
        format(look -> look.withBold(now));
    }

    public void italic() {
        boolean now = !look().italic();
        format(look -> look.withItalic(now));
    }

    /** More or fewer decimal places than the cell shows now. */
    public void decimals(int more) {
        NumberFormat now = look().number();
        if (now.kind() == NumberFormat.Kind.GENERAL && book.value(sheet, row(), column()) instanceof Value.Number n && n.looks() != null) {
            now = n.looks();
        }
        int places = switch (now.kind()) {
            case NUMBER, MONEY, PERCENT -> now.decimals();
            default -> book.value(sheet, row(), column()) instanceof Value.Number n ? Math.max(0, n.n().stripTrailingZeros().scale()) : 0;
        };
        NumberFormat to = now.withDecimals(places + more);
        format(look -> look.with(to));
    }

    /** Draws lines, or takes them all off. */
    public void lines(Lines which, Edge edge) {
        Area in = area();
        doing(() -> {
            if (which == Lines.NONE || which == Lines.ALL) {
                Borders all = which == Lines.NONE ? Borders.NONE : new Borders(edge, edge, edge, edge);
                book.format(sheet, in, look -> look.withBorders(all));
                return;
            }
            book.outline(sheet, in, which == Lines.BOTTOM ? null : edge, which == Lines.OUTSIDE ? edge : null, which == Lines.TOP ? null : edge,
                    which == Lines.OUTSIDE ? edge : null);
        });
    }

    public void width(int first, int last, Double points) {
        doing(() -> book.width(sheet, first, last, points));
    }

    /** Makes columns as wide as what's in them. An empty one stays as it is. */
    public void fit(int first, int last) {
        Area used = shown().grid().used();
        GridDraw draw = new GridDraw(book, sheet, marks());
        Map<Integer, Double> widths = new HashMap<>();
        for (int column = first; used != null && column <= Math.min(last, used.right()); column++) {
            Double fitting = draw.fitting(column, used);
            if (fitting != null) {
                widths.put(column, fitting);
            }
        }
        doing(() -> book.widths(sheet, widths));
    }

    public void height(int first, int last, Double points) {
        doing(() -> book.height(sheet, first, last, points));
    }

    /** Keeps what's above and to the left of the cell in sight, or lets it all go if something is kept already. */
    public void freeze() {
        boolean now = shown().frozenRows() + shown().frozenColumns() > 0;
        doing(() -> book.freeze(sheet, now ? 0 : row(), now ? 0 : column()));
    }

    /** As many as are selected, before them. */
    public void insertRows() {
        doing(() -> book.insertRows(sheet, area().top(), area().height()));
    }

    public void deleteRows() {
        doing(() -> book.deleteRows(sheet, area().top(), area().height()));
    }

    public void insertColumns() {
        doing(() -> book.insertColumns(sheet, area().left(), area().width()));
    }

    public void deleteColumns() {
        doing(() -> book.deleteColumns(sheet, area().left(), area().width()));
    }

    public void fillDown() {
        doing(() -> book.fillDown(sheet, area()));
    }

    public void fillRight() {
        doing(() -> book.fillRight(sheet, area()));
    }

    /** Which cells would be sorted: those that are selected, or all of them if it's only one. Null if there's nothing in them. */
    public Area sortable() {
        Area used = shown().grid().used();
        if (area().size() == 1 || used == null) {
            return used;
        }
        Area in = area();
        return !in.meets(used) ? null : new Area(in.top(), Math.max(in.left(), used.left()), Math.min(in.bottom(), used.bottom()), Math.min(in.right(), used.right()));
    }

    /** What's in the first row of these cells, which can be their headings. */
    public List<String> headings(Area of) {
        return IntStream.rangeClosed(of.left(), of.right()).mapToObj(column -> book.shown(sheet, of.top(), column, marks())).toList();
    }

    public void sort(List<Workbook.Order> by, boolean heading) {
        doing(() -> book.sort(sheet, area(), by, heading));
    }

    // Undo

    public void undo() {
        if (book.canUndo()) {
            book.undo();
            showLast();
        }
    }

    public void redo() {
        if (book.canRedo()) {
            book.redo();
            showLast();
        }
    }

    private void showLast() {
        sheet = book.lastSheet();
        select(book.last());
    }

    // Sheets

    public void addSheet() {
        doing(() -> sheet = book.addSheet(sheet));
    }

    public void renameSheet(String name) {
        Spot at = spot();
        if (doing(() -> book.renameSheet(sheet, name))) {
            spots.put(shown().name(), at);
        }
    }

    /** Further left or right among the tabs. */
    public void moveSheet(int step) {
        int to = sheet + step;
        if (to >= 0 && to < book.book().sheets().size()) {
            doing(() -> {
                book.moveSheet(sheet, to);
                sheet = to;
            });
        }
    }

    public void deleteSheet() {
        doing(() -> {
            book.deleteSheet(sheet);
            sheet = Math.max(0, sheet - 1);
        });
    }

    // The clipboard

    /** Copies what's selected. The answer is for other programs. */
    public String copy() {
        return hold(false);
    }

    /** Marks what's selected to be moved. It stays until it's pasted. */
    public String cut() {
        return hold(true);
    }

    private String hold(boolean cut) {
        String text = book.text(sheet, area(), marks());
        held = new Held(book.copy(sheet, area()), text, cut ? book.book() : null);
        changed();
        return text;
    }

    /** What's been copied or cut on this sheet and can still be pasted, to draw a line round it, or null. */
    public Area holding() {
        return held != null && held.clip.sheet().equals(shown().name()) ? held.clip.from() : null;
    }

    public void letGo() {
        if (held != null) {
            held = null;
            changed();
        }
    }

    /**
     * Pastes. What's on the computer's clipboard decides: if it's what was copied here, all of the cells come, and if another
     * program has put something there since, that does.
     *
     * @param clipboard the clipboard's text, or null if it has none
     * @return how many had to be left as text, as they could be read in two ways, or -1 if nothing was pasted
     */
    public int paste(String clipboard, Workbook.Paste what) {
        int[] asked = {-1};
        // Windows and other programs change how lines end.
        boolean ours = held != null && clipboard != null && plain(clipboard).equals(plain(held.text));
        if (ours && held.cutFrom != null && held.cutFrom == book.book()) {
            Held moving = held;
            doing(() -> {
                select(book.move(book.book().indexOf(moving.clip.sheet()), moving.clip.from(), sheet, area().top(), area().left()).where());
                held = null;
                asked[0] = 0;
            });
        } else if (ours) {
            doing(() -> {
                select(book.paste(held.clip, sheet, area(), what).where());
                asked[0] = 0;
            });
        } else if (clipboard != null && !clipboard.isEmpty()) {
            doing(() -> {
                Workbook.Done done = book.pasteText(clipboard, sheet, area().top(), area().left(), entry);
                select(done.where());
                asked[0] = done.skipped();
            });
        }
        return asked[0];
    }

    private static String plain(String text) {
        return text.replace("\r\n", "\n").stripTrailing();
    }

    // Finding

    /** Selects the next cell that has it, going round to the start. Answers whether there's one. */
    public boolean find(Seek seek, boolean forward) {
        List<Seek.Found> all = book.find(seek, marks());
        if (all.isEmpty()) {
            return false;
        }
        Seek.Found next = null;
        for (Seek.Found each : forward ? all : all.reversed()) {
            int way = Integer.compare(each.sheet(), sheet);
            way = way != 0 ? way : Integer.compare(each.row(), row());
            way = way != 0 ? way : Integer.compare(each.column(), column());
            if (forward ? way > 0 : way < 0) {
                next = each;
                break;
            }
        }
        next = next != null ? next : forward ? all.getFirst() : all.getLast();
        sheet = next.sheet();
        select(next.row(), next.column(), false);
        return true;
    }

    /** Replaces it in this cell if it's there, and goes to the next. Answers whether anything was replaced. */
    public boolean replace(Seek seek, String with) {
        Workbook.Done[] done = new Workbook.Done[1];
        doing(() -> done[0] = book.replace(seek, with, List.of(new Seek.Found(sheet, row(), column()))));
        find(seek, true);
        return done[0] != null && done[0].count() > 0;
    }

    /** Null if it couldn't be done, which has been said. */
    public Workbook.Done replaceAll(Seek seek, String with) {
        Workbook.Done[] done = new Workbook.Done[1];
        doing(() -> done[0] = book.replace(seek, with, null));
        return done[0];
    }
}
