package com.dframework.sets;

import com.dframework.learning.Fraction;
import com.dframework.learning.Practice.Verdict;
import com.dframework.learning.Shapes;
import com.dframework.learning.Shapes.Box;
import com.dframework.relativity.Pen;
import com.dframework.relativity.Pen.Ink;
import com.dframework.sets.NumberMap.Kind;
import java.math.BigInteger;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/** Part 8: sets with no end, which of them can be put in a list, and which are too big for one. */
public final class InfinityBoard extends ViewBoard {

    /** What the counting numbers are paired with. */
    private enum With {
        CUPS, EVENS, INTEGERS
    }

    static final int COLUMNS = 7;
    static final int FURTHEST = 1_000_000;
    static final int ROWS = 6;
    static final int TOPS = 8;
    static final int DIGITS = 6;
    static final int MEMBERS = 5;
    private static final List<String> PEOPLE = List.of(WORDS.say("people").split(", "));

    private With with;
    private int first;
    private int chosen;
    private int top;
    private int bottom;
    private final int[][] digits = new int[DIGITS][DIGITS];
    private final boolean[][] in = new boolean[MEMBERS][MEMBERS];
    private int lists;
    private int row;
    private int column;
    private Kind kind;

    private final NumberMap map = new NumberMap();
    private double wide;
    private double high;
    private double left;

    InfinityBoard() {
        super(8, "pairs", "grid", "diagonal", "subsets", "map");
        reset();
    }

    @Override
    protected void start() {
        with = With.EVENS;
        first = 1;
        chosen = 1;
        top = 1;
        bottom = 1;
        row = 0;
        column = 0;
        kind = null;
        lists = 0;
        fill();
    }

    /** A list to begin with. It's the same every time, so that a talk can count on it. */
    private void fill() {
        for (int i = 0; i < DIGITS; i++) {
            for (int j = 0; j < DIGITS; j++) {
                digits[i][j] = (1 + 7 * i + 4 * j + i * j * (3 + lists) + lists * (2 * i + 1)) % 10;
            }
        }
        for (int i = 0; i < MEMBERS; i++) {
            for (int j = 0; j < MEMBERS; j++) {
                in[i][j] = (2 * i * i + 3 * j + i * j + 1 + lists * (i + j + 1)) % 5 < 2;
            }
        }
    }

    @Override
    void setOwn(String what, String[] given) {
        switch (what) {
            case "with" -> with = With.valueOf(given[0].toUpperCase(java.util.Locale.ROOT));
            case "fraction" -> {
                top = whole(given)[0];
                bottom = whole(given)[1];
            }
            case "row" -> row = Integer.parseInt(given[0]) - 1;
            case "sign" -> kind = Kind.valueOf(given[0].toUpperCase(java.util.Locale.ROOT));
            default -> throw new IllegalArgumentException(what);
        }
    }

    // ---- what's paired with what -------------------------------------------------------------

    /** The even number, or the integer, that a counting number is paired with. */
    static int partner(int number, boolean evens) {
        return evens ? 2 * number : number % 2 == 0 ? number / 2 : -(number - 1) / 2;
    }

    /** Where a fraction comes in the list that goes diagonal by diagonal, missing out any that have come already. */
    static int place(int top, int bottom) {
        int count = 0;
        for (int sum = 2; sum <= top + bottom; sum++) {
            for (int i = 1; i < sum && (sum < top + bottom || i <= top); i++) {
                count += lowest(i, sum - i) ? 1 : 0;
            }
        }
        return count;
    }

    static boolean lowest(int top, int bottom) {
        return BigInteger.valueOf(top).gcd(BigInteger.valueOf(bottom)).equals(BigInteger.ONE);
    }

    /** The next fraction along the diagonals, whether or not it's come already. */
    private void step(int way) {
        if (way > 0) {
            if (bottom == 1) {
                cell(1, top + 1);
            } else {
                cell(top + 1, bottom - 1);
            }
        } else if (top > 1) {
            cell(top - 1, bottom + 1);
        } else if (bottom > 1) {
            cell(bottom - 1, 1);
        }
    }

