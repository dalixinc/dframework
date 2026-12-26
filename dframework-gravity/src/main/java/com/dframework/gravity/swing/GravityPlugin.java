package com.dframework.gravity.swing;

import java.net.URL;

import javax.swing.JComponent;

import com.dframework.gravity.GravityInfo;
import com.dframework.swing.plugin.DPlugin;
import com.dframework.swing.plugin.PluginContext;

/** General Relativity, for Swing: a visual tutorial under Tutorials on the Outlook bar, after Orbits. */
public final class GravityPlugin implements DPlugin {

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
    public JComponent createView(PluginContext context) {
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
            view.closeBackground();
        }
    }
}
