package com.dframework.office.numeri;

import com.dframework.office.numeri.CellFormat.Borders;
import com.dframework.office.numeri.CellFormat.Edge;
import com.dframework.office.numeri.Entry.Typed;
import com.dframework.office.numeri.Value.Problem;
import java.math.BigDecimal;
import java.time.Clock;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.IntUnaryOperator;
import java.util.function.UnaryOperator;

/**
 * A workbook that's being worked on: what's in it, what its formulas come to, and undo. A screen shows it, and sends it each
 * change. Each change is all done or not done at all: if it can't be, it says why, and nothing is different.
 */
public final class Workbook {

    private static final int MOST_STEPS = 1000;
    /** How many changed cells undo keeps, in all. The newest change is always kept. */
    private static final long MOST_KEPT = 4_000_000;

    /** The workbook before a change, and where to look after it's undone. */
    private record Step(Book book, int sheet, Area where, long size) {
    }

    /** One thing to sort by. */
    public record Order(int column, boolean down) {
    }

    /** What a paste brings. */
    public enum Paste {
        ALL,
        /** What the cells came to, without formulas or how they looked. */
        VALUES
    }

    /** What pasting or replacing did. */
    public record Done(Area where, int count, int skipped) {
    }

    private Book book;
    private final Calc calc;
    private final Deque<Step> undo = new ArrayDeque<>();
    private final Deque<Step> redo = new ArrayDeque<>();
    private long kept;
    private Book saved;
    private int lastSheet;
    private Area last = Area.of(0, 0);

    public Workbook(Book book) {
        this(book, Clock.systemDefaultZone());
    }

    public Workbook(Book book, Clock clock) {
        this.book = book;
        this.saved = book;
        this.calc = new Calc(book, clock);
    }

    public Book book() {
        return book;
    }

    Calc calc() {
        return calc;
    }

    // What a screen shows

    /** What a cell comes to. */
    public Value value(int sheet, int row, int column) {
        return calc.value(sheet, row, column);
    }

    /** What a cell shows. */
    public String shown(int sheet, int row, int column, Marks marks) {
        return book.sheet(sheet).format(row, column).number().show(value(sheet, row, column), marks);
    }

    /** Why a cell has no answer, in plain words, or null if nothing is wrong. */
    public String problem(int sheet, int row, int column) {
        return value(sheet, row, column) instanceof Problem problem ? problem.why() : null;
    }

    public Summary summary(int sheet, List<Area> areas) {
        long[] many = new long[2];
        BigDecimal[] sum = {BigDecimal.ZERO};
        NumberFormat[] looks = new NumberFormat[1];
        for (int i = 0; i < areas.size(); i++) {
            List<Area> before = areas.subList(0, i);
            book.sheet(sheet).grid().each(areas.get(i), (row, column, cell) -> {
                if (cell.blank() || before.stream().anyMatch(each -> each.contains(row, column))) {
                    return;
                }
                many[0]++;
                if (value(sheet, row, column) instanceof Value.Number number) {
                    NumberFormat how = cell.format().number().kind() == NumberFormat.Kind.GENERAL ? number.looks() : cell.format().number();
                    looks[0] = many[1]++ == 0 ? how : looks[0] != null && looks[0].equals(how) ? how : null;
                    sum[0] = sum[0].add(number.n());
                }
            });
        }
        try {
            boolean date = looks[0] != null && looks[0].kind() == NumberFormat.Kind.DATE;
            NumberFormat total = !date ? looks[0] : looks[0].date().hasDate() ? null : NumberFormat.date(DateShape.LASTING);
            return new Summary(many[0], many[1], many[1] == 0 ? null : new Value.Number(Numbers.held(sum[0]), total),
                    many[1] == 0 ? null : new Value.Number(Numbers.over(Numbers.held(sum[0]), BigDecimal.valueOf(many[1])), looks[0]));
        } catch (Stop e) {   // it's too large a number
            return new Summary(many[0], many[1], null, null);
        }
    }

    /** Works out again what changes by itself, such as the time. */
    public void again() {
        calc.again();
    }

    // Undo

    private void show(Book next, int sheet, Area where, long size) throws SheetException {
        if (next == book) {
            return;
        }
        next.check();
        undo.push(new Step(book, sheet, where, size));
        kept += size;
        redo.clear();
        while (undo.size() > MOST_STEPS || kept > MOST_KEPT && undo.size() > 1) {
            kept -= undo.removeLast().size;
        }
        now(next, sheet, where);
    }

