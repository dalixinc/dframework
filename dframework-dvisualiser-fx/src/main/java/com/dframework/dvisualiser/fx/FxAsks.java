package com.dframework.dvisualiser.fx;

import com.dframework.dvisualiser.SheetDesk;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Supplier;
import javafx.scene.control.Alert;
import javafx.scene.control.Alert.AlertType;
import javafx.scene.control.ButtonBar.ButtonData;
import javafx.scene.control.ButtonType;
import javafx.scene.layout.Region;
import javafx.stage.FileChooser;
import javafx.stage.FileChooser.ExtensionFilter;
import javafx.stage.Window;

/** Asks about files, with JavaFX's own dialogs. */
final class FxAsks implements SheetDesk.Asks {

    private final Supplier<Window> owner;
    private File folder;

    FxAsks(Supplier<Window> owner) {
        this.owner = owner;
    }

    private static FileChooser chooser(String title, File start) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle(title);
        if (start != null && start.isDirectory()) {
            chooser.setInitialDirectory(start);
        }
        chooser.getExtensionFilters().add(new ExtensionFilter("DVisualiser equations (*" + SheetDesk.ENDING + ")",
                "*" + SheetDesk.ENDING));
        return chooser;
    }

    @Override
    public Path open() {
        FileChooser chooser = chooser("Open Equations", folder);
        chooser.getExtensionFilters().add(new ExtensionFilter("All files", "*.*"));
        File chosen = chooser.showOpenDialog(owner.get());
        if (chosen == null) {
            return null;
        }
        folder = chosen.getParentFile();
        return chosen.toPath();
    }

    @Override
    public Path saveAs(String name, Path from) {
        FileChooser chooser = chooser("Save the Equations As", from == null ? folder : from.toFile());
        chooser.setInitialFileName(name);
        File chosen = chooser.showSaveDialog(owner.get());
        if (chosen == null) {
            return null;
        }
        folder = chosen.getParentFile();
        Path to = chosen.toPath().resolveSibling(SheetDesk.named(chosen.getName()));
        // The chooser asked about the name as it was typed, not with the ending added.
        ButtonType replace = new ButtonType("Replace", ButtonData.OK_DONE);
        return to.equals(chosen.toPath()) || !Files.exists(to) || ask(AlertType.WARNING, "Save As",
                to.getFileName() + " is there already. Replace it?", replace, ButtonType.CANCEL) == replace ? to : null;
    }

    private ButtonType ask(AlertType type, String title, String words, ButtonType... buttons) {
        Alert alert = new Alert(type, words, buttons);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.getDialogPane().setMinHeight(Region.USE_PREF_SIZE);
        alert.initOwner(owner.get());
        return alert.showAndWait().orElse(ButtonType.CANCEL);
    }

    @Override
    public SheetDesk.Unsaved unsaved(String name) {
        ButtonType save = new ButtonType("Save", ButtonData.YES);
        ButtonType discard = new ButtonType("Don't Save", ButtonData.NO);
        ButtonType chosen = ask(AlertType.WARNING, "Not Saved", "Save the changes to " + name + "?", save, discard,
                ButtonType.CANCEL);
        return chosen == save ? SheetDesk.Unsaved.SAVE
                : chosen == discard ? SheetDesk.Unsaved.DISCARD : SheetDesk.Unsaved.CANCEL;
    }

    @Override
    public void problem(String title, String why) {
        ask(AlertType.ERROR, title, why, ButtonType.OK);
    }
}
