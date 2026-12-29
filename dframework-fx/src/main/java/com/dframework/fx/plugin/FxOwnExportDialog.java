package com.dframework.fx.plugin;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.RadioButton;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleGroup;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;

import com.dframework.core.export.AppDeckExporter;
import com.dframework.core.export.ExportException;
import com.dframework.core.export.ExportKind;
import com.dframework.core.export.ExportText;
import com.dframework.core.export.OpenFolder;
import com.dframework.core.export.OwnExport;
import com.dframework.core.applet.AppletConfig;
import com.dframework.core.export.OwnProgram;
import com.dframework.core.export.OwnSite;
import com.dframework.core.export.Toolkit;
import com.dframework.fx.applet.FxApplet;

/**
 * Exports an App Deck that's a program of its own, from that program, the same as Swing's (DOwnExportDialog): one of three
 * kinds, where to save it, and one Export button, then how it's getting on. The work is {@link OwnExport}'s, off the JavaFX
 * thread.
 */
public final class FxOwnExportDialog {

    private final OwnExport export;
    private final Stage stage = new Stage();
    private final ToggleGroup group = new ToggleGroup();
    private final Map<ExportKind, RadioButton> kinds = new EnumMap<>(ExportKind.class);
    private final TextField place = new TextField();
    private final Button browse = new Button(ExportText.BROWSE);
    private final Label note = wrapped("");
    private final ProgressBar busy = new ProgressBar();
    private final TextArea output = new TextArea();
    private final Button start = new Button(ExportText.START);
    private final Button openFolder = new Button(ExportText.OPEN_FOLDER);
    private final Button close = new Button("Close");
    /** The name last suggested, to change with the kind unless another was typed. */
    private String suggested = "";
    private Path lastZip;

