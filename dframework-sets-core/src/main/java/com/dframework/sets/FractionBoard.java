package com.dframework.sets;

import com.dframework.learning.Exercise;
import com.dframework.learning.Fraction;
import com.dframework.learning.NumberLine;
import com.dframework.learning.Practice.Verdict;
import com.dframework.learning.Shapes;
import com.dframework.learning.Shapes.Box;
import com.dframework.relativity.Pen;
import com.dframework.relativity.Pen.Ink;
import com.dframework.sets.NumberMap.Kind;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/** Part 4: fractions as points on the line, another one between any two, and why their decimals stop or repeat. */
public final class FractionBoard extends Board {

    enum View {
        MAP, BETWEEN, DECIMAL
    }

    static final int LEAST = -2;
    static final int MOST = 3;
    /** Few enough that a whole division fits in the picture. */
    static final int BIGGEST = 12;
    /** Far enough to make the point. The numbers don't stop there. */
    static final int FURTHEST = 40;
    private static final Fraction HALF = Fraction.of(1, 2);
    private static final Fraction TWELFTH = Fraction.of(1, 12);

    private View view;
    private int top;
    private int bottom;
    private Kind chosen;
    /** The two ends, and the one found between them, if it has been. */
    private Fraction left;
    private Fraction right;
    private Fraction middle;
    /** What the line shows, and what it showed before it was last zoomed. */
    private Fraction from;
    private Fraction to;
    private Fraction wasFrom;
    private Fraction wasTo;
    private int zooms;
    private boolean leftChosen;

    private final NumberMap map = new NumberMap();
    private NumberLine line;
    private double split;
    private boolean held;

    FractionBoard() {
        super(4);
        reset();
    }

    @Override
    protected void arrange(String setup) {
        view = View.MAP;
        top = 1;
        bottom = 2;
        chosen = null;
        held = false;
        between(Fraction.of(1, 3), HALF);
        for (String each : setup.split("\\|")) {
            String[] words = each.strip().split(" ");
            switch (words[0]) {
                case "fraction" -> {
                    top = Integer.parseInt(words[1].split("/")[0]);
                    bottom = Integer.parseInt(words[1].split("/")[1]);
                }
                case "view" -> view = View.valueOf(words[1].toUpperCase(java.util.Locale.ROOT));
                case "map" -> chosen = Kind.valueOf(words[1].toUpperCase(java.util.Locale.ROOT));
                default -> throw new IllegalArgumentException(setup);
            }
        }
    }

    private void between(Fraction low, Fraction high) {
        left = low;
        right = high;
        middle = null;
        from = Fraction.ZERO;
        to = Fraction.of(1);
        wasFrom = null;
        wasTo = null;
        zooms = 0;
        leftChosen = true;
    }

    Fraction value() {
        return Fraction.of(top, bottom);
    }

    View view() {
        return view;
    }

    Fraction[] found() {
        return new Fraction[] {left, middle, right};
    }

    Fraction[] window() {
        return new Fraction[] {from, to};
    }

    /** Puts the point here, if it's on the line. */
    void set(int newTop, int newBottom) {
        bottom = Math.max(1, Math.min(BIGGEST, newBottom));
        top = Math.max(LEAST * bottom, Math.min(MOST * bottom, newTop));
        changed();
    }

    /** Finds the number halfway between the ends. If there's one already, it becomes an end, and the line zooms in. */
    void find() {
        if (zooms >= FURTHEST) {
            return;
        }
        if (middle != null) {
            // First from one side and then from the other, so they close in on something in the middle.
            if (zooms % 2 == 0) {
                right = middle;
            } else {
                left = middle;
            }
            wasFrom = from;
            wasTo = to;
            Fraction edge = right.minus(left).times(Fraction.of(1, 4));
            from = left.minus(edge);
            to = right.plus(edge);
            zooms++;
        }
        middle = left.plus(right).times(HALF);
        changed();
    }

