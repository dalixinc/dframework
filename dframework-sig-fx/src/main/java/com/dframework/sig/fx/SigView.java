package com.dframework.sig.fx;

import java.io.File;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.function.BiFunction;

import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.SplitPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.Tooltip;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.FileChooser;

import com.dframework.core.exec.CommandRunner;
import com.dframework.fx.FxIcons;
import com.dframework.fx.exec.FxCommandPane;
import com.dframework.fx.field.DTextField;
import com.dframework.fx.layout.DCollapsiblePane;
import com.dframework.fx.layout.Splits;
import com.dframework.fx.notify.DToast;
import com.dframework.fx.plugin.FxPluginContext;
import com.dframework.sig.Gpg;
import com.dframework.sig.GpgListener;
import com.dframework.sig.GpgReport;
import com.dframework.sig.HashReport;
import com.dframework.sig.SigInfo;
import com.dframework.sig.SigSetup;
import com.dframework.sig.Tone;

/**
 * Signature Manager's user interface for JavaFX. It mirrors the Swing view:
 * the file to check, then three tabs (Hash check, GPG signature and Keys), and
 * "Under the hood", which shows the command behind each tab, the commands run,
 * and which gpg and keyring are used. What it says and records comes from
 * {@link HashReport} and {@link GpgReport}, so the two read and audit alike.
 */
final class SigView extends BorderPane {

    static final String GOOD = "#27AE60";
    static final String WARN = "#D08C00";
    static final String BAD = "#E0443E";

    private static final String LAST_FOLDER = "lastFolder";

    final FxPluginContext context;
    final SigSetup setup;
    private final DTextField file = new DTextField();
    private final Button browse = new Button("Browse…");
    private final TabPane tabs = new TabPane();
    final HashTab hash;
    final GpgTab gpg;
    final KeysTab keys;
    private final Tab hashTab;
    private final Tab gpgTab;
    private final Tab keysTab;
    private final FxCommandPane commandPane;
    private final Label whichGpg = new Label(" ");
    private final DCollapsiblePane underTheHood;
    private Optional<Gpg> foundGpg = Optional.empty();
    private boolean gpgLooked;

    SigView(FxPluginContext context, SigSetup setup) {
        this.context = context;
        this.setup = setup;
        setPadding(new Insets(4, 12, 12, 12));
        commandPane = new FxCommandPane(context.auditLog(), context.plugin().id(), SigInfo.HASH_ACTION,
                SigInfo.GPG_ACTION);

        file.setPromptText("The download: an installer, an ISO, a zip… or drop it here");
        file.setTooltip(new Tooltip("The file to check. Type its path, choose it, or drag it onto Signature Manager."));
        browse.setTooltip(new Tooltip("Choose the file to check"));
        browse.setMinWidth(Region.USE_PREF_SIZE);
        Label label = new Label("File to check");
        label.setMinWidth(Region.USE_PREF_SIZE);
        HBox top = new HBox(8, label, file, browse);
        top.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(file, Priority.ALWAYS);
        setTop(top);

        hash = new HashTab(this);
        gpg = new GpgTab(this);
        keys = new KeysTab(this);
        hashTab = new Tab("Hash check", hash);
        gpgTab = new Tab("GPG signature", gpg);
        keysTab = new Tab("Keys", keys);
        tabs.getTabs().addAll(hashTab, gpgTab, keysTab);
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);

        whichGpg.setDisable(true);
        whichGpg.setWrapText(true);
        VBox hood = new VBox(4, whichGpg, commandPane);
        VBox.setVgrow(commandPane, Priority.ALWAYS);
        underTheHood = new DCollapsiblePane("Under the hood", hood, true);
        underTheHood.rememberState(context.preferences(), "underTheHood.expanded");
        SplitPane body = Splits.detailsBelow(tabs, underTheHood, 0.3);
        BorderPane.setMargin(body, new Insets(8, 0, 0, 0));
        setCenter(body);