    /** @param folder where to offer to save it */
    FxOwnExportDialog(Window owner, OwnExport export, Path folder) {
        this.export = export;
        VBox form = new VBox(4, wrapped(export.intro()), heading(ExportText.KIND));
        for (ExportKind kind : OwnExport.KINDS) {
            RadioButton button = new RadioButton(kind.label());
            button.setToggleGroup(group);
            button.setUserData(kind);
            kinds.put(kind, button);
            Optional<String> why = export.cannot(kind);
            button.setDisable(why.isPresent());
            Label about = wrapped(export.sentence(kind) + why.map(reason -> "\nNot here: " + reason).orElse(""));
            about.setPadding(new Insets(0, 0, 4, 24));
            button.setAccessibleHelp(about.getText());
            form.getChildren().addAll(button, about);
        }
        place.setText(folder.toString());
        place.setAccessibleText(ExportText.WHERE);
        HBox.setHgrow(place, Priority.ALWAYS);
        busy.setMaxWidth(Double.MAX_VALUE);
        busy.managedProperty().bind(busy.visibleProperty());
        busy.setVisible(false);
        form.getChildren().addAll(heading(ExportText.WHERE), new HBox(6, place, browse), note, busy);

        output.setEditable(false);
        output.setPrefRowCount(8);
        output.setStyle("-fx-font-family: monospace;");
        VBox.setVgrow(output, Priority.ALWAYS);
        openFolder.setDisable(true);
        start.setDefaultButton(true);
        browse.setOnAction(e -> browse());
        start.setOnAction(e -> start());
        openFolder.setOnAction(e -> openFolder());
        close.setOnAction(e -> stage.close());
        HBox buttons = new HBox(8, openFolder, start, close);
        buttons.setAlignment(Pos.CENTER_RIGHT);
        BorderPane root = new BorderPane(new VBox(4, new Label(ExportText.PROGRESS), output), form, null, buttons, null);
        BorderPane.setMargin(form, new Insets(0, 0, 8, 0));
        BorderPane.setMargin(buttons, new Insets(8, 0, 0, 0));
        root.setPadding(new Insets(12));
        root.setPrefSize(700, 620);

        stage.initOwner(owner);
        stage.initModality(Modality.WINDOW_MODAL);
        stage.setTitle(export.title());
        stage.setScene(new Scene(root));
        // Not while it's working: the export would carry on unseen.
        stage.setOnCloseRequest(e -> {
            if (close.isDisable()) {
                e.consume();
            }
        });
        stage.getScene().addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() == KeyCode.ESCAPE && !close.isDisable()) {
                stage.close();
                e.consume();
            }
        });
        export.first().ifPresent(kind -> kinds.get(kind).setSelected(true));
        refresh();
        group.selectedToggleProperty().addListener((seen, was, now) -> refresh());
    }

    /**
     * The export of an App Deck that's this program.
     *
     * @param main its main class
     * @param deck the App Deck it's showing
     */
    public static OwnExport of(OwnProgram program, Class<?> main, AppletConfig deck) {
        return OwnExport.onDesktop(program, Toolkit.JAVAFX, deck, FxPluginHost.discover(), OwnSite.find(program, OwnSite.usualStarts(main)));
    }

    /** Puts it on the File menu. */
    public static void addToMenu(FxApplet applet, OwnExport export) {
        applet.addFileCommand(export.title() + "…", null, () -> open(applet.stage(), export));
    }

    /** Puts it in a group of the Outlook bar. It opens over the screen, which stays. */
    public static void addToBar(FxApplet applet, String group, OwnExport export) {
        applet.addBarCommand(group, export.title(), OwnExport.ICON, () -> open(applet.stage(), export));
    }

    /** Opens it over {@code owner}, which can't be used until it closes. */
    public static void open(Window owner, OwnExport export) {
        new FxOwnExportDialog(owner, export, Path.of(System.getProperty("user.home"))).stage.show();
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

    private Optional<ExportKind> kind() {
        return Optional.ofNullable(group.getSelectedToggle()).map(toggle -> (ExportKind) toggle.getUserData());
    }

    /** Suggests a name for the kind chosen, and says what's worth knowing about it. */
    private void refresh() {
        Optional<ExportKind> kind = kind();
        start.setDisable(kind.isEmpty());
        kind.ifPresent(chosen -> {
            String name = export.fileName(chosen);
            String now = place.getText();
            if (now.endsWith(suggested)) {
                place.setText(now.substring(0, now.length() - suggested.length())
                        + (suggested.isEmpty() && !now.endsWith(File.separator) ? File.separator : "") + name);
                suggested = name;
            }
            note.setText(export.warning(chosen).orElse(""));
        });
    }

    private void browse() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle(export.title());
        File now = new File(place.getText());
        if (now.getParentFile() != null && now.getParentFile().isDirectory()) {
            chooser.setInitialDirectory(now.getParentFile());
        }
        chooser.setInitialFileName(now.getName());
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Zip files (.zip)", "*.zip"));
        File chosen = chooser.showSaveDialog(stage);
        if (chosen != null) {
            place.setText(chosen.getPath());
        }
    }

    private void start() {
        Path zip;
        try {
            zip = OwnExport.place(place.getText());
        } catch (ExportException e) {
            note.setText(e.getMessage());
            return;
        }
        place.setText(zip.toString());
        boolean there = Files.exists(zip);
        if (there) {
            Alert box = new Alert(Alert.AlertType.CONFIRMATION, ExportText.replace(zip.getFileName().toString()), ButtonType.OK,
                    ButtonType.CANCEL);
            box.initOwner(stage);
            box.setHeaderText(export.title());
            if (!box.showAndWait().equals(Optional.of(ButtonType.OK))) {
                return;
            }
        }
        run(kind().orElseThrow(), zip, there);
    }

    private void working(boolean on) {
        busy.setVisible(on);
        kinds.forEach((kind, button) -> button.setDisable(on || export.cannot(kind).isPresent()));
        for (Node each : List.of(place, browse, start, close)) {
            each.setDisable(on);
        }
    }

    private void run(ExportKind kind, Path zip, boolean replace) {
        output.clear();
        openFolder.setDisable(true);
        note.setText(ExportText.WORKING);
        working(true);
        Task<AppDeckExporter.Result> task = new Task<>() {
            @Override
            protected AppDeckExporter.Result call() throws ExportException {
                return export.export(kind, zip, replace, line -> Platform.runLater(() -> output.appendText(line + "\n")));
            }
        };
        task.setOnSucceeded(e -> {
            working(false);
            lastZip = task.getValue().zip();
            openFolder.setDisable(false);
            note.setText(ExportText.done(task.getValue()));
        });
        task.setOnFailed(e -> {
            working(false);
            Throwable failure = task.getException();
            String message = failure.getMessage() == null ? failure.toString() : failure.getMessage();
            output.appendText("\n" + message + "\n");
            note.setText(message);
        });
        Thread worker = new Thread(task, "dframework-export");
        worker.setDaemon(true);
        worker.start();
    }

    private void openFolder() {
        try {
            OpenFolder.open(lastZip.toAbsolutePath().getParent());
        } catch (IOException e) {
            note.setText("The folder couldn't be opened: " + e.getMessage());
        }
    }

    /** For tests: its window. */
    Stage stage() {
        return stage;
    }
}
