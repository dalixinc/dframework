package com.dframework.sets;

import com.dframework.learning.Exercise;
import com.dframework.learning.Practice.Verdict;
import com.dframework.learning.Shapes;
import com.dframework.learning.Shapes.Box;
import com.dframework.relativity.Pen;
import com.dframework.relativity.Pen.Ink;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Part 1: fruit that goes in and out of a set. */
public final class SetBoard extends Board {

    private static final List<String> FRUIT = List.of(WORDS.say("fruits").split(", "));

    /** Which fruit are in, in the order they went in. */
    private final List<Integer> in = new ArrayList<>();
    /** The other set, or null if this idea doesn't have one. */
    private Set<String> b;
    private int chosen;
    /** How many places round the list has been turned, to write it in another order. */
    private int turned;

    private int held = -1;
    private boolean moved;
    private double heldX;
    private double heldY;
    private double pressedX;
    private double pressedY;
    private Box[] boxes = new Box[0];
    private double cx;
    private double cy;
    private double radius;

    SetBoard() {
        super(1);
        reset();
    }

    @Override
    protected void arrange(String setup) {
        in.clear();
        b = null;
        chosen = 0;
        turned = 0;
        held = -1;
        for (String each : setup.split("\\|")) {
            List<String> words = new ArrayList<>(Arrays.asList(each.strip().split(" +")));
            String what = words.remove(0);
            switch (what) {
                case "in" -> words.forEach(name -> in.add(which(name)));
                case "b" -> b = new LinkedHashSet<>(words);
                case "choose" -> chosen = which(words.get(0));
                default -> throw new IllegalArgumentException(setup);
            }
        }
    }

    /** Which fruit this is. The second apple is apple2. */
    private static int which(String name) {
        int at = name.equals("apple2") ? FRUIT.lastIndexOf("apple") : FRUIT.indexOf(name);
        if (at < 0) {
            throw new IllegalArgumentException(name);
        }
        return at;
    }

    /** What's in A, each once. */
    public Set<String> members() {
        Set<String> names = new LinkedHashSet<>();
        in.forEach(each -> names.add(FRUIT.get(each)));
        return names;
    }

    /** Puts a fruit in, or takes it out. */
    void move(int fruit) {
        chosen = fruit;
        if (!in.remove((Integer) fruit)) {
            in.add(fruit);
        }
        turned = 0;
        changed();
    }

    @Override
    protected Verdict judge(Exercise exercise) {
        Set<String> members = members();
        boolean right = switch (exercise.kind()) {
            case "size" -> members.size() == Integer.parseInt(exercise.wanted());
            case "set" -> members.equals(exercise.wanted().isEmpty() ? Set.of() : Set.of(exercise.wanted().split(" ")));
            case "inside" -> b.containsAll(members) && members.size() == Integer.parseInt(exercise.wanted());
            default -> throw new IllegalArgumentException(exercise.answer());
        };
        if (right) {
            return Verdict.RIGHT;
        }
        return Verdict.wrong(in.size() > members.size() ? exercise.wrong().getOrDefault("repeat", "") : "");
    }

    @Override
    public List<Command> commands() {
        return List.of(new Command(WORDS.say("order"), WORDS.say("order help"), false, () -> turned = members().size() < 2 ? 0 : turned % (members().size() - 1) + 1),
                new Command(WORDS.say("empty"), WORDS.say("empty help"), false, () -> {
                    in.clear();
                    turned = 0;
                    changed();
                }));
    }

    static String written(Iterable<String> names) {
        String list = String.join(", ", names);
        return list.isEmpty() ? "{ }" : "{" + list + "}";
    }

