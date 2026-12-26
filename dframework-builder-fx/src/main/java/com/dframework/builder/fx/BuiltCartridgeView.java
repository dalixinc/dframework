package com.dframework.builder.fx;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.List;
import java.util.Map;

import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.VBox;

import com.dframework.builder.BuilderInfo;
import com.dframework.builder.CartridgeDesign;
import com.dframework.builder.CartridgeEngine;
import com.dframework.builder.DesignCheck;
import com.dframework.builder.DesignException;
import com.dframework.builder.DesignFile;
import com.dframework.fx.plugin.FxPluginContext;

/**
 * A built Cartridge's page on the JavaFX Outlook bar. Each time it's shown it looks at its file, and if the file has
 * been saved again since, it shows what's there now. One that isn't finished says what's left, with a way into the
 * builder, instead of running.
 */
final class BuiltCartridgeView extends BorderPane {

    private final Path file;
    private final FxPluginContext context;
    private final CartridgeEngine engine;
    /** When the file was last read; {@code null} if it couldn't be. */
    private FileTime read;
    /** What's running, or {@code null} when a message is shown instead. */
    private CartridgeView running;

    BuiltCartridgeView(Path file, CartridgeDesign design, FxPluginContext context, Path sampleFile) {
        this.file = file;
        this.context = context;
        this.engine = new CartridgeEngine(context, sampleFile, System::getenv);
        this.read = modified();
        show(design);
    }

    /** Shows the file as it is now, if it's been saved again since it was read and nothing is running. */
    void reloadIfChanged() {
        FileTime now = modified();
        if (now != null && now.equals(read) || running != null && running.isRunning()) {
            return;
        }
        read = now;
        if (now == null) {
            message("The file this Cartridge was made from isn't there any more: " + file + ".", false);
            return;
        }
        try {
            show(DesignFile.read(file));
        } catch (DesignException e) {
            message("This Cartridge's file can't be read: " + e.getMessage(), true);
        }
    }

    /** Opens the design in Cartridge Builder. */
    void edit() {
        if (!context.open(BuilderInfo.ID, Map.of(CartridgeBuilderPlugin.OPEN_FILE, file.toString()))) {
            Say.warning(this, "Cartridge Builder isn't on, so this can't be opened there. Turn it on in the "
                    + "Plugin Manager.");
        }
    }

    /** What's on screen, for tests: the running page, or {@code null} if a message is shown. */
    CartridgeView running() {
        return running;
    }

    private void show(CartridgeDesign design) {
        List<String> problems = DesignCheck.problems(design);
        if (!problems.isEmpty()) {
            message(design.name() + " isn't finished yet:\n\n• " + String.join("\n• ", problems), true);
            return;
        }
        stop();
        running = new CartridgeView(design, engine, context);
        setCenter(running);
    }

    private void message(String text, boolean editable) {
        stop();
        Label words = new Label(text);
        words.setWrapText(true);
        VBox page = new VBox(12, words);
        page.setPadding(new Insets(16));
        if (editable) {
            Button edit = new Button("Edit in Cartridge Builder");
            edit.setOnAction(e -> edit());
            page.getChildren().add(edit);
        }
        setCenter(page);
    }

    private void stop() {
        if (running != null) {
            running.dispose();
            running = null;
        }
        setCenter(null);
    }

    private FileTime modified() {
        try {
            return Files.getLastModifiedTime(file);
        } catch (IOException gone) {
            return null;
        }
    }

    void dispose() {
        stop();
        engine.close();
    }
}
