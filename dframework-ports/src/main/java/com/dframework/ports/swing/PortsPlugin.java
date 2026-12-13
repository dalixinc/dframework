package com.dframework.ports.swing;

import java.net.URL;
import java.util.function.Supplier;

import javax.swing.JComponent;

import com.dframework.ports.PortWatch;
import com.dframework.ports.PortsInfo;
import com.dframework.swing.plugin.DPlugin;
import com.dframework.swing.plugin.PluginContext;

/**
 * Port Watch, a DFramework plugin: which programs are listening on which
 * ports, who they're connected to, and, one click away, the app each belongs
 * to in App Manager. It only reads; every look you ask for is shown and
 * recorded in the audit log.
 *
 * <p>Registered in {@code META-INF/services/com.dframework.swing.plugin.DPlugin},
 * so any DFramework Swing host with this jar on its classpath finds it.
 */
public final class PortsPlugin implements DPlugin {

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
    public JComponent createView(PluginContext context) {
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
        view.onShow();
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
