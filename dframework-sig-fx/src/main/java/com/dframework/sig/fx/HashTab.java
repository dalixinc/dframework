package com.dframework.sig.fx;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import com.dframework.fx.notify.DToast;
import com.dframework.sig.Beside;
import com.dframework.sig.ChecksumFile;
import com.dframework.sig.ChecksumLine;
import com.dframework.sig.ExpectedHash;
import com.dframework.sig.FileCheck;
import com.dframework.sig.FileHasher;
import com.dframework.sig.HashAlgorithm;
import com.dframework.sig.HashCheck;
import com.dframework.sig.HashReport;
import com.dframework.sig.SigInfo;
import com.dframework.sig.Tone;

/** The Hash check tab: algorithm, expected hash or checksum file, Check, and the result. */
final class HashTab extends ScrollPane {

    private static final String LAST_ALGORITHM = "algorithm";
    private static final String MONO = "-fx-font-family: monospace;";

    private final SigView view;
    private final ComboBox<HashAlgorithm> algorithm = new ComboBox<>();
    private final Label caution = SigView.sentence();
    private final TextArea expected = new TextArea();
    private final Label expectedNote = SigView.sentence();
    private final Button loadSums = new Button("Load checksum file…");
    private final Button clear = new Button("Clear");
    private final Label offer = new Label();
    private final Button offerLoad = new Button("Load it");
    private final ListView<ChecksumLine> entries = new ListView<>();
    private final Button check = new Button("Check");
    private final Button stop = new Button("Stop");
    private final ProgressBar progress = new ProgressBar(0);
    private final Label progressText = new Label(" ");
    private final Label headline = new Label();
    private final Label result = SigView.sentence();
    private final TextField computed = new TextField();
    private final Button copy = new Button("Copy");

    private Optional<Path> offered = Optional.empty();
    private FileHasher hasher;
    private Task<HashCheck.Result> running;
    private HashCheck.Result last;
    private boolean filling;

    HashTab(SigView view) {
        this.view = view;
        algorithm.getItems().setAll(HashAlgorithm.values());
        algorithm.setValue(HashAlgorithm.fromName(view.context.preferences().get(LAST_ALGORITHM, "SHA-256"))
                .orElse(HashAlgorithm.SHA_256));
        algorithm.setTooltip(new Tooltip("The hash the publisher gives. SHA-256 is the usual one."));
        expected.setWrapText(true);
        expected.setPrefRowCount(2);
        expected.setStyle(MONO);
        expected.setTooltip(new Tooltip("Paste the publisher's hash: the hash alone, a line from SHA256SUMS, or the "
                + "BSD style \"SHA256 (file) = hash\""));
        entries.setPrefHeight(110);
        entries.setCellFactory(list -> new ListCell<>() {
            @Override
            protected void updateItem(ChecksumLine c, boolean empty) {
                super.updateItem(c, empty);
                setText(empty || c == null ? null
                        : (c.fileName().isEmpty() ? "(no name)" : c.fileName()) + "   " + c.hex());
            }
        });
        SigView.show(entries, false);
        SigView.show(offer, false);
        SigView.show(offerLoad, false);
        computed.setEditable(false);
        computed.setStyle(MONO + " -fx-font-weight: bold;");
        progress.setMaxWidth(Double.MAX_VALUE);
        check.setTooltip(new Tooltip("Work out the file's hash, and compare it with the expected one"));
        copy.setTooltip(new Tooltip("Copy the computed hash"));
        for (Button b : List.of(loadSums, clear, offerLoad, check, stop, copy)) {
            b.setMinWidth(Region.USE_PREF_SIZE);
        }

        GridPane form = new GridPane();
        form.setHgap(8);
        form.setVgap(6);
        ColumnConstraints labels = new ColumnConstraints();
        labels.setMinWidth(Region.USE_PREF_SIZE);
        ColumnConstraints fields = new ColumnConstraints();
        fields.setHgrow(Priority.ALWAYS);
        fields.setFillWidth(true);
        form.getColumnConstraints().addAll(labels, fields);
        HBox progressRow = new HBox(8, progress, progressText);
        progressRow.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(progress, Priority.ALWAYS);
        progressText.setMinWidth(Region.USE_PREF_SIZE);
        form.addRow(0, new Label("Algorithm"), algorithm);
        form.add(caution, 1, 1);
        form.addRow(2, new Label("Expected hash"), expected);
        form.add(expectedNote, 1, 3);
        form.add(row(loadSums, clear, offer, offerLoad), 1, 4);
        form.add(entries, 1, 5);
        form.add(row(check, stop), 1, 6);
        form.add(progressRow, 1, 7);

        Label computedLabel = new Label("Computed hash");
        computedLabel.setMinWidth(Region.USE_PREF_SIZE);
        HBox hashRow = new HBox(8, computedLabel, computed, copy);
        hashRow.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(computed, Priority.ALWAYS);
        VBox content = new VBox(8, form, headline, result, hashRow);
        content.setPadding(new Insets(10, 6, 6, 6));
        setContent(content);
        setFitToWidth(true);
        getStyleClass().add("edge-to-edge");

        algorithm.valueProperty().addListener((o, was, now) -> algorithmChosen(true));
        expected.textProperty().addListener(o -> expectedChanged());
        loadSums.setOnAction(e -> browseChecksums());
        clear.setOnAction(e -> clearExpected());
        offerLoad.setOnAction(e -> offered.ifPresent(this::loadChecksums));
        entries.getSelectionModel().selectedItemProperty().addListener((o, was, now) -> {
            if (now != null && !filling) {
                expected.setText(now.hex());
            }
        });
        check.setOnAction(e -> check());
        stop.setOnAction(e -> stop());
        copy.setOnAction(e -> copyHash());
        algorithmChosen(false);
        show(new HashReport.Status(Tone.NEUTRAL, "", HashReport.IDLE));
        updateButtons();
    }