    /** Moves an end to another place on the line, but never past the other end. */
    private void move(boolean first, Fraction where) {
        leftChosen = first;
        boolean fits = where.compareTo(from) >= 0 && where.compareTo(to) <= 0 && (first ? where.compareTo(right) < 0 : where.compareTo(left) > 0);
        if (fits && !where.equals(first ? left : right)) {
            if (first) {
                left = where;
            } else {
                right = where;
            }
            middle = null;
            changed();
        }
    }

    private Fraction notch() {
        return to.minus(from).times(TWELFTH);
    }

    @Override
    protected Verdict judge(Exercise exercise) {
        if (!exercise.kind().equals("point")) {
            throw new IllegalArgumentException(exercise.answer());
        }
        return value().equals(Fraction.read(exercise.wanted()).orElseThrow()) ? Verdict.RIGHT : Verdict.wrong(WORDS.say("your point", written()));
    }

    @Override
    public String keys() {
        return WORDS.say("keys 4 " + view.name().toLowerCase(java.util.Locale.ROOT));
    }

    @Override
    public List<String> everyKeys() {
        return java.util.Arrays.stream(View.values()).map(each -> WORDS.say("keys 4 " + each.name().toLowerCase(java.util.Locale.ROOT))).toList();
    }

    @Override
    public List<Command> commands() {
        List<Command> commands = new ArrayList<>();
        for (View each : View.values()) {
            String name = "view " + each.name().toLowerCase(java.util.Locale.ROOT);
            commands.add(new Command(WORDS.say(name), WORDS.say(name + " help"), view == each, () -> {
                view = each;
                changed();
            }));
        }
        if (view == View.BETWEEN) {
            commands.add(new Command(WORDS.say("find"), WORDS.say("find help"), false, this::find));
            commands.add(new Command(WORDS.say("again"), WORDS.say("again help"), false, () -> {
                between(Fraction.of(1, 3), HALF);
                changed();
            }));
        } else {
            commands.add(new Command(WORDS.say("top less"), WORDS.say("top help"), false, () -> set(top - 1, bottom)));
            commands.add(new Command(WORDS.say("top more"), WORDS.say("top help"), false, () -> set(top + 1, bottom)));
            commands.add(new Command(WORDS.say("bottom less"), WORDS.say("bottom help"), false, () -> set(top, bottom - 1)));
            commands.add(new Command(WORDS.say("bottom more"), WORDS.say("bottom help"), false, () -> set(top, bottom + 1)));
        }
        return commands;
    }

    @Override
    public List<List<String>> everyCommands() {
        View now = view;
        List<List<String>> every = new ArrayList<>();
        for (View each : View.values()) {
            view = each;
            every.addAll(super.everyCommands());
        }
        view = now;
        return every;
    }

    /** As it is, and not in its lowest terms. */
    private String written() {
        return (top + "/" + bottom).replace('-', '−');
    }

