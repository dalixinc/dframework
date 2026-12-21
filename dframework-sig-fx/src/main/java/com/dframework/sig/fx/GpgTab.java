package com.dframework.sig.fx;

import java.nio.file.Path;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Orientation;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import com.dframework.core.exec.CommandLines;
import com.dframework.fx.field.DTextField;
import com.dframework.fx.notify.DToast;
import com.dframework.fx.table.DTableView;
import com.dframework.sig.Beside;
import com.dframework.sig.FileCheck;
import com.dframework.sig.Gpg;
import com.dframework.sig.GpgListener;
import com.dframework.sig.GpgReport;
import com.dframework.sig.GpgRunner;
import com.dframework.sig.GpgVerdict;
import com.dframework.sig.SigInfo;
import com.dframework.sig.SigSetup;
import com.dframework.sig.SignatureCheck;
import com.dframework.sig.Tone;

/** The GPG signature tab: the signature, an optional key file, Verify, the result, and gpg's own output. */
final class GpgTab extends VBox {

    private final SigView view;
    private final Label banner = SigView.sentence();
    private final DTextField signature = new DTextField();
    private final Button browseSignature = new Button("Browse…");
    private final DTextField key = new DTextField();
    private final Button browseKey = new Button("Browse…");
    private final Button clearKey = new Button("Clear");
    private final Label keyNote = SigView.sentence();
    private final Button verify = new Button("Verify");
    private final Button stop = new Button("Stop");
    private final Label headline = new Label();
    private final Label result = SigView.sentence();
    private final DTableView<Map.Entry<String, String>> detailTable = new DTableView<>();
    private final Button copyFingerprint = new Button("Copy fingerprint");
    private final TextArea output = new TextArea();

    private Optional<Gpg> gpg = Optional.empty();
    private boolean gpgKnown;
    private GpgRunner runner;
    private Task<SignatureCheck.Result> running;
    private SignatureCheck.Result last;

    GpgTab(SigView view) {
        super(8);
        this.view = view;
        setPadding(new Insets(10, 6, 6, 6));
        signature.setPromptText("file.iso.asc, .sig or .gpg");
        signature.setTooltip(new Tooltip("The detached signature the publisher gives beside the download"));
        key.setPromptText("Optional: the publisher's public key, .asc or .gpg");
        key.setTooltip(new Tooltip("Check against this key, in a temporary keyring, instead of your own keyring"));
        verify.setTooltip(new Tooltip("Check the signature with gpg"));
        output.setEditable(false);
        output.setStyle("-fx-font-family: monospace;");
        output.setPrefRowCount(5);
        for (Button b : List.of(browseSignature, browseKey, clearKey, verify, stop, copyFingerprint)) {
            b.setMinWidth(Region.USE_PREF_SIZE);
        }

        TableColumn<Map.Entry<String, String>, String> field = DTableView.column("Field", Map.Entry::getKey);
        field.setPrefWidth(110);
        TableColumn<Map.Entry<String, String>, String> value = DTableView.column("Value", Map.Entry::getValue);
        value.setPrefWidth(400);
        detailTable.getColumns().add(field);
        detailTable.getColumns().add(value);
        detailTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_LAST_COLUMN);
        detailTable.setEmptyText("The signer, the key's fingerprint and the date appear here.");
        detailTable.setMinHeight(80);
        detailTable.setFixedCellSize(28);

        GridPane form = new GridPane();
        form.setHgap(8);
        form.setVgap(6);
        ColumnConstraints labels = new ColumnConstraints();
        labels.setMinWidth(Region.USE_PREF_SIZE);
        ColumnConstraints fields = new ColumnConstraints();
        fields.setHgrow(Priority.ALWAYS);
        form.getColumnConstraints().addAll(labels, fields);
        form.addRow(0, new Label("Signature file"), fieldRow(signature, browseSignature));
        form.addRow(1, new Label("Public key file"), fieldRow(key, browseKey, clearKey));
        form.add(keyNote, 1, 2);
        HBox buttons = new HBox(6, verify, stop);
        buttons.setAlignment(Pos.CENTER_LEFT);
        form.add(buttons, 1, 3);