    private void now(Book next, int sheet, Area where) {
        book = next;
        lastSheet = Math.min(sheet, next.sheets().size() - 1);
        last = where;
        calc.show(next);
    }

    public boolean canUndo() {
        return !undo.isEmpty();
    }

    public boolean canRedo() {
        return !redo.isEmpty();
    }

    public void undo() {
        if (canUndo()) {
            Step step = undo.pop();
            kept -= step.size;
            redo.push(new Step(book, step.sheet, step.where, step.size));
            now(step.book, step.sheet, step.where);
        }
    }

    public void redo() {
        if (canRedo()) {
            Step step = redo.pop();
            kept += step.size;
            undo.push(new Step(book, step.sheet, step.where, step.size));
            now(step.book, step.sheet, step.where);
        }
    }

    /** Where the last change was, or what was undone, to show it. */
    public int lastSheet() {
        return lastSheet;
    }

    public Area last() {
        return last;
    }

    /** Whether it's different from the file. */
    public boolean changed() {
        return book != saved;
    }

    /** It's the same as the file now. */
    public void saved(Book as) {
        saved = as;
    }

    // Cells

    /** Puts what was typed in a cell. If something has to be asked, it's in there as text for now, and typing it again reads it. */
    public Typed type(int sheet, int row, int column, String text, Entry entry) throws SheetException {
        CellFormat format = book.sheet(sheet).format(row, column);
        Typed typed = entry.read(text, format);
        CellFormat now = typed.looks() != null && format.number().kind() == NumberFormat.Kind.GENERAL ? format.with(typed.looks()) : format;
        put(sheet, row, column, new Cell(typed.content(), now));
        return typed;
    }

    /** What to show for typing over a cell. */
    public String editing(int sheet, int row, int column, Entry entry) {
        return entry.editing(book.sheet(sheet).content(row, column), book.sheet(sheet).format(row, column));
    }

    void put(int sheet, int row, int column, Cell cell) throws SheetException {
        Sheet before = book.sheet(sheet);
        if (new Cell(before.content(row, column), before.format(row, column)).equals(cell)) {
            return;
        }
        Grid.Change grid = before.grid().change();
        grid.set(row, column, needed(before, row, column, cell));
        show(book.with(sheet, before.with(grid.done())), sheet, Area.of(row, column), 1);
    }

    /** The cell, or null if there's no need for one there: it's empty, and looks as it would anyway. */
    private static Cell needed(Sheet sheet, int row, int column, Cell cell) {
        return cell.blank() && cell.format().equals(sheet.around(row, column)) ? null : cell;
    }

    /** Takes out what's in some cells. How they look stays. */
    public void clear(int sheet, Area area) throws SheetException {
        Sheet before = book.sheet(sheet);
        Grid.Change grid = before.grid().change();
        long[] many = new long[1];
        before.grid().each(area, (row, column, cell) -> {
            if (!cell.blank()) {
                grid.set(row, column, needed(before, row, column, cell.with(Value.EMPTY)));
                many[0]++;
            }
        });
        if (many[0] > 0) {
            show(book.with(sheet, before.with(grid.done())), sheet, area, many[0]);
        }
    }

    /** Changes how some cells look. Whole rows and columns stay so for what's typed in them later. */
    public void format(int sheet, Area area, UnaryOperator<CellFormat> how) throws SheetException {
        Sheet now = formatted(book.sheet(sheet), area, how);
        long[] many = new long[1];
        now.grid().each(area, (row, column, cell) -> many[0]++);
        show(book.with(sheet, now), sheet, area, Math.max(1, many[0]));
    }

