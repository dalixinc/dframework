package com.dframework.office.numeri;

import com.dframework.office.numeri.Formula.Part;
import com.dframework.office.numeri.Value.Problem;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Works out a workbook's formulas. It keeps what each one refers to, so that when a cell changes only what depends on it is
 * worked out again, each formula once, after everything it needs. A formula that needs itself is found, and said to.
 *
 * <p>Nothing here calls itself for each link in a chain, so a chain can be as long as a sheet.
 */
final class Calc {

    /** How much work one change can make, in cells looked at, before the rest is given up. It's some seconds. */
    static final long MOST_WORK = 1_500_000_000L;
    /** With more formulas than this in circles, or after them, they're all said to be in one. */
    private static final int MOST_TO_UNTANGLE = 20_000;
    private static final long MOST_LINKS = 5_000_000;
    private static final int TILE_ROWS = 8;
    private static final int TILE_COLUMNS = 4;
    private static final int MOST_TILES = 64;

    /** A formula in its cell. */
    private static final class Node {
        private final int sheet;
        private final int row;
        private final int column;
        private final Formula formula;
        private final Set<Long> cells = new HashSet<>();
        private final List<Range> ranges = new ArrayList<>();
        private Value value = Value.EMPTY;
        /** How many of the formulas it needs haven't been worked out yet, or -1 if it isn't to be worked out again. */
        private int waits = -1;
        private int place;

        Node(int sheet, int row, int column, Formula formula) {
            this.sheet = sheet;
            this.row = row;
            this.column = column;
            this.formula = formula;
        }

        long key() {
            return Calc.key(sheet, row, column);
        }
    }

    private record Place(int sheet, Area area) {
    }

    /** Some cells that at least one formula refers to together. */
    private static final class Range {
        private final Place place;
        private final Set<Node> users = new LinkedHashSet<>();

        Range(Place place) {
            this.place = place;
        }
    }

    /** There was more to do than there can be. */
    private static final class TooMuch extends RuntimeException {
        private static final long serialVersionUID = 1L;

        TooMuch() {
            super(null, null, false, false);
        }
    }

    private final Clock clock;
    private Book book;
    private final Map<String, Integer> names = new HashMap<>();
    private final Map<Long, Node> nodes = new HashMap<>();
    private final Map<Long, Set<Node>> users = new HashMap<>();
    private final Map<Place, Range> ranges = new HashMap<>();
    private final Map<Long, Set<Range>> tiles = new HashMap<>();
    /** Ranges too large to be in every tile they cover. */
    private final Map<Integer, Set<Range>> wide = new HashMap<>();
    private final Set<Node> moving = new HashSet<>();
    private final Map<Place, Lookup> lookups = new HashMap<>();
    private LocalDateTime now;
    private long work;
    private long most = MOST_WORK;
    private int worked;

    Calc(Book book, Clock clock) {
        this.clock = clock;
        this.book = book;
        all();
    }

    /** For a test. */
    void mostWork(long cells) {
        most = cells;
    }

    /** How many formulas the last change worked out. */
    int worked() {
        return worked;
    }

    private static long key(int sheet, int row, int column) {
        return (long) sheet << 34 | (long) row << 14 | column;
    }

    private static long tile(int sheet, int row, int column) {
        return key(sheet, row >> TILE_ROWS, column >> TILE_COLUMNS);
    }

    /** What a cell comes to. */
    Value value(int sheet, int row, int column) {
        return value(sheet, row, column, book.sheet(sheet).grid().at(row, column));
    }

    private Value value(int sheet, int row, int column, Cell cell) {
        if (cell == null) {
            return Value.EMPTY;
        }
        if (cell.content() instanceof Value plain) {
            return plain;
        }
        Node node = nodes.get(key(sheet, row, column));
        return node == null ? Value.EMPTY : node.value;
    }

