package com.dframework.fx.plugin;

import com.dframework.core.applet.AppletDraft;
import com.dframework.core.export.AdminItem;
import com.dframework.core.export.AppDeckExporter;
import com.dframework.core.export.ExportException;
import com.dframework.core.export.ExportKind;
import com.dframework.core.export.ExportRequest;
import com.dframework.core.export.ExportText;
import com.dframework.core.export.OpenFolder;
import com.dframework.core.export.Toolkit;
import com.dframework.core.export.WebBuild;
import com.dframework.core.plugin.Plugin;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.TextArea;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;

/**
 * The JavaFX Meta Creator's Export App Deck dialog, the same as Swing's (DExportDialog): which kind, which toolkit,
 * whether to include the assistant, and for the web which Admin screens, then where to save it, then the export's
 * progress and output. The work is done by {@link AppDeckExporter}, off the JavaFX thread.
 */
final class FxExportDialog {

    private final AppletDraft draft;
    private final List<? extends Plugin> installed;
    private final Supplier<WebBuild> webSource;
    private final Consumer<ExportException> onProblems;
    private WebBuild web;
    private Path folder;
    private Path lastZip;

    private final Stage stage = new Stage();
    private final ToggleGroup kindGroup = new ToggleGroup();
    private final Map<ExportKind, RadioButton> kinds = new EnumMap<>(ExportKind.class);
    private final ToggleGroup toolkitGroup = new ToggleGroup();
    private final RadioButton swing = new RadioButton(Toolkit.SWING.label());
    private final RadioButton javafx = new RadioButton(Toolkit.JAVAFX.label());
    private final CheckBox assistant = new CheckBox(ExportText.ASSISTANT);
    private final Map<AdminItem, CheckBox> admin = new EnumMap<>(AdminItem.class);
    private final Label note = wrapped("");
    private final TextArea output = new TextArea();
    private final Button export = new Button(ExportText.EXPORT);
    private final Button openFolder = new Button(ExportText.OPEN_FOLDER);
    private final Button close = new Button("Close");
    /** Why a choice can't be made here, said under it. */
    private final Map<RadioButton, String> reasons = new java.util.LinkedHashMap<>();

    FxExportDialog(Window owner, AppletDraft draft, boolean unsaved, List<? extends Plugin> installed,
            Supplier<WebBuild> webSource, Path folder, Consumer<ExportException> onProblems) {
        this.draft = draft;
        this.installed = installed;
        this.webSource = webSource;
        this.folder = folder;
        this.onProblems = onProblems;

        Label intro = wrapped(ExportText.intro(draft.name()));
        intro.setStyle("-fx-font-weight: bold;");
        VBox form = new VBox(4, intro);
        if (unsaved) {
            form.getChildren().add(wrapped(ExportText.UNSAVED));
        }

        form.getChildren().add(heading(ExportText.KIND));
        for (ExportKind kind : ExportKind.values()) {
            RadioButton button = new RadioButton(kind.label() + ":  " + kind.sentence());
            button.setToggleGroup(kindGroup);
            button.setUserData(kind);
            kinds.put(kind, button);
            form.getChildren().add(button);
        }
        kinds.get(ExportKind.DESKTOP).setSelected(true);
        ExportText.nativeMissing().ifPresent(why -> {
            disable(kinds.get(ExportKind.NATIVE), why);
            Label reason = wrapped(why);
            reason.setPadding(new Insets(0, 0, 0, 24));
            form.getChildren().add(reason);
        });
        kindGroup.selectedToggleProperty().addListener((seen, was, now) -> refresh());

        form.getChildren().add(heading(ExportText.TOOLKIT));
        swing.setToggleGroup(toolkitGroup);
        javafx.setToggleGroup(toolkitGroup);
        swing.setSelected(true);   // Swing is the usual choice
        javafx.setTooltip(new Tooltip(ExportText.javafxTip()));
        AppDeckExporter.cannotExport(Toolkit.SWING).ifPresent(why -> disable(swing, why));
        AppDeckExporter.cannotExport(Toolkit.JAVAFX).ifPresent(why -> disable(javafx, why));
        if (swing.isDisable() && !javafx.isDisable()) {
            javafx.setSelected(true);
        }
        toolkitGroup.selectedToggleProperty().addListener((seen, was, now) -> refresh());
        form.getChildren().add(new HBox(12, swing, javafx));

        assistant.setTooltip(new Tooltip(ExportText.ASSISTANT_TIP));
        form.getChildren().addAll(spacer(), assistant);

        form.getChildren().add(heading(ExportText.ADMIN));
        HBox adminRow = new HBox(10);
        for (AdminItem item : AdminItem.values()) {
            CheckBox box = new CheckBox(item.label());
            box.setSelected(true);
            if (item.always()) {
                box.setTooltip(new Tooltip(ExportText.ADMIN_TIP));
            }
            admin.put(item, box);
            adminRow.getChildren().add(box);
        }
        form.getChildren().addAll(adminRow, spacer(), note);

        output.setEditable(false);
        output.setPrefRowCount(10);
        output.setStyle("-fx-font-family: monospace;");
        VBox.setVgrow(output, Priority.ALWAYS);

        openFolder.setDisable(true);
        export.setDefaultButton(true);
        export.setOnAction(e -> chooseAndExport());
        openFolder.setOnAction(e -> openFolder());
        close.setOnAction(e -> stage.close());
        HBox buttons = new HBox(8, openFolder, export, close);
        buttons.setAlignment(Pos.CENTER_RIGHT);

        BorderPane root = new BorderPane(new VBox(4, new Label("Output"), output), form, null, buttons, null);
        BorderPane.setMargin(buttons, new Insets(8, 0, 0, 0));
        BorderPane.setMargin(form, new Insets(0, 0, 8, 0));
        root.setPadding(new Insets(12));
        root.setPrefWidth(700);

        stage.initOwner(owner);
        stage.initModality(Modality.WINDOW_MODAL);
        stage.setTitle(ExportText.TITLE);
        stage.setScene(new Scene(root));
        // Not while it's working: the export would carry on unseen.
        stage.setOnCloseRequest(e -> {
            if (close.isDisable()) {
                e.consume();
            }
        });
        refresh();
    }