    private static Sheet formatted(Sheet before, Area area, UnaryOperator<CellFormat> how) throws SheetException {
        Grid.Change grid = before.grid().change();
        Map<Integer, CellFormat> columns = new TreeMap<>(before.columnFormats());
        Map<Integer, CellFormat> rows = new TreeMap<>(before.rowFormats());
        if (area.wholeColumns()) {
            for (int column = area.left(); column <= area.right(); column++) {
                changed(columns, column, how.apply(columns.getOrDefault(column, CellFormat.USUAL)));
            }
            for (Map.Entry<Integer, CellFormat> row : before.rowFormats().entrySet()) {   // where they cross
                if (area.wholeRows()) {
                    changed(rows, row.getKey(), how.apply(row.getValue()));
                    continue;
                }
                for (int column = area.left(); column <= area.right(); column++) {
                    if (grid.at(row.getKey(), column) == null) {
                        grid.set(row.getKey(), column, new Cell(Value.EMPTY, row.getValue()));
                    }
                }
            }
        } else if (area.wholeRows()) {
            for (int row = area.top(); row <= area.bottom(); row++) {
                rows.put(row, how.apply(rows.getOrDefault(row, CellFormat.USUAL)));
            }
        } else {
            if (area.size() > Book.MOST_CELLS) {
                throw new SheetException("That's too many cells to change at once. Choose whole rows or columns.");
            }
            for (int row = area.top(); row <= area.bottom(); row++) {
                for (int column = area.left(); column <= area.right(); column++) {
                    if (grid.at(row, column) == null) {
                        grid.set(row, column, new Cell(Value.EMPTY, before.around(row, column)));
                    }
                }
            }
        }
        Sheet now = before.looking(columns, rows);
        // Those that were put in above are looked at too.
        grid.done().each(area, (row, column, cell) -> {
            grid.set(row, column, needed(now, row, column, cell.with(how.apply(cell.format()))));
        });
        return now.with(grid.done());
    }

    /** Draws a line along the sides of an area, as one change. A side that's null is left as it is. */
    void outline(int sheet, Area area, Edge top, Edge right, Edge bottom, Edge left) throws SheetException {
        Book before = book;
        Book next = before;
        List<Area> sides = List.of(new Area(area.top(), area.left(), area.top(), area.right()), new Area(area.top(), area.right(), area.bottom(), area.right()),
                new Area(area.bottom(), area.left(), area.bottom(), area.right()), new Area(area.top(), area.left(), area.bottom(), area.left()));
        List<Edge> edges = Arrays.asList(top, right, bottom, left);
        long many = 0;
        for (int i = 0; i < sides.size(); i++) {
            Edge edge = edges.get(i);
            int side = i;
            if (edge != null) {
                next = next.with(sheet, formatted(next.sheet(sheet), sides.get(i), look -> look.withBorders(along(look.borders(), side, edge))));
                many += Math.min(sides.get(i).size(), Book.MOST_CELLS);
            }
        }
        show(next, sheet, area, Math.max(1, many));
    }

    private static Borders along(Borders was, int side, Edge edge) {
        return new Borders(side == 0 ? edge : was.top(), side == 1 ? edge : was.right(), side == 2 ? edge : was.bottom(), side == 3 ? edge : was.left());
    }

    private static void changed(Map<Integer, CellFormat> formats, int which, CellFormat to) {
        if (to.equals(CellFormat.USUAL)) {
            formats.remove(which);
        } else {
            formats.put(which, to);
        }
    }

    /** Null is the usual width. */
    public void width(int sheet, int first, int lastColumn, Double points) throws SheetException {
        Sheet before = book.sheet(sheet);
        show(book.with(sheet, before.sized(sized(before.widths(), first, lastColumn, points), before.heights())), sheet, Area.columns(first, lastColumn), 1);
    }

    /** A width for each of some columns, as one change. */
    void widths(int sheet, Map<Integer, Double> points) throws SheetException {
        Sheet before = book.sheet(sheet);
        Map<Integer, Double> now = new TreeMap<>(before.widths());
        now.putAll(points);
        if (!points.isEmpty()) {
            show(book.with(sheet, before.sized(now, before.heights())), sheet, Area.columns(Collections.min(points.keySet()), Collections.max(points.keySet())), 1);
        }
    }

    public void height(int sheet, int first, int lastRow, Double points) throws SheetException {
        Sheet before = book.sheet(sheet);
        show(book.with(sheet, before.sized(before.widths(), sized(before.heights(), first, lastRow, points))), sheet, Area.rows(first, lastRow), 1);
    }

    private static Map<Integer, Double> sized(Map<Integer, Double> sizes, int first, int last, Double points) {
        Map<Integer, Double> now = new TreeMap<>(sizes);
        for (int i = first; i <= last; i++) {
            if (points == null) {
                now.remove(i);
            } else {
                now.put(i, Math.clamp(points, 2, Sheet.MOST_SIZE));
            }
        }
        return now;
    }