    /** Goes over to another version of the workbook, and works out what's different. */
    void show(Book next) {
        Book before = book;
        book = next;
        boolean same = before.sheets().size() == next.sheets().size();
        for (int i = 0; same && i < next.sheets().size(); i++) {
            same = before.sheet(i).name().equals(next.sheet(i).name());
        }
        if (!same) {
            all();
            return;
        }
        List<Node> added = new ArrayList<>();
        Set<Long> changed = new LinkedHashSet<>();
        for (int i = 0; i < next.sheets().size(); i++) {
            int sheet = i;
            Grid.changes(before.sheet(i).grid(), next.sheet(i).grid(), (row, column, was, is) -> {
                long key = key(sheet, row, column);
                changed.add(key);
                Node old = was != null && was.content() instanceof Formula ? nodes.get(key) : null;
                if (is != null && is.content() instanceof Formula formula) {
                    if (old == null || !old.formula.equals(formula)) {
                        remove(old);
                        added.add(new Node(sheet, row, column, formula));
                    }
                } else {
                    remove(old);
                }
            });
        }
        added.forEach(this::add);
        List<Node> first = new ArrayList<>(added);
        first.addAll(moving);
        work(changed, first);
    }

    /** Works out again what changes by itself, such as the time. */
    void again() {
        work(Set.of(), List.copyOf(moving));
    }

    private void all() {
        names.clear();
        nodes.clear();
        users.clear();
        ranges.clear();
        tiles.clear();
        wide.clear();
        moving.clear();
        for (int i = 0; i < book.sheets().size(); i++) {
            names.put(book.sheet(i).name().toLowerCase(Locale.ROOT), i);
        }
        for (int i = 0; i < book.sheets().size(); i++) {
            int sheet = i;
            book.sheet(i).grid().each((row, column, cell) -> {
                if (cell.content() instanceof Formula formula) {
                    add(new Node(sheet, row, column, formula));
                }
            });
        }
        work(Set.of(), nodes.values());
    }

    private int sheet(Ref ref, int own) {
        return ref.sheet() == null ? own : names.getOrDefault(ref.sheet().toLowerCase(Locale.ROOT), -1);
    }

    private void add(Node node) {
        nodes.put(node.key(), node);
        if (node.formula.moves()) {
            moving.add(node);
        }
        for (Ref ref : node.formula.refs()) {
            int sheet = sheet(ref, node.sheet);
            if (sheet < 0) {
                continue;
            }
            if (ref.area().size() == 1) {
                long cell = key(sheet, ref.area().top(), ref.area().left());
                if (node.cells.add(cell)) {
                    users.computeIfAbsent(cell, k -> new LinkedHashSet<>()).add(node);
                }
                continue;
            }
            Place place = new Place(sheet, ref.area());
            Range range = ranges.get(place);
            if (range == null) {
                range = new Range(place);
                ranges.put(place, range);
                index(range, true);
            }
            if (range.users.add(node)) {
                node.ranges.add(range);
            }
        }
    }

    private void index(Range range, boolean in) {
        Area area = range.place.area;
        long high = (area.bottom() >> TILE_ROWS) - (area.top() >> TILE_ROWS) + 1L;
        long across = (area.right() >> TILE_COLUMNS) - (area.left() >> TILE_COLUMNS) + 1L;
        if (high * across > MOST_TILES) {
            put(wide, range.place.sheet, range, in);
            return;
        }
        for (int row = area.top() >> TILE_ROWS; row <= area.bottom() >> TILE_ROWS; row++) {
            for (int column = area.left() >> TILE_COLUMNS; column <= area.right() >> TILE_COLUMNS; column++) {
                put(tiles, key(range.place.sheet, row, column), range, in);
            }
        }
    }

    private static <K> void put(Map<K, Set<Range>> index, K key, Range range, boolean in) {
        if (in) {
            index.computeIfAbsent(key, k -> new LinkedHashSet<>()).add(range);
        } else if (index.get(key).remove(range) && index.get(key).isEmpty()) {
            index.remove(key);
        }
    }

