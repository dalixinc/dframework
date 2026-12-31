package com.dframework.sets;

import com.dframework.learning.Exercise;
import com.dframework.learning.Practice.Verdict;
import com.dframework.relativity.Pen;
import java.util.ArrayList;
import java.util.List;

/** A part with a few views of its idea to choose from. If one of them is the map, it has numbers to sort. */
abstract class ViewBoard extends Board {

    private static final String MAP = "map";

    private final int part;
    private final List<String> views;
    private Sorter sorter;
    private String view;

    ViewBoard(int part, String... views) {
        super(part);
        this.part = part;
        this.views = List.of(views);
        view = views[0];
    }

    final void sorts(NumberMap.Kind... kinds) {
        sorter = new Sorter(this, part, kinds);
    }

    final Sorter sorter() {
        return sorter;
    }

    final String view() {
        return view;
    }

    private boolean sorting() {
        return sorter != null && view.equals(MAP);
    }

    @Override
    final void arrange(String setup) {
        view = views.get(0);
        if (sorter != null) {
            sorter.reset();
        }
        start();
        for (String each : setup.split("\\|")) {
            String[] words = each.strip().split(" ", 2);
            if (words[0].equals("view") && views.contains(words[1])) {
                view = words[1];
            } else if (words[0].equals("number") && sorter != null) {
                sorter.choose(words[1]);
            } else if (words[0].equals("map") && sorter != null) {
                sorter.point(NumberMap.Kind.valueOf(words[1].toUpperCase(java.util.Locale.ROOT)));
            } else {
                set(words[0], words.length > 1 ? words[1].split(" ") : new String[0]);
            }
        }
    }

    /** Puts everything of this part's own back to how it starts. */
    abstract void start();

    /** One piece of a setup that isn't about the view or the map. */
    abstract void set(String what, String[] with);

    static int[] whole(String[] with) {
        return java.util.Arrays.stream(with).mapToInt(Integer::parseInt).toArray();
    }

    @Override
    final Verdict judge(Exercise exercise) {
        if (exercise.kind().equals("sort")) {
            return sorter.placed(exercise.wanted()) ? Verdict.RIGHT : Verdict.wrong("");
        }
        return judge(exercise.kind(), exercise.wanted().isEmpty() ? new String[0] : exercise.wanted().split(" "));
    }

    abstract Verdict judge(String kind, String[] wanted);

    static Verdict verdict(boolean right, String because) {
        return right ? Verdict.RIGHT : Verdict.wrong(because);
    }

    @Override
    public final String keys() {
        return keys(view);
    }

    private String keys(String which) {
        return WORDS.say("keys " + part + " " + which);
    }

    @Override
    public final List<String> everyKeys() {
        return views.stream().map(this::keys).toList();
    }

    @Override
    public final List<Command> commands() {
        List<Command> commands = new ArrayList<>();
        for (String each : views) {
            String name = "view " + part + " " + each;
            commands.add(new Command(WORDS.say(name), WORDS.say(name + " help"), view.equals(each), () -> look(each)));
        }
        commands.addAll(sorting() ? sorter.commands() : more());
        return commands;
    }

    private void look(String which) {
        view = which;
        changed();
    }

    /** The buttons for this view, after the ones that choose it. */
    abstract List<Command> more();

    static Command button(String name, Runnable run) {
        return new Command(WORDS.say(name), WORDS.say(name + " help"), false, run);
    }

    @Override
    public final List<List<String>> everyCommands() {
        String now = view;
        List<List<String>> every = new ArrayList<>();
        for (String each : views) {
            view = each;
            every.addAll(super.everyCommands());
        }
        view = now;
        return every;
    }

    @Override
    final List<Line> lines() {
        if (sorting()) {
            return sorter.lines();
        }
        List<Line> lines = new ArrayList<>();
        say(lines);
        return lines;
    }

    /** What's beside this view. */
    abstract void say(List<Line> lines);

    static Line strong(String text) {
        return new Line(text, true);
    }

    static Line plain(String name, Object... with) {
        return new Line(WORDS.say(name, with), false);
    }

    @Override
    public final void paint(Pen pen, double width, double height) {
        if (sorting()) {
            sorter.paint(pen, width, height);
        } else {
            draw(pen, width, height);
        }
    }

    abstract void draw(Pen pen, double width, double height);

    @Override
    public final void press(double x, double y) {
        if (sorting()) {
            sorter.press(x, y);
        } else {
            down(x, y);
        }
    }

    abstract void down(double x, double y);

    @Override
    public final void drag(double x, double y) {
        if (sorting()) {
            sorter.drag(x, y);
        } else {
            move(x, y);
        }
    }

    abstract void move(double x, double y);

    @Override
    public final void release(double x, double y) {
        if (sorting()) {
            sorter.release(x, y);
        } else {
            up();
        }
    }

    abstract void up();

    @Override
    public final void key(Key key) {
        if (key == Key.MOVE) {
            look(views.get((views.indexOf(view) + 1) % views.size()));
        } else if (sorting()) {
            sorter.key(key);
        } else {
            tap(key);
        }
    }

    /** A key other than the one that changes the view. */
    abstract void tap(Key key);
}
