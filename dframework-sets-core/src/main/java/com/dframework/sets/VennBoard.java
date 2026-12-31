package com.dframework.sets;

import com.dframework.learning.Exercise;
import com.dframework.learning.Practice.Verdict;
import com.dframework.relativity.Pen;
import com.dframework.relativity.Pen.Ink;
import com.dframework.sets.Shapes.Box;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Part 2: people in rings that cross, and a name for whatever is coloured. */
public final class VennBoard extends Board {

    private static final List<String> PEOPLE = List.of(WORDS.say("people").split(", "));
    /** Where everyone starts: 1 for tea, 2 for coffee and 4 for cake, added up. */
    private static final int[] START = {1, 2, 7, 3, 0, 5};
    /** Other ways to write some of them, which are worth knowing. */
    private static final List<String> ALSO = List.of("A′ ∩ B′", "A′ ∪ B′", "A ∩ B′", "B ∩ A′", "(A ∪ B) ∖ (A ∩ B)", "A′ ∩ B′ ∩ C′", "A′ ∪ B′ ∪ C′",
            "(A ∩ B) ∪ (A ∩ C)", "(A ∪ B) ∩ (A ∪ C)");

    private int circles = 2;
    private int colours;
    private final int[] where = START.clone();
    private int chosen;
    /** The part that the keys are at, or -1 until they're used. */
    private int at = -1;

    private int held = -1;
    private boolean moved;
    private double heldX;
    private double heldY;
    private double pressedX;
    private double pressedY;
    private Shape shape;
    private Box[] boxes = new Box[0];

    VennBoard() {
        super(2);
        reset();
    }

    @Override
    void arrange(String setup) {
        circles = 2;
        colours = 0;
        chosen = 0;
        at = -1;
        held = -1;
        for (String each : setup.split("\\|")) {
            String[] words = each.strip().split(" ", 2);
            switch (words[0]) {
                case "circles" -> circles = Integer.parseInt(words[1].strip());
                case "colour" -> colours = Venn.read(words[1], circles);
                default -> throw new IllegalArgumentException(setup);
            }
        }
        settle();
    }

    private void settle() {
        for (int i = 0; i < where.length; i++) {
            where[i] = START[i] & Venn.parts(circles) - 1;
        }
    }

    public int colours() {
        return colours;
    }

    public int circles() {
        return circles;
    }

    int where(int person) {
        return where[person];
    }

    void colour(int part) {
        colours ^= 1 << part;
        changed();
    }

    void put(int person, int part) {
        chosen = person;
        if (where[person] != part) {
            where[person] = part;
            changed();
        }
    }

    @Override
    Verdict judge(Exercise exercise) {
        int given;
        String wanted;
        if (exercise.kind().equals("put")) {
            String[] who = exercise.wanted().split(" ", 2);
            given = 1 << where[PEOPLE.indexOf(who[0])];
            wanted = who[1];
        } else {
            given = colours;
            wanted = exercise.wanted();
        }
        if (given == Venn.read(wanted, circles)) {
            return Verdict.RIGHT;
        }
        // The names of wrong answers are for what was coloured, whatever the person would have called it.
        return Verdict.wrong(exercise.wrong().entrySet().stream().filter(each -> Venn.read(each.getKey(), circles) == given)
                .map(Map.Entry::getValue).findFirst().orElse(""));
    }

    @Override
    public List<Command> commands() {
        return commands(practice().now().isEmpty());
    }

    @Override
    public List<List<String>> everyCommands() {
        return List.of(commands(true).stream().map(Command::label).toList());
    }

    /** An exercise only makes sense with the rings it starts with, so they can't be changed until it's closed. */
    private List<Command> commands(boolean rings) {
        List<Command> commands = new ArrayList<>();
        for (int many = 2; rings && many <= 3; many++) {
            int chosenRings = many;
            commands.add(new Command(WORDS.say(many == 2 ? "two" : "three"), WORDS.say("rings help"), circles == many, () -> {
                circles = chosenRings;
                colours = 0;
                at = -1;
                settle();
                changed();
            }));
        }
        for (String name : List.of("A ∩ B", "A ∪ B", "A ∖ B", "A′")) {
            commands.add(new Command(name, WORDS.say("colour help", name), colours == Venn.read(name, circles), () -> {
                colours = Venn.read(name, circles);
                changed();
            }));
        }
        commands.add(new Command(WORDS.say("clear"), WORDS.say("clear help"), false, () -> {
            colours = 0;
            changed();
        }));
        return commands;
    }

    // ---- in words ---------------------------------------------------------------------------