    private static HBox row(Node... parts) {
        HBox box = new HBox(6, parts);
        box.setAlignment(Pos.CENTER_LEFT);
        return box;
    }

    void applyIcons() {
        check.setGraphic(SigView.icon("search"));
        stop.setGraphic(SigView.icon("stop"));
        copy.setGraphic(SigView.icon("copy"));
        loadSums.setGraphic(SigView.icon("open"));
    }

    HashAlgorithm algorithm() {
        return algorithm.getValue();
    }

    /** Shows MD5's warning (and a toast) or SHA-1's note, and remembers the choice. */
    private void algorithmChosen(boolean byPerson) {
        HashAlgorithm a = algorithm();
        view.context.preferences().put(LAST_ALGORITHM, a.label());
        SigView.say(caution, a == HashAlgorithm.MD5 ? Tone.BAD : Tone.WARNING, a.caution().orElse(""));
        if (byPerson && a == HashAlgorithm.MD5) {
            view.toast(DToast::warning, HashAlgorithm.MD5_WARNING);
        }
        expectedChanged();
        view.updateUnderTheHood();
    }

    void setAlgorithm(HashAlgorithm a) {
        algorithm.setValue(a);
    }

    void setExpected(String text) {
        expected.setText(text);
    }

    String cautionText() {
        return caution.getText();
    }

    String expectedNoteText() {
        return expectedNote.getText();
    }

    /** Says plainly what's wrong with the pasted hash, as it's typed. */
    private void expectedChanged() {
        Optional<String> name = view.chosenFile().map(p -> p.getFileName() == null ? "" : p.getFileName().toString());
        ExpectedHash.Reading r = ExpectedHash.read(expected.getText(), name);
        String note = "";
        Tone tone = Tone.BAD;
        if (r instanceof ExpectedHash.Problem p) {
            note = p.message();
        } else if (r instanceof ExpectedHash.Found f) {
            if (f.hash().algorithm().isPresent() && f.hash().algorithm().get() != algorithm()) {
                // The pasted line says which: choose it, as people would.
                setAlgorithm(f.hash().algorithm().get());
                return;
            }
            Optional<String> problem = f.hash().problemWith(algorithm());
            Optional<String> warning = name.flatMap(f.hash()::nameWarning);
            note = problem.or(() -> warning).orElse("");
            tone = problem.isPresent() ? Tone.BAD : Tone.WARNING;
        }
        SigView.say(expectedNote, tone, note);
        updateButtons();
    }

    private void clearExpected() {
        expected.setText("");
        entries.getItems().clear();
        SigView.show(entries, false);
    }

    /** Offers a checksum file found beside the chosen file. */
    void fileChosen(Path file) {
        offered = Beside.checksums(file).stream().findFirst();
        offer.setText(offered.map(p -> "Beside it: " + p.getFileName()).orElse(""));
        SigView.show(offer, offered.isPresent());
        SigView.show(offerLoad, offered.isPresent());
        expectedChanged();
    }

    void browseChecksums() {
        view.choose("Choose the checksum file, such as SHA256SUMS", view.besideFile()).ifPresent(this::loadChecksums);
    }

