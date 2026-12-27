package com.dframework.dpaint.fx;

import com.dframework.dpaint.Document;
import com.dframework.dpaint.NewSize;
import com.dframework.dpaint.PictureFile;
import com.dframework.dpaint.PictureFile.Kind;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.function.Supplier;
import javafx.scene.control.Alert;
import javafx.scene.control.Alert.AlertType;
import javafx.scene.control.ButtonBar.ButtonData;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.layout.Region;
import javafx.stage.FileChooser;
import javafx.stage.FileChooser.ExtensionFilter;
import javafx.stage.Window;

/** Asks a person, with JavaFX's own dialogs. */
final class FxDialogs implements Dialogs {

    private final Supplier<Window> owner;
    private File folder;

    FxDialogs(Supplier<Window> owner) {
        this.owner = owner;
    }

    private FileChooser chooser(String title, Path start) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle(title);
        File from = start == null ? folder : start.toFile();
        if (from != null && from.isDirectory()) {
            chooser.setInitialDirectory(from);
        }
        return chooser;
    }

    @Override
    public Path open() {
        FileChooser chooser = chooser("Open a Picture", null);
        chooser.getExtensionFilters().add(new ExtensionFilter("Pictures (PNG, JPEG, GIF)", "*.png", "*.jpg", "*.jpeg",
                "*.jfif", "*.gif", "*.PNG", "*.JPG", "*.JPEG", "*.GIF"));
        File chosen = chooser.showOpenDialog(owner.get());
        if (chosen == null) {
            return null;
        }
        folder = chosen.getParentFile();
        return chosen.toPath();
    }

    @Override
    public Path saveAs(Document document) {
        FileChooser chooser = chooser("Save the Picture As", document.folder());
        ExtensionFilter png = new ExtensionFilter("PNG picture (*.png)", "*.png");
        ExtensionFilter jpeg = new ExtensionFilter("JPEG picture (*.jpg)", "*.jpg", "*.jpeg", "*.jfif");
        chooser.getExtensionFilters().addAll(png, jpeg);
        chooser.setSelectedExtensionFilter(Kind.of(document.suggestedName()) == Kind.JPEG ? jpeg : png);
        chooser.setInitialFileName(document.suggestedName());
        File chosen = chooser.showSaveDialog(owner.get());
        if (chosen == null) {
            return null;
        }
        folder = chosen.getParentFile();
        Path to = chosen.toPath();
        if (Kind.of(chosen.getName()) == null) {
            to = to.resolveSibling(PictureFile.named(chosen.getName(),
                    chooser.getSelectedExtensionFilter() == jpeg ? Kind.JPEG : Kind.PNG));
            // The chooser asked about the name as it was typed, not this one.
            if (Files.exists(to) && !replace(to.getFileName().toString())) {
                return null;
            }
        }
        return to;
    }

    private boolean replace(String name) {
        ButtonType replace = new ButtonType("Replace", ButtonData.OK_DONE);
        return ask(alert(AlertType.WARNING, "Save As", name + " is there already. Replace it?", replace,
                ButtonType.CANCEL)) == replace;
    }

    private Alert alert(AlertType type, String title, String words, ButtonType... buttons) {
        Alert alert = new Alert(type, words, buttons);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.getDialogPane().setMinHeight(Region.USE_PREF_SIZE);
        return alert;
    }

    private ButtonType ask(Dialog<ButtonType> dialog) {
        dialog.initOwner(owner.get());
        return dialog.showAndWait().orElse(ButtonType.CANCEL);
    }

    @Override
    public Unsaved unsaved(String name) {
        ButtonType save = new ButtonType("Save", ButtonData.YES);
        ButtonType discard = new ButtonType("Don't Save", ButtonData.NO);
        ButtonType chosen = ask(alert(AlertType.WARNING, "Not Saved", "Save the changes to " + name + "?", save, discard,
                ButtonType.CANCEL));
        return chosen == save ? Unsaved.SAVE : chosen == discard ? Unsaved.DISCARD : Unsaved.CANCEL;
    }

    @Override
    public boolean size(String title, NewSize size, boolean scaling) {
        FxSizeForm form = new FxSizeForm(size, scaling);
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle(title);
        dialog.getDialogPane().setContent(form);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        if (ask(dialog) != ButtonType.OK) {
            return false;
        }
        form.finish();
        return true;
    }

    @Override
    public void say(String title, String words) {
        ask(alert(AlertType.INFORMATION, title, words, ButtonType.OK));
    }

    @Override
    public void problem(String title, String why) {
        ask(alert(AlertType.ERROR, title, why, ButtonType.OK));
    }
}
