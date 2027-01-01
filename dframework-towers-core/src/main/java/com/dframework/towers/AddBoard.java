package com.dframework.towers;

import com.dframework.learning.Fraction;
import com.dframework.learning.NumberLine;
import com.dframework.learning.Practice.Verdict;
import com.dframework.learning.Rings;
import com.dframework.learning.Shapes;
import com.dframework.learning.Shapes.Box;
import com.dframework.relativity.Pen;
import com.dframework.relativity.Pen.Ink;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;

/** Part 1: adding, as sets put together, as steps along a line, and as groups with brackets. */
public final class AddBoard extends TowersBoard {

    private static final List<String> PEOPLE = List.of(WORDS.say("people").split(", "));
    /** The places a person can be, in the order that Move them goes through: A only, both, B only, and neither. */
    private static final int[] ROUND = {1, 3, 2, 0};
    /** The most steps in either walk. */
    static final int MOST = 7;
    private static final int BIGGEST_GROUP = 5;

    /** Where each person is: 1 for A and 2 for B, added up. */
    private final int[] where = new int[PEOPLE.size()];
    private int person;
    /** Where the keys would move them to, or -1 until they're used. */
    private int at;
    private int first;
    private int then;
    private boolean both;
    private final int[] groups = new int[3];
    private int group;
    /** Whether the brackets are round the last two. */
    private boolean last;

    private Rings rings;
    private Box[] boxes = new Box[0];
    private boolean moved;
    private double heldX;
    private double heldY;
    private double pressedX;
    private double pressedY;
    /** What's being dragged: a person, or 1 for the first walk and 2 for the second, or -1. */
    private int held;
    private NumberLine line;
    private double rowHeight;
    private final Box[] groupBoxes = new Box[3];

    AddBoard() {
        super(1, "sets", "steps", "groups");
        reset();
    }

    @Override
    protected void start() {
        set("people", "1 1 1 2 2 0".split(" "));
        set("walk", "3 4".split(" "));
        set("groups", "2 3 4".split(" "));
        both = false;
        last = false;
        person = 0;
        at = -1;
        group = 0;
        held = -1;
    }

    @Override
    protected void set(String what, String[] with) {
        switch (what) {
            case "people" -> System.arraycopy(whole(with), 0, where, 0, where.length);
            case "walk" -> {
                first = Integer.parseInt(with[0]);
                then = Integer.parseInt(with[1]);
            }
            case "both" -> both = true;
            case "groups" -> System.arraycopy(whole(with), 0, groups, 0, groups.length);
            default -> throw new IllegalArgumentException(what);
        }
    }

    // ---- what there is ----------------------------------------------------------------------

    /** How many are in A if {@code ring} is 1, in B if it's 2, and in either if it's 3. */
    int in(int ring) {
        return (int) Arrays.stream(where).filter(each -> (each & ring) != 0).count();
    }

    private List<String> who(java.util.function.IntPredicate place) {
        return IntStream.range(0, where.length).filter(i -> place.test(where[i])).mapToObj(PEOPLE::get).toList();
    }

    void put(int who, int place) {
        person = who;
        if (where[who] != place) {
            where[who] = place;
            changed();
        }
    }

    void walk(int one, int two) {
        first = within(0, one, MOST);
        then = within(0, two, MOST);
        changed();
    }

    private void resize(int by) {
        groups[group] = within(1, groups[group] + by, BIGGEST_GROUP);
        changed();
    }

    private void brackets() {
        last = !last;
        changed();
    }

    private void order() {
        both = !both;
        changed();
    }

    private static int after(int place) {
        for (int i = 0; i < ROUND.length; i++) {
            if (ROUND[i] == place) {
                return ROUND[(i + 1) % ROUND.length];
            }
        }
        throw new IllegalArgumentException();
    }

    @Override
    protected Verdict judge(String kind, String[] wanted) {
        int[] want = whole(wanted);
        return switch (kind) {
            case "people" -> verdict(in(1) == want[0] && in(2) == want[1] && in(3) == want[2], WORDS.say("your people", in(1), in(2), in(3)));
            case "steps" -> verdict(first == want[0] && then == want[1], WORDS.say("your steps", first + " + " + then));
            default -> throw new IllegalArgumentException(kind);
        };
    }

    // ---- in words ---------------------------------------------------------------------------

    private static String list(List<String> names) {
        int but = names.size() - 1;
        return but < 1 ? String.join("", names) : String.join(", ", names.subList(0, but)) + " and " + names.get(but);
    }

