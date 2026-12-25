package com.dframework.builder.swing;

import java.net.URL;
import java.nio.file.Path;
import java.util.Objects;

import javax.swing.JComponent;

import com.dframework.builder.BuilderInfo;
import com.dframework.builder.CartridgeEngine;
import com.dframework.builder.DesignStore;
import com.dframework.connectors.SampleDatabase;
import com.dframework.swing.plugin.DPlugin;
import com.dframework.swing.plugin.PluginContext;

/**
 * Cartridge Builder, for Swing: build a Cartridge from DFramework's widgets, wire it to a SQL or REST connector and
 * try it, then save it as a file. It has its own group, Build, on the Outlook bar.
 */
public final class CartridgeBuilderPlugin implements DPlugin {

    private final DesignStore store;
    private final Path sampleFile;
    private BuilderView view;

    public CartridgeBuilderPlugin() {
        this(DesignStore.standard(), SampleDatabase.defaultFile());
    }

    /** For tests: designs saved in {@code store}, and the sample bookshop at {@code sampleFile}. */
    CartridgeBuilderPlugin(DesignStore store, Path sampleFile) {
        this.store = Objects.requireNonNull(store, "store");
        this.sampleFile = Objects.requireNonNull(sampleFile, "sampleFile");
    }

    @Override
    public String id() {
        return BuilderInfo.ID;
    }

    @Override
    public String name() {
        return BuilderInfo.NAME;
    }

    @Override
    public String description() {
        return BuilderInfo.DESCRIPTION;
    }

    @Override
    public String category() {
        return BuilderInfo.CATEGORY;
    }

    @Override
    public URL iconUrl() {
        return BuilderInfo.iconUrl();
    }

    @Override
    public String iconId() {
        return BuilderInfo.ICON_ID;
    }

    @Override
    public JComponent createView(PluginContext context) {
        view = new BuilderView(context, store, new CartridgeEngine(context, sampleFile, System::getenv));
        context.addCommand(BuilderInfo.NAME, "New Cartridge", view::newDesign);
        context.addCommand(BuilderInfo.NAME, "Save", view::save);
        context.addCommand(BuilderInfo.NAME, "Try it", view::showTryIt);
        context.addCommand(BuilderInfo.NAME, "Design", view::showDesign);
        return view;
    }

    @Override
    public void dispose() {
        if (view != null) {
            view.dispose();
            view = null;
        }
    }
}
