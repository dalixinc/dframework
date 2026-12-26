package com.dframework.builder.fx;

import java.net.URL;
import java.nio.file.Path;
import java.util.Objects;
import java.util.Optional;

import javafx.scene.Node;

import com.dframework.builder.BuilderInfo;
import com.dframework.builder.CartridgeDesign;
import com.dframework.core.icon.DIcons;
import com.dframework.fx.plugin.FxPlugin;
import com.dframework.fx.plugin.FxPluginContext;

/**
 * A Cartridge built in Cartridge Builder, on the JavaFX Outlook bar: its design's name, group and icon, and its page,
 * run as Try it runs it. Its id is {@link BuilderInfo#builtId}, the same as in Swing, so its audit records and
 * settings are its own.
 */
final class BuiltCartridgePlugin implements FxPlugin {

    private final Path file;
    private final CartridgeDesign design;
    private final Path sampleFile;
    private BuiltCartridgeView view;

    BuiltCartridgePlugin(Path file, CartridgeDesign design, Path sampleFile) {
        this.file = Objects.requireNonNull(file, "file");
        this.design = Objects.requireNonNull(design, "design");
        this.sampleFile = Objects.requireNonNull(sampleFile, "sampleFile");
    }

    @Override
    public String id() {
        return BuilderInfo.builtId(design.id());
    }

    @Override
    public String name() {
        return design.name();
    }

    @Override
    public String description() {
        return design.description().isEmpty() ? "Built in Cartridge Builder." : design.description();
    }

    @Override
    public String category() {
        return design.group();
    }

    @Override
    public String iconId() {
        return CartridgeDesign.ICONS.contains(design.icon()) ? design.icon() : CartridgeDesign.DEFAULT_ICON;
    }

    @Override
    public URL iconUrl() {
        return DIcons.spectrum(iconId(), 32, false).orElse(null);
    }

    @Override
    public Optional<Path> source() {
        return Optional.of(file);
    }

    @Override
    public Node createView(FxPluginContext context) {
        view = new BuiltCartridgeView(file, design, context, sampleFile);
        context.addCommand(design.name(), "Edit in Cartridge Builder", view::edit);
        return view;
    }

    @Override
    public void onShow() {
        if (view != null) {
            view.reloadIfChanged();
        }
    }

    @Override
    public void dispose() {
        if (view != null) {
            view.dispose();
            view = null;
        }
    }
}