    @Override
    protected void say(List<Line> lines) {
        switch (view()) {
            case "sets" -> saySets(lines);
            case "steps" -> saySteps(lines);
            default -> sayGroups(lines);
        }
    }

    private void saySets(List<Line> lines) {
        int a = in(1);
        int b = in(2);
        List<String> twice = who(place -> place == 3);
        String sum = a + " + " + b;
        lines.add(strong(sum + (twice.isEmpty() ? "" : " − " + twice.size()) + " = " + in(3)));
        if (twice.isEmpty()) {
            lines.add(plain("nobody twice"));
        } else {
            lines.add(plain("twice", sum, a + b, list(twice)));
            lines.add(plain("take away", twice.size(), in(3)));
        }
        List<String> all = who(place -> place != 0);
        lines.add(all.isEmpty() ? plain("together none") : plain("together", list(all)));
        lines.add(plain("person", PEOPLE.get(person), WORDS.say("in " + where[person]), WORDS.say("to " + (at < 0 ? after(where[person]) : at))));
    }

    private void saySteps(List<Line> lines) {
        int sum = first + then;
        lines.add(strong(first + " + " + then + " = " + sum + (both ? " = " + then + " + " + first : "")));
        lines.add(sum == 0 ? plain("land none") : then == 0 ? plain("land first", first) : first == 0 ? plain("land then", then)
                : plain("land", count("steps", first), then, sum));
        if (both) {
            lines.add(plain("land both", sum));
        }
    }

    private void sayGroups(List<Line> lines) {
        int a = groups[0];
        int b = groups[1];
        int c = groups[2];
        int sum = a + b + c;
        if (last) {
            lines.add(strong(a + " + (" + b + " + " + c + ") = " + sum));
            lines.add(plain("first group", b + " + " + c, b + c, a + " + " + (b + c), sum));
        } else {
            lines.add(strong("(" + a + " + " + b + ") + " + c + " = " + sum));
            lines.add(plain("first group", a + " + " + b, a + b, a + b + " + " + c, sum));
        }
        lines.add(plain("dots stay"));
        lines.add(plain("change", WORDS.say("which " + (group + 1))));
    }

    @Override
    protected List<Command> more() {
        return switch (view()) {
            case "sets" -> List.of(button("next person", () -> person = (person + 1) % PEOPLE.size()),
                    button("move person", () -> {
                        put(person, at < 0 ? after(where[person]) : at);
                        at = -1;
                    }));
            case "steps" -> {
                Command orders = button("both orders", this::order);
                yield List.of(new Command(orders.label(), orders.help(), both, orders.run()),
                        button("less first", () -> walk(first - 1, then)), button("more first", () -> walk(first + 1, then)),
                        button("less then", () -> walk(first, then - 1)), button("more then", () -> walk(first, then + 1)));
            }
            default -> List.of(button("brackets", this::brackets), button("next number", () -> group = (group + 1) % 3),
                    button("fewer", () -> resize(-1)), button("more", () -> resize(1)));
        };
    }

    // ---- the picture ------------------------------------------------------------------------

    @Override
    protected void draw(Pen pen, double width, double height) {
        switch (view()) {
            case "sets" -> drawSets(pen, width, height);
            case "steps" -> drawSteps(pen, width, height);
            default -> drawGroups(pen, width, height);
        }
    }

    private void drawSets(Pen pen, double width, double height) {
        if (rings == null || !rings.fits(pen, width, height, 2)) {
            // Room for the widest the names can be.
            rings = new Rings(pen, width, height, List.of(WORDS.say("ring", "A", PEOPLE.size()), WORDS.say("ring", "B", PEOPLE.size())), "", PEOPLE);
        }
        boxes = rings.places(where);
        rings.draw(pen, Arrays.asList(boxes), List.of(WORDS.say("ring", "A", in(1)), WORDS.say("ring", "B", in(2))), "");
        if (focused() && at >= 0) {
            rings.mark(pen, at);
        }
        for (int i = 0; i < boxes.length; i++) {
            if (!(i == held && moved)) {
                Shapes.token(pen, boxes[i], PEOPLE.get(i), i == person);
            }
        }
        if (held >= 0 && moved) {
            Shapes.token(pen, rings.held(heldX, heldY), PEOPLE.get(held), true);
        }
    }