        browse.setOnAction(e -> browseFile());
        file.setOnAction(e -> fileChosen());
        file.textProperty().addListener(o -> updateUnderTheHood());
        tabs.getSelectionModel().selectedItemProperty().addListener((o, was, now) -> {
            updateUnderTheHood();
            if (now == keysTab) {
                keys.firstShown();
            }
        });
        setOnDragOver(e -> {
            if (e.getDragboard().hasFiles()) {
                e.acceptTransferModes(TransferMode.COPY);
            }
            e.consume();
        });
        setOnDragDropped(e -> {
            List<File> files = e.getDragboard().getFiles();
            boolean taken = files != null && !files.isEmpty();
            if (taken) {
                chooseFile(files.get(0).toPath());
            }
            e.setDropCompleted(taken);
            e.consume();
        });
        applyIcons();
        FxIcons.onChange(this::applyIcons);
        lookForGpg();
        updateUnderTheHood();
    }

    private void applyIcons() {
        browse.setGraphic(icon("open"));
        hashTab.setGraphic(icon("file"));
        gpgTab.setGraphic(icon("certificate"));
        keysTab.setGraphic(icon("key"));
        hash.applyIcons();
        gpg.applyIcons();
        keys.applyIcons();
    }

    static Node icon(String id) {
        return FxIcons.view(FxIcons.small(id, 16), 16);
    }

    /** Finds gpg in the background, then tells the GPG and Keys tabs. */
    private void lookForGpg() {
        Task<Optional<Gpg>> task = new Task<>() {
            @Override
            protected Optional<Gpg> call() {
                return setup.findGpg();
            }
        };
        task.setOnSucceeded(e -> gpgFound(task.getValue()));
        task.setOnFailed(e -> gpgFound(Optional.empty()));
        background(task, "dframework-sig-find");
    }

    private void gpgFound(Optional<Gpg> found) {
        foundGpg = found;
        gpgLooked = true;
        whichGpg.setText(setup.describe(found));
        gpg.gpgFound(found);
        keys.gpgFound(found);
        updateUnderTheHood();
    }

    static void background(Task<?> task, String name) {
        Thread thread = new Thread(task, name);
        thread.setDaemon(true);
        thread.start();
    }

    // ---- the file ------------------------------------------------------------------------------

    /** The file to check, if a path is typed. */
    Optional<Path> chosenFile() {
        String text = file.getText() == null ? "" : file.getText().strip();
        if (text.isEmpty()) {
            return Optional.empty();
        }
        try {
            return Optional.of(Path.of(text));
        } catch (InvalidPathException e) {
            return Optional.empty();
        }
    }

    String fileText() {
        return file.getText() == null ? "" : file.getText();
    }

    void browseFile() {
        choose("Choose the file to check", null).ifPresent(this::chooseFile);
    }

    /** Sets the file to check, and offers what's beside it. */
    void chooseFile(Path chosen) {
        file.setText(chosen.toString());
        fileChosen();
    }

    private void fileChosen() {
        chosenFile().ifPresent(f -> {
            Path folder = f.toAbsolutePath().getParent();
            if (folder != null) {
                context.preferences().put(LAST_FOLDER, folder.toString());
            }
            hash.fileChosen(f);
            gpg.fileChosen(f);
        });
        updateUnderTheHood();
    }

    /** A file chooser starting in the last folder used. */
    Optional<Path> choose(String title, Path startIn) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle(title);
        File folder = startIn != null ? startIn.toFile()
                : new File(context.preferences().get(LAST_FOLDER, System.getProperty("user.home")));
        if (folder.isDirectory()) {
            chooser.setInitialDirectory(folder);
        }
        File chosen = chooser.showOpenDialog(getScene() == null ? null : getScene().getWindow());
        return Optional.ofNullable(chosen).map(File::toPath);
    }

    /** The folder a chooser for a file beside the download should start in. */
    Path besideFile() {
        return chosenFile().map(Path::toAbsolutePath).map(Path::getParent).orElse(null);
    }

    // ---- shared by the tabs ------------------------------------------------------------------------

    /** Tells the audit log about a gpg command, which the command history then lists. */
    GpgListener auditing(GpgListener toScreen) {
        return new GpgListener() {
            @Override
            public void note(String text) {
                toScreen.note(text);
            }

            @Override
            public void started(List<String> command) {
                toScreen.started(command);
            }

            @Override
            public void line(String line) {
                toScreen.line(line);
            }

            @Override
            public void finished(List<String> command, CommandRunner.Outcome outcome, boolean timedOut) {
                context.audit(SigInfo.GPG_ACTION, GpgReport.keysDetails(command, outcome, timedOut));
                toScreen.finished(command, outcome, timedOut);
            }
        };
    }

    void updateUnderTheHood() {
        if (hash == null || gpg == null || keys == null) {
            return;   // still being built
        }
        Tab tab = tabs.getSelectionModel().getSelectedItem();
        if (tab == hashTab) {
            commandPane.setCaption(HashReport.CAPTION);
            commandPane.setCommand(HashReport.display(hash.algorithm(),
                    chosenFile().orElse(Path.of(SigSetup.FILE)), setup.system()));
        } else if (tab == gpgTab) {
            commandPane.setCaption(gpg.caption());
            commandPane.setCommand(gpg.preview(foundGpg));
        } else {
            commandPane.setCaption(GpgReport.KEYS_CAPTION);
            commandPane.setCommand(setup.previewList(foundGpg));
        }
    }

    String underTheHoodCommand() {
        return commandPane.getCommand();
    }

    void selectTab(int index) {
        tabs.getSelectionModel().select(index);
    }

    boolean gpgLooked() {
        return gpgLooked;
    }

    String whichGpgText() {
        return whichGpg.getText();
    }

    void copy(String text, String said) {
        ClipboardContent content = new ClipboardContent();
        content.putString(text);
        Clipboard.getSystemClipboard().setContent(content);
        toast(DToast::info, said);
    }

    /** Shows a toast, if the view is in a window (it isn't in some tests). */
    void toast(BiFunction<Node, String, DToast> kind, String message) {
        if (getScene() != null && getScene().getWindow() != null && getScene().getWindow().isShowing()) {
            kind.apply(this, message);
        }
    }

    static String style(Tone tone) {
        return switch (tone) {
            case NEUTRAL -> "";
            case GOOD -> "-fx-text-fill: " + GOOD + ";";
            case WARNING -> "-fx-text-fill: " + WARN + ";";
            case BAD -> "-fx-text-fill: " + BAD + ";";
        };
    }

    /** A sentence that wraps: for results and notes. */
    static Label sentence() {
        Label l = new Label();
        l.setWrapText(true);
        l.setMaxWidth(Double.MAX_VALUE);
        l.setMinHeight(Region.USE_PREF_SIZE);
        show(l, false);
        return l;
    }

    /** Shows a sentence in its tone, hiding it while there's nothing to say. */
    static void say(Label l, Tone tone, String text) {
        l.setStyle(style(tone));
        l.setText(text);
        show(l, !text.isBlank());
    }

    static void show(Node n, boolean shown) {
        n.setVisible(shown);
        n.setManaged(shown);
    }

    /** A large result headline, in its tone. */
    static void headline(Label l, Tone tone, String text) {
        l.setStyle("-fx-font-size: 1.5em; -fx-font-weight: bold; " + style(tone));
        l.setText(text);
        show(l, !text.isBlank());
    }

    // ---- commands ----------------------------------------------------------------------------------

    void checkHash() {
        selectTab(0);
        hash.check();
    }

    void copyHash() {
        hash.copyHash();
    }

    void browseChecksums() {
        selectTab(0);
        hash.browseChecksums();
    }

    void verify() {
        selectTab(1);
        gpg.verify();
    }

    void copyFingerprint() {
        gpg.copyFingerprint();
    }

    void showKeys() {
        selectTab(2);
        keys.refresh();
    }

    void stop() {
        hash.stop();
        gpg.stop();
        keys.stop();
    }

    void focusFile() {
        file.requestFocus();
    }

    void toggleUnderTheHood() {
        underTheHood.setExpanded(!underTheHood.isExpanded());
    }

    boolean isBusy() {
        return hash.isBusy() || gpg.isBusy() || keys.isBusy();
    }

    /** Stops whatever is running and detaches from the audit log. */
    void dispose() {
        stop();
        commandPane.dispose();
    }
}