    @Override
    protected List<Line> lines() {
        List<Line> lines = new ArrayList<>();
        if (view == View.BETWEEN) {
            if (middle == null) {
                lines.add(new Line(left + " < ? < " + right, true));
                lines.add(new Line(WORDS.say("between ask"), false));
            } else {
                lines.add(new Line(left + " < " + middle + " < " + right, true));
                lines.add(new Line(WORDS.say("between found", middle), false));
            }
            if (zooms > 0) {
                lines.add(new Line(WORDS.say("between zoomed", String.format(java.util.Locale.UK, "%,d", Fraction.of(1).over(to.minus(from)).floor())), false));
            }
            if (zooms >= FURTHEST) {
                lines.add(new Line(WORDS.say("between enough"), false));
            }
            return lines;
        }
        Division division = Division.of(top, bottom);
        String simplest = value().toString();
        if (view == View.DECIMAL) {
            lines.add(new Line(written() + " = " + division.decimal(), true));
            lines.add(new Line(division.stops() ? WORDS.say("decimal stops") : WORDS.say("decimal repeats", division.block()), false));
            lines.add(new Line(bottom == 1 ? WORDS.say("decimal whole") : bottom == 2 ? WORDS.say("decimal two") : WORDS.say("decimal why", bottom, bottom - 1), false));
            if (division.negative()) {
                lines.add(new Line(WORDS.say("decimal negative"), false));
            }
            return lines;
        }
        lines.add(new Line(written().equals(simplest) ? simplest : written() + " = " + simplest, true));
        lines.add(new Line(bottom == 1 ? WORDS.say("parts whole") : WORDS.say(Math.abs(top) == 1 ? "parts one" : "parts", Math.abs(top), bottom), false));
        lines.add(new Line(WORDS.say("names", IntStream.rangeClosed(1, 3).mapToObj(i -> (value().top().intValue() * i + "/" + value().bottom().intValue() * i).replace('-', '−'))
                .collect(Collectors.joining(", "))), false));
        lines.add(new Line(WORDS.say("home " + Kind.smallest(value()).key(), simplest), false));
        if (chosen != null) {
            lines.add(new Line(WORDS.say("about " + chosen.key(), chosen.sign), false));
        }
        return lines;
    }

    // ---- the picture ------------------------------------------------------------------------

    @Override
    public void paint(Pen pen, double width, double height) {
        switch (view) {
            case MAP -> paintMap(pen, width, height);
            case BETWEEN -> paintBetween(pen, width, height);
            case DECIMAL -> paintDecimal(pen, width, height);
        }
    }

    private void paintMap(Pen pen, double width, double height) {
        double high = pen.lineHeight();
        split = Math.max(high * 3.4, height * 0.5);
        double axis = split - high - 10;
        line = new NumberLine(Fraction.of(LEAST), Fraction.of(MOST), 16, width - 16);
        pen.ink(Ink.TEXT);
        pen.line(4, axis, width - 4, axis, Shapes.THICK, false);
        Shapes.arrow(pen, width - 2, axis, 1);
        Shapes.arrow(pen, 2, axis, -1);
        for (Fraction tick : line.ticks(Fraction.of(1, bottom))) {
            double tall = tick.isWhole() ? 9 : 5;
            pen.line(line.x(tick), axis - tall, line.x(tick), axis + tall, tick.isWhole() ? 2.5 : 1.5, false);
            if (tick.isWhole()) {
                pen.text(tick.toString(), line.x(tick) - pen.textWidth(tick.toString(), false) / 2, axis + 9 + pen.ascent(), false);
            }
        }
        double tall = Math.min(high * 1.5, axis - high - 12);
        parts(pen, axis - 12, tall);
        point(pen, value(), written(), axis, axis - 12 - tall - 6, width, true, true);
        map.draw(pen, new Box(1, split + 4, width - 2, height - split - 6), Kind.RATIONALS, value(), chosen);
    }

    /** Every whole that the fraction reaches into, cut into its parts, with the ones it has filled in. */
    private void parts(Pen pen, double low, double tall) {
        int way = top < 0 ? -1 : 1;
        int many = Math.abs(top);
        int wholes = Math.max(1, (many + bottom - 1) / bottom);
        for (int i = 0; i < wholes * bottom; i++) {
            double a = line.x(Fraction.of(way * i, bottom));
            double b = line.x(Fraction.of(way * (i + 1), bottom));
            double[] xs = {a, b, b, a, a};
            double[] ys = {low - tall, low - tall, low, low, low - tall};
            if (i < many) {
                pen.ink(Ink.ACCENT_FILL);
                pen.polygon(xs, ys, true);
                pen.ink(Ink.ACCENT);
                pen.line(a, low, b, low, 4, false);
            }
            pen.ink(Ink.TEXT);
            pen.polyline(xs, ys, 1.5);
        }
    }