    private void cell(int newTop, int newBottom) {
        if (newTop >= 1 && newTop <= TOPS && newBottom >= 1 && newBottom <= ROWS) {
            top = newTop;
            bottom = newBottom;
            changed();
        }
    }

    /** The digit that the new number has in this place: never the one on the diagonal. */
    int fresh(int place) {
        return digits[place][place] == 5 ? 6 : 5;
    }

    int digit(int which, int place) {
        return digits[which][place];
    }

    boolean isIn(int set, int member) {
        return in[set][member];
    }

    /** Everyone who isn't in their own set. */
    List<Integer> leftOut() {
        return IntStream.range(0, MEMBERS).filter(i -> !in[i][i]).mapToObj(i -> i + 1).toList();
    }

    private static String braces(List<Integer> members) {
        return members.isEmpty() ? "∅" : members.stream().map(String::valueOf).collect(Collectors.joining(", ", "{", "}"));
    }

    private List<Integer> set(int which) {
        return IntStream.range(0, MEMBERS).filter(i -> in[which][i]).mapToObj(i -> i + 1).toList();
    }

    private boolean subsets() {
        return view().equals("subsets");
    }

    private int size() {
        return subsets() ? MEMBERS : DIGITS;
    }

    /** The chosen row, which may have been chosen in the bigger of the two tables. */
    private int row() {
        return Math.min(row, size() - 1);
    }

    private int column() {
        return Math.min(column, size() - 1);
    }

    /** Changes a digit, or puts a member in a set or takes it out. */
    void change(int which, int place) {
        row = which;
        column = place;
        if (subsets()) {
            in[which][place] = !in[which][place];
        } else {
            digits[which][place] = (digits[which][place] + 1) % 10;
        }
        changed();
    }

    @Override
    protected Verdict judge(String kind, String[] wanted) {
        return switch (kind) {
            case "new" -> {
                String now = IntStream.range(0, DIGITS).mapToObj(i -> String.valueOf(fresh(i))).collect(Collectors.joining());
                yield verdict(now.startsWith(wanted[0]), WORDS.say("your new", now));
            }
            case "leftout" -> verdict(leftOut().equals(IntStream.of(whole(wanted)).boxed().toList()), WORDS.say("your left out", braces(leftOut())));
            default -> throw new IllegalArgumentException(kind);
        };
    }

    @Override
    List<Command> moreOwn() {
        return switch (view()) {
            case "pairs" -> List.of(pairs(With.EVENS), pairs(With.INTEGERS), button("further", this::further));
            case "grid" -> List.of(button("path back", () -> step(-1)), button("path on", () -> step(1)));
            case "map" -> List.of();
            default -> List.of(button("another list", () -> {
                lists = (lists + 1) % 7;
                fill();
                changed();
            }));
        };
    }

    private Command pairs(With which) {
        String name = "with " + which.name().toLowerCase(java.util.Locale.ROOT);
        return new Command(WORDS.say(name), WORDS.say(name + " help"), with == which, () -> {
            with = which;
            changed();
        });
    }

    /** Ten times as far, or back to the start. */
    private void further() {
        choose(chosen * 10L > FURTHEST ? 1 : chosen * 10);
    }

    private void choose(int number) {
        int most = with == With.CUPS ? PEOPLE.size() : FURTHEST;
        chosen = Math.max(1, Math.min(most, number));
        if (chosen < first) {
            first = chosen;
        } else if (chosen >= first + COLUMNS) {
            first = chosen - COLUMNS + 1;
        }
        changed();
    }

    private static String comma(int number) {
        return String.format("%,d", number).replace('-', '−');
    }