    /** Such as "likes tea, but not coffee". */
    String say(Venn.Term term) {
        String likes = things(term.in(), " and ");
        String not = things(term.about() & ~term.in(), " or ");
        return not.isEmpty() ? WORDS.say("likes", likes) : likes.isEmpty() ? WORDS.say("likes not", not) : WORDS.say("likes but", likes, not);
    }

    private String things(int which, String last) {
        List<String> things = new ArrayList<>();
        for (int i = 0; i < circles; i++) {
            if ((which >> i & 1) == 1) {
                things.add(WORDS.say("thing " + i));
            }
        }
        int but = things.size() - 1;
        return but < 1 ? String.join("", things) : String.join(", ", things.subList(0, but)) + last + things.get(but);
    }

    @Override
    List<Line> lines() {
        List<Line> lines = new ArrayList<>();
        String name = Venn.name(colours, circles).text();
        if (colours == 0) {
            lines.add(new Line(WORDS.say("nothing coloured"), true));
        } else {
            lines.add(new Line(name, true));
            List<Venn.Term> terms = Venn.terms(colours, circles);
            if (colours == Venn.all(circles)) {
                lines.add(new Line(WORDS.say("everything coloured"), false));
            } else if (terms.size() == 1) {
                lines.add(new Line(WORDS.say("coloured one", say(terms.get(0))), false));
            } else {
                lines.add(new Line(WORDS.say("coloured many") + "\n" + String.join("\n", terms.stream().map(each -> "• " + say(each)).toList()), false));
            }
            ALSO.stream().filter(each -> (circles == 3 || !each.contains("C")) && !each.equals(name) && Venn.read(each, circles) == colours).findFirst()
                    .ifPresent(each -> lines.add(new Line(WORDS.say("same as", each), false)));
            List<String> inside = new ArrayList<>();
            for (int i = 0; i < where.length; i++) {
                if ((colours >> where[i] & 1) == 1) {
                    inside.add(PEOPLE.get(i));
                }
            }
            lines.add(new Line(WORDS.say("in it", inside.isEmpty() ? WORDS.say("no one") : String.join(", ", inside)), false));
        }
        lines.add(new Line(WORDS.say("person", PEOPLE.get(chosen), say(new Venn.Term(where[chosen], Venn.parts(circles) - 1))), false));
        return lines;
    }

    // ---- where everything is ----------------------------------------------------------------

    /** The rings and the box, at one size, and where names go in each part. */
    static final class Shape {

        final double width;
        final double height;
        final double line;
        final double tokenWidth;
        final double tokenHeight;
        final double[] cx;
        final double[] cy;
        final double radius;
        private final List<Box> labels;
        private final Map<Integer, List<Box>> slots = new HashMap<>();

        Shape(Pen pen, double width, double height, int circles) {
            this.width = width;
            this.height = height;
            line = pen.lineHeight();
            tokenWidth = PEOPLE.stream().mapToDouble(each -> pen.textWidth(each, true)).max().orElse(0) + line * 0.6;
            tokenHeight = line * 1.15;
            double top = line + 4;
            if (circles == 2) {
                radius = Math.min((height - top - 8) / 2, width * 0.27);
                double middle = top + (height - top) / 2;
                cx = new double[] {width / 2 - radius * 0.56, width / 2 + radius * 0.56};
                cy = new double[] {middle, middle};
            } else {
                radius = Math.min((height - 8) / 3, width * 0.23);
                double above = 4 + radius;
                cx = new double[] {width / 2 - radius * 0.58, width / 2 + radius * 0.58, width / 2};
                cy = new double[] {above, above, above + radius};
            }
            labels = new ArrayList<>();
            for (int i = 0; i < circles; i++) {
                double wide = pen.textWidth(label(i), true) + 8;
                labels.add(i == 2 ? new Box(width - wide - 6, height - line - 6, wide, line) : new Box(i == 0 ? 6 : width - wide - 6, 5, wide, line));
            }
            double wide = pen.textWidth(WORDS.say("everyone"), false) + 8;
            labels.add(new Box(6, height - line - 6, wide, line));
        }

        static String label(int circle) {
            return WORDS.say("ring", (char) ('A' + circle), WORDS.say("thing " + circle));
        }

        /** Which part a point is in. */
        int part(double x, double y) {
            int part = 0;
            for (int i = 0; i < cx.length; i++) {
                if (Math.hypot(x - cx[i], y - cy[i]) < radius) {
                    part |= 1 << i;
                }
            }
            return part;
        }

