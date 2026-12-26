package com.dframework.orbits.swing;

import java.net.URL;

import javax.swing.JComponent;

import com.dframework.orbits.OrbitInfo;
import com.dframework.swing.plugin.DPlugin;
import com.dframework.swing.plugin.PluginContext;

/** Orbits, for Swing: a visual tutorial under Tutorials on the Outlook bar, after Spring and Spring Boot. */
public final class OrbitsPlugin implements DPlugin {

    private OrbitsView view;

    @Override
    public String id() {
        return OrbitInfo.ID;
    }

    @Override
    public String name() {
        return OrbitInfo.NAME;
    }

    @Override
    public String description() {
        return OrbitInfo.DESCRIPTION;
    }

    @Override
    public String category() {
        return OrbitInfo.CATEGORY;
    }

    @Override
    public int order() {
        return OrbitInfo.ORDER;
    }

    @Override
    public URL iconUrl() {
        return OrbitInfo.iconUrl();
    }

    @Override
    public String iconId() {
        return OrbitInfo.ICON_ID;
    }

    @Override
    public JComponent createView(PluginContext context) {
        view = new OrbitsView();
        context.addCommand(OrbitInfo.NAME, "Set to Circular Orbital Speed", view::toCircularSpeed);
        context.addCommand(OrbitInfo.NAME, "Set to Escape Velocity", view::toEscapeVelocity);
        context.addCommand(OrbitInfo.NAME, "How Orbits Work", view::showBackground);
        return view;
    }

    @Override
    public void dispose() {
        if (view != null) {
            view.closeBackground();
        }
    }
}
