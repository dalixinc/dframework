package com.dframework.serve.fx;

import java.net.URL;

import javafx.application.Platform;
import javafx.scene.Node;

import com.dframework.fx.plugin.FxPlugin;
import com.dframework.fx.plugin.FxPluginContext;
import com.dframework.serve.ServeInfo;

/**
 * The D Server for JavaFX hosts: serve a folder over HTTP with the JDK's own
 * file server, watch each request arrive, and see (and copy) the
 * {@code jwebserver} command that does the same.
 *
 * <p>It has the same id as the Swing plugin, so the two share remembered
 * settings and audit history. Registered with {@code provides} in its module
 * and in {@code META-INF/services/com.dframework.fx.plugin.FxPlugin}, so a
 * host finds it on the module path or the class path.
 */
public final class ServePlugin implements FxPlugin {

    private ServeView view;

    @Override
    public String id() {
        return ServeInfo.ID;
    }

    @Override
    public String name() {
        return ServeInfo.NAME;
    }

    @Override
    public String description() {
        return ServeInfo.DESCRIPTION;
    }

    @Override
    public URL iconUrl() {
        return ServeInfo.iconUrl();
    }

    @Override
    public String iconId() {
        return ServeInfo.ICON_ID;
    }

    @Override
    public Node createView(FxPluginContext context) {
        view = new ServeView(context);
        context.addCommand(ServeInfo.NAME, "Start Serving", view::start);
        context.addCommand(ServeInfo.NAME, "Stop Serving", view::stop);
        context.addCommand(ServeInfo.NAME, "Open in Browser", view::openInBrowser);
        context.addCommand(ServeInfo.NAME, "Copy Command", view::copyCommand);
        context.addCommand(ServeInfo.NAME, "Show or Hide Under the Hood", view::toggleUnderTheHood);
        if (view.canExplain()) {
            context.addCommand(ServeInfo.NAME, "Explain Requests with AI", view::explainRequests);
        }
        return view;
    }

    @Override
    public void onShow() {
        Platform.runLater(view::focusFolder);
    }

    @Override
    public void dispose() {
        if (view != null) {
            view.dispose();
        }
    }
}
