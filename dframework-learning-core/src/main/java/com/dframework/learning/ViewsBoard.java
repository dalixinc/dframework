package com.dframework.learning;

import com.dframework.learning.Practice.Verdict;
import com.dframework.relativity.Pen;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** A part with a few views of its idea to choose from, with a button for each. */
public abstract class ViewsBoard extends LessonBoard {

    private final LessonFile file;
    private final List<String> views;
    private String view;

    protected ViewsBoard(LessonFile file, int part, String... views) {
        super(file, part);
        this.file = file;
        this.views = List.of(views);
        view = views[0];
    }

    public final String view() {
        return view;
    }

    // ---- setting up, and answering ----------------------------------------------------------

    @Override
    protected void arrange(String setup) {
        view = views.get(0);
        start();
        for (String each : setup.split("\\|")) {
            String[] words = each.strip().split(" ", 2);
            if (words[0].equals("view") && views.contains(words[1])) {
                view = words[1];
            } else if (!words[0].isEmpty()) {
                set(words[0], words.length > 1 ? words[1].split(" ") : new String[0]);
            }
        }
    }

    /** Puts everything of this part's own back to how it starts. */
    protected abstract void start();

    /** One piece of a setup that isn't about the view. */
    protected abstract void set(String what, String[] with);

    protected static int[] whole(String[] with) {
        return Arrays.stream(with).mapToInt(Integer::parseInt).toArray();
    }

    @Override
    protected Verdict judge(Exercise exercise) {
        return judge(exercise.kind(), exercise.wanted().isEmpty() ? new String[0] : exercise.wanted().split(" "));
    }

    protected abstract Verdict judge(String kind, String[] wanted);

    protected static Verdict verdict(boolean right, String because) {
        return right ? Verdict.RIGHT : Verdict.wrong(because);
    }

    // ---- in words ---------------------------------------------------------------------------

    @Override
    public final String keys() {
        return keys(view);
    }

    private String keys(String which) {
        return file.say("keys " + part() + " " + which);
    }

    @Override
    public final List<String> everyKeys() {
        return views.stream().map(this::keys).toList();
    }

    @Override
    protected List<Line> lines() {
        List<Line> lines = new ArrayList<>();
        say(lines);
        return lines;
    }

    /** What's beside this view. */
    protected abstract void say(List<Line> lines);

    protected static Line strong(String text) {
        return new Line(text, true);
    }

    protected final Line plain(String name, Object... with) {
        return new Line(file.say(name, with), false);
    }

    // ---- the buttons ------------------------------------------------------------------------

    @Override
    public final List<Command> commands() {
        return commands(!keepsView());
    }

    private List<Command> commands(boolean choose) {
        List<Command> commands = new ArrayList<>();
        for (String each : views) {
            if (choose) {
                String name = "view " + part() + " " + each;
                commands.add(new Command(file.say(name), file.say(name + " help"), view.equals(each), () -> look(each)));
            }
        }
        commands.addAll(more());
        return commands;
    }

    /** Whether the view can't be changed just now, such as in an exercise that only makes sense in the one it starts with. */
    protected boolean keepsView() {
        return false;
    }

    private void look(String which) {
        view = which;
        changed();
    }

    /** The buttons for this view, after the ones that choose it. */
    protected abstract List<Command> more();

    protected final Command button(String name, Runnable run) {
        return new Command(file.say(name), file.say(name + " help"), false, run);
    }

    @Override
    public final List<List<String>> everyCommands() {
        String now = view;
        List<List<String>> every = new ArrayList<>();
        for (String each : views) {
            view = each;
            every.add(commands(true).stream().map(Command::label).toList());
        }
        view = now;
        return every;
    }

    // ---- the picture ------------------------------------------------------------------------

    @Override
    public void paint(Pen pen, double width, double height) {
        draw(pen, width, height);
    }

    protected abstract void draw(Pen pen, double width, double height);

    @Override
    public void press(double x, double y) {
        down(x, y);
    }

    protected abstract void down(double x, double y);

    @Override
    public void drag(double x, double y) {
        move(x, y);
    }

    protected abstract void move(double x, double y);

    @Override
    public void release(double x, double y) {
        up();
    }

    protected abstract void up();

    @Override
    public final void key(Key key) {
        if (key != Key.MOVE) {
            tapped(key);
        } else if (!keepsView()) {
            look(views.get((views.indexOf(view) + 1) % views.size()));
        }
    }

    /** Passes on a key other than the one that changes the view. */
    protected void tapped(Key key) {
        tap(key);
    }

    /** A key other than the one that changes the view. */
    protected abstract void tap(Key key);
}
