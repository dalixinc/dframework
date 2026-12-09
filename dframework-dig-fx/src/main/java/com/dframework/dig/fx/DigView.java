package com.dframework.dig.fx;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;

import javafx.application.Platform;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.scene.control.Spinner;
import javafx.scene.control.SplitPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.TitledPane;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import atlantafx.base.controls.ToggleSwitch;

import com.dframework.core.exec.CommandRunner;
import com.dframework.core.table.TableFilter;
import com.dframework.dig.DigCommand;
import com.dframework.dig.DigExplainPrompt;
import com.dframework.dig.DigInfo;
import com.dframework.dig.DigInput;
import com.dframework.dig.DigOptions;
import com.dframework.dig.DigOutput;
import com.dframework.dig.DigReport;
import com.dframework.fx.ai.FxExplainPane;
import com.dframework.fx.exec.FxCommandPane;
import com.dframework.fx.field.DTextField;
import com.dframework.fx.layout.Splits;
import com.dframework.fx.notify.DToast;
import com.dframework.fx.plugin.FxPluginContext;

/**
 * The DNS Dig user interface for JavaFX: the form, the results, and "Under
 * the hood". It mirrors the Swing view; what it says and records comes from
 * {@link DigReport}, so the two read and audit alike.
 */
final class DigView extends BorderPane {

    private static final String GOOD = "#27AE60";
    private static final String WARN = "#D08C00";
    private static final String BAD = "#E0443E";
    private static final List<String> COLUMNS = List.of("Section", "Name", "TTL", "Class", "Type", "Data");

    private final FxPluginContext context;
    private final boolean digAvailable;

    private final DTextField name = new DTextField();
    private final ComboBox<String> type = new ComboBox<>(FXCollections.observableArrayList(DigOptions.TYPES));
    private final DTextField server = new DTextField();
    private final Spinner<Integer> timeout = new Spinner<>(1, 30, DigOptions.DEFAULT_TIMEOUT);
    private final Map<DigOptions.Flag, ToggleSwitch> switches = new EnumMap<>(DigOptions.Flag.class);
    private final Button run = new Button("Dig");
    private final Button stop = new Button("Stop");
    private final Button explain = new Button("Explain with AI");
    private final FxExplainPane explainPane;
    private final Tab explainTab;
    /** The last finished run, for explaining: display command, exit code, output. */
    private LastRun lastRun;

    private record LastRun(String command, int exitCode, List<String> lines) {
    }

    private final Label status = new Label(" ");
    private final ObservableList<DigOutput.DnsRecord> records = FXCollections.observableArrayList();
    private final FilteredList<DigOutput.DnsRecord> shownRecords = new FilteredList<>(records);
    private final TableView<DigOutput.DnsRecord> answers = new TableView<>(shownRecords);
    private final TextArea raw = new TextArea();
    private final TabPane results = new TabPane();
    private final Tab answersTab;
    private final Tab rawTab;

    private final FxCommandPane commandPane;
    private final TitledPane underTheHood;

    private CommandRunner runner;

    DigView(FxPluginContext context) {
        this.context = context;
        this.digAvailable = CommandRunner.locate(DigCommand.EXECUTABLE).isPresent();
        this.explainPane = context.ai()
                .map(ai -> new FxExplainPane(ai, context.auditLog(), context.plugin().id(), context.preferences()))
                .orElse(null);
        this.commandPane = new FxCommandPane(context.auditLog(), context.plugin().id(), DigInfo.RUN_ACTION);
        commandPane.setCaption("This is the command that runs when you press Dig:");
        setPadding(new Insets(4, 12, 12, 12));

        VBox top = new VBox(6);
        if (!digAvailable) {
            top.getChildren().add(missingDigBanner());
        }
        top.getChildren().addAll(form(), status);
        setTop(top);

        raw.setEditable(false);
        raw.setStyle("-fx-font-family: monospace;");
        answersTab = new Tab("Answers", answersView());
        rawTab = new Tab("Raw output", raw);
        results.getTabs().addAll(answersTab, rawTab);
        if (explainPane != null) {
            explainTab = new Tab("AI explanation", explainPane);
            results.getTabs().add(explainTab);
            explainPane.runningProperty().addListener((o, was, now) -> updateButtons());
        } else {
            explainTab = null;
        }
        results.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);

