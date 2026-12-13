package com.dframework.ports.fx;

import java.net.URL;
import java.util.function.Supplier;

import javafx.application.Platform;
import javafx.scene.Node;

import com.dframework.fx.plugin.FxPlugin;
import com.dframework.fx.plugin.FxPluginContext;
import com.dframework.ports.PortWatch;
import com.dframework.ports.PortsInfo;

/**
 * Port Watch for JavaFX hosts: which programs are listening on which ports, who they're connected to, and, one click away, the app each belongs
 * to in App Manager. It only reads; every look you ask for is shown and
 * recorded in the audit log.
 *
 * <p>It has the same id as the Swing plugin, so the two share remembered settings
 * and audit history. Registered with {@code provides} in its module and in
 * {@code META-INF/services/com.dframework.fx.plugin.FxPlugin}, so a host finds
 * it on the module path or the class path.
 */
public final class PortsPlugin implements FxPlugin {

    private final Supplier<PortWatch> engine;
    private PortsView view;

    public PortsPlugin() {
        this(PortWatch::new);
    }

    /** For tests: an engine with canned output. */
    PortsPlugin(Supplier<PortWatch> engine) {
        this.engine = engine;
    }

    @Override
    public String id() {
        return PortsInfo.ID;
    }

    @Override
    public String name() {
        return PortsInfo.NAME;
    }

    @Override
    public String description() {
        return PortsInfo.DESCRIPTION;
    }

    @Override
    public URL iconUrl() {
        return PortsInfo.iconUrl();
    }

    @Override
    public String iconId() {
        return PortsInfo.ICON_ID;
    }

    @Override
    public Node createView(FxPluginContext context) {
        view = new PortsView(context, engine.get());
        context.addCommand(PortsInfo.NAME, "Refresh Ports", view::refresh);
        context.addCommand(PortsInfo.NAME, "Keep Watching Ports", () -> view.setWatching(true));
        context.addCommand(PortsInfo.NAME, "Stop Watching Ports", () -> view.setWatching(false));
        if (context.canOpen(PortsInfo.APP_MANAGER_ID)) {
            context.addCommand(PortsInfo.NAME, "Show Selected Port's App in App Manager", view::showSelectedOwner);
        }
        context.addCommand(PortsInfo.NAME, "Copy Command", view::copyCommand);
        context.addCommand(PortsInfo.NAME, "Show or Hide Under the Hood", view::toggleUnderTheHood);
        if (view.canExplain()) {
            context.addCommand(PortsInfo.NAME, "Explain Ports with AI", view::explainPorts);
        }
        return view;
    }

    @Override
    public void onShow() {
        Platform.runLater(view::onShow);
    }

    @Override
    public void onHide() {
        view.onHide();
    }

    @Override
    public void dispose() {
        if (view != null) {
            view.dispose();
        }
    }
}
