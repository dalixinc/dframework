package com.dframework.sets;

import com.dframework.learning.Exercise;
import com.dframework.learning.LessonFile;
import com.dframework.learning.Practice.Verdict;
import com.dframework.learning.ViewsBoard;
import com.dframework.relativity.Pen;
import java.util.List;
import java.util.Locale;

/** A part with a few views of its idea. If one of them is the map, it has numbers to sort. */
abstract class ViewBoard extends ViewsBoard {

    static final LessonFile WORDS = Board.WORDS;
    private static final String MAP = "map";

    private Sorter sorter;

    ViewBoard(int part, String... views) {
        super(WORDS, part, views);
    }

    final void sorts(NumberMap.Kind... kinds) {
        sorter = new Sorter(this::changed, part(), kinds);
    }

    final Sorter sorter() {
        return sorter;
    }

    private boolean sorting() {
        return sorter != null && view().equals(MAP);
    }

    @Override
    protected final void arrange(String setup) {
        if (sorter != null) {
            sorter.reset();
        }
        super.arrange(setup);
    }

    @Override
    protected final void set(String what, String[] with) {
        if (what.equals("number") && sorter != null) {
            sorter.choose(String.join(" ", with));
        } else if (what.equals(MAP) && sorter != null) {
            sorter.point(NumberMap.Kind.valueOf(with[0].toUpperCase(Locale.ROOT)));
        } else {
            setOwn(what, with);
        }
    }

    /** One piece of a setup that isn't about the view or the map. */
    abstract void setOwn(String what, String[] with);

    @Override
    protected final Verdict judge(Exercise exercise) {
        return exercise.kind().equals("sort") ? verdict(sorter.placed(exercise.wanted()), "") : super.judge(exercise);
    }

    @Override
    protected final List<Command> more() {
        return sorting() ? sorter.commands() : moreOwn();
    }

    /** The buttons for a view that isn't the map. */
    abstract List<Command> moreOwn();

    @Override
    protected final List<Line> lines() {
        return sorting() ? sorter.lines() : super.lines();
    }

    @Override
    public final void paint(Pen pen, double width, double height) {
        if (sorting()) {
            sorter.paint(pen, width, height);
        } else {
            super.paint(pen, width, height);
        }
    }

    @Override
    public final void press(double x, double y) {
        if (sorting()) {
            sorter.press(x, y);
        } else {
            super.press(x, y);
        }
    }

    @Override
    public final void drag(double x, double y) {
        if (sorting()) {
            sorter.drag(x, y);
        } else {
            super.drag(x, y);
        }
    }

    @Override
    public final void release(double x, double y) {
        if (sorting()) {
            sorter.release(x, y);
        } else {
            super.release(x, y);
        }
    }

    @Override
    protected final void tapped(Key key) {
        if (sorting()) {
            sorter.key(key);
        } else {
            super.tapped(key);
        }
    }
}