        private boolean fits(Box box, int part, double inset) {
            if (box.x() < 9 || box.y() < 9 || box.x() + box.width() > width - 9 || box.y() + box.height() > height - 9 || labels.stream().anyMatch(each -> each.meets(box, 2))) {
                return false;
            }
            for (int i = 0; i <= 4; i++) {
                double x = box.x() + inset + (box.width() - 2 * inset) * i / 4;
                if (part(x, box.y() + inset / 2) != part || part(x, box.y() + box.height() - inset / 2) != part) {
                    return false;
                }
            }
            return true;
        }

        /** Places for this many people in a part: inside it and apart if there's room, and closer together if there isn't. */
        List<Box> slots(int part, int many) {
            return slots.computeIfAbsent(part * 10 + many, key -> findSlots(part, many));
        }

        private List<Box> findSlots(int part, int many) {
            List<Box> best = List.of();
            for (double gap : new double[] {5, 1, -tokenHeight * 0.3, -tokenHeight * 0.6}) {
                for (double inset : new double[] {-3, tokenHeight * 0.3, tokenHeight * 0.7}) {
                    List<Box> usable = new ArrayList<>();
                    for (double y = 4; y + tokenHeight < height; y += 3) {
                        for (double x = 4; x + tokenWidth < width; x += 3) {
                            Box box = new Box(x, y, tokenWidth, tokenHeight);
                            if (fits(box, part, inset)) {
                                usable.add(box);
                            }
                        }
                    }
                    if (usable.isEmpty()) {
                        continue;
                    }
                    // From the middle of the part, except outside the rings, where the corners have the most room.
                    double mx = part == 0 ? 0 : usable.stream().mapToDouble(Box::x).average().orElse(0);
                    double my = part == 0 ? height / 2 : usable.stream().mapToDouble(Box::y).average().orElse(0);
                    for (boolean packed : new boolean[] {false, true}) {
                        List<Box> order = new ArrayList<>(usable);
                        if (!packed) {
                            order.sort(Comparator.comparingDouble(each -> Math.hypot(each.x() - mx, each.y() - my)));
                        }
                        List<Box> found = new ArrayList<>();
                        for (Box box : order) {
                            if (found.size() < many && found.stream().noneMatch(each -> each.meets(box, gap))) {
                                found.add(box);
                            }
                        }
                        if (found.size() > best.size()) {
                            best = found;
                        }
                        if (best.size() == many) {
                            return best;
                        }
                    }
                }
            }
            return best;
        }
    }

    // ---- the picture ------------------------------------------------------------------------

    @Override
    public void paint(Pen pen, double width, double height) {
        if (shape == null || shape.width != width || shape.height != height || shape.cx.length != circles || shape.line != pen.lineHeight()) {
            shape = new Shape(pen, width, height, circles);
        }
        boxes = new Box[PEOPLE.size()];
        int[] used = new int[Venn.parts(circles)];
        int[] many = new int[Venn.parts(circles)];
        Arrays.stream(where).forEach(part -> many[part]++);
        for (int i = 0; i < boxes.length; i++) {
            List<Box> slots = shape.slots(where[i], many[where[i]]);
            if (slots.isEmpty()) {
                slots = List.of(new Box(0, 0, shape.tokenWidth, shape.tokenHeight));
            }
            boxes[i] = slots.get(Math.min(used[where[i]]++, slots.size() - 1));
        }

        List<Box> clear = Arrays.asList(boxes);
        pen.ink(Ink.ACCENT);
        hatch(pen);
        pen.ink(Ink.TEXT);
        pen.polyline(new double[] {2, width - 2, width - 2, 2, 2}, new double[] {2, 2, height - 2, height - 2, 2}, 2);
        // Each ring has its own kind of line, so they can be told apart without colour.
        Shapes.ring(pen, shape.cx[0], shape.cy[0], shape.radius, 1, 0, clear);
        Shapes.ring(pen, shape.cx[1], shape.cy[1], shape.radius, 12, 6, clear);
        if (circles == 3) {
            Shapes.ring(pen, shape.cx[2], shape.cy[2], shape.radius, 2, 4, clear);
        }
        for (int i = 0; i < circles; i++) {
            Box label = shape.labels.get(i);
            pen.text(Shape.label(i), label.x() + 4, label.y() + pen.ascent(), true);
        }
        Box everyone = shape.labels.get(circles);
        pen.text(WORDS.say("everyone"), everyone.x() + 4, everyone.y() + pen.ascent(), false);

        if (focused() && at >= 0 && !shape.slots(at, 1).isEmpty()) {
            Box here = shape.slots(at, 1).get(0);
            pen.ink(Ink.TEXT);
            pen.polyline(new double[] {here.x() - 4, here.x() + here.width() + 4, here.x() + here.width() + 4, here.x() - 4, here.x() - 4},
                    new double[] {here.y() - 4, here.y() - 4, here.y() + here.height() + 4, here.y() + here.height() + 4, here.y() - 4}, 2);
        }
        for (int i = 0; i < boxes.length; i++) {
            if (!(i == held && moved)) {
                Shapes.token(pen, boxes[i], PEOPLE.get(i), i == chosen);
            }
        }
        if (held >= 0 && moved) {
            Shapes.token(pen, Shapes.under(heldX, heldY, shape.tokenWidth, shape.tokenHeight, width, height), PEOPLE.get(held), true);
        }
    }