    void show() {
        stage.show();
    }

    private static Label wrapped(String text) {
        Label label = new Label(text);
        label.setWrapText(true);
        label.setMinHeight(Region.USE_PREF_SIZE);
        return label;
    }

    private static Label heading(String text) {
        Label label = new Label(text);
        label.setStyle("-fx-font-weight: bold;");
        label.setPadding(new Insets(8, 0, 0, 0));
        return label;
    }

    private static Region spacer() {
        Region space = new Region();
        space.setMinHeight(4);
        return space;
    }

    /** A disabled control shows no tooltip in JavaFX, so the reason is also said under it. */
    private void disable(RadioButton button, String why) {
        button.setDisable(true);
        button.setTooltip(new Tooltip(why));
        reasons.put(button, why);
    }

    ExportKind kind() {
        return kindGroup.getSelectedToggle() == null ? ExportKind.DESKTOP : (ExportKind) kindGroup.getSelectedToggle().getUserData();
    }

    Toolkit toolkit() {
        return javafx.isSelected() ? Toolkit.JAVAFX : Toolkit.SWING;
    }

    /** Turns on what goes with the kind chosen, and says what's worth knowing about it. */
    private void refresh() {
        boolean webKind = kind() == ExportKind.WEB;
        swing.setDisable(webKind || AppDeckExporter.cannotExport(Toolkit.SWING).isPresent());
        javafx.setDisable(webKind || AppDeckExporter.cannotExport(Toolkit.JAVAFX).isPresent());
        assistant.setDisable(webKind);
        admin.forEach((item, box) -> box.setDisable(!webKind || item.always()));
        boolean ready = true;
        String text;
        if (webKind) {
            web = webSource.get();
            if (web.web().isEmpty()) {
                text = web.problem();
                ready = false;
            } else {
                text = "From " + web.web().get().resolve("dist") + "." + web.outOfDate().map(old -> " " + old).orElse("");
            }
        } else if (toolkit() == Toolkit.JAVAFX) {
            text = ExportText.javafxTip();
        } else {
            text = "";
        }
        for (RadioButton toolkitChoice : List.of(swing, javafx)) {
            if (!webKind && reasons.containsKey(toolkitChoice)) {
                text = (text + " " + reasons.get(toolkitChoice)).strip();
            }
        }
        note.setText(text);
        export.setDisable(!ready);
        if (stage.isShowing()) {
            stage.sizeToScene();
        }
    }