    @Override
    protected List<Line> lines() {
        List<Line> lines = new ArrayList<>();
        Set<String> members = members();
        lines.add(new Line("A = " + written(members), true));
        lines.add(new Line(switch (members.size()) {
            case 0 -> WORDS.say("members none");
            case 1 -> WORDS.say("members one");
            default -> WORDS.say("members", members.size());
        }, false));
        if (in.size() > members.size()) {
            lines.add(new Line(WORDS.say("same repeats", written(in.stream().map(FRUIT::get).toList())), false));
        }
        if (turned > 0) {
            List<String> other = new ArrayList<>(members);
            java.util.Collections.rotate(other, turned);
            lines.add(new Line(WORDS.say("same order", written(other)), false));
        }
        String name = FRUIT.get(chosen);
        lines.add(new Line(WORDS.say(members.contains(name) ? "is in" : "not in", name), false));
        if (b != null) {
            lines.add(new Line("B = " + written(b), true));
            List<String> missing = b.stream().filter(each -> !members.contains(each)).toList();
            lines.add(new Line(!missing.isEmpty() ? WORDS.say("not subset", missing.get(0)) : WORDS.say(b.equals(members) ? "equal" : "subset"), false));
        }
        return lines;
    }

    // ---- the picture ------------------------------------------------------------------------

    @Override
    public void paint(Pen pen, double width, double height) {
        double line = pen.lineHeight();
        double tokenWidth = FRUIT.stream().mapToDouble(each -> pen.textWidth(each, true)).max().orElse(0) + line * 1.4;
        double tokenHeight = Math.min(line * 1.7, (height - line * 2) / 3 - 4);
        radius = Math.min(height / 2 - 4, width * 0.29);
        cx = width - radius - 4;
        cy = height / 2;

        pen.ink(Ink.MUTED);
        pen.text(WORDS.say("outside"), 2, pen.ascent(), false);
        pen.ink(Ink.TEXT);
        Shapes.ring(pen, cx, cy, radius, 1, 0, List.of());
        pen.text("A", cx - radius * 0.72 - pen.textWidth("A", true) - 8, cy - radius * 0.72, true);

        double trayWidth = width - 2 * radius - 24;
        double stepX = Math.min(tokenWidth + 10, Math.max(tokenWidth, trayWidth / 2));
        double stepY = Math.min(tokenHeight + 14, (height - line * 1.4) / 3);
        double trayY = line * 1.4;
        double ringStepX = Math.min(tokenWidth + 6, radius * 0.86);
        boxes = new Box[FRUIT.size()];
        for (int i = 0; i < boxes.length; i++) {
            int place = in.indexOf(i);
            double x = 2 + i % 2 * stepX;
            double y = trayY + i / 2 * stepY;
            if (place >= 0) {
                // Its place outside stays marked, so it's plain where it goes back to.
                pen.ink(Ink.GRID);
                pen.line(x + tokenWidth * 0.3, y + tokenHeight / 2, x + tokenWidth * 0.7, y + tokenHeight / 2, 2, true);
                x = cx - ringStepX / 2 + place % 2 * ringStepX - tokenWidth / 2;
                y = cy + (place / 2 - (Math.max(1, (in.size() + 1) / 2) - 1) / 2.0) * Math.min(stepY, radius * 0.55) - tokenHeight / 2;
                if (in.size() % 2 == 1 && place == in.size() - 1) {
                    x = cx - tokenWidth / 2;
                }
            }
            boxes[i] = new Box(x, y, tokenWidth, tokenHeight);
        }
        for (int i = 0; i < boxes.length; i++) {
            if (!(i == held && moved)) {
                Shapes.token(pen, boxes[i], FRUIT.get(i), i == chosen);
            }
        }
        if (held >= 0 && moved) {
            Shapes.token(pen, Shapes.under(heldX, heldY, tokenWidth, tokenHeight, width, height), FRUIT.get(held), true);
        }
    }

    @Override
    public void press(double x, double y) {
        held = -1;
        moved = false;
        for (int i = boxes.length - 1; i >= 0; i--) {
            if (boxes[i].has(x, y)) {
                held = i;
                chosen = i;
                pressedX = x;
                pressedY = y;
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
        if (held >= 0 && (!moved || in.contains(held) != Math.hypot(x - cx, y - cy) <= radius)) {
            move(held);
        }
        held = -1;
        moved = false;
    }

    @Override
    public void key(Key key) {
        switch (key) {
            case LEFT, UP -> chosen = (chosen + FRUIT.size() - 1) % FRUIT.size();
            case RIGHT, DOWN -> chosen = (chosen + 1) % FRUIT.size();
            default -> move(chosen);
        }
    }

    // ---- for the tests

    Box box(int fruit) {
        return boxes[fruit];
    }

    double[] ring() {
        return new double[] {cx, cy, radius};
    }
}