    /** A point, and its name with the bottom of the letters at {@code baseline}. */
    private void point(Pen pen, Fraction where, String name, double axis, double baseline, double width, boolean solid, boolean strong) {
        double x = line.x(where);
        pen.ink(Ink.ACCENT);
        if (solid) {
            pen.oval(x - 7, axis - 7, 14, 14, true);
        } else {
            Shapes.ring(pen, x, axis, 8, 1, 0, List.of());
        }
        double wide = pen.textWidth(name, strong);
        pen.ink(Ink.TEXT);
        pen.text(name, Math.max(2, Math.min(width - wide - 2, x - wide / 2)), baseline, strong);
    }

    private void paintBetween(Pen pen, double width, double height) {
        double high = pen.lineHeight();
        split = height;
        double axis = wasFrom == null ? height * 0.5 : height - high * 2 - 18;
        line = new NumberLine(from, to, 16, width - 16);
        if (wasFrom != null) {
            // Where this line came from: the one before, with the part of it that has been made bigger.
            NumberLine before = new NumberLine(wasFrom, wasTo, 16, width - 16);
            double above = high + 12;
            double a = Math.max(16, before.x(from));
            double b = Math.min(width - 16, before.x(to));
            pen.ink(Ink.MUTED);
            pen.text(WORDS.say("line before"), 2, pen.ascent(), false);
            pen.line(16, above, width - 16, above, 2, false);
            pen.ink(Ink.ACCENT_FILL);
            pen.polygon(new double[] {a, b, width - 16, 16}, new double[] {above, above, axis - high - 20, axis - high - 20}, true);
            pen.ink(Ink.ACCENT);
            pen.line(a, above, b, above, 6, false);
            pen.line(a, above, 16, axis - high - 20, 1.5, true);
            pen.line(b, above, width - 16, axis - high - 20, 1.5, true);
        }
        pen.ink(Ink.TEXT);
        pen.line(4, axis, width - 4, axis, Shapes.THICK, false);
        for (Fraction tick : line.ticks(notch())) {
            pen.line(line.x(tick), axis - 4, line.x(tick), axis + 4, 1.5, false);
        }
        for (Fraction whole : line.ticks(Fraction.of(1))) {
            if (!whole.equals(left) && !whole.equals(right)) {
                pen.text(whole.toString(), line.x(whole) - pen.textWidth(whole.toString(), false) / 2, axis + 12 + pen.ascent(), false);
            }
        }
        // The two ends' names are on lines of their own, so long ones don't run into each other.
        point(pen, left, left.toString(), axis, axis + 12 + pen.ascent(), width, false, focused() && leftChosen);
        point(pen, right, right.toString(), axis, axis + 12 + high + pen.ascent(), width, false, focused() && !leftChosen);
        if (middle != null) {
            point(pen, middle, middle.toString(), axis, axis - 13, width, true, true);
        }
    }

