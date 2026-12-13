package com.dframework.apps.fx;

import java.net.URL;
import java.util.Map;
import java.util.Optional;
import java.util.function.Supplier;

import javafx.scene.Node;

import com.dframework.apps.AppManager;
import com.dframework.apps.AppsInfo;
import com.dframework.apps.AppsReport;
import com.dframework.fx.plugin.FxPlugin;
import com.dframework.fx.plugin.FxPluginContext;

/**
 * App Manager for JavaFX hosts: the apps and services you're running, with
 * Quit, Force quit, Restart, Resume, Start, Reset and Restore for an app and
 * Restart, Stop and Start for a service. Every command it runs is shown
 * under the hood and recorded in the audit log.
 *
 * <p>It has the same id as the Swing plugin, so the two share remembered
 * settings and audit history. Registered with {@code provides} in its module
 * and in {@code META-INF/services/com.dframework.fx.plugin.FxPlugin}, so a
 * host finds it on the module path or the class path.
 */
public final class AppsPlugin implements FxPlugin {

    private final Supplier<AppManager> engine;
    private AppsView view;

    public AppsPlugin() {
        this(AppManager::forThisUser);
    }

    /** For tests: an engine looking at a throwaway home. */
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
    public Node createView(FxPluginContext context) {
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
