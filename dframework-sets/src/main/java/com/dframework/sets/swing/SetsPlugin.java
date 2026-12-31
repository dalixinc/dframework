package com.dframework.sets.swing;

import java.net.URL;

import javax.swing.JComponent;

import com.dframework.sets.SetsInfo;
import com.dframework.swing.plugin.DPlugin;
import com.dframework.swing.plugin.PluginContext;

/** Sets and Numbers, for Swing: the first mathematics lesson, under Learning System on the Outlook bar. */
public final class SetsPlugin implements DPlugin {

    private SetsView view;

    @Override
    public String id() {
        return SetsInfo.ID;
    }

    @Override
    public String name() {
        return SetsInfo.NAME;
    }

    @Override
    public String description() {
        return SetsInfo.DESCRIPTION;
    }

    @Override
    public String category() {
        return SetsInfo.CATEGORY;
    }

    @Override
    public int order() {
        return SetsInfo.LESSON.order();
    }

    @Override
    public URL iconUrl() {
        return SetsInfo.iconUrl();
    }

    @Override
    public String iconId() {
        return SetsInfo.ICON_ID;
    }

    @Override
    public JComponent createView(PluginContext context) {
        view = new SetsView();
        context.addCommand(SetsInfo.NAME, "Next Part of Sets and Numbers", view::nextPart);
        context.addCommand(SetsInfo.NAME, "Next Idea in Sets and Numbers", view::nextIdea);
        context.addCommand(SetsInfo.NAME, "Reset This Part of Sets and Numbers", view::reset);
        context.addCommand(SetsInfo.NAME, "How Sets and Numbers Work", view::showBackground);
        return view;
    }

    @Override
    public void dispose() {
        if (view != null) {
            view.closeBackground();
        }
    }
}