    /** Where to save it, asking before replacing a file, then the export itself. */
    private void chooseAndExport() {
        ExportKind kind = kind();
        Toolkit toolkit = toolkit();
        if (kind == ExportKind.WEB && web.outOfDate().isPresent()
                && !confirm(web.outOfDate().get() + "\n\n" + ExportText.OLD_WEB, Alert.AlertType.WARNING)) {
            return;
        }
        FileChooser chooser = new FileChooser();
        chooser.setTitle(ExportText.TITLE);
        if (Files.isDirectory(folder)) {
            chooser.setInitialDirectory(folder.toFile());
        }
        chooser.setInitialFileName(AppDeckExporter.suggestedName(AppDeckExporter.idOf(draft), kind, toolkit));
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Zip files (.zip)", "*.zip"));
        File chosen = chooser.showSaveDialog(stage);
        if (chosen == null) {
            return;
        }
        Path zip = chosen.toPath();
        if (!zip.getFileName().toString().endsWith(".zip")) {
            zip = zip.resolveSibling(zip.getFileName() + ".zip");
        }
        // The system's save dialog may have asked already; asking here as well keeps it the same everywhere.
        boolean replace = false;
        if (Files.exists(zip)) {
            if (!confirm(ExportText.replace(zip.getFileName().toString()), Alert.AlertType.CONFIRMATION)) {
                return;
            }
            replace = true;
        }
        folder = zip.toAbsolutePath().getParent();
        Set<AdminItem> chosenAdmin = EnumSet.noneOf(AdminItem.class);
        admin.forEach((item, box) -> {
            if (box.isSelected() || item.always()) {
                chosenAdmin.add(item);
            }
        });
        run(new ExportRequest(draft, installed, kind, toolkit, assistant.isSelected(), chosenAdmin,
                kind == ExportKind.WEB ? web.web() : Optional.empty(), zip, replace));
    }

    private boolean confirm(String question, Alert.AlertType type) {
        Alert box = new Alert(type, question, ButtonType.OK, ButtonType.CANCEL);
        box.initOwner(stage);
        box.setHeaderText(ExportText.TITLE);
        return box.showAndWait().equals(Optional.of(ButtonType.OK));
    }

    private void run(ExportRequest request) {
        output.clear();
        export.setDisable(true);
        close.setDisable(true);
        openFolder.setDisable(true);
        note.setText(ExportText.WORKING);
        Task<AppDeckExporter.Result> task = new Task<>() {
            @Override
            protected AppDeckExporter.Result call() throws ExportException {
                return AppDeckExporter.export(request, line -> Platform.runLater(() -> output.appendText(line + "\n")));
            }
        };
        task.setOnSucceeded(e -> {
            AppDeckExporter.Result result = task.getValue();
            lastZip = result.zip();
            output.appendText("\n" + String.join("\n", result.contents()) + "\n");
            note.setText(ExportText.done(result));
            finished();
            openFolder.setDisable(false);
        });
        task.setOnFailed(e -> {
            Throwable failure = task.getException();
            String message = failure.getMessage() == null ? failure.toString() : failure.getMessage();
            output.appendText("\n" + message + "\n");
            note.setText(message);
            finished();
            if (failure instanceof ExportException problem && !problem.problems().isEmpty()) {
                stage.close();
                onProblems.accept(problem);
            }
        });
        Thread worker = new Thread(task, "dframework-export");
        worker.setDaemon(true);
        worker.start();
    }

    private void finished() {
        export.setDisable(false);
        close.setDisable(false);
        stage.sizeToScene();
    }

    /** Opens the zip's folder in the system's file manager. */
    private void openFolder() {
        if (lastZip == null) {
            return;
        }
        try {
            OpenFolder.open(lastZip.toAbsolutePath().getParent());
        } catch (java.io.IOException e) {
            note.setText("The folder couldn't be opened: " + e.getMessage());
        }
    }

    /** For tests: the dialog's parts. */
    Node root() {
        return stage.getScene().getRoot();
    }
}
