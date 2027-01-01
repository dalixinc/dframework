package com.dframework.sets;

import com.dframework.learning.Exercise;
import com.dframework.learning.Practice.Verdict;
import com.dframework.learning.Rings;
import com.dframework.learning.Shapes;
import com.dframework.learning.Shapes.Box;
import com.dframework.relativity.Pen;
import com.dframework.relativity.Pen.Ink;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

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
    private Rings shape;
    private Box[] boxes = new Box[0];

    VennBoard() {
        super(2);
        reset();
    }

    @Override
    protected void arrange(String setup) {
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
    protected Verdict judge(Exercise exercise) {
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
    protected List<Line> lines() {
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

    /** What a ring is called, in its corner. */
    private static String label(int circle) {
        return WORDS.say("ring", (char) ('A' + circle), WORDS.say("thing " + circle));
    }

    // ---- the picture ------------------------------------------------------------------------

    @Override
    public void paint(Pen pen, double width, double height) {
        List<String> names = IntStream.range(0, circles).mapToObj(VennBoard::label).toList();
        if (shape == null || !shape.fits(pen, width, height, circles)) {
            shape = new Rings(pen, width, height, names, WORDS.say("everyone"), PEOPLE);
        }
        boxes = shape.places(where);

        List<Box> clear = Arrays.asList(boxes);
        pen.ink(Ink.ACCENT);
        hatch(pen, width, height);
        shape.draw(pen, clear, names, WORDS.say("everyone"));
        if (focused() && at >= 0) {
            shape.mark(pen, at);
        }
        for (int i = 0; i < boxes.length; i++) {
            if (!(i == held && moved)) {
                Shapes.token(pen, boxes[i], PEOPLE.get(i), i == chosen);
            }
        }
        if (held >= 0 && moved) {
            Shapes.token(pen, shape.held(heldX, heldY), PEOPLE.get(held), true);
        }
    }

    /** Slanting lines across whatever is coloured, which stop at the rings and go round the names. */
    private void hatch(Pen pen, double width, double height) {
        if (colours == 0) {
            return;
        }
        List<Box> clear = new ArrayList<>(shape.labels());
        clear.addAll(Arrays.asList(boxes));
        double low = 3;
        for (double sum = 9; sum < width + height; sum += 9) {
            double from = Math.max(low, sum - height + low);
            double to = Math.min(width - low, sum - low);
            if (from >= to) {
                continue;
            }
            List<Double> cuts = new ArrayList<>(List.of(from, to));
            for (int i = 0; i < circles; i++) {
                // Where x + y = sum meets the ring.
                double u = (sum + shape.cx(i) - shape.cy(i)) / 2;
                double off = u - shape.cx(i);
                double half = shape.radius() * shape.radius() / 2 - off * off;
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

    Rings shape() {
        return shape;
    }

    Box box(int person) {
        return boxes[person];
    }
}