    @Override
    protected void say(List<Line> lines) {
        switch (view()) {
            case "pairs" -> {
                if (with == With.CUPS) {
                    lines.add(strong(WORDS.say("cups title")));
                    lines.add(plain("cups"));
                } else {
                    int other = partner(chosen, with == With.EVENS);
                    lines.add(strong(comma(chosen) + " ↔ " + comma(other)));
                    lines.add(plain(with == With.EVENS ? "pair evens" : chosen == 1 ? "pair zero" : chosen % 2 == 0 ? "pair positive" : "pair negative", comma(chosen), comma(other)));
                    lines.add(plain(with == With.EVENS ? "all evens" : "all integers"));
                }
            }
            case "grid" -> {
                String name = top + "/" + bottom;
                if (lowest(top, bottom)) {
                    lines.add(strong(WORDS.say("listed title", name, place(top, bottom))));
                } else {
                    lines.add(strong(WORDS.say("repeat title", name)));
                    lines.add(plain("repeat", name, Fraction.of(top, bottom).isWhole() ? Fraction.of(top, bottom) + "/1" : Fraction.of(top, bottom)));
                }
                lines.add(plain("listed"));
                lines.add(plain("listed negatives"));
            }
            case "diagonal" -> {
                lines.add(strong(WORDS.say("new title", IntStream.range(0, DIGITS).mapToObj(i -> String.valueOf(fresh(i))).collect(Collectors.joining()))));
                lines.add(plain("new row", row() + 1, digits[row()][row()], fresh(row())));
                lines.add(plain("new rule"));
            }
            case "subsets" -> {
                lines.add(strong(WORDS.say("left out title", braces(leftOut()))));
                lines.add(plain(in[row()][row()] ? "left out in" : "left out not", row() + 1, braces(set(row()))));
                lines.add(plain("left out rule"));
            }
            default -> {
                if (kind == null) {
                    lines.add(strong(WORDS.say("sizes title")));
                    lines.add(plain("sizes"));
                } else {
                    String name = WORDS.say("the " + kind.key());
                    name = name.substring(0, 1).toUpperCase(java.util.Locale.ROOT) + name.substring(1);
                    lines.add(strong(WORDS.say(kind.ordinal() < Kind.REALS.ordinal() ? "size list" : "size more", name)));
                    lines.add(plain("size " + kind.key()));
                }
            }
        }
    }

    // ---- the picture ------------------------------------------------------------------------

    @Override
    protected void draw(Pen pen, double width, double height) {
        switch (view()) {
            case "pairs" -> drawPairs(pen, width, height);
            case "grid" -> drawGrid(pen, width, height);
            case "map" -> map.draw(pen, new Box(1, 1, width - 2, height - 2), List.of(Kind.values()), null, "", kind);
            default -> drawTable(pen, width, height);
        }
    }

    private int columns() {
        return with == With.CUPS ? PEOPLE.size() : COLUMNS;
    }

    private void drawPairs(Pen pen, double width, double height) {
        wide = width / columns();
        double tall = pen.lineHeight() * 1.3;
        double upper = height * 0.5 - tall * 1.9;
        double lower = height * 0.5 + tall * 0.9;
        for (int i = 0; i < columns(); i++) {
            int number = first + i;
            double x = wide * (i + 0.5);
            boolean now = number == chosen && with != With.CUPS;
            String one = with == With.CUPS ? PEOPLE.get(i) : comma(number);
            String other = with == With.CUPS ? WORDS.say("cup") : comma(partner(number, with == With.EVENS));
            pen.ink(now ? Ink.ACCENT : Ink.MUTED);
            pen.line(x, upper + tall + 4, x, lower - 4, now ? 4 : 2, false);
            pen.polygon(new double[] {x, x - 6, x + 6}, new double[] {upper + tall + 2, upper + tall + 11, upper + tall + 11}, true);
            pen.polygon(new double[] {x, x - 6, x + 6}, new double[] {lower - 2, lower - 11, lower - 11}, true);
            for (int j = 0; j < 2; j++) {
                String name = j == 0 ? one : other;
                double across = Math.min(wide - 3, Math.max(tall, pen.textWidth(name, true) + tall * 0.6));
                if (pen.textWidth(name, true) > wide - 3) {
                    pen.ink(Ink.TEXT);
                    if (now) {
                        Shapes.label(pen, name, x, (j == 0 ? upper : lower) + pen.ascent() + 3, width, true);
                    }
                } else {
                    Shapes.token(pen, new Box(x - across / 2, j == 0 ? upper : lower, across, tall), name, now);
                }
            }
        }
    }

