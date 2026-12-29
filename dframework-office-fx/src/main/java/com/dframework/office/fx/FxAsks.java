package com.dframework.office.fx;

import com.dframework.office.OfficeInfo;
import com.dframework.office.verba.Desk;
import com.dframework.office.verba.DocFile;
import com.dframework.office.verba.DocFile.Kind;
import com.dframework.office.verba.PageSetup;
import com.dframework.office.verba.PageSetup.Paper;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Alert.AlertType;
import javafx.scene.control.ButtonBar.ButtonData;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Region;
import javafx.stage.FileChooser;
import javafx.stage.FileChooser.ExtensionFilter;
import javafx.stage.Window;

/** Asks a person, with JavaFX's own dialogs. */
final class FxAsks implements Desk.Asks {

    private final Supplier<Window> owner;
    private File folder;
    private Consumer<String> notes = words -> { };

    FxAsks(Supplier<Window> owner) {
        this.owner = owner;
        Path mine = OfficeInfo.documentsFolder();
        this.folder = mine == null ? null : mine.toFile();
    }

    /** Where notes are shown. */
    void showNotes(Consumer<String> now) {
        notes = now;
    }

    Window window() {
        return owner.get();
    }

    private FileChooser chooser(String title, Path start, ExtensionFilter... filters) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle(title);
        File from = start == null ? folder : start.toFile();
        if (from != null && from.isDirectory()) {
            chooser.setInitialDirectory(from);
        }
        chooser.getExtensionFilters().addAll(filters);
        return chooser;
    }

    /** Some computers tell capitals apart in a file's ending. */
    private static ExtensionFilter filter(String words, String... endings) {
        List<String> all = new ArrayList<>();
        for (String each : endings) {
            all.add("*." + each);
            all.add("*." + each.toUpperCase(Locale.ROOT));
        }
        return new ExtensionFilter(words, all);
    }

    private Path open(FileChooser chooser) {
        File chosen = chooser.showOpenDialog(owner.get());
        if (chosen == null) {
            return null;
        }
        folder = chosen.getParentFile();
        return chosen.toPath();
    }

    @Override
    public Path open() {
        return open(chooser("Open a Document", null, filter("Documents (rich text and plain text)", "rtf", "txt", "text", "md", "log", "csv"),
                new ExtensionFilter("All files", "*.*")));
    }

    @Override
    public Path picture() {
        return open(chooser("Insert a Picture", null, filter("Pictures (PNG, JPEG, GIF, BMP)", "png", "jpg", "jpeg", "jfif", "gif", "bmp")));
    }

    @Override
    public Path saveAs(String name, Kind kind, Path in) {
        Map<ExtensionFilter, Kind> kinds = new LinkedHashMap<>();
        kinds.put(new ExtensionFilter("Rich text (*.rtf)", "*.rtf"), Kind.RICH);
        kinds.put(new ExtensionFilter("Plain text (*.txt)", "*.txt"), Kind.TEXT);
        FileChooser chooser = chooser("Save As", in, kinds.keySet().toArray(ExtensionFilter[]::new));
        kinds.forEach((filter, each) -> {
            if (each == kind) {
                chooser.setSelectedExtensionFilter(filter);
            }
        });
        // Without an ending, so that choosing another kind is what decides it.
        chooser.setInitialFileName(name.replaceFirst("(?i)\\.(rtf|txt)$", ""));
        return saved(chooser, chosen -> DocFile.named(chosen, kinds.getOrDefault(chooser.getSelectedExtensionFilter(), kind)));
    }

    @Override
    public Path saveAsPdf(String name, Path in) {
        FileChooser chooser = chooser("Save as PDF", in, new ExtensionFilter("PDF (*.pdf)", "*.pdf"));
        chooser.setInitialFileName(name);
        return saved(chooser, chosen -> chosen.toLowerCase(Locale.ROOT).endsWith(".pdf") ? chosen : chosen + ".pdf");
    }

    private interface Naming {
        String of(String chosen);
    }

    private Path saved(FileChooser chooser, Naming naming) {
        File chosen = chooser.showSaveDialog(owner.get());
        if (chosen == null) {
            return null;
        }
        folder = chosen.getParentFile();
        Path whole = chosen.toPath().resolveSibling(naming.of(chosen.getName()));
        // The chooser asked about the name as it was typed, not this one.
        boolean replaces = !whole.equals(chosen.toPath()) && Files.exists(whole);
        return !replaces || choose(chooser.getTitle(), whole.getFileName() + " is there already. Replace it?", "Replace", "Cancel") == 0 ? whole : null;
    }

    private static Alert alert(String title, String words, ButtonType... buttons) {
        Alert alert = new Alert(AlertType.WARNING, words, buttons);
        alert.setTitle(title);
        alert.setHeaderText(null);
        alert.getDialogPane().setMinHeight(Region.USE_PREF_SIZE);
        return alert;
    }

    private ButtonType ask(Dialog<ButtonType> dialog) {
        dialog.initOwner(owner.get());
        return dialog.showAndWait().orElse(null);
    }

    @Override
    public int choose(String title, String words, String... choices) {
        List<ButtonType> buttons = new ArrayList<>();
        for (int i = 0; i < choices.length; i++) {
            // Closing the window is the same as the one that cancels.
            buttons.add(new ButtonType(choices[i], choices[i].equals("Cancel") ? ButtonData.CANCEL_CLOSE : i == 0 ? ButtonData.YES : ButtonData.NO));
        }
        return buttons.indexOf(ask(alert(title, words, buttons.toArray(ButtonType[]::new))));
    }

    @Override
    public void problem(String title, String words) {
        ask(alert(title, words, ButtonType.OK));
    }

    @Override
    public void note(String words) {
        notes.accept(words);
    }

    private static GridPane form(Object... labelsAndFields) {
        GridPane form = new GridPane(10, 8);
        for (int i = 0; i < labelsAndFields.length; i += 2) {
            Label label = new Label(labelsAndFields[i].toString());
            label.setLabelFor((Node) labelsAndFields[i + 1]);
            form.addRow(i / 2, label, (Node) labelsAndFields[i + 1]);
        }
        return form;
    }

    private static Dialog<ButtonType> dialog(String title, Node content, ButtonType... buttons) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle(title);
        dialog.getDialogPane().setContent(content);
        dialog.getDialogPane().getButtonTypes().setAll(buttons);
        return dialog;
    }

    @Override
    public Desk.Link link(Desk.Link now) {
        TextField words = new TextField(now.words());
        TextField address = new TextField(now.address());
        address.setPrefColumnCount(26);
        ButtonType remove = new ButtonType("Remove Link", ButtonData.LEFT);
        Dialog<ButtonType> dialog = dialog("Link", form("Words", words, "Web page or email address", address), ButtonType.OK, ButtonType.CANCEL);
        if (!now.address().isEmpty()) {
            dialog.getDialogPane().getButtonTypes().add(remove);
        }
        dialog.setOnShown(e -> Platform.runLater(now.words().isEmpty() ? words::requestFocus : address::requestFocus));
        ButtonType chosen = ask(dialog);
        return chosen == ButtonType.OK ? new Desk.Link(words.getText(), address.getText()) : chosen == remove ? new Desk.Link(now.words(), "") : null;
    }

    @Override
    public PageSetup pageSetup(PageSetup now) {
        PageForm form = new PageForm(now);
        return ask(dialog("Page Setup", form.pane, ButtonType.OK, ButtonType.CANCEL)) == ButtonType.OK ? form.page() : null;
    }

    /** The paper and the margins, which are in centimetres. */
    static final class PageForm {
        final GridPane pane;
        final ComboBox<String> paper = new ComboBox<>();
        final ComboBox<String> way = new ComboBox<>();
        final List<Spinner<Double>> margins;
        private final PageSetup was;

        PageForm(PageSetup now) {
            was = now;
            for (Paper each : Paper.values()) {
                paper.getItems().add(each.label());
            }
            if (now.paper() == null) {   // a size with no name, from another program
                paper.getItems().add("As it is");
            }
            paper.getSelectionModel().select(now.paper() == null ? paper.getItems().size() - 1 : now.paper().ordinal());
            way.getItems().setAll("Upright", "Sideways");
            way.getSelectionModel().select(now.sideways() ? 1 : 0);
            margins = now.margins().stream().map(each -> {
                Spinner<Double> spinner = new Spinner<>(0.0, 20.0, each, 0.1);
                spinner.setEditable(true);
                return spinner;
            }).toList();
            pane = form("Paper", paper, "Way round", way, "Top margin (cm)", margins.get(0), "Bottom margin (cm)", margins.get(1), "Left margin (cm)",
                    margins.get(2), "Right margin (cm)", margins.get(3));
        }

        PageSetup page() {
            int chosen = paper.getSelectionModel().getSelectedIndex();
            PageSetup on = chosen < Paper.values().length ? was.on(Paper.values()[chosen], way.getSelectionModel().getSelectedIndex() == 1) : was;
            return on.margins(margins.stream().map(Spinner::getValue).toList());
        }
    }
}
