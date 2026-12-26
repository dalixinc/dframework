package com.dframework.builder.fx;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;

import com.dframework.builder.DesignStore;
import com.dframework.connectors.SampleDatabase;
import com.dframework.fx.plugin.FxPlugin;
import com.dframework.fx.plugin.FxPluginSource;

/**
 * The Cartridges built in Cartridge Builder and saved in {@code ~/.dframework/cartridges}, for the JavaFX Outlook
 * bar: one plugin for each design there, in the group the design names. A file that can't be read is left out,
 * saying why, and the Plugin Manager lists it with the others it couldn't load.
 */
public final class BuiltCartridges implements FxPluginSource {

    private final DesignStore store;
    private final Path sampleFile;

    public BuiltCartridges() {
        this(DesignStore.standard(), SampleDatabase.defaultFile());
    }

    /** For tests: designs saved in {@code store}, and the sample bookshop at {@code sampleFile}. */
    BuiltCartridges(DesignStore store, Path sampleFile) {
        this.store = Objects.requireNonNull(store, "store");
        this.sampleFile = Objects.requireNonNull(sampleFile, "sampleFile");
    }

    @Override
    public List<FxPlugin> plugins(Consumer<String> skipped) {
        List<FxPlugin> out = new ArrayList<>();
        for (DesignStore.Entry entry : store.list()) {
            if (entry.readable()) {
                out.add(new BuiltCartridgePlugin(entry.file(), entry.design(), sampleFile));
            } else {
                skipped.accept(entry.file().getFileName() + ": " + entry.problem());
            }
        }
        return out;
    }
}