    private void remove(Node node) {
        if (node == null) {
            return;
        }
        nodes.remove(node.key(), node);
        moving.remove(node);
        for (long cell : node.cells) {
            Set<Node> all = users.get(cell);
            if (all.remove(node) && all.isEmpty()) {
                users.remove(cell);
            }
        }
        for (Range range : node.ranges) {
            if (range.users.remove(node) && range.users.isEmpty()) {
                ranges.remove(range.place);
                index(range, false);
            }
        }
    }

    private void spend(long cells) {
        work += cells;
        if (work > most) {
            throw new TooMuch();
        }
    }

    /** Every formula that refers to a cell. One that does so in two ways is given twice, and always as many times. */
    private void users(long key, Consumer<Node> each) {
        users(key, null, each);
    }

    /** @param done ranges to leave out, which those found are added to. Null for none */
    private void users(long key, Set<Range> done, Consumer<Node> each) {
        Set<Node> direct = users.get(key);
        if (direct != null) {
            spend(direct.size());
            direct.forEach(each);
        }
        int sheet = (int) (key >>> 34);
        int row = (int) (key >>> 14) & Area.ROWS - 1;
        int column = (int) key & Area.COLUMNS - 1;
        users(tiles.get(tile(sheet, row, column)), row, column, done, each);
        users(wide.get(sheet), row, column, done, each);
    }

    private void users(Set<Range> some, int row, int column, Set<Range> done, Consumer<Node> each) {
        if (some == null) {
            return;
        }
        spend(some.size());
        for (Range range : some) {
            if (range.place.area.contains(row, column) && (done == null || done.add(range))) {
                spend(range.users.size());
                range.users.forEach(each);
            }
        }
    }

    /** Works out some formulas, and everything that depends on them or on some cells. */
    private void work(Set<Long> changed, Collection<Node> first) {
        work = 0;
        worked = 0;
        now = LocalDateTime.now(clock);
        lookups.clear();
        List<Node> todo = new ArrayList<>();
        Consumer<Node> need = node -> {
            if (node.waits < 0) {
                node.waits = 0;
                todo.add(node);
            }
        };
        try {
            first.forEach(need);
            Set<Range> woken = new HashSet<>();   // each needs saying only once, however many of its cells have changed
            for (long cell : changed) {
                users(cell, woken, need);
            }
            for (int i = 0; i < todo.size(); i++) {   // it grows
                users(todo.get(i).key(), need);
            }
            for (Node node : todo) {
                users(node.key(), user -> user.waits++);
            }
            ArrayDeque<Node> ready = new ArrayDeque<>();
            todo.stream().filter(node -> node.waits == 0).forEach(ready::add);
            while (!ready.isEmpty()) {
                Node node = ready.poll();
                node.value = workOut(node);
                node.waits = -1;
                worked++;
                users(node.key(), user -> {
                    if (--user.waits == 0) {
                        ready.add(user);
                    }
                });
            }
            circles(todo.stream().filter(node -> node.waits > 0).toList());
        } catch (TooMuch e) {
            todo.stream().filter(node -> node.waits >= 0).forEach(node -> node.value = Problem.of(Problem.Kind.TOO_MUCH));
        } finally {
            todo.forEach(node -> node.waits = -1);
            lookups.clear();
        }
    }