    private void drawGrid(Pen pen, double width, double height) {
        wide = width / TOPS;
        high = height / ROWS;
        // The way through, up one diagonal after another, as far as the one that's chosen. It stops short of the names.
        pen.ink(Ink.ACCENT);
        for (int sum = 3; sum <= top + bottom; sum++) {
            for (int i = 2; i < sum && (sum < top + bottom || i <= top); i++) {
                if (i <= TOPS && sum - i + 1 <= ROWS) {
                    double x = wide * (i - 1);
                    double y = high * (sum - i);
                    pen.line(x - wide * 0.18, y + high * 0.18, x + wide * 0.18, y - high * 0.18, 2.5, false);
                }
            }
        }
        for (int j = 1; j <= ROWS; j++) {
            for (int i = 1; i <= TOPS; i++) {
                boolean now = i == top && j == bottom;
                boolean passed = i + j < top + bottom || i + j == top + bottom && i <= top;
                String name = i + "/" + j;
                double tall = Math.min(high - 2, pen.lineHeight() * 1.15);
                double across = Math.min(wide - 2, pen.textWidth(name, true) + tall * 0.7);
                Box box = new Box(wide * (i - 0.5) - across / 2, high * (j - 0.5) - tall / 2, across, tall);
                if (lowest(i, j) && (passed || now)) {
                    Shapes.token(pen, box, name, now);
                } else {
                    if (now) {
                        Shapes.token(pen, box, name, true);
                    } else {
                        pen.ink(Ink.MUTED);
                        pen.text(name, wide * (i - 0.5) - pen.textWidth(name, false) / 2, high * (j - 0.5) - pen.lineHeight() / 2 + pen.ascent(), false);
                    }
                    if (!lowest(i, j)) {
                        // One that's come already is crossed out.
                        pen.ink(Ink.MUTED);
                        pen.line(box.x() + 2, box.y() + tall - 2, box.x() + across - 2, box.y() + 2, 1.5, false);
                    }
                }
            }
        }
    }

    /** The list, with its diagonal marked, and what the diagonal makes underneath. */
    private void drawTable(Pen pen, double width, double height) {
        boolean sets = subsets();
        int size = size();
        high = (height - 6) / (size + (sets ? 2 : 1));
        left = Math.max(pen.textWidth(WORDS.say("new"), true), Math.max(pen.textWidth(WORDS.say("left out"), true), pen.textWidth("6: 0.", false))) + 10;
        wide = Math.min(high * 1.6, (width - left - 24) / size);
        double down = sets ? high : 0;
        for (int i = 0; i < size; i++) {
            double base = down + high * (i + 0.5) - pen.lineHeight() / 2 + pen.ascent();
            pen.ink(Ink.TEXT);
            String name = sets ? i + 1 + " ↔" : i + 1 + ": 0.";
            pen.text(name, left - pen.textWidth(name, i == row()) - 6, base, i == row());
            if (sets) {
                String head = String.valueOf(i + 1);
                pen.text(head, left + wide * (i + 0.5) - pen.textWidth(head, true) / 2, high * 0.5 - pen.lineHeight() / 2 + pen.ascent(), true);
            }
            for (int j = 0; j < size; j++) {
                double x = left + wide * j;
                double y = down + high * i;
                if (i == j) {
                    pen.ink(Ink.ACCENT_FILL);
                    pen.polygon(new double[] {x + 1, x + wide - 1, x + wide - 1, x + 1}, new double[] {y + 1, y + 1, y + high - 1, y + high - 1}, true);
                    pen.ink(Ink.ACCENT);
                    frame(pen, x + 1, y + 1, wide - 2, high - 2, 2.5);
                }
                if (sets) {
                    mark(pen, x + wide / 2, y + high / 2, in[i][j]);
                } else {
                    pen.ink(Ink.TEXT);
                    String digit = String.valueOf(digits[i][j]);
                    pen.text(digit, x + (wide - pen.textWidth(digit, i == j)) / 2, base, i == j);
                }
                if (focused() && i == row() && j == column()) {
                    pen.ink(Ink.TEXT);
                    frame(pen, x + 4, y + 4, wide - 8, high - 8, 1.5);
                }
            }
            if (!sets) {
                pen.ink(Ink.TEXT);
                pen.text("…", left + wide * size + 4, base, false);
            }
        }
        double y = down + high * size + 4;
        pen.ink(Ink.TEXT);
        pen.line(2, y, left + wide * size + 20, y, Shapes.THICK, false);
        double base = y + high * 0.5 - pen.lineHeight() / 2 + pen.ascent();
        String name = WORDS.say(sets ? "left out" : "new");
        pen.text(name, left - pen.textWidth(name, true) - 6, base, true);
        for (int i = 0; i < size; i++) {
            if (sets) {
                mark(pen, left + wide * (i + 0.5), y + high / 2, !in[i][i]);
            } else {
                String digit = String.valueOf(fresh(i));
                pen.ink(Ink.TEXT);
                pen.text(digit, left + wide * (i + 0.5) - pen.textWidth(digit, true) / 2, base, true);
            }
        }
    }

