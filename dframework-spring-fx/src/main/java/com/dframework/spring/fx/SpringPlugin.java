package com.dframework.spring.fx;

import java.net.URL;

import javafx.scene.Node;

import com.dframework.spring.SpringInfo;
import com.dframework.fx.plugin.FxPlugin;
import com.dframework.fx.plugin.FxPluginContext;

/** Spring and Spring Boot, for JavaFX: a visual tutorial under Tutorials on the Outlook bar, after Escape Velocity. */
public final class SpringPlugin implements FxPlugin {

    private SpringView view;

    @Override
    public String id() {
        return SpringInfo.ID;
    }

    @Override
    public String name() {
        return SpringInfo.NAME;
    }

    @Override
    public String description() {
        return SpringInfo.DESCRIPTION;
    }

    @Override
    public String category() {
        return SpringInfo.CATEGORY;
    }

    @Override
    public int order() {
        return SpringInfo.ORDER;
    }

    @Override
    public URL iconUrl() {
        return SpringInfo.iconUrl();
    }

    @Override
    public String iconId() {
        return SpringInfo.ICON_ID;
    }

    @Override
    public Node createView(FxPluginContext context) {
        view = new SpringView();
        context.addCommand(SpringInfo.NAME, "Next Step in the Spring Tutorial", view::next);
        context.addCommand(SpringInfo.NAME, "How Spring and Spring Boot Work", view::showBackground);
        return view;
    }

    @Override
    public void dispose() {
        if (view != null) {
            view.dispose();
        }
    }
}