    /**
     * What's left is in a circle, or needs something that is. Those that only need one are worked out, as they may not mind. Two
     * are in a circle together if each can be reached from the other, which is found as Robert Tarjan showed how to.
     */
    private void circles(List<Node> left) {
        left.forEach(node -> node.value = Problem.of(Problem.Kind.CIRCLE));
        if (left.isEmpty() || left.size() > MOST_TO_UNTANGLE) {
            return;
        }
        for (int i = 0; i < left.size(); i++) {
            left.get(i).place = i;
        }
        int[][] next = new int[left.size()][];
        long links = 0;
        for (int i = 0; i < next.length; i++) {
            List<Integer> all = new ArrayList<>();
            users(left.get(i).key(), user -> all.add(user.place));
            next[i] = all.stream().mapToInt(Integer::intValue).toArray();
            links += next[i].length;
            if (links > MOST_LINKS) {
                return;
            }
        }
        List<Node> after = after(left, next);
        for (Node node : after.reversed()) {
            node.value = workOut(node);
            worked++;
        }
    }

    /** Those that aren't in a circle themselves, each before everything that it needs. */
    private static List<Node> after(List<Node> left, int[][] next) {
        int[] seen = new int[next.length];   // when each was first come to, from 1
        int[] back = new int[next.length];   // the earliest that can be got back to from it
        int[] at = new int[next.length];
        boolean[] open = new boolean[next.length];
        ArrayDeque<Integer> path = new ArrayDeque<>();
        ArrayDeque<Integer> found = new ArrayDeque<>();
        List<Node> after = new ArrayList<>();
        int time = 0;
        for (int start = 0; start < next.length; start++) {
            if (seen[start] > 0) {
                continue;
            }
            path.push(start);
            while (!path.isEmpty()) {
                int node = path.peek();
                if (seen[node] == 0) {
                    seen[node] = ++time;
                    back[node] = time;
                    open[node] = true;
                    found.push(node);
                }
                if (at[node] < next[node].length) {
                    int to = next[node][at[node]++];
                    if (seen[to] == 0) {
                        path.push(to);
                    } else if (open[to]) {
                        back[node] = Math.min(back[node], seen[to]);
                    }
                    continue;
                }
                path.pop();
                if (!path.isEmpty()) {
                    back[path.peek()] = Math.min(back[path.peek()], back[node]);
                }
                if (back[node] == seen[node]) {
                    boolean alone = found.peek() == node && Arrays.stream(next[node]).noneMatch(to -> to == node);
                    int last;
                    do {
                        last = found.pop();
                        open[last] = false;
                    } while (last != node);
                    if (alone) {
                        after.add(left.get(node));
                    }
                }
            }
        }
        return after;
    }

    private Value workOut(Node node) {
        try {
            Value value = new Working(node).of(node.formula.part());
            return value == Value.EMPTY ? Value.Number.of(0) : value;
        } catch (Stop e) {
            return e.problem();
        }
    }

    /** Works out one formula. */
    private final class Working {

        private final Node node;

        Working(Node node) {
            this.node = node;
        }

        Value of(Part part) {
            return switch (part) {
                case Part.Fixed fixed -> fixed.value();
                case Part.Missing none -> Value.EMPTY;
                case Part.Cells cells -> one(cells.ref());
                case Part.One one -> {
                    Value.Number n = Work.number(of(one.part()));
                    yield switch (one.sign()) {
                        case '-' -> new Value.Number(n.n().negate(), n.looks());
                        case '%' -> new Value.Number(Numbers.held(n.n().movePointLeft(2)), n.looks());
                        default -> n;
                    };
                }
                case Part.Two two -> two(two);
                case Part.Call call -> {
                    if (call.function() == null) {
                        throw new Stop(Problem.Kind.NO_NAME, "DNumeri has no function called " + call.name() + ".");
                    }
                    yield call.function().work().of(new Things(call.parts()));
                }
            };
        }

        /** A long sum, such as A1+A2+A3 and so on, is deep on its left. */
        private Value two(Part.Two last) {
            ArrayDeque<Part.Two> all = new ArrayDeque<>();
            Part part = last;
            while (part instanceof Part.Two two) {
                all.push(two);
                part = two.left();
            }
            Value value = any(part);
            while (!all.isEmpty()) {
                Part.Two two = all.pop();
                value = Work.two(two.sign(), value, any(two.right()));
            }
            return value;
        }