    private void paintDecimal(Pen pen, double width, double height) {
        split = 0;
        Division division = Division.of(top, bottom);
        double high = Math.min(pen.lineHeight() * 1.2, height / 9);
        double widest = 0;
        int rows = division.digits().size();
        for (int i = 0; i < rows; i++) {
            int into = i == 0 ? division.top() : division.remainders().get(i - 1) * 10;
            boolean again = i == rows - 1 && !division.stops();
            String row = WORDS.say(again ? "row again" : "row", into, division.bottom(), division.digits().get(i), division.remainders().get(i));
            boolean strong = i == rows - 1;
            pen.ink(Ink.TEXT);
            pen.text(row, 2, i * high + pen.ascent(), strong);
            widest = Math.max(widest, pen.textWidth(row, strong));
        }
        double room = width - widest - 16;
        double token = Math.max(pen.textWidth("10", true) + 12, pen.lineHeight() * 1.2);
        List<Integer> loop = division.loop();
        if (loop.isEmpty() || room < token * 2.6) {
            return;
        }
        // The remainders that come round again, in a ring.
        double radius = Math.min(room - token, height - token - 4) / 2;
        double cx = width - radius - token / 2 - 2;
        double cy = height / 2;
        List<Box> boxes = new ArrayList<>();
        for (int i = 0; i < loop.size(); i++) {
            double angle = 2 * Math.PI * i / loop.size() - Math.PI / 2;
            boxes.add(new Box(cx + radius * Math.cos(angle) - token / 2, cy + radius * Math.sin(angle) - pen.lineHeight() * 0.6, token, pen.lineHeight() * 1.2));
        }
        pen.ink(Ink.TEXT);
        Shapes.ring(pen, cx, cy, radius, 1, 0, boxes);
        for (int i = 0; i < loop.size(); i++) {
            // An arrowhead halfway to the next, pointing the way they go.
            double angle = 2 * Math.PI * (i + 0.5) / loop.size() - Math.PI / 2;
            double x = cx + radius * Math.cos(angle);
            double y = cy + radius * Math.sin(angle);
            double dx = -Math.sin(angle);
            double dy = Math.cos(angle);
            pen.ink(Ink.TEXT);
            pen.polygon(new double[] {x + dx * 7, x - dx * 5 - dy * 7, x - dx * 5 + dy * 7}, new double[] {y + dy * 7, y - dy * 5 + dx * 7, y - dy * 5 - dx * 7}, true);
            Shapes.token(pen, boxes.get(i), String.valueOf(loop.get(i)), i == 0);
        }
        String name = WORDS.say("loop");
        if (pen.textWidth(name, false) < 2 * radius - token) {
            pen.ink(Ink.MUTED);
            pen.text(name, cx - pen.textWidth(name, false) / 2, cy + pen.ascent() / 2, false);
        }
    }

    @Override
    public void press(double x, double y) {
        held = false;
        if (line == null || view == View.DECIMAL) {
            return;
        }
        if (view == View.MAP && y > split) {
            Kind kind = map.at(x, y);
            chosen = kind == chosen ? null : kind;
            return;
        }
        held = true;
        if (view == View.BETWEEN) {
            leftChosen = Math.abs(x - line.x(left)) <= Math.abs(x - line.x(right));
        }
        drag(x, y);
    }

    @Override
    public void drag(double x, double y) {
        if (!held) {
            return;
        }
        if (view == View.BETWEEN) {
            // Pressing an end where it is leaves it, even if it isn't on one of the marks.
            if (Math.abs(x - line.x(leftChosen ? left : right)) > 6) {
                move(leftChosen, line.nearest(x, notch()));
            }
        } else {
            Fraction near = line.nearest(x, Fraction.of(1, bottom)).times(Fraction.of(bottom));
            if (near.top().intValue() != top) {
                set(near.top().intValue(), bottom);
            }
        }
    }

    @Override
    public void release(double x, double y) {
        held = false;
    }

    @Override
    public void key(Key key) {
        if (key == Key.MOVE) {
            view = View.values()[(view.ordinal() + 1) % View.values().length];
            changed();
        } else if (view == View.BETWEEN) {
            switch (key) {
                case UP, DOWN -> leftChosen = !leftChosen;
                case LEFT -> move(leftChosen, (leftChosen ? left : right).minus(notch()));
                case RIGHT -> move(leftChosen, (leftChosen ? left : right).plus(notch()));
                default -> find();
            }
        } else {
            switch (key) {
                case LEFT -> set(top - 1, bottom);
                case RIGHT -> set(top + 1, bottom);
                case UP -> set(top, bottom + 1);
                case DOWN -> set(top, bottom - 1);
                default -> chosen = view == View.DECIMAL || chosen == Kind.RATIONALS ? null : chosen == null ? Kind.NATURALS : Kind.values()[chosen.ordinal() + 1];
            }
        }
    }

    // ---- for the tests

    double at(Fraction number) {
        return line.x(number);
    }
}