    /** Loads a checksum file, chooses its algorithm, and picks the chosen file's line. */
    void loadChecksums(Path path) {
        Optional<String> problem = FileCheck.problem(path, "the checksum file");
        if (problem.isPresent()) {
            SigView.say(expectedNote, Tone.BAD, problem.get());
            return;
        }
        ChecksumFile sums;
        try {
            sums = ChecksumFile.read(path);
        } catch (IOException | IllegalArgumentException e) {
            SigView.say(expectedNote, Tone.BAD, String.valueOf(e.getMessage()));
            return;
        }
        filling = true;
        entries.getItems().setAll(sums.entries());
        filling = false;
        SigView.show(entries, true);
        sums.suggestedAlgorithm().ifPresent(this::setAlgorithm);
        Optional<String> name = view.chosenFile().map(p -> p.getFileName().toString());
        Optional<ChecksumLine> mine = name.flatMap(sums::find);
        if (mine.isPresent()) {
            entries.getSelectionModel().select(mine.get());
            entries.scrollTo(mine.get());
            expected.setText(mine.get().hex());
        } else {
            SigView.say(expectedNote, Tone.BAD, name.isEmpty() ? "Choose the file to check, then pick its line below."
                    : path.getFileName() + " has no line for " + name.get() + ". It has: "
                    + String.join(", ", sums.names()) + ".");
        }
    }

    int checksumEntries() {
        return entries.getItems().size();
    }

    /** Works out the hash in the background, then compares it. */
    void check() {
        if (running != null) {
            return;
        }
        Optional<String> problem = FileCheck.problem(view.fileText(), "the file to check");
        if (problem.isPresent()) {
            show(new HashReport.Status(Tone.BAD, "Couldn't read", problem.get()));
            return;
        }
        Path file = view.chosenFile().orElseThrow();
        HashAlgorithm a = algorithm();
        ExpectedHash.Reading r = ExpectedHash.read(expected.getText(),
                Optional.ofNullable(file.getFileName()).map(Path::toString));
        Optional<String> want = Optional.empty();
        if (r instanceof ExpectedHash.Problem p) {
            show(new HashReport.Status(Tone.BAD, "Check the expected hash", p.message()));
            return;
        }
        if (r instanceof ExpectedHash.Found f) {
            Optional<String> wrong = f.hash().problemWith(a);
            if (wrong.isPresent()) {
                show(new HashReport.Status(Tone.BAD, "Check the expected hash", wrong.get()));
                return;
            }
            want = Optional.of(f.hash().hex());
        }
        if (a == HashAlgorithm.MD5) {
            view.toast(DToast::warning, HashAlgorithm.MD5_WARNING);
        }
        computed.setText("");
        show(new HashReport.Status(Tone.NEUTRAL, "Checking…", "Reading " + file.getFileName() + "…"));
        hasher = new FileHasher();
        FileHasher h = hasher;
        Optional<String> compareWith = want;
        Task<HashCheck.Result> task = new Task<>() {
            @Override
            protected HashCheck.Result call() {
                return HashCheck.run(h, file, a, compareWith, (read, size) -> {
                    updateProgress(read, Math.max(size, 1));
                    updateMessage(HashReport.progress(read, size));
                });
            }
        };
        progress.progressProperty().bind(task.progressProperty());
        progressText.textProperty().bind(task.messageProperty());
        task.setOnSucceeded(e -> done(() -> finished(task.getValue())));
        task.setOnFailed(e -> done(() -> show(new HashReport.Status(Tone.BAD, "Couldn't read",
                String.valueOf(task.getException())))));
        task.setOnCancelled(e -> done(() -> show(new HashReport.Status(Tone.WARNING, "Cancelled", "Stopped."))));
        running = task;
        updateButtons();
        SigView.background(task, "dframework-sig-hash");
    }

    private void done(Runnable then) {
        running = null;
        progress.progressProperty().unbind();
        progressText.textProperty().unbind();
        then.run();
        updateButtons();
    }

    private void finished(HashCheck.Result r) {
        last = r;
        view.context.audit(SigInfo.HASH_ACTION, HashReport.details(r, view.setup.system()));
        show(HashReport.status(r));
        computed.setText(r.computed());
        if (r.outcome() == HashCheck.Outcome.PASS) {
            view.toast(DToast::success, "Pass: the hash matches");
        } else if (r.outcome() == HashCheck.Outcome.MISMATCH) {
            view.toast(DToast::error, "Mismatch: the hash doesn't match");
        }
    }

    private void show(HashReport.Status s) {
        SigView.headline(headline, s.tone(), s.headline().strip());
        SigView.say(result, Tone.NEUTRAL, s.text());
    }

    void stop() {
        if (hasher != null) {
            hasher.cancel();
        }
    }

    void copyHash() {
        if (!computed.getText().isEmpty()) {
            view.copy(computed.getText(), "Copied the " + algorithm().label() + " hash");
        }
    }

    boolean isBusy() {
        return running != null;
    }

    Optional<HashCheck.Result> lastResult() {
        return Optional.ofNullable(last);
    }

    String headlineText() {
        return headline.getText();
    }

    String computedHash() {
        return computed.getText();
    }

    private void updateButtons() {
        boolean busy = running != null;
        check.setDisable(busy);
        stop.setDisable(!busy);
        algorithm.setDisable(busy);
        copy.setDisable(busy || computed.getText().isEmpty());
    }
}
