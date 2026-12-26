package com.dframework.gravity.fx;

import java.net.URL;

import javafx.scene.Node;

import com.dframework.gravity.GravityInfo;
import com.dframework.fx.plugin.FxPlugin;
import com.dframework.fx.plugin.FxPluginContext;

/** General Relativity, for JavaFX: a visual tutorial under Tutorials on the Outlook bar, after Orbits. */
public final class GravityPlugin implements FxPlugin {

    private GravityView view;

    @Override
    public String id() {
        return GravityInfo.ID;
    }

    @Override
    public String name() {
        return GravityInfo.NAME;
    }

    @Override
    public String description() {
        return GravityInfo.DESCRIPTION;
    }

    @Override
    public String category() {
        return GravityInfo.CATEGORY;
    }

    @Override
    public int order() {
        return GravityInfo.ORDER;
    }

    @Override
    public URL iconUrl() {
        return GravityInfo.iconUrl();
    }

    @Override
    public String iconId() {
        return GravityInfo.ICON_ID;
    }

    @Override
    public Node createView(FxPluginContext context) {
        view = new GravityView();
        context.addCommand(GravityInfo.NAME, "Next Part of General Relativity", view::nextPart);
        context.addCommand(GravityInfo.NAME, "Set Starlight to the Sun's Edge", view::toSunsEdge);
        context.addCommand(GravityInfo.NAME, "Set Clock to Satellite Navigation's Height", view::toSatnavHeight);
        context.addCommand(GravityInfo.NAME, "How General Relativity Works", view::showBackground);
        return view;
    }

    @Override
    public void dispose() {
        if (view != null) {
            view.dispose();
        }
    }
}