    /** Slanting lines across whatever is coloured, which stop at the rings and go round the names. */
    private void hatch(Pen pen) {
        if (colours == 0) {
            return;
        }
        List<Box> clear = new ArrayList<>(shape.labels);
        clear.addAll(Arrays.asList(boxes));
        double low = 3;
        for (double sum = 9; sum < shape.width + shape.height; sum += 9) {
            double from = Math.max(low, sum - shape.height + low);
            double to = Math.min(shape.width - low, sum - low);
            if (from >= to) {
                continue;
            }
            List<Double> cuts = new ArrayList<>(List.of(from, to));
            for (int i = 0; i < circles; i++) {
                // Where x + y = sum meets the ring.
                double u = (sum + shape.cx[i] - shape.cy[i]) / 2;
                double off = u - shape.cx[i];
                double half = shape.radius * shape.radius / 2 - off * off;
                if (half > 0) {
                    cuts.add(u - Math.sqrt(half));
                    cuts.add(u + Math.sqrt(half));
                }
            }
            for (Box box : clear) {
                cuts.addAll(List.of(box.x() - 2, box.x() + box.width() + 2, sum - box.y() + 2, sum - box.y() - box.height() - 2));
            }
            List<Double> inside = cuts.stream().filter(x -> x >= from && x <= to).sorted().toList();
            double start = Double.NaN;
            for (int i = 0; i + 1 < inside.size(); i++) {
                double x = (inside.get(i) + inside.get(i + 1)) / 2;
                double y = sum - x;
                boolean on = (colours >> shape.part(x, y) & 1) == 1
                        && clear.stream().noneMatch(box -> new Box(box.x() - 2, box.y() - 2, box.width() + 4, box.height() + 4).has(x, y));
                if (on && Double.isNaN(start)) {
                    start = inside.get(i);
                }
                boolean last = i + 2 == inside.size();
                if (!Double.isNaN(start) && (!on || last)) {
                    double end = on ? inside.get(i + 1) : inside.get(i);
                    if (end - start > 0.5) {
                        pen.line(start, sum - start, end, sum - end, 2.5, false);
                    }
                    start = Double.NaN;
                }
            }
        }
    }

    @Override
    public void press(double x, double y) {
        held = -1;
        moved = false;
        pressedX = x;
        pressedY = y;
        for (int i = boxes.length - 1; i >= 0; i--) {
            if (boxes[i].has(x, y)) {
                held = i;
                chosen = i;
                return;
            }
        }
    }

    @Override
    public void drag(double x, double y) {
        moved |= Math.hypot(x - pressedX, y - pressedY) > 5;
        heldX = x;
        heldY = y;
    }

    @Override
    public void release(double x, double y) {
        if (shape != null) {
            if (held >= 0 && moved) {
                put(held, shape.part(x, y));
            } else if (held < 0 && shape.part(x, y) == shape.part(pressedX, pressedY)) {
                colour(shape.part(x, y));
            }
        }
        held = -1;
        moved = false;
    }

    @Override
    public void key(Key key) {
        int parts = Venn.parts(circles);
        switch (key) {
            case LEFT -> chosen = (chosen + PEOPLE.size() - 1) % PEOPLE.size();
            case RIGHT -> chosen = (chosen + 1) % PEOPLE.size();
            case DOWN -> at = (at + 1) % parts;
            case UP -> at = at <= 0 ? parts - 1 : at - 1;
            case MOVE -> {
                at = at < 0 ? (where[chosen] + 1) % parts : at;
                put(chosen, at);
            }
            case COLOUR -> {
                at = Math.max(at, 0);
                colour(at);
            }
        }
    }

    // ---- for the tests

    Shape shape() {
        return shape;
    }

    Box box(int person) {
        return boxes[person];
    }
}