    private void drawSteps(Pen pen, double width, double height) {
        line = new NumberLine(Fraction.of(0), Fraction.of(2 * MOST), 16, width - 20);
        rowHeight = height / (both ? 2 : 1);
        drawWalks(pen, width, rowHeight, 0, first, then);
        if (both) {
            drawWalks(pen, width, rowHeight, rowHeight, then, first);
        }
    }

    /** Two walks along a line: {@code one} steps, and then {@code two}. The first walk is always solid, and the second broken. */
    private void drawWalks(Pen pen, double width, double high, double top, int one, int two) {
        double text = pen.lineHeight();
        double axis = top + high - text - 12;
        boolean named = high > text * 3.4;
        if (named) {
            pen.ink(Ink.MUTED);
            pen.text(WORDS.say("walk order", count("steps", one), two), 6, top + 2 + pen.ascent(), false);
        }
        pen.ink(Ink.TEXT);
        pen.line(8, axis, width - 4, axis, Shapes.THICK, false);
        Shapes.arrow(pen, width - 2, axis, 1);
        int sum = one + two;
        double step = x(1) - x(0);
        for (int i = 0; i <= 2 * MOST; i++) {
            pen.line(x(i), axis - 6, x(i), axis + 6, 2.5, false);
            boolean marked = i == sum || i == one;
            if (marked || pen.textWidth("14", false) + 6 < step || i % 2 == 0 && Math.abs(i - sum) > 1 && Math.abs(i - one) > 1) {
                String name = String.valueOf(i);
                pen.text(name, x(i) - pen.textWidth(name, marked) / 2, axis + 9 + pen.ascent(), marked);
            }
        }
        double rise = Math.max(6, Math.min(step * 1.1, axis - top - 14 - (named ? text : 0)));
        for (int i = 0; i < sum; i++) {
            pen.ink(i < one ? Ink.ACCENT : Ink.TEXT);
            Shapes.hop(pen, x(i), x(i + 1), axis - 8, rise, i >= one);
        }
        pen.ink(Ink.ACCENT);
        pen.oval(x(one) - 6, axis - 6, 12, 12, true);
        Shapes.ring(pen, x(sum), axis, 9, 1, 0, List.of());
    }

    private double x(int number) {
        return line.x(Fraction.of(number));
    }

    private void drawGroups(Pen pen, double width, double height) {
        int all = Arrays.stream(groups).sum();
        double gap = 26;
        // The same size whatever the numbers are, so nothing jumps.
        double size = Math.min((width - 2 * gap - 30) / (3 * BIGGEST_GROUP), Math.min(30, height * 0.25));
        double text = pen.lineHeight();
        double x = (width - all * size - 2 * gap) / 2;
        double y = height / 2 - size / 2;
        for (int i = 0; i < 3; i++) {
            groupBoxes[i] = new Box(x, y - text - 6, groups[i] * size, size + text + 10);
            x += groups[i] * size + gap;
        }
        Box from = groupBoxes[last ? 1 : 0];
        Box to = groupBoxes[last ? 2 : 1];
        double left = from.x() - 9;
        double right = to.x() + to.width() + 9;
        double top = from.y() - 5;
        double low = from.y() + from.height() + 5;
        pen.ink(Ink.ACCENT_FILL);
        pen.polygon(new double[] {left, right, right, left}, new double[] {top, top, low, low}, true);
        pen.ink(Ink.TEXT);
        bracket(pen, left, top, low, 1);
        bracket(pen, right, top, low, -1);
        for (int i = 0; i < 3; i++) {
            Box box = groupBoxes[i];
            for (int j = 0; j < groups[i]; j++) {
                // The middle ones are square, so the three can be told apart.
                double dx = box.x() + j * size + 2;
                pen.ink(Ink.ACCENT);
                if (i == 1) {
                    pen.polyline(new double[] {dx, dx + size - 4, dx + size - 4, dx, dx}, new double[] {y, y, y + size - 4, y + size - 4, y}, Shapes.THICK);
                } else {
                    pen.oval(dx, y, size - 4, size - 4, i == 0);
                }
            }
            String name = String.valueOf(groups[i]);
            double middle = box.x() + box.width() / 2;
            pen.ink(Ink.TEXT);
            Shapes.label(pen, name, middle, box.y() + pen.ascent(), width, true);
            if (i == group) {
                double wide = pen.textWidth(name, true) / 2 + 4;
                pen.line(middle - wide, box.y() + text, middle + wide, box.y() + text, Shapes.THICK, false);
            }
            if (i < 2) {
                Shapes.label(pen, "+", box.x() + box.width() + gap / 2, y + (size - 4 - text) / 2 + pen.ascent(), width, true);
            }
        }
        int sum = last ? groups[1] + groups[2] : groups[0] + groups[1];
        if (low + text + 4 < height) {
            Shapes.label(pen, String.valueOf(sum), (left + right) / 2, low + 4 + pen.ascent(), width, true);
        }
    }