        // The details and gpg's own output side by side, so both have height in a small window.
        Region gap = new Region();
        HBox.setHgrow(gap, Priority.ALWAYS);
        HBox copyRow = new HBox(gap, copyFingerprint);
        VBox details = new VBox(4, new Label("What gpg found"), detailTable, copyRow);
        VBox.setVgrow(detailTable, Priority.ALWAYS);
        VBox raw = new VBox(4, new Label("gpg's own output"), output);
        VBox.setVgrow(output, Priority.ALWAYS);
        SplitPane split = new SplitPane(details, raw);
        split.setOrientation(Orientation.HORIZONTAL);
        split.setDividerPositions(0.55);
        VBox.setVgrow(split, Priority.ALWAYS);
        getChildren().addAll(banner, form, headline, result, split);

        browseSignature.setOnAction(e -> view.choose("Choose the signature file", view.besideFile())
                .ifPresent(p -> signature.setText(p.toString())));
        browseKey.setOnAction(e -> view.choose("Choose the publisher's public key file", view.besideFile())
                .ifPresent(p -> key.setText(p.toString())));
        clearKey.setOnAction(e -> key.setText(""));
        signature.textProperty().addListener(o -> inputsChanged());
        key.textProperty().addListener(o -> inputsChanged());
        verify.setOnAction(e -> verify());
        stop.setOnAction(e -> stop());
        copyFingerprint.setOnAction(e -> copyFingerprint());
        show(new GpgReport.Status(Tone.NEUTRAL, "", GpgReport.IDLE));
        inputsChanged();
    }

    private static HBox fieldRow(Node field, Node... buttons) {
        HBox box = new HBox(6, field);
        box.getChildren().addAll(buttons);
        box.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(field, Priority.ALWAYS);
        return box;
    }

    void applyIcons() {
        verify.setGraphic(SigView.icon("certificate"));
        stop.setGraphic(SigView.icon("stop"));
        copyFingerprint.setGraphic(SigView.icon("copy"));
        browseSignature.setGraphic(SigView.icon("open"));
        browseKey.setGraphic(SigView.icon("key"));
    }

    void gpgFound(Optional<Gpg> found) {
        gpg = found;
        gpgKnown = true;
        verify.setTooltip(new Tooltip(found.map(g -> "Check the signature with " + g.program()
                + (g.version().isEmpty() ? "" : " (" + g.version() + ")")).orElse("gpg isn't installed here")));
        SigView.say(banner, Tone.WARNING, found.isEmpty() ? GpgReport.missingGpg(s -> s, s -> s) : "");
        updateButtons();
    }

    /** Fills in the signature found beside the download, if the box is empty. */
    void fileChosen(Path file) {
        if (text(signature).isBlank()) {
            Beside.signatures(file).stream().findFirst().ifPresent(p -> signature.setText(p.toString()));
        }
        inputsChanged();
    }

    private static String text(DTextField f) {
        return f.getText() == null ? "" : f.getText();
    }

    void setSignature(Path p) {
        signature.setText(p.toString());
    }

    void setKey(Optional<Path> p) {
        key.setText(p.map(Path::toString).orElse(""));
    }

    private Optional<Path> keyFile() {
        String k = text(key).strip();
        return k.isEmpty() ? Optional.empty() : Optional.of(Path.of(k));
    }

    private void inputsChanged() {
        SigView.say(keyNote, Tone.GOOD, text(key).isBlank() ? "" : GpgReport.KEY_FILE_NOTE);
        view.updateUnderTheHood();
        updateButtons();
    }

    String keyNoteText() {
        return keyNote.getText();
    }

    String caption() {
        return text(key).isBlank() ? GpgReport.CAPTION
                : "After importing the key file into a temporary keyring, this is the gpg command that runs:";
    }

    String preview(Optional<Gpg> found) {
        Path file = view.chosenFile().orElse(Path.of(SigSetup.FILE));
        Path sig = text(signature).isBlank() ? Path.of(SigSetup.SIGNATURE) : Path.of(text(signature).strip());
        try {
            return view.setup.previewVerify(found, file, sig, keyFile());
        } catch (RuntimeException e) {
            return "";
        }
    }

    /** Checks the signature in the background. */
    void verify() {
        if (running != null || gpg.isEmpty()) {
            return;
        }
        Optional<String> problem = FileCheck.problem(view.fileText(), "the file to check")
                .or(() -> FileCheck.problem(text(signature), "the signature file"))
                .or(() -> text(key).isBlank() ? Optional.empty() : FileCheck.problem(text(key), "the public key file"));
        if (problem.isPresent()) {
            show(new GpgReport.Status(Tone.BAD, "Couldn't check", problem.get()));
            return;
        }
        SignatureCheck.Request request = new SignatureCheck.Request(view.chosenFile().orElseThrow(),
                Path.of(text(signature).strip()), keyFile());
        output.clear();
        detailTable.getSourceItems().clear();
        show(new GpgReport.Status(Tone.NEUTRAL, "Checking…", request.publicKey().map(GpgReport::temporaryNote)
                .orElse(GpgReport.CHECKING_KEYRING)));
        runner = view.setup.runner();
        GpgRunner r = runner;
        Gpg g = gpg.get();
        GpgListener toScreen = new GpgListener() {
            @Override
            public void note(String text) {
                Platform.runLater(() -> output.appendText("# " + text + "\n"));
            }

            @Override
            public void started(List<String> command) {
                Platform.runLater(() -> output.appendText("$ " + CommandLines.display(command) + "\n"));
            }

            @Override
            public void line(String line) {
                Platform.runLater(() -> output.appendText(line + "\n"));
            }
        };
        GpgListener listener = view.auditing(toScreen);
        Task<SignatureCheck.Result> task = new Task<>() {
            @Override
            protected SignatureCheck.Result call() {
                return SignatureCheck.run(g, r, request, view.setup.keyringHome(), listener);
            }
        };
        // After the listener's lines, which are queued on the JavaFX thread before this.
        task.setOnSucceeded(e -> Platform.runLater(() -> finished(request, task.getValue())));
        task.setOnFailed(e -> {
            running = null;
            show(new GpgReport.Status(Tone.BAD, "Couldn't check", String.valueOf(task.getException())));
            updateButtons();
        });
        running = task;
        updateButtons();
        SigView.background(task, "dframework-sig-verify");
    }

    private void finished(SignatureCheck.Request request, SignatureCheck.Result r) {
        running = null;
        last = r;
        view.context.audit(SigInfo.VERIFY_ACTION, GpgReport.details(request, r));
        GpgReport.Status s = GpgReport.status(r);
        show(s);
        detailTable.getSourceItems().setAll(GpgReport.details(r, ZoneId.systemDefault()));
        if (r.commands().isEmpty()) {
            output.setText(String.join("\n", r.output()));
        }
        switch (r.verdict().outcome()) {
            case TRUSTED, NOT_TRUSTED -> view.toast(s.tone() == Tone.GOOD ? DToast::success : DToast::warning,
                    s.headline());
            case BAD, EXPIRED_OR_REVOKED -> view.toast(DToast::error, s.headline());
            default -> { }
        }
        updateButtons();
    }

    private void show(GpgReport.Status s) {
        SigView.headline(headline, s.tone(), s.headline().strip());
        SigView.say(result, Tone.NEUTRAL, s.text());
    }

    void stop() {
        if (runner != null) {
            runner.cancel();
        }
    }

    void copyFingerprint() {
        if (last != null && !last.verdict().fingerprint().isEmpty()) {
            view.copy(last.verdict().fingerprint(), "Copied the fingerprint");
        }
    }

    boolean isBusy() {
        return running != null;
    }

    boolean gpgKnown() {
        return gpgKnown;
    }

    Optional<SignatureCheck.Result> lastResult() {
        return Optional.ofNullable(last);
    }

    String headlineText() {
        return headline.getText();
    }

    String outputText() {
        return output.getText();
    }

    boolean bannerShown() {
        return banner.isVisible();
    }

    /** For tests: whether the outcome is this one. */
    boolean outcomeIs(GpgVerdict.Outcome o) {
        return last != null && last.verdict().outcome() == o;
    }

    private void updateButtons() {
        boolean busy = running != null;
        verify.setDisable(busy || gpg.isEmpty());
        stop.setDisable(!busy);
        copyFingerprint.setDisable(last == null || last.verdict().fingerprint().isEmpty());
    }
}
