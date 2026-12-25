package com.dframework.relativity.fx;

import java.net.URL;

import javafx.scene.Node;

import com.dframework.fx.plugin.FxPlugin;
import com.dframework.fx.plugin.FxPluginContext;
import com.dframework.relativity.RelativityInfo;

/** Special Relativity, for JavaFX: a visual tutorial under Tutorials on the Outlook bar. */
public final class RelativityPlugin implements FxPlugin {

    private RelativityView view;

    /** Made by the plugin host, through the service loader. */
    public RelativityPlugin() {
    }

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
    public Node createView(FxPluginContext context) {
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
            view.dispose();
        }
    }
}