    /** A round bracket: one that opens if {@code way} is 1, and one that closes if it's −1. */
    private static void bracket(Pen pen, double x, double top, double low, int way) {
        double[] xs = new double[9];
        double[] ys = new double[9];
        for (int i = 0; i <= 8; i++) {
            xs[i] = x + way * (4 - 7 * Math.sin(Math.PI * i / 8));
            ys[i] = top + (low - top) * i / 8;
        }
        pen.polyline(xs, ys, Shapes.THICK);
    }

    // ---- the mouse and the keys -------------------------------------------------------------

    @Override
    protected void down(double x, double y) {
        held = -1;
        moved = false;
        pressedX = x;
        pressedY = y;
        switch (view()) {
            case "sets" -> {
                for (int i = boxes.length - 1; i >= 0 && held < 0; i--) {
                    if (boxes[i].has(x, y)) {
                        held = i;
                        person = i;
                    }
                }
            }
            case "steps" -> {
                if (line != null) {
                    boolean other = both && y > rowHeight;
                    int one = other ? then : first;
                    double toMiddle = Math.abs(x - x(one));
                    double toEnd = Math.abs(x - x(first + then));
                    // When the second walk has no steps, the two ends are in the same place. Going right makes the second one longer.
                    boolean middle = toMiddle < toEnd || toMiddle == toEnd && x < x(one);
                    held = (other ? 3 : 1) + (middle ? 0 : 1);
                    move(x, y);
                }
            }
            default -> {
                int pressed = -1;
                for (int i = 0; i < 3; i++) {
                    if (groupBoxes[i] != null && groupBoxes[i].has(x, y)) {
                        pressed = i;
                    }
                }
                if (pressed < 0) {
                    brackets();
                } else {
                    group = pressed;
                }
            }
        }
    }

    @Override
    protected void move(double x, double y) {
        if (view().equals("sets")) {
            moved |= Math.hypot(x - pressedX, y - pressedY) > 5;
            heldX = x;
            heldY = y;
        } else if (view().equals("steps") && held > 0) {
            int to = line.nearest(x, Fraction.of(1)).top().intValue();
            switch (held) {
                case 1 -> walk(to, then);
                case 2 -> walk(first, to - first);
                case 3 -> walk(first, to);
                default -> walk(to - then, then);
            }
        }
    }

    @Override
    protected void up() {
        if (view().equals("sets") && held >= 0 && moved && rings != null) {
            put(held, rings.part(heldX, heldY));
        }
        held = -1;
        moved = false;
    }

    @Override
    protected void tap(Key key) {
        switch (view()) {
            case "sets" -> tapSets(key);
            case "steps" -> {
                switch (key) {
                    case LEFT -> walk(first - 1, then);
                    case RIGHT -> walk(first + 1, then);
                    case DOWN -> walk(first, then - 1);
                    case UP -> walk(first, then + 1);
                    default -> order();
                }
            }
            default -> {
                switch (key) {
                    case LEFT -> group = (group + 2) % 3;
                    case RIGHT -> group = (group + 1) % 3;
                    case DOWN -> resize(-1);
                    case UP -> resize(1);
                    default -> brackets();
                }
            }
        }
    }

    private void tapSets(Key key) {
        switch (key) {
            case LEFT -> person = (person + PEOPLE.size() - 1) % PEOPLE.size();
            case RIGHT -> person = (person + 1) % PEOPLE.size();
            case DOWN -> at = (at + 1) % 4;
            case UP -> at = at <= 0 ? 3 : at - 1;
            default -> {
                put(person, at < 0 ? after(where[person]) : at);
            }
        }
    }

    // ---- for the tests

    Box box(int who) {
        return boxes[who];
    }

    double[] place(int where) {
        Box box = rings.slots(where, 1).get(0);
        return new double[] {box.x() + box.width() / 2, box.y() + box.height() / 2};
    }

    double at(int number) {
        return x(number);
    }

    int[] sums() {
        return new int[] {first, then, groups[0], groups[1], groups[2], last ? 1 : 0};
    }
}