    /** Keeps some rows at the top and columns at the left. None is 0. */
    public void freeze(int sheet, int rows, int columns) throws SheetException {
        Sheet before = book.sheet(sheet);
        if (rows < 0 || columns < 0 || rows >= Area.ROWS || columns >= Area.COLUMNS) {
            throw new SheetException("There'd be nothing left to scroll.");
        }
        if (rows != before.frozenRows() || columns != before.frozenColumns()) {
            show(book.with(sheet, before.frozen(rows, columns)), sheet, Area.of(0, 0), 1);
        }
    }

    // Rows and columns

    public void insertRows(int sheet, int at, int many) throws SheetException {
        move(sheet, at, many, true);
    }

    public void deleteRows(int sheet, int at, int many) throws SheetException {
        move(sheet, at, -many, true);
    }

    public void insertColumns(int sheet, int at, int many) throws SheetException {
        move(sheet, at, many, false);
    }

    public void deleteColumns(int sheet, int at, int many) throws SheetException {
        move(sheet, at, -many, false);
    }

    /** Puts some in before a place, or takes some out from it if there are less than none. */
    private void move(int sheet, int at, int many, boolean rows) throws SheetException {
        int most = rows ? Area.ROWS : Area.COLUMNS;
        if (many == 0 || at < 0 || at >= most || at - (long) many > most || many > most - at) {
            throw new SheetException("There aren't that many " + (rows ? "rows." : "columns."));
        }
        Sheet before = book.sheet(sheet);
        Area used = before.grid().used();
        if (many > 0 && used != null && (rows ? used.bottom() : used.right()) >= most - many && (rows ? used.bottom() : used.right()) >= at) {
            throw new SheetException("There's no room: something is in the last " + (rows ? "rows" : "columns") + " of the sheet.");
        }
        IntUnaryOperator to = i -> i < at ? i : many < 0 && i < at - many ? -1 : i + many >= most ? -1 : i + many;
        Sheet now = before.with(rows ? before.grid().moveRows(to) : before.grid().moveColumns(to))
                .sized(rows ? before.widths() : moved(before.widths(), to), rows ? moved(before.heights(), to) : before.heights())
                .looking(rows ? before.columnFormats() : moved(before.columnFormats(), to), rows ? moved(before.rowFormats(), to) : before.rowFormats());
        int frozen = rows ? before.frozenRows() : before.frozenColumns();
        int still = many > 0 ? at < frozen ? Math.min(frozen + many, most - 1) : frozen : frozen - Math.max(0, Math.min(frozen, at - many) - at);
        now = now.frozen(rows ? still : before.frozenRows(), rows ? before.frozenColumns() : still);
        Book next = refer(book.with(sheet, now), (ref, own) -> {
            if (!ref.isOn(before.name(), own)) {
                return ref;
            }
            Area area = ref.area();
            int first = shifted(rows ? area.top() : area.left(), at, many, most, true);
            int last = shifted(rows ? area.bottom() : area.right(), at, many, most, false);
            if (!ref.one() && (rows ? area.wholeColumns() : area.wholeRows())) {
                return ref;
            }
            return first > last || first >= most ? null
                    : ref.to(rows ? new Area(first, area.left(), last, area.right()) : new Area(area.top(), first, area.bottom(), last));
        });
        int end = Math.min(most, at + Math.max(many, 1)) - 1;
        show(next, sheet, rows ? Area.rows(at, end) : Area.columns(at, end), before.grid().size() + 1L);
    }

    /** Where one end of a reference goes. What's taken out leaves the first end on what follows, and the last on what's before. */
    private static int shifted(int end, int at, int many, int most, boolean first) {
        if (end < at) {
            return end;
        }
        if (many > 0) {
            return first ? end + many : Math.min(most - 1, end + many);
        }
        return end >= at - many ? end + many : first ? at : at - 1;
    }

    private static <T> Map<Integer, T> moved(Map<Integer, T> map, IntUnaryOperator to) {
        Map<Integer, T> now = new TreeMap<>();
        map.forEach((which, what) -> {
            if (to.applyAsInt(which) >= 0) {
                now.put(to.applyAsInt(which), what);
            }
        });
        return now;
    }

    /** What a reference on a sheet becomes, or null. */
    private interface Refer {
        Ref to(Ref ref, String own);
    }

