package com.dframework.os.fx;

import java.net.URL;
import java.util.function.Supplier;

import javafx.application.Platform;
import javafx.scene.Node;

import com.dframework.fx.plugin.FxPlugin;
import com.dframework.fx.plugin.FxPluginContext;
import com.dframework.os.OsInfo;
import com.dframework.os.SystemInfo;

/**
 * OS Commander for JavaFX hosts, a DFramework plugin: what's in this computer and
 * what its operating system is, with a command behind every fact. It only
 * reads, and never asks for administrator rights; what it runs is shown and
 * recorded in the audit log.
 *
 * <p>It has the same id as the Swing plugin, so the two share remembered settings
 * and audit history. Registered with {@code provides} in its module and in
 * {@code META-INF/services/com.dframework.fx.plugin.FxPlugin}, so a host finds
 * it on the module path or the class path.
 */
public final class OsPlugin implements FxPlugin {

    private final Supplier<SystemInfo> engine;
    private OsView view;

    public OsPlugin() {
        this(SystemInfo::new);
    }

    /** For tests: an engine that looks at a made-up computer. */
    OsPlugin(Supplier<SystemInfo> engine) {
        this.engine = engine;
    }

    @Override
    public String id() {
        return OsInfo.ID;
    }

    @Override
    public String name() {
        return OsInfo.NAME;
    }

    @Override
    public String description() {
        return OsInfo.DESCRIPTION;
    }

    @Override
    public URL iconUrl() {
        return OsInfo.iconUrl();
    }

    @Override
    public String iconId() {
        return OsInfo.ICON_ID;
    }

    @Override
    public Node createView(FxPluginContext context) {
        view = new OsView(context, engine.get());
        context.addCommand(OsInfo.NAME, "Look at This Computer Again", view::refresh);
        context.addCommand(OsInfo.NAME, "Copy Everything About This Computer", view::copyAll);
        context.addCommand(OsInfo.NAME, "Copy Command", view::copyCommand);
        context.addCommand(OsInfo.NAME, "Show or Hide Under the Hood", view::toggleUnderTheHood);
        return view;
    }

    @Override
    public void onShow() {
        Platform.runLater(view::onShow);
    }

    @Override
    public void dispose() {
        if (view != null) {
            view.dispose();
        }
    }
}
