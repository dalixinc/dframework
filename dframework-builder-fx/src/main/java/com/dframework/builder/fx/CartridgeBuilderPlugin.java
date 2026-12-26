package com.dframework.builder.fx;

import java.net.URL;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.Map;
import java.util.Objects;

import javafx.scene.Node;

import com.dframework.builder.BuilderInfo;
import com.dframework.builder.CartridgeEngine;
import com.dframework.builder.DesignException;
import com.dframework.builder.DesignFile;
import com.dframework.builder.DesignStore;
import com.dframework.connectors.SampleDatabase;
import com.dframework.fx.plugin.FxPlugin;
import com.dframework.fx.plugin.FxPluginContext;

/**
 * Cartridge Builder, for JavaFX: build a Cartridge from DFramework's widgets, wire its buttons to SQL and REST
 * connectors and try it, then save it, which puts it on the Outlook bar. Its designs are the same files as the Swing
 * builder's, so a Cartridge built in either opens and runs in both.
 */
public final class CartridgeBuilderPlugin implements FxPlugin {

    /** The request key naming a design file to open, as Edit in Cartridge Builder sends it. */
    public static final String OPEN_FILE = "file";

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
    public String iconId() {
        return BuilderInfo.ICON_ID;
    }

    @Override
    public URL iconUrl() {
        return BuilderInfo.iconUrl();
    }

    @Override
    public Node createView(FxPluginContext context) {
        view = new BuilderView(context, store, new CartridgeEngine(context, sampleFile, System::getenv));
        context.addCommand(name(), "New Cartridge", view::newDesign);
        context.addCommand(name(), "Save", view::save);
        context.addCommand(name(), "Try it", view::showTryIt);
        context.addCommand(name(), "Design", view::showDesign);
        return view;
    }

    /** Understands {@link #OPEN_FILE}: opens that design, asking first if there are changes that aren't saved. */
    @Override
    public boolean onRequest(Map<String, String> request) {
        String path = request.get(OPEN_FILE);
        if (view == null || path == null) {
            return false;
        }
        try {
            Path from = Path.of(path);
            view.open(DesignFile.read(from), from);
        } catch (DesignException | InvalidPathException e) {
            Say.error(view, e.getMessage());
        }
        return true;
    }

    /** The builder's screen, once it's been made; for tests. */
    BuilderView view() {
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