    /** Changes where every formula refers to. */
    private static Book refer(Book from, Refer how) throws SheetException {
        Book now = from;
        for (int i = 0; i < from.sheets().size(); i++) {
            Sheet sheet = from.sheet(i);
            Grid.Change grid = sheet.grid().change();
            boolean[] any = new boolean[1];
            SheetException[] wrong = new SheetException[1];
            sheet.grid().each((row, column, cell) -> {
                if (cell.content() instanceof Formula formula && wrong[0] == null) {
                    try {
                        Formula moved = formula.moved(ref -> how.to(ref, sheet.name()));
                        if (moved != formula) {
                            grid.set(row, column, cell.with(moved));
                            any[0] = true;
                        }
                    } catch (SheetException e) {
                        wrong[0] = new SheetException("That would make the formula in " + sheet.name() + ", " + Area.name(row, column) + " too long.");
                    }
                }
            });
            if (wrong[0] != null) {
                throw wrong[0];
            }
            now = any[0] ? now.with(i, sheet.with(grid.done())) : now;
        }
        return now;
    }

    // Sheets

    /** Adds one after another, and gives its place. */
    public int addSheet(int after) throws SheetException {
        Book.check(0, book.sheets().size() + 1);
        List<Sheet> all = new ArrayList<>(book.sheets());
        all.add(after + 1, Sheet.empty(book.freeName()));
        show(new Book(all), after + 1, Area.of(0, 0), 1);
        return after + 1;
    }

    public void renameSheet(int sheet, String name) throws SheetException {
        String wrong = Sheet.wrongWith(name);
        String old = book.sheet(sheet).name();
        int other = book.indexOf(name);
        if (wrong != null || other >= 0 && other != sheet) {
            throw new SheetException(wrong != null ? wrong : "There's already a sheet called " + book.sheet(other).name() + ".");
        }
        if (!name.equals(old)) {
            show(refer(book.with(sheet, book.sheet(sheet).named(name)), (ref, own) -> ref.sheet() != null && ref.sheet().equalsIgnoreCase(old) ? ref.on(name) : ref),
                    sheet, Area.of(0, 0), 1);
        }
    }

    public void moveSheet(int sheet, int to) throws SheetException {
        List<Sheet> all = new ArrayList<>(book.sheets());
        all.add(to, all.remove(sheet));
        if (sheet != to) {
            show(new Book(all), to, Area.of(0, 0), 1);
        }
    }

    /** Formulas that refer to it have nothing to refer to any more, and say so. */
    public void deleteSheet(int sheet) throws SheetException {
        if (book.sheets().size() == 1) {
            throw new SheetException("A workbook has at least one sheet. Add another before you delete this one.");
        }
        String name = book.sheet(sheet).name();
        List<Sheet> all = new ArrayList<>(book.sheets());
        all.remove(sheet);
        show(refer(new Book(all), (ref, own) -> ref.sheet() != null && ref.sheet().equalsIgnoreCase(name) ? null : ref), Math.max(0, sheet - 1),
                Area.of(0, 0), book.sheet(sheet).grid().size() + 1L);
    }

    // Copying

    public Clip copy(int sheet, Area area) {
        Grid.Change cells = Grid.EMPTY.change();
        Grid.Change values = Grid.EMPTY.change();
        Sheet from = book.sheet(sheet);
        from.grid().each(area, (row, column, cell) -> {
            cells.set(row, column, cell);
            values.set(row, column, new Cell(value(sheet, row, column), cell.format()));
        });
        return new Clip(from.name(), area, cells.done(), values.done());
    }

    /** What another program is given: what the cells show. */
    public String text(int sheet, Area area, Marks marks) {
        Area used = book.sheet(sheet).grid().used();
        int bottom = used == null ? area.top() : Math.clamp(used.bottom(), area.top(), area.bottom());
        int right = used == null ? area.left() : Math.clamp(used.right(), area.left(), area.right());
        // All of what was chosen, unless it's whole rows or columns.
        bottom = area.wholeColumns() ? bottom : area.bottom();
        right = area.wholeRows() ? right : area.right();
        List<List<String>> rows = new ArrayList<>();
        for (int row = area.top(); row <= bottom; row++) {
            List<String> fields = new ArrayList<>();
            for (int column = area.left(); column <= right; column++) {
                fields.add(shown(sheet, row, column, marks));
            }
            rows.add(fields);
        }
        return Clip.text(rows);
    }

