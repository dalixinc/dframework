package com.dframework.dig.fx;

import java.net.URL;

import javafx.application.Platform;
import javafx.scene.Node;

import com.dframework.dig.DigInfo;
import com.dframework.fx.plugin.FxPlugin;
import com.dframework.fx.plugin.FxPluginContext;

/**
 * DNS Dig for JavaFX hosts: look up DNS records with the {@code dig} command,
 * see the parsed answers and the raw output, and see (and copy) exactly which
 * command runs. Every run is recorded in the audit log.
 *
 * <p>It has the same id as the Swing plugin, so the two share remembered
 * settings and audit history. Registered with {@code provides} in its module
 * and in {@code META-INF/services/com.dframework.fx.plugin.FxPlugin}, so a
 * host finds it on the module path or the class path.
 */
public final class DigPlugin implements FxPlugin {

    private DigView view;

    @Override
    public String id() {
        return DigInfo.ID;
    }

    @Override
    public String name() {
        return DigInfo.NAME;
    }

    @Override
    public String description() {
        return DigInfo.DESCRIPTION;
    }

    @Override
    public URL iconUrl() {
        return DigInfo.iconUrl();
    }

    @Override
    public String iconId() {
        return DigInfo.ICON_ID;
    }

    @Override
    public Node createView(FxPluginContext context) {
        view = new DigView(context);
        context.addCommand(DigInfo.NAME, "Run Lookup", view::run);
        context.addCommand(DigInfo.NAME, "Copy Command", view::copyCommand);
        context.addCommand(DigInfo.NAME, "Show or Hide Under the Hood", view::toggleUnderTheHood);
        if (view.canExplain()) {
            context.addCommand(DigInfo.NAME, "Explain Result with AI", view::explainResult);
        }
        return view;
    }

    @Override
    public void onShow() {
        Platform.runLater(view::focusName);
    }

    @Override
    public void dispose() {
        if (view != null) {
            view.dispose();
        }
    }
}
