package com.dframework.apps.swing;

import java.net.URL;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

import javax.swing.JComponent;

import com.dframework.apps.AppManager;
import com.dframework.apps.AppsInfo;
import com.dframework.apps.AppsReport;
import com.dframework.swing.plugin.DPlugin;
import com.dframework.swing.plugin.PluginContext;

/**
 * App Manager, a DFramework plugin: the apps and background services you're
 * running, and ways to quit, force quit, restart, resume, reset and restore
 * them, like Windows Settings' Apps page. Every command it runs is shown
 * and recorded in the audit log.
 *
 * <p>Registered in {@code META-INF/services/com.dframework.swing.plugin.DPlugin},
 * so any DFramework Swing host with this jar on its classpath finds it.
 */
public final class AppsPlugin implements DPlugin {

    private final Supplier<AppManager> engine;
    private AppsView view;

    public AppsPlugin() {
        this(AppManager::forThisUser);
    }

    /** For tests: an engine with a throwaway home folder. */
    AppsPlugin(Supplier<AppManager> engine) {
        this.engine = engine;
    }

    @Override
    public String id() {
        return AppsInfo.ID;
    }

    @Override
    public String name() {
        return AppsInfo.NAME;
    }

    @Override
    public String description() {
        return AppsInfo.DESCRIPTION;
    }

    @Override
    public URL iconUrl() {
        return AppsInfo.iconUrl();
    }

    @Override
    public String iconId() {
        return AppsInfo.ICON_ID;
    }

    @Override
    public JComponent createView(PluginContext context) {
        view = new AppsView(context, engine.get());
        context.addCommand(AppsInfo.NAME, "Refresh Apps", view::refresh);
        context.addCommand(AppsInfo.NAME, "Quit Selected App", view::quitSelected);
        context.addCommand(AppsInfo.NAME, "Restart Selected App", view::restartSelected);
        context.addCommand(AppsInfo.NAME, "Show Services", view::showServices);
        context.addCommand(AppsInfo.NAME, "Show or Hide Under the Hood", view::toggleUnderTheHood);
        if (view.canExplain()) {
            context.addCommand(AppsInfo.NAME, "Explain Selected App with AI", view::explainSelected);
        }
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

    /**
     * Understands {@code "pid"} ({@link AppsInfo#PID_REQUEST}): shows the app
     * that owns that process, with an optional {@code "program"} name for the
     * message if none does.
     */
    @Override
    public boolean onRequest(Map<String, String> request) {
        Optional<Long> pid = AppsReport.requestedPid(request);
        return view != null && pid.isPresent()
                && view.showProcess(pid.get(), request.get(AppsInfo.PROGRAM_REQUEST));
    }
}