    /** Pastes cells. If the place is larger, they're repeated to fill it when they fit a whole number of times. */
    public Done paste(Clip clip, int sheet, Area to, Paste what) throws SheetException {
        Area from = clip.from();
        int down = to.height() % from.height() == 0 && !from.wholeColumns() ? to.height() / from.height() : 1;
        int across = to.width() % from.width() == 0 && !from.wholeRows() ? to.width() / from.width() : 1;
        Area where = placed(to.top(), to.left(), (long) from.height() * down, (long) from.width() * across);
        if (clip.grid().size() * (long) down * across > Book.MOST_CELLS) {
            throw new SheetException("That's too many cells to paste.");
        }
        Sheet before = book.sheet(sheet);
        boolean away = !before.name().equalsIgnoreCase(clip.sheet());
        Grid.Change grid = before.grid().change();
        before.grid().each(where, (row, column, cell) -> grid.set(row, column, what == Paste.VALUES ? needed(before, row, column, cell.with(Value.EMPTY)) : null));
        SheetException[] wrong = new SheetException[1];
        for (int i = 0; i < down; i++) {
            for (int j = 0; j < across; j++) {
                int rows = to.top() - from.top() + i * from.height();
                int columns = to.left() - from.left() + j * from.width();
                (what == Paste.VALUES ? clip.values() : clip.grid()).each((row, column, cell) -> {
                    try {
                        CellFormat format = what == Paste.VALUES ? before.format(row + rows, column + columns) : cell.format();
                        Content content = cell.content() instanceof Formula formula ? formula.copied(rows, columns) : cell.content();
                        grid.set(row + rows, column + columns, needed(before, row + rows, column + columns, new Cell(content, format)));
                    } catch (SheetException e) {
                        wrong[0] = e;
                    }
                });
            }
        }
        if (wrong[0] != null) {
            throw wrong[0];
        }
        show(book.with(sheet, before.with(grid.done())), sheet, where, Math.max(1, clip.grid().size() * (long) down * across));
        return new Done(where, 1, 0);
    }

    private static Area placed(int top, int left, long height, long width) throws SheetException {
        if (top + height > Area.ROWS || left + width > Area.COLUMNS) {
            throw new SheetException("There isn't room for that before the end of the sheet.");
        }
        return new Area(top, left, (int) (top + height - 1), (int) (left + width - 1));
    }

    /** Moves cells, as cutting and pasting does. Formulas anywhere that refer to them follow, and theirs still refer to what they did. */
    public Done move(int sheet, Area area, int toSheet, int row, int column) throws SheetException {
        Area where = placed(row, column, area.height(), area.width());
        if (sheet == toSheet && where.equals(area)) {
            return new Done(where, 0, 0);
        }
        Sheet from = book.sheet(sheet);
        Sheet to = book.sheet(toSheet);
        int down = row - area.top();
        int across = column - area.left();
        Clip cells = copy(sheet, area);
        Grid.Change taken = from.grid().change();
        cells.grid().each((r, c, cell) -> taken.set(r, c, null));
        Book next = book.with(sheet, from.with(taken.done()));
        // What's moved is put right on its own, as its formulas are still those of the sheet it's from.
        Refer follow = (ref, own) -> !ref.isOn(from.name(), own) || !area.contains(ref.area()) ? ref
                : new Ref(to.name().equalsIgnoreCase(own) ? null : to.name(), new Area(ref.area().top() + down, ref.area().left() + across,
                        ref.area().bottom() + down, ref.area().right() + across), ref.one(), ref.fixed());
        next = refer(next, (ref, own) -> {
            Ref now = follow.to(ref, own);
            return now == ref || ref.sheet() == null || now.sheet() != null ? now : now.on(ref.sheet().equalsIgnoreCase(to.name()) ? ref.sheet() : null);
        });
        Grid.Change put = next.sheet(toSheet).grid().change();
        next.sheet(toSheet).grid().each(where, (r, c, cell) -> put.set(r, c, null));
        SheetException[] wrong = new SheetException[1];
        cells.grid().each((r, c, cell) -> {
            Cell now = cell;
            if (cell.content() instanceof Formula formula) {
                try {
                    now = cell.with(formula.moved(ref -> {
                        boolean moves = ref.isOn(from.name(), from.name()) && area.contains(ref.area());
                        Ref shifted = moves ? new Ref(ref.sheet(), new Area(ref.area().top() + down, ref.area().left() + across, ref.area().bottom() + down,
                                ref.area().right() + across), ref.one(), ref.fixed()) : ref;
                        if (sheet == toSheet) {
                            return shifted;
                        }
                        return moves ? shifted.on(null) : ref.isOn(to.name(), from.name()) ? ref : shifted.on(ref.sheet() == null ? from.name() : ref.sheet());
                    }));
                } catch (SheetException e) {
                    wrong[0] = e;
                }
            }
            put.set(r + down, c + across, needed(to, r + down, c + across, now));
        });
        if (wrong[0] != null) {
            throw wrong[0];
        }
        show(next.with(toSheet, next.sheet(toSheet).with(put.done())), toSheet, where, cells.grid().size() * 2L + 1);
        return new Done(where, cells.grid().size(), 0);
    }

