package com.dframework.sets.fx;

import java.net.URL;

import javafx.scene.Node;

import com.dframework.sets.SetsInfo;
import com.dframework.fx.plugin.FxPlugin;
import com.dframework.fx.plugin.FxPluginContext;

/** Sets and Numbers, for JavaFX: the first mathematics lesson, under Learning System on the Outlook bar. */
public final class SetsPlugin implements FxPlugin {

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
    public Node createView(FxPluginContext context) {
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
            view.dispose();
        }
    }
}
