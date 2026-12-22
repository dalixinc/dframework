package com.dframework.connectors.fx;

import java.net.URL;
import java.nio.file.Path;

import javafx.application.Platform;
import javafx.scene.Node;

import com.dframework.connectors.ConnectorsDemoInfo;
import com.dframework.connectors.SampleDatabase;
import com.dframework.fx.plugin.FxPlugin;
import com.dframework.fx.plugin.FxPluginContext;

/**
 * Connectors Demo, for JavaFX: a SQL tab that queries a sample SQLite database (or MySQL or PostgreSQL), read-only
 * unless asked otherwise, and a REST API tab that calls a sample API running on this computer.
 */
public final class ConnectorsDemoPlugin implements FxPlugin {

    private final Path sampleFile;
    private ConnectorsDemoView view;

    public ConnectorsDemoPlugin() {
        this(SampleDatabase.defaultFile());
    }

    /** For tests: the sample database somewhere throwaway, never in the person's own folder. */
    ConnectorsDemoPlugin(Path sampleFile) {
        this.sampleFile = sampleFile;
    }

    @Override
    public String id() {
        return ConnectorsDemoInfo.ID;
    }

    @Override
    public String name() {
        return ConnectorsDemoInfo.NAME;
    }

    @Override
    public String description() {
        return ConnectorsDemoInfo.DESCRIPTION;
    }

    @Override
    public URL iconUrl() {
        return ConnectorsDemoInfo.iconUrl();
    }

    @Override
    public String iconId() {
        return ConnectorsDemoInfo.ICON_ID;
    }

    @Override
    public Node createView(FxPluginContext context) {
        view = new ConnectorsDemoView(context, sampleFile);
        String n = ConnectorsDemoInfo.NAME;
        context.addCommand(n, "Run Query", view::runQuery);
        context.addCommand(n, "Stop Query", view::stopQuery);
        context.addCommand(n, "Reset Sample Database", view::askToResetSample);
        context.addCommand(n, "Send Request", view::sendRequest);
        context.addCommand(n, "Start Sample API", view::startSampleApi);
        context.addCommand(n, "Stop Sample API", view::stopSampleApi);
        context.addCommand(n, "Show or Hide Under the Hood", view::toggleUnderTheHood);
        return view;
    }

    @Override
    public void onShow() {
        Platform.runLater(view::focusFirst);
    }

    @Override
    public void dispose() {
        if (view != null) {
            view.dispose();
        }
    }
}