    /**
     * Pastes text from another program, with tabs between the columns. It's read as if it were typed, but never as a formula.
     * What has to be asked stays as text, and {@link Done#skipped} says how many there were.
     */
    public Done pasteText(String text, int sheet, int row, int column, Entry entry) throws SheetException {
        List<List<String>> rows = Clip.rows(text);
        int wide = rows.stream().mapToInt(List::size).max().orElse(1);
        Area where = placed(row, column, Math.max(1, rows.size()), wide);
        Sheet before = book.sheet(sheet);
        Grid.Change grid = before.grid().change();
        int asked = 0;
        for (int i = 0; i < rows.size(); i++) {
            for (int j = 0; j < rows.get(i).size(); j++) {
                CellFormat format = before.format(row + i, column + j);
                String field = rows.get(i).get(j);
                boolean kept = format.number().kind() == NumberFormat.Kind.TEXT;
                Typed typed = field.isEmpty() ? new Typed(Value.EMPTY, null, null) : kept ? new Typed(new Value.Text(field), null, null) : entry.plain(field);
                asked += typed.ask() == null ? 0 : 1;
                CellFormat now = typed.looks() != null && format.number().kind() == NumberFormat.Kind.GENERAL ? format.with(typed.looks()) : format;
                grid.set(row + i, column + j, needed(before, row + i, column + j, new Cell(typed.content(), now)));
            }
        }
        show(book.with(sheet, before.with(grid.done())), sheet, where, where.size());
        return new Done(where, 1, asked);
    }

    /** Copies the first row of an area down over the rest of it. */
    public void fillDown(int sheet, Area area) throws SheetException {
        if (area.height() > 1) {
            fill(sheet, new Area(area.top(), area.left(), area.top(), area.right()), new Area(area.top() + 1, area.left(), area.bottom(), area.right()), area);
        }
    }

    /** Copies the first column of an area right over the rest of it. */
    public void fillRight(int sheet, Area area) throws SheetException {
        if (area.width() > 1) {
            fill(sheet, new Area(area.top(), area.left(), area.bottom(), area.left()), new Area(area.top(), area.left() + 1, area.bottom(), area.right()), area);
        }
    }

    private void fill(int sheet, Area from, Area to, Area all) throws SheetException {
        paste(copy(sheet, from), sheet, to, Paste.ALL);
        lastSheet = sheet;
        last = all;
    }

    // Sorting