    private static void frame(Pen pen, double x, double y, double wide, double high, double thick) {
        pen.polyline(new double[] {x, x + wide, x + wide, x, x}, new double[] {y, y, y + high, y + high, y}, thick);
    }

    /** A filled dot for in, and a small dash for not in, so they can be told apart without colour. */
    private static void mark(Pen pen, double x, double y, boolean yes) {
        pen.ink(yes ? Ink.ACCENT : Ink.MUTED);
        if (yes) {
            pen.oval(x - 7, y - 7, 14, 14, true);
        } else {
            pen.line(x - 5, y, x + 5, y, 2, false);
        }
    }

    @Override
    protected void down(double x, double y) {
        if (view().equals("map")) {
            Kind at = map.at(x, y);
            kind = at == kind ? null : at;
            return;
        }
        if (wide == 0) {
            return;
        }
        switch (view()) {
            case "pairs" -> choose(first + Math.max(0, Math.min(columns() - 1, (int) (x / wide))));
            case "grid" -> cell((int) (x / wide) + 1, (int) (y / high) + 1);
            default -> {
                int i = (int) Math.floor((y - (subsets() ? high : 0)) / high);
                int j = (int) Math.floor((x - left) / wide);
                if (i >= 0 && i < size()) {
                    if (j >= 0 && j < size()) {
                        change(i, j);
                    } else {
                        row = i;
                    }
                }
            }
        }
    }

    @Override
    protected void move(double x, double y) {
        // Everything here is pressed, not dragged.
    }

    @Override
    protected void up() {
        // Nothing is held.
    }

    @Override
    protected void tap(Key key) {
        int across = key == Key.LEFT ? -1 : key == Key.RIGHT ? 1 : 0;
        int up = key == Key.UP ? -1 : key == Key.DOWN ? 1 : 0;
        switch (view()) {
            case "pairs" -> {
                if (key == Key.COLOUR) {
                    further();
                } else {
                    choose(chosen + across + up * COLUMNS);
                }
            }
            case "grid" -> {
                if (key == Key.COLOUR) {
                    step(1);
                } else {
                    cell(top + across, bottom + up);
                }
            }
            case "map" -> {
                int many = Kind.values().length;
                int now = kind == null ? -1 : kind.ordinal();
                kind = Kind.values()[now < 0 ? 0 : Math.floorMod(now + (across < 0 || up > 0 ? -1 : 1), many)];
            }
            default -> {
                if (key == Key.COLOUR) {
                    change(row(), column());
                } else {
                    row = Math.max(0, Math.min(size() - 1, row() + up));
                    column = Math.max(0, Math.min(size() - 1, column() + across));
                }
            }
        }
    }

    // ---- for the tests

    double[] cellAt(int which, int place) {
        return new double[] {left + wide * (place + 0.5), (subsets() ? high : 0) + high * (which + 0.5)};
    }

    int[] fraction() {
        return new int[] {top, bottom};
    }
}
