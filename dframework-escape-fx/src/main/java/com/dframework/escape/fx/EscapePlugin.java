package com.dframework.escape.fx;

import java.net.URL;

import javafx.scene.Node;

import com.dframework.escape.EscapeInfo;
import com.dframework.fx.plugin.FxPlugin;
import com.dframework.fx.plugin.FxPluginContext;

/** Escape Velocity, for JavaFX: a visual tutorial under Tutorials on the Outlook bar, after Special Relativity. */
public final class EscapePlugin implements FxPlugin {

    private EscapeView view;

    @Override
    public String id() {
        return EscapeInfo.ID;
    }

    @Override
    public String name() {
        return EscapeInfo.NAME;
    }

    @Override
    public String description() {
        return EscapeInfo.DESCRIPTION;
    }

    @Override
    public String category() {
        return EscapeInfo.CATEGORY;
    }

    @Override
    public int order() {
        return EscapeInfo.ORDER;
    }

    @Override
    public URL iconUrl() {
        return EscapeInfo.iconUrl();
    }

    @Override
    public String iconId() {
        return EscapeInfo.ICON_ID;
    }

    @Override
    public Node createView(FxPluginContext context) {
        view = new EscapeView();
        context.addCommand(EscapeInfo.NAME, "Set to Escape Velocity", view::toEscapeVelocity);
        context.addCommand(EscapeInfo.NAME, "How Escape Velocity Works", view::showBackground);
        return view;
    }

    @Override
    public void dispose() {
        if (view != null) {
            view.dispose();
        }
    }
}