        private Value any(Part part) {
            try {
                return of(part);
            } catch (Stop e) {
                return e.problem();
            }
        }

        private int sheet(Ref ref) {
            int sheet = Calc.this.sheet(ref, node.sheet);
            if (sheet < 0) {
                throw new Stop(Problem.Kind.NO_CELL, "There's no sheet called " + ref.sheet() + ".");
            }
            return sheet;
        }

        private Value one(Ref ref) {
            int sheet = sheet(ref);
            if (ref.area().size() > 1) {
                throw new Stop(Problem.Kind.WRONG_KIND, "This needs one cell, and " + ref.cells() + " is more than one.");
            }
            return seen(sheet, ref.area().top(), ref.area().left(), book.sheet(sheet).grid().at(ref.area().top(), ref.area().left()));
        }

        /** A cell's value as a formula sees it: with how it's shown, and where a problem came from. */
        private Value seen(int sheet, int row, int column, Cell cell) {
            Value value = value(sheet, row, column, cell);
            if (value instanceof Value.Number number && cell.format().number().kind() != NumberFormat.Kind.GENERAL) {
                NumberFormat how = cell.format().number();
                return switch (how.kind()) {
                    case DATE, MONEY, PERCENT -> new Value.Number(number.n(), how);
                    default -> number.looks() == null ? number : new Value.Number(number.n());
                };
            }
            if (value instanceof Problem problem && !problem.why().startsWith("In ")) {
                return new Problem(problem.kind(), "In " + (sheet == node.sheet ? "" : book.sheet(sheet).name() + ", ") + Area.name(row, column) + ": " + problem.why());
            }
            return value;
        }

        /** What a function was given, each worked out once. */
        private final class Things implements Given {

            private final List<Part> parts;
            private final Value[] values;

            Things(List<Part> parts) {
                this.parts = parts;
                this.values = new Value[parts.size()];
            }

            @Override
            public int count() {
                return parts.size();
            }

            @Override
            public Value any(int which) {
                if (values[which] == null) {
                    values[which] = Working.this.any(parts.get(which));
                }
                return values[which];
            }

            @Override
            public Given.Place place(int which) {
                return parts.get(which) instanceof Part.Cells cells ? new Cells(sheet(cells.ref()), cells.ref().area()) : null;
            }

            @Override
            public LocalDateTime now() {
                return now;
            }
        }

        private final class Cells implements Given.Place {

            private final int sheet;
            private final Area area;
            private final Grid grid;

            Cells(int sheet, Area area) {
                this.sheet = sheet;
                this.area = area;
                this.grid = book.sheet(sheet).grid();
            }

            @Override
            public Area area() {
                return area;
            }

            @Override
            public Value at(int down, int across) {
                int row = area.top() + down;
                int column = area.left() + across;
                spend(1);
                return row >= Area.ROWS || column >= Area.COLUMNS ? Value.EMPTY : seen(sheet, row, column, grid.at(row, column));
            }

            @Override
            public void each(Given.Look look) {
                grid.each(area, (row, column, cell) -> {
                    spend(1);
                    if (!cell.blank()) {
                        look.at(row - area.top(), column - area.left(), seen(sheet, row, column, cell));
                    }
                });
            }

            @Override
            public Given.Place like(Area shape) {
                return new Cells(sheet, new Area(area.top(), area.left(), Math.min(area.top() + shape.height(), Area.ROWS) - 1,
                        Math.min(area.left() + shape.width(), Area.COLUMNS) - 1));
            }

            @Override
            public Lookup firstColumn() {
                Area first = new Area(area.top(), area.left(), area.bottom(), area.left());
                return lookups.computeIfAbsent(new Place(sheet, first), place -> {
                    Lookup lookup = new Lookup();
                    new Cells(sheet, first).each((down, across, value) -> lookup.add(down, value));
                    return lookup;
                });
            }
        }
    }
}
