package com.dframework.os.swing;

import java.net.URL;
import java.util.function.Supplier;

import javax.swing.JComponent;

import com.dframework.os.OsInfo;
import com.dframework.os.SystemInfo;
import com.dframework.swing.plugin.DPlugin;
import com.dframework.swing.plugin.PluginContext;

/**
 * OS Commander, a DFramework plugin: what's in this computer and
 * what its operating system is, with a command behind every fact. It only
 * reads, and never asks for administrator rights; what it runs is shown and
 * recorded in the audit log.
 *
 * <p>Registered in {@code META-INF/services/com.dframework.swing.plugin.DPlugin},
 * so any DFramework Swing host with this jar on its classpath finds it.
 */
public final class OsPlugin implements DPlugin {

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
    public JComponent createView(PluginContext context) {
        view = new OsView(context, engine.get());
        context.addCommand(OsInfo.NAME, "Look at This Computer Again", view::refresh);
        context.addCommand(OsInfo.NAME, "Copy Everything About This Computer", view::copyAll);
        context.addCommand(OsInfo.NAME, "Copy Command", view::copyCommand);
        context.addCommand(OsInfo.NAME, "Show or Hide Under the Hood", view::toggleUnderTheHood);
        return view;
    }

    @Override
    public void onShow() {
        view.onShow();
    }

    @Override
    public void dispose() {
        if (view != null) {
            view.dispose();
        }
    }
}