        underTheHood = new TitledPane("Under the hood", commandPane);
        underTheHood.setExpanded(context.preferences().getBoolean("underTheHood.expanded", true));
        underTheHood.expandedProperty().addListener((o, was, now) ->
                context.preferences().putBoolean("underTheHood.expanded", now));

        // A split, so the details never squeeze the results; collapsing gives the room back.
        SplitPane body = Splits.detailsBelow(results, underTheHood, 0.4);
        BorderPane.setMargin(body, new Insets(8, 0, 0, 0));
        setCenter(body);

        restoreSettings();
        wireUp();
        updatePreview();
        updateButtons();
    }

    // ---- building the form -------------------------------------------------------------

    private GridPane form() {
        name.setInputFilter(DigInput.nameFilter());
        name.setValidator(DigInput.nameValidator(this::isReverse));
        name.setPromptText("example.com");
        name.setPrefColumnCount(26);
        server.setInputFilter(DigInput.serverFilter());
        server.setValidator(DigInput.serverValidator());
        server.setPromptText("system resolver");
        server.setPrefColumnCount(16);
        timeout.setPrefWidth(80);
        run.setTooltip(new Tooltip("Run dig (Enter)"));

        MenuButton presets = new MenuButton();
        presets.setTooltip(new Tooltip("Choose a public DNS server"));
        for (Map.Entry<String, String> preset : DigReport.SERVERS) {
            MenuItem item = new MenuItem(preset.getKey());
            item.setOnAction(e -> server.setText(preset.getValue()));
            presets.getItems().add(item);
        }

        GridPane grid = new GridPane();
        grid.setHgap(8);
        grid.setVgap(6);
        HBox buttons = new HBox(8, run, stop);
        if (context.ai().isPresent()) {
            explain.setTooltip(new Tooltip("Have " + context.ai().get().name()
                    + " explain the last result in plain English"));
            buttons.getChildren().add(explain);
        }
        grid.addRow(0, new Label("Name"), name, new Label("Type"), type, buttons);
        GridPane.setHgrow(name, Priority.ALWAYS);

        HBox serverRow = new HBox(4, server, presets);
        HBox.setHgrow(server, Priority.ALWAYS);
        HBox timeoutRow = new HBox(4, timeout, new Label("s"));
        timeoutRow.setAlignment(Pos.CENTER_LEFT);
        grid.addRow(1, new Label("Server"), serverRow, new Label("Timeout"), timeoutRow);

        FlowPane options = new FlowPane(14, 4);
        for (DigOptions.Flag flag : DigOptions.Flag.values()) {
            ToggleSwitch toggle = new ToggleSwitch(flag.label());
            toggle.setTooltip(new Tooltip(flag.description()));
            switches.put(flag, toggle);
            options.getChildren().add(toggle);
        }
        grid.add(options, 0, 2, 5, 1);
        return grid;
    }

    private VBox answersView() {
        TextField filter = new TextField();
        filter.setPromptText("Filter answers");
        filter.textProperty().addListener((o, was, query) -> {
            List<TableFilter.Term> terms = TableFilter.parse(query, COLUMNS);
            shownRecords.setPredicate(terms.isEmpty() ? null
                    : r -> TableFilter.matches(terms, c -> cellText(r, c), COLUMNS.size()));
        });

        answers.getColumns().add(column("Section", DigOutput.DnsRecord::section, 80));
        answers.getColumns().add(column("Name", DigOutput.DnsRecord::name, 200));
        TableColumn<DigOutput.DnsRecord, Integer> ttl = new TableColumn<>("TTL");
        ttl.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue().ttl()));
        ttl.setPrefWidth(70);
        answers.getColumns().add(ttl);
        answers.getColumns().add(column("Class", DigOutput.DnsRecord::dnsClass, 60));
        answers.getColumns().add(column("Type", DigOutput.DnsRecord::type, 70));
        answers.getColumns().add(column("Data", DigOutput.DnsRecord::data, 300));
        answers.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_LAST_COLUMN);   // Data takes what's left
        answers.setPlaceholder(new Label("No records yet. Enter a name and press Dig."));
        VBox.setVgrow(answers, Priority.ALWAYS);

        VBox box = new VBox(6, filter, answers);
        box.setPadding(new Insets(6, 0, 0, 0));
        return box;
    }

    private static TableColumn<DigOutput.DnsRecord, String> column(String title,
            Function<DigOutput.DnsRecord, String> value, double width) {
        TableColumn<DigOutput.DnsRecord, String> column = new TableColumn<>(title);
        column.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(value.apply(c.getValue())));
        column.setPrefWidth(width);
        return column;
    }

    private static String cellText(DigOutput.DnsRecord r, int column) {
        Object value = switch (column) {
            case 0 -> r.section();
            case 1 -> r.name();
            case 2 -> r.ttl();
            case 3 -> r.dnsClass();
            case 4 -> r.type();
            default -> r.data();
        };
        return value == null ? "" : value.toString();
    }

    private Label missingDigBanner() {
        Label banner = new Label(DigReport.MISSING_DIG);
        banner.setWrapText(true);
        banner.setStyle("-fx-text-fill: " + BAD + "; -fx-font-weight: bold;");
        banner.setPadding(new Insets(4, 0, 4, 0));
        return banner;
    }

    private void wireUp() {
        name.textProperty().addListener(o -> updatePreview());
        server.textProperty().addListener(o -> updatePreview());
        type.valueProperty().addListener(o -> updatePreview());
        timeout.valueProperty().addListener(o -> updatePreview());
        switches.forEach((flag, toggle) -> toggle.selectedProperty().addListener((o, was, on) -> {
            if (flag == DigOptions.Flag.REVERSE) {
                type.setDisable(on);
                name.setValidator(DigInput.nameValidator(this::isReverse));   // re-check with the new rule
                name.setPromptText(on ? "8.8.8.8" : "example.com");
            }
            if (flag == DigOptions.Flag.SHORT) {
                switches.get(DigOptions.Flag.ANSWER_ONLY).setDisable(on);
            }
            updatePreview();
        }));
        name.setOnAction(e -> run());
        server.setOnAction(e -> run());
        run.setOnAction(e -> run());
        stop.setOnAction(e -> cancel());
        explain.setOnAction(e -> explainResult());
    }

    // ---- behaviour ------------------------------------------------------------------------

    private boolean isReverse() {
        ToggleSwitch reverse = switches.get(DigOptions.Flag.REVERSE);
        return reverse != null && reverse.isSelected();
    }

    DigOptions currentOptions() {
        Set<DigOptions.Flag> flags = EnumSet.noneOf(DigOptions.Flag.class);
        switches.forEach((flag, toggle) -> {
            if (toggle.isSelected()) {
                flags.add(flag);
            }
        });
        return new DigOptions(name.getText(), type.getValue(), server.getText(), flags, timeout.getValue());
    }

    /** The command as it stands, for the preview. "NAME" stands in until a name is typed. */
    String previewCommand() {
        return DigReport.preview(currentOptions());
    }

    private void updatePreview() {
        commandPane.setCommand(previewCommand());
    }

    /** Runs dig with the form's current options. */
    void run() {
        if (runner != null || !digAvailable) {
            return;
        }
        boolean nameOk = name.validateInput();
        boolean serverOk = server.validateInput();
        if (!nameOk || !serverOk) {
            (nameOk ? server : name).requestFocus();
            return;
        }
        DigOptions options = currentOptions();
        List<String> command = DigCommand.arguments(options);
        String display = DigCommand.display(command);
        DigReport.save(context.preferences(), options);

        raw.setText("$ " + display + "\n\n");
        records.clear();
        setStatus(DigReport.running(display));
        CommandRunner current = new CommandRunner();
        runner = current;
        updateButtons();

        Task<CommandRunner.Outcome> task = new Task<>() {
            @Override
            protected CommandRunner.Outcome call() throws Exception {
                return current.run(command, line -> Platform.runLater(() -> raw.appendText(line + "\n")));
            }
        };
        task.setOnSucceeded(e -> {
            runner = null;
            finished(options, display, task.getValue());
            updateButtons();
        });
        task.setOnFailed(e -> {
            runner = null;
            failed(options, display, task.getException());
            updateButtons();
        });
        Thread thread = new Thread(task, "dframework-dig");
        thread.setDaemon(true);
        thread.start();
    }

    void cancel() {
        CommandRunner current = runner;
        if (current != null) {
            current.cancel();
        }
        if (explainPane != null) {
            explainPane.cancel();
        }
    }

    /** Asks the AI assistant to explain the last result. */
    void explainResult() {
        if (explainPane == null || lastRun == null || explainPane.isRunning()) {
            return;
        }
        results.getSelectionModel().select(explainTab);
        try {
            explainPane.explain(lastRun.command(),
                    DigExplainPrompt.build(lastRun.command(), lastRun.exitCode(), lastRun.lines()));
        } catch (IllegalArgumentException tooLong) {
            explainPane.showMessage(tooLong.getMessage());
        }
    }

    boolean canExplain() {
        return explainPane != null;
    }

    boolean isRunning() {
        return runner != null;
    }

    private void updateButtons() {
        boolean digging = runner != null;
        boolean explaining = explainPane != null && explainPane.isRunning();
        run.setDisable(!digAvailable || digging);
        stop.setDisable(!digging && !explaining);
        explain.setDisable(lastRun == null || digging || explaining);
    }

    /** Stops any running lookup and detaches from the audit log. */
    void dispose() {
        cancel();
        commandPane.dispose();
    }

    void copyCommand() {
        commandPane.copyCommand();
    }

    void toggleUnderTheHood() {
        underTheHood.setExpanded(!underTheHood.isExpanded());
    }

    void focusName() {
        name.requestFocus();
    }

    private void finished(DigOptions options, String display, CommandRunner.Outcome outcome) {
        lastRun = outcome.cancelled() ? null : new LastRun(display, outcome.exitCode(), outcome.lines());
        DigOutput.Result result = DigOutput.parse(outcome.lines(), options);
        records.setAll(result.records());
        setStatus(DigReport.finished(outcome, result.summary()));
        if (!outcome.cancelled() && outcome.exitCode() != 0) {
            toastError("dig failed: " + DigReport.failureReason(result.summary()));
        }
        results.getSelectionModel().select(result.records().isEmpty() ? rawTab : answersTab);
        context.audit(DigInfo.RUN_ACTION, DigReport.auditDetails(options, display, outcome, result));
    }

    private void failed(DigOptions options, String display, Throwable error) {
        lastRun = null;   // nothing (new) to explain
        String message = DigReport.couldNotRun(error);
        setStatus(new DigReport.Status(DigReport.Tone.BAD, message));
        raw.appendText("\n" + DigReport.errorText(error) + "\n");
        toastError(message);
        context.audit(DigInfo.RUN_ACTION, DigReport.auditDetails(options, display, error));
    }

    /** Pops up an error, if the view is on screen (it may have been closed while dig ran). */
    private void toastError(String message) {
        if (getScene() != null && getScene().getWindow() != null && getScene().getWindow().isShowing()) {
            DToast.error(this, message);
        }
    }

    private void setStatus(DigReport.Status s) {
        String colour = switch (s.tone()) {
            case NEUTRAL -> null;
            case GOOD -> GOOD;
            case WARNING -> WARN;
            case BAD -> BAD;
        };
        status.setStyle(colour == null ? "" : "-fx-text-fill: " + colour + ";");
        status.setText(s.text());
    }

    /** The status line as shown, for tests. */
    String statusText() {
        return status.getText();
    }

    // ---- remembered settings ---------------------------------------------------------------

    private void restoreSettings() {
        DigOptions saved = DigReport.restore(context.preferences());
        name.setText(saved.name());
        type.setValue(saved.type());
        server.setText(saved.server());
        timeout.getValueFactory().setValue(Math.min(30, saved.timeoutSeconds()));
        switches.forEach((flag, toggle) -> toggle.setSelected(saved.has(flag)));
        type.setDisable(isReverse());
        switches.get(DigOptions.Flag.ANSWER_ONLY).setDisable(switches.get(DigOptions.Flag.SHORT).isSelected());
    }
}
