package com.dframework.sets;

import com.dframework.learning.LessonBoard.Command;
import com.dframework.learning.LessonBoard.Key;
import com.dframework.learning.LessonBoard.Line;
import com.dframework.learning.Shapes;
import com.dframework.learning.Shapes.Box;
import com.dframework.relativity.Pen;
import com.dframework.sets.NumberMap.Kind;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/** Numbers to put where they belong on the map. The numbers, and why each belongs where it does, are in the lesson's words. */
final class Sorter {

    private final Runnable changed;
    private final List<Kind> kinds;
    private final List<String> numbers;
    private final boolean[] placed;
    private final NumberMap map = new NumberMap();
    private List<Box> tokens = List.of();
    private int number;
    /** The box that's chosen, and the one that the number was last put in wrongly. */
    private Kind chosen;
    private Kind tried;

    private boolean held;
    private boolean moved;
    private double heldX;
    private double heldY;
    private double pressedX;
    private double pressedY;

    Sorter(Runnable changed, int part, Kind... kinds) {
        this.changed = changed;
        this.kinds = List.of(kinds);
        numbers = List.of(Board.WORDS.say("sort " + part).split(", "));
        placed = new boolean[numbers.size()];
    }

    /** The smallest of these sets that a number is in. */
    static Kind home(String number, List<Kind> kinds) {
        Kind smallest = Kind.valueOf(Board.WORDS.say("home of " + number).toUpperCase(Locale.ROOT));
        return kinds.stream().filter(each -> each.ordinal() >= smallest.ordinal()).findFirst().orElseThrow();
    }

    List<String> numbers() {
        return numbers;
    }

    List<Kind> kinds() {
        return kinds;
    }

    void reset() {
        Arrays.fill(placed, false);
        number = 0;
        chosen = null;
        tried = null;
        held = false;
    }

    void choose(String name) {
        number = numbers.indexOf(name);
        if (number < 0) {
            throw new IllegalArgumentException(name);
        }
        tried = null;
    }

    private void choose(int which) {
        number = Math.floorMod(which, numbers.size());
        tried = null;
    }

    void point(Kind kind) {
        chosen = kind;
    }

    boolean placed(String name) {
        return placed[numbers.indexOf(name)];
    }

    /** Puts the number in a box. It only stays if that's the smallest set it's in. */
    void put(Kind kind) {
        if (kind == null) {
            return;
        }
        boolean right = kind == home(numbers.get(number), kinds);
        placed[number] = right;
        tried = right ? null : kind;
        chosen = null;
        changed.run();
    }

    List<Command> commands() {
        return List.of(new Command(Board.WORDS.say("another"), Board.WORDS.say("another help"), false, () -> choose(number + 1)),
                new Command(Board.WORDS.say("put"), Board.WORDS.say("put help"), false, () -> put(chosen)));
    }

    List<Line> lines() {
        List<Line> lines = new ArrayList<>();
        String name = numbers.get(number);
        Kind home = home(name, kinds);
        if (placed[number]) {
            lines.add(new Line(name + ": " + Board.WORDS.say("one of " + home.key()), true));
            lines.add(new Line(Board.WORDS.say("because " + name), false));
        } else {
            lines.add(new Line(Board.WORDS.say("where", name), true));
            lines.add(new Line(tried == null ? Board.WORDS.say("where help")
                    : Board.WORDS.say(tried.ordinal() < home.ordinal() ? "not there" : "smaller", name, Board.WORDS.say("the " + tried.key())), false));
        }
        if (chosen != null) {
            lines.add(new Line(Board.WORDS.say("about " + chosen.key(), chosen.sign), false));
        }
        int done = 0;
        for (boolean each : placed) {
            done += each ? 1 : 0;
        }
        lines.add(new Line(Board.WORDS.say("sorted", done, numbers.size()), false));
        return lines;
    }

    void paint(Pen pen, double width, double height) {
        double high = pen.lineHeight() * 1.2;
        List<Box> boxes = new ArrayList<>();
        double x = 2;
        double y = 2;
        for (String each : numbers) {
            double wide = pen.textWidth(each, true) + high * 0.8;
            if (x + wide > width - 2) {
                x = 2;
                y += high + 5;
            }
            boxes.add(new Box(x, y, wide, high));
            x += wide + 7;
        }
        tokens = boxes;
        double top = y + high + 8;
        map.draw(pen, new Box(1, top, width - 2, height - top - 2), kinds, placed[number] ? home(numbers.get(number), kinds) : null, numbers.get(number), chosen);
        for (int i = 0; i < tokens.size(); i++) {
            Box box = tokens.get(i);
            if (i == number && held && moved) {
                box = Shapes.under(heldX, heldY, box.width(), box.height(), width, height);
            }
            Shapes.token(pen, box, numbers.get(i), i == number);
        }
    }

    void press(double x, double y) {
        held = false;
        for (int i = 0; i < tokens.size(); i++) {
            if (tokens.get(i).has(x, y)) {
                choose(i);
                held = true;
                moved = false;
                pressedX = x;
                pressedY = y;
                return;
            }
        }
        Kind kind = map.at(x, y);
        chosen = kind == chosen ? null : kind;
    }

    void drag(double x, double y) {
        if (held) {
            moved |= Math.hypot(x - pressedX, y - pressedY) > 4;
            heldX = x;
            heldY = y;
        }
    }

    void release(double x, double y) {
        if (held && moved) {
            put(map.at(x, y));
        }
        held = false;
    }

    void key(Key key) {
        switch (key) {
            case LEFT -> choose(number - 1);
            case RIGHT -> choose(number + 1);
            case UP, DOWN -> {
                int at = chosen == null ? -1 : kinds.indexOf(chosen);
                chosen = kinds.get(at < 0 ? 0 : Math.floorMod(at + (key == Key.UP ? 1 : -1), kinds.size()));
            }
            default -> put(chosen);
        }
    }

    // ---- for the tests

    double[] token(String name) {
        Box box = tokens.get(numbers.indexOf(name));
        return new double[] {box.x() + box.width() / 2, box.y() + box.height() / 2};
    }

    Kind at(double x, double y) {
        return map.at(x, y);
    }
}
