package com.dframework.sets;

import com.dframework.learning.Answer;
import com.dframework.learning.Exercise;
import com.dframework.learning.Exercise.Level;
import com.dframework.learning.LessonFile;
import com.dframework.learning.Practice;
import com.dframework.learning.Practice.Verdict;
import com.dframework.relativity.Pen;
import com.dframework.relativity.RelativityBackground;
import java.util.ArrayList;
import java.util.List;

/**
 * One part of the lesson: where the person has got to, the picture they play with, and the exercises. The screens only show it, and
 * pass on what's pressed, so Swing and JavaFX can't differ.
 */
public abstract class Board {

    /** Every word of the lesson. */
    public static final LessonFile WORDS = LessonFile.parse(LessonFile.read(Board.class.getResourceAsStream("lesson.txt")));

    /** The keys that work in the picture. */
    public enum Key {
        LEFT, RIGHT, UP, DOWN, MOVE, COLOUR
    }

    /** A button for this part: what it says and does, and whether it's on. */
    public record Command(String label, String help, boolean on, Runnable run) {
    }

    /** What's shown above the picture: a heading, and what follows it. */
    public record Words(String title, String text) {
    }

    private final int part;
    private final int steps;
    private final Practice practice;
    private int step = 1;
    private boolean focused;

    Board(int part) {
        this.part = part;
        int count = 0;
        while (has("step " + part + "." + (count + 1))) {
            count++;
        }
        steps = count;
        practice = new Practice(WORDS.exercises(part));
    }

    /** The parts, in order. */
    public static List<Board> all() {
        return List.of(new SetBoard(), new VennBoard(), new CountBoard(), new FractionBoard(), new RealBoard(), new EquationBoard(), new PlaneBoard(),
                new InfinityBoard());
    }

    /** How it works. */
    public static List<RelativityBackground.Section> background() {
        return RelativityBackground.parse(LessonFile.read(Board.class.getResourceAsStream("background.txt")));
    }

    private static boolean has(String name) {
        try {
            WORDS.say(name);
            return true;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    // ---- where they are ---------------------------------------------------------------------

    public String title() {
        return WORDS.say("part " + part);
    }

    public int step() {
        return step;
    }

    public int steps() {
        return steps;
    }

    /** Such as "2 of 7". */
    public String stepText() {
        return WORDS.say("step of", step, steps);
    }

    public boolean canGoBack() {
        return step > 1 || practice.now().isPresent();
    }

    public boolean canGoOn() {
        return step < steps || practice.now().isPresent();
    }

    /** The idea before, or back to this one from an exercise. */
    public void back() {
        show(practice.now().isPresent() ? step : Math.max(1, step - 1));
    }

    /** The next idea, or back to this one from an exercise. */
    public void next() {
        show(practice.now().isPresent() ? step : Math.min(steps, step + 1));
    }

    /** Shows an idea, with its picture as it starts. */
    public void show(int which) {
        step = which;
        practice.stop();
        String setup = "step " + part + "." + step + " setup";
        arrange(has(setup) ? WORDS.say(setup) : "");
    }

    /** Puts everything in this part back to how it started. */
    public void reset() {
        show(1);
    }

    // ---- exercises --------------------------------------------------------------------------

    public Practice practice() {
        return practice;
    }

    public void pick(Level level) {
        arrange(practice.pick(level).setup());
    }

    public void check() {
        practice.now().ifPresent(exercise -> practice.check(
                exercise.typed() ? Answer.judge(exercise, practice.typed()) : judge(exercise)));
    }

    public Words words() {
        if (practice.now().isEmpty()) {
            return new Words(WORDS.say("step " + part + "." + step + " title"), WORDS.say("step " + part + "." + step));
        }
        Exercise now = practice.now().get();
        return new Words(now.ask(), practice.reply().isEmpty() ? trying(now, practice.count()) : practice.reply());
    }

    private static String trying(Exercise exercise, String count) {
        return WORDS.say(exercise.typed() ? "try number" : "try", exercise.level().label(), count);
    }

    /** Everything that could be shown above the picture, so a screen can leave room for the longest. */
    public List<Words> everyWords() {
        List<Words> every = new ArrayList<>();
        for (int i = 1; i <= steps; i++) {
            every.add(new Words(WORDS.say("step " + part + "." + i + " title"), WORDS.say("step " + part + "." + i)));
        }
        for (Exercise each : WORDS.exercises(part)) {
            every.add(new Words(each.ask(), trying(each, "3 of 3")));
            every.add(new Words(each.ask(), each.yes()));
            every.add(new Words(each.ask(), "Not yet. " + each.hint()));
            every.add(new Words(each.ask(), each.why()));
            each.wrong().values().forEach(wrong -> every.add(new Words(each.ask(), wrong + " " + each.why())));
        }
        return every;
    }

    /** The picture has changed. */
    final void changed() {
        practice.moved();
    }

    // ---- the picture ------------------------------------------------------------------------

    public void focus(boolean now) {
        focused = now;
    }

    final boolean focused() {
        return focused;
    }

    /** How to use the picture. */
    public String keys() {
        return WORDS.say("keys " + part);
    }

    /** Everything {@link #keys} could say, so a screen can leave room for the longest. */
    public List<String> everyKeys() {
        return List.of(keys());
    }

    /** Sets the picture up, such as {@code in apple pear | b apple plum}. */
    abstract void arrange(String setup);

    abstract Verdict judge(Exercise exercise);

    public abstract List<Command> commands();

    /** The labels of every set of buttons this part can have, so a screen can leave room for the longest. */
    public List<List<String>> everyCommands() {
        return List.of(commands().stream().map(Command::label).toList());
    }

    /** Draws the picture, and remembers where everything is, for {@link #press}. */
    public abstract void paint(Pen pen, double width, double height);

    /** What's beside the picture. */
    abstract List<Line> lines();

    /** A line beside the picture, and whether it matters most. */
    record Line(String text, boolean strong) {
    }

    /** Draws what's beside the picture, and says how tall it is. If it won't all fit, the last lines, which matter least, are left out. */
    public final double paintSide(Pen pen, double width, double height) {
        Shapes.Column column = new Shapes.Column(pen, width);
        List<Line> lines = lines();
        for (Line line : lines) {
            if (column.height() + column.needs(line.text(), line.strong()) > height && line != lines.get(0)) {
                break;
            }
            column.say(line.text(), Pen.Ink.TEXT, line.strong()).gap();
        }
        return column.height() - Shapes.GAP;
    }

    /** What's beside the picture, as one piece of text to be read aloud. */
    public final String describe() {
        return String.join(" ", lines().stream().map(Line::text).toList());
    }

    public abstract void press(double x, double y);

    public abstract void drag(double x, double y);

    public abstract void release(double x, double y);

    public abstract void key(Key key);
}
