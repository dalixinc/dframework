package com.dframework.escape.swing;

import java.net.URL;

import javax.swing.JComponent;

import com.dframework.escape.EscapeInfo;
import com.dframework.swing.plugin.DPlugin;
import com.dframework.swing.plugin.PluginContext;

/** Escape Velocity, for Swing: a visual tutorial under Tutorials on the Outlook bar, after Special Relativity. */
public final class EscapePlugin implements DPlugin {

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
    public JComponent createView(PluginContext context) {
        view = new EscapeView();
        context.addCommand(EscapeInfo.NAME, "Set to Escape Velocity", view::toEscapeVelocity);
        context.addCommand(EscapeInfo.NAME, "How Escape Velocity Works", view::showBackground);
        return view;
    }

    @Override
    public void dispose() {
        if (view != null) {
            view.closeBackground();
        }
    }
}
