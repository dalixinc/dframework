package com.dframework.dpaint.fx;

import com.dframework.dpaint.Document;
import com.dframework.dpaint.Filters;
import com.dframework.dpaint.Gradient;
import com.dframework.dpaint.NewSize;
import com.dframework.dpaint.PictureFile.Kind;
import com.dframework.dpaint.PictureFile;
import com.dframework.dpaint.Shadow;
import com.dframework.dpaint.Timing;
import com.dframework.dpaint.Words;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.control.Alert.AlertType;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonBar.ButtonData;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.layout.Region;
import javafx.stage.FileChooser.ExtensionFilter;
import javafx.stage.FileChooser;
import javafx.stage.Window;

/** Asks a person, with JavaFX's own dialogs. */
final class FxDialogs implements Dialogs {

    private final Supplier<Window> owner;
    private File folder;

    FxDialogs(Supplier<Window> owner) {
        this.owner = owner;
        Path mine = Document.picturesFolder();
        this.folder = mine == null ? null : mine.toFile();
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
        chooser.getExtensionFilters().add(new ExtensionFilter("Pictures (PNG, JPEG, GIF, ORA)", "*.png", "*.jpg",
                "*.jpeg", "*.jfif", "*.gif", "*.ora", "*.PNG", "*.JPG", "*.JPEG", "*.GIF", "*.ORA"));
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
        Map<ExtensionFilter, Kind> kinds = new LinkedHashMap<>();
        kinds.put(new ExtensionFilter("PNG picture (*.png)", "*.png"), Kind.PNG);
        kinds.put(new ExtensionFilter("JPEG picture (*.jpg)", "*.jpg", "*.jpeg", "*.jfif"), Kind.JPEG);
        kinds.put(new ExtensionFilter("GIF, which can be animated (*.gif)", "*.gif"), Kind.GIF);
        kinds.put(new ExtensionFilter("ORA, which keeps the layers (*.ora)", "*.ora"), Kind.ORA);
        chooser.getExtensionFilters().addAll(kinds.keySet());
        kinds.forEach((filter, kind) -> {
            if (kind == Kind.of(document.suggestedName())) {
                chooser.setSelectedExtensionFilter(filter);
            }
        });
        chooser.setInitialFileName(document.suggestedName());
        File chosen = chooser.showSaveDialog(owner.get());
        if (chosen == null) {
            return null;
        }
        folder = chosen.getParentFile();
        Path to = chosen.toPath();
        if (Kind.of(chosen.getName()) == null) {
            to = to.resolveSibling(PictureFile.named(chosen.getName(),
                    kinds.getOrDefault(chooser.getSelectedExtensionFilter(), Kind.PNG)));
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
    public Boolean grow(String question) {
        ButtonType larger = new ButtonType("Make It Larger", ButtonData.YES);
        ButtonType same = new ButtonType("Keep Its Size", ButtonData.NO);
        ButtonType chosen = ask(alert(AlertType.CONFIRMATION, "Paste", question, larger, same, ButtonType.CANCEL));
        return chosen == larger ? Boolean.TRUE : chosen == same ? Boolean.FALSE : null;
    }

    @Override
    public boolean size(String title, NewSize size, boolean scaling) {
        FxSizeForm form = new FxSizeForm(size, scaling);
        if (ask(dialog(title, form)) != ButtonType.OK) {
            return false;
        }
        form.finish();
        return true;
    }

    @Override
    public Boolean filters(boolean animated, Consumer<Filters> show) {
        FxFiltersForm form = new FxFiltersForm(animated, show);
        Dialog<ButtonType> dialog = dialog("Filters", form);
        aside(dialog, () -> { });
        if (ask(dialog) != ButtonType.OK) {
            form.stop();
            return null;
        }
        form.finish();
        return animated && form.every.isSelected();
    }

    @Override
    public Boolean shadow(Shadow last, boolean part, boolean animated, Consumer<Shadow> show) {
        FxShadowForm form = new FxShadowForm(last, animated, show);
        Dialog<ButtonType> dialog = dialog(part ? "Shadow of the Selected Part" : "Shadow of This Layer", form);
        aside(dialog, () -> { });
        if (ask(dialog) != ButtonType.OK) {
            form.stop();
            return null;
        }
        form.finish();
        return animated && form.every.isSelected();
    }

    /** Puts it at the right of the window, where it hides less of the picture, and then does this. */
    private void aside(Dialog<?> dialog, Runnable then) {
        Window window = owner.get();
        dialog.setOnShown(e -> Platform.runLater(() -> {   // JavaFX puts it in the middle first
            Window shown = dialog.getDialogPane().getScene().getWindow();
            shown.setX(Math.max(window.getX(), window.getX() + window.getWidth() - shown.getWidth() - 20));
            then.run();
        }));
    }

    @Override
    public Timing timing(Timing now, boolean several) {
        FxTimingForm form = new FxTimingForm(now, several);
        return ask(dialog("Speed and Repeats", form)) == ButtonType.OK ? form.timing() : null;
    }

    @Override
    public Words words(Words last, Consumer<Words> show) {
        FxWordsForm form = new FxWordsForm(last, show);
        Dialog<ButtonType> dialog = dialog("Text", form);
        aside(dialog, form.text::requestFocus);
        boolean wanted = ask(dialog) == ButtonType.OK;
        form.stop();
        return wanted ? form.finish() : null;
    }

    @Override
    public Gradient gradient(Gradient last, boolean part) {
        FxGradientForm form = new FxGradientForm(last, part);
        return ask(dialog("Gradient", form)) == ButtonType.OK ? form.gradient() : null;
    }

    private static Dialog<ButtonType> dialog(String title, Node form) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle(title);
        dialog.getDialogPane().setContent(form);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        return dialog;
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
