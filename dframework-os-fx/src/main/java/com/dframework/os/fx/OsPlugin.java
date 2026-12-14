package com.dframework.os.fx;

import java.net.URL;
import java.nio.file.Path;
import java.time.Clock;
import java.util.List;
import java.util.function.Supplier;

import javafx.application.Platform;
import javafx.scene.Node;

import com.dframework.fx.plugin.FxPlugin;
import com.dframework.fx.plugin.FxPluginContext;
import com.dframework.core.plugin.PluginSetting;
import com.dframework.os.Commander;
import com.dframework.os.OsInfo;
import com.dframework.os.OsSettings;
import com.dframework.os.Probe;
import com.dframework.os.SystemInfo;

/**
 * OS Commander for JavaFX hosts, a DFramework plugin: what's in this computer, what
 * it's doing and what's gone wrong, with a command behind every answer. It only
 * looks, and never asks for administrator rights; what it runs is shown and
 * recorded in the audit log.
 *
 * <p>It has the same id as the Swing plugin, so the two share remembered settings
 * and audit history. Registered with {@code provides} in its module and in
 * {@code META-INF/services/com.dframework.fx.plugin.FxPlugin}, so a host finds
 * it on the module path or the class path.
 */
public final class OsPlugin implements FxPlugin {

    private final Supplier<Probe> computer;
    private final Path folder;
    private OsView view;

    public OsPlugin() {
        this(Probe::real, OsInfo.folder());
    }

    /** For tests: a made-up computer, and somewhere else to keep its files. */
    OsPlugin(Supplier<Probe> computer, Path folder) {
        this.computer = computer;
        this.folder = folder;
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
        view = new OsView(context, new SystemInfo(computer.get(), Clock.systemUTC()),
                new Commander(computer.get(), new OsSettings(context)), folder);
        context.addCommand(OsInfo.NAME, "Look at This Computer Again", view::refresh);
        context.addCommand(OsInfo.NAME, "Copy Everything About This Computer", view::copyAll);
        context.addCommand(OsInfo.NAME, "Show Operations", view::showOperations);
        context.addCommand(OsInfo.NAME, "Run Operation", view::runOperation);
        context.addCommand(OsInfo.NAME, "Stop Operation", view.operations()::stop);
        context.addCommand(OsInfo.NAME, "Reload Operations", view.operations()::load);
        context.addCommand(OsInfo.NAME, "Show History", view::showHistory);
        context.addCommand(OsInfo.NAME, "Clear History", view.history()::clear);
        context.addCommand(OsInfo.NAME, "Copy Result", view::copyResult);
        if (view.canExplain()) {
            context.addCommand(OsInfo.NAME, "Explain Result with AI", view::explain);
        }
        context.addCommand(OsInfo.NAME, "Copy Command", view::copyCommand);
        context.addCommand(OsInfo.NAME, "Show or Hide Under the Hood", view::toggleUnderTheHood);
        return view;
    }

    @Override
    public List<PluginSetting> settings() {
        return OsSettings.described();
    }

    @Override
    public void onSettingsChanged() {
        view.settings().showCurrent();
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