    /**
     * Puts rows in order. Numbers come first, then text, then true and false, and empty cells last whichever way it goes. In a
     * formula, a reference to its own row goes with it, and any other stays where it was.
     *
     * @param heading whether the first row is a heading, which stays
     */
    public void sort(int sheet, Area area, List<Order> by, boolean heading) throws SheetException {
        Sheet before = book.sheet(sheet);
        Area used = before.grid().used();
        int top = area.top() + (heading ? 1 : 0);
        int bottom = used == null ? top : Math.min(area.bottom(), used.bottom());
        if (bottom <= top || by.isEmpty()) {
            return;
        }
        Comparator<Integer> order = (a, b) -> 0;
        for (Order each : by) {
            Comparator<Integer> one = (a, b) -> {
                Value left = value(sheet, a, each.column);
                Value right = value(sheet, b, each.column);
                boolean empty = left == Value.EMPTY || right == Value.EMPTY;
                int way = empty ? Integer.compare(Work.rank(left), Work.rank(right)) : left instanceof Problem && right instanceof Problem ? 0 : Work.compare(left, right);
                return each.down && !empty ? -way : way;
            };
            order = order.thenComparing(one);
        }
        List<Integer> rows = new ArrayList<>();
        for (int row = top; row <= bottom; row++) {
            rows.add(row);
        }
        rows.sort(order);
        Grid.Change grid = before.grid().change();
        Area moving = new Area(top, area.left(), bottom, area.right());
        before.grid().each(moving, (row, column, cell) -> grid.set(row, column, null));
        SheetException[] wrong = new SheetException[1];
        for (int i = 0; i < rows.size(); i++) {
            int now = top + i;
            int old = rows.get(i);
            before.grid().each(new Area(old, area.left(), old, area.right()), (row, column, cell) -> {
                Cell put = cell;
                if (cell.content() instanceof Formula formula && now != old) {
                    try {
                        put = cell.with(formula.moved(ref -> ref.isOn(before.name(), before.name()) && ref.area().height() == 1 && ref.area().top() == old && !ref.fixed().top()
                                ? ref.to(new Area(now, ref.area().left(), now, ref.area().right())) : ref));
                    } catch (SheetException e) {
                        wrong[0] = e;
                    }
                }
                grid.set(now, column, needed(before, now, column, put));
            });
        }
        if (wrong[0] != null) {
            throw wrong[0];
        }
        Grid done = grid.done();
        if (!done.equals(before.grid())) {
            show(book.with(sheet, before.with(done)), sheet, area, Math.min(done.size(), moving.size()) + 1);
        }
    }

    // Finding

    /** Every cell that has it, in what's typed or in what's shown, a sheet and then a row at a time. */
    public List<Seek.Found> find(Seek seek, Marks marks) {
        List<Seek.Found> found = new ArrayList<>();
        for (int i = 0; i < book.sheets().size(); i++) {
            int sheet = i;
            book.sheet(i).grid().each((row, column, cell) -> {
                if (!cell.blank() && (seek.in(source(cell)) || seek.in(cell.format().number().show(value(sheet, row, column), marks)))) {
                    found.add(new Seek.Found(sheet, row, column));
                }
            });
        }
        return found;
    }

    private static String source(Cell cell) {
        return switch (cell.content()) {
            case Formula formula -> formula.source();
            case Value.Number number -> Numbers.whole(number.n());
            case Value value -> NumberFormat.GENERAL.show(value, Marks.POINT);
        };
    }

    /**
     * Replaces it in what's typed in some cells, or in all of them for null. Text stays text, and a number has to stay a number:
     * one that wouldn't, and a formula that couldn't be read, are left alone and counted.
     */
    public Done replace(Seek seek, String with, List<Seek.Found> in) throws SheetException {
        List<Seek.Found> where = in == null ? find(seek, Marks.POINT) : in;
        Map<Integer, Grid.Change> grids = new TreeMap<>();
        int done = 0;
        int skipped = 0;
        for (Seek.Found each : where) {
            Cell cell = book.sheet(each.sheet()).grid().at(each.row(), each.column());
            if (cell == null || !seek.in(source(cell))) {
                skipped++;   // it's only in what the cell shows
                continue;
            }
            String text = seek.replace(source(cell), with);
            Content now;
            if (cell.content() instanceof Value.Text) {
                Book.checkText(text.length());
                now = text.isEmpty() ? Value.EMPTY : new Value.Text(text);
            } else if (cell.content() instanceof Formula) {
                now = formula(text);
            } else {
                BigDecimal n = Numbers.read(text);
                now = n == null ? null : new Value.Number(n);
            }
            if (now == null) {
                skipped++;
                continue;
            }
            done++;
            grids.computeIfAbsent(each.sheet(), sheet -> book.sheet(sheet).grid().change())
                    .set(each.row(), each.column(), needed(book.sheet(each.sheet()), each.row(), each.column(), cell.with(now)));
        }
        if (done > 0) {
            Book next = book;
            for (Map.Entry<Integer, Grid.Change> each : grids.entrySet()) {
                next = next.with(each.getKey(), next.sheet(each.getKey()).with(each.getValue().done()));
            }
            Seek.Found first = where.getFirst();
            show(next, first.sheet(), Area.of(first.row(), first.column()), done);
        }
        return new Done(last, done, skipped);
    }

    private static Formula formula(String text) {
        try {
            return text.startsWith("=") ? Formula.of(text) : null;
        } catch (SheetException e) {
            return null;
        }
    }
}
