package com.dframework.relativity.swing;

import java.net.URL;

import javax.swing.JComponent;

import com.dframework.relativity.RelativityInfo;
import com.dframework.swing.plugin.DPlugin;
import com.dframework.swing.plugin.PluginContext;

/** Special Relativity, for Swing: a visual tutorial under Tutorials on the Outlook bar. */
public final class RelativityPlugin implements DPlugin {

    private RelativityView view;

    @Override
    public String id() {
        return RelativityInfo.ID;
    }

    @Override
    public String name() {
        return RelativityInfo.NAME;
    }

    @Override
    public String description() {
        return RelativityInfo.DESCRIPTION;
    }

    @Override
    public String category() {
        return RelativityInfo.CATEGORY;
    }

    @Override
    public URL iconUrl() {
        return RelativityInfo.iconUrl();
    }

    @Override
    public String iconId() {
        return RelativityInfo.ICON_ID;
    }

    @Override
    public JComponent createView(PluginContext context) {
        view = new RelativityView();
        context.addCommand(RelativityInfo.NAME, "Restart the Clocks", view::restartClocks);
        context.addCommand(RelativityInfo.NAME, "How Special Relativity Works", view::showBackground);
        return view;
    }

    @Override
    public void onShow() {
        if (view != null) {
            view.startClocks();
        }
    }

    @Override
    public void onHide() {
        if (view != null) {
            view.stopClocks();
        }
    }

    @Override
    public void dispose() {
        if (view != null) {
            view.stopClocks();
            view.closeBackground();
        }
    }
}
