package com.dframework.learning.swing;

import com.dframework.learning.Lesson;
import com.dframework.learning.LessonInfo;
import com.dframework.learning.SharedIdeas;
import com.dframework.swing.plugin.DPlugin;
import com.dframework.swing.plugin.PluginContext;
import java.net.URL;
import java.util.Map;
import javax.swing.JComponent;

/**
 * A lesson's Cartridge, for Swing, under Learning System on the Outlook bar. A lesson extends it with only its own {@link LessonInfo}.
 *
 * <p>It understands a request with {@code part}, a number from 1, to show that part.
 */
public abstract class LessonPlugin implements DPlugin {

    private final LessonInfo info;
    private LessonView view;

    protected LessonPlugin(LessonInfo info) {
        this.info = info;
    }

    @Override
    public final String id() {
        return info.id();
    }

    @Override
    public final String name() {
        return info.name();
    }

    @Override
    public final String description() {
        return info.description();
    }

    @Override
    public final String category() {
        return Lesson.GROUP;
    }

    @Override
    public final int order() {
        return info.lesson().order();
    }

    @Override
    public final URL iconUrl() {
        return info.iconUrl();
    }

    @Override
    public final String iconId() {
        return info.iconId();
    }

    @Override
    public final JComponent createView(PluginContext context) {
        view = new LessonView(info, context);
        context.addCommand(name(), "Next Part of " + name(), view::nextPart);
        context.addCommand(name(), "Next Idea in " + name(), view::nextIdea);
        context.addCommand(name(), "Reset This Part of " + name(), view::reset);
        context.addCommand(name(), info.words().say("background command"), view::showBackground);
        return view;
    }

    @Override
    public final void onShow() {
        view.shown();
    }

    @Override
    public final boolean onRequest(Map<String, String> request) {
        return request.containsKey(SharedIdeas.PART) && view.goTo(request.get(SharedIdeas.PART));
    }

    @Override
    public final void dispose() {
        if (view != null) {
            view.closeBackground();
        }
    }
}
