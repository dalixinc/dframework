package com.dframework.builder.swing;

import java.nio.file.InvalidPathException;
import java.util.Map;
import com.dframework.builder.DesignException;
import com.dframework.builder.DesignFile;
import com.dframework.swing.notify.DToast;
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

    /**
     * The request that opens a design in the builder: {@code Map.of(OPEN_FILE, "/path/to/book-finder.json")}. A built
     * Cartridge's "Edit in Cartridge Builder" sends it.
     */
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
            DToast.error(view, e.getMessage());
        }
        return true;
    }

    @Override
    public void dispose() {
        if (view != null) {
            view.dispose();
            view = null;
        }
    }
}
