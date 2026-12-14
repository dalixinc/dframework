package com.dframework.os.fx;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;

import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import com.dframework.fx.FxIcons;
import com.dframework.fx.busy.DBusyPane;
import com.dframework.fx.button.DToggleSwitch;
import com.dframework.fx.field.DSearchField;
import com.dframework.fx.field.DTextField;
import com.dframework.fx.plugin.FxPluginContext;
import com.dframework.fx.table.DTablePane;
import com.dframework.fx.table.DTableView;
import com.dframework.os.Choices;
import com.dframework.os.Commander;
import com.dframework.os.HistoryReport;
import com.dframework.os.InputRule;
import com.dframework.os.Operation;
import com.dframework.os.OperationLibrary;
import com.dframework.os.OperationMenu;
import com.dframework.os.OperationsReport;
import com.dframework.os.OsInfo;
import com.dframework.os.OsSettings;
import com.dframework.os.PastRun;
import com.dframework.os.ResultTable;
import com.dframework.os.RunHistory;
import com.dframework.os.ResultTable.Cell;

/**
 * The Operations tab for JavaFX: pick one, set its switches, run it, and read
 * what came back as a table or as text. It mirrors the Swing one; what it says
 * and records comes from {@link OperationsReport}.
 */
final class OperationsPane extends BorderPane {

    private static final String LAST = "operations.last";
    /** Roughly a letter's width, for sizing columns to what's in them. */
    private static final double LETTER = 7.5;

    private final FxPluginContext context;
    private final Commander commander;
    private final Path userFolder;
    private final RunHistory history;
    private final OsSettings settings;
    private Runnable onChange = () -> { };

    private final ComboBox<String> category = new ComboBox<>();
    private final ComboBox<OperationMenu.Entry> operation = new ComboBox<>();
    private final Button run = new Button("Run");
    private final Button stop = new Button("Stop");
    private final Button reload = new Button();
    private final Label plain = wrapped(" ");
    private final GridPane choicesPanel = new GridPane();
    private final Label status = wrapped(OperationsReport.LOADING);
    private final DToggleSwitch asText = new DToggleSwitch("As text");
    private final Button copy = new Button("Copy result");
    private final Button explain = new Button("Explain with AI");
    private final Button related = new Button();

    private final DTableView<List<Cell>> table = new DTableView<>();
    private final DTablePane<List<Cell>> tablePane = new DTablePane<>(table, OperationsReport.FILTER);
    private final TextArea text = new TextArea();
    private final DSearchField find = new DSearchField(OperationsReport.FIND);
    private final Label lineCount = new Label();
    private final BorderPane textPane = new BorderPane(text);
    private final DBusyPane busy = new DBusyPane(new StackPane(textPane, tablePane));

    /** Reads each choice on show, by its id. */
    private final Map<String, Supplier<Boolean>> switches = new HashMap<>();
    private final Map<String, Supplier<String>> values = new HashMap<>();
    private final List<DTextField> fields = new ArrayList<>();
    /** What was chosen for each operation, so it's still there on coming back. */
    private final Map<String, Choices> remembered = new HashMap<>();

    private OperationMenu menu = OperationMenu.NONE;
    private Commander.Result result;
    private List<String> lines = List.of();
    private boolean loading;
    private volatile String trouble = "";
    private boolean running;
    private boolean stale;
    private boolean filling;
    /** Replaced in tests, which can't answer a dialog. */
    Predicate<Commander.Confirmation> confirm = this::ask;

    OperationsPane(FxPluginContext context, Commander commander, Path userFolder, RunHistory history, OsSettings settings,
            boolean canExplain) {
        this.context = context;
        this.commander = commander;
        this.userFolder = userFolder;
        this.history = history;
        this.settings = settings;
        setPadding(new Insets(8, 0, 0, 0));

        category.setTooltip(new Tooltip("What it's about"));
        category.setAccessibleText("Category");
        operation.setTooltip(new Tooltip("What to do. Grey ones can't run here: pick one to see why"));
        operation.setAccessibleText("Operation");
        operation.setPrefWidth(240);   // the same for every category, so Run stays put
        category.setPrefWidth(155);
        operation.setCellFactory(list -> new EntryCell());
        operation.setButtonCell(new EntryCell());
        operation.setVisibleRowCount(16);
        run.setTooltip(new Tooltip("Run it. Anything that changes the system asks first"));
        stop.setTooltip(new Tooltip("Stop the operation that's running"));
        reload.setAccessibleText("Reload");
        reload.setTooltip(new Tooltip("Reload: read the operation files again, after changing your own in " + userFolder));
        asText.setTooltip(new Tooltip("Show exactly what the command printed, instead of a table"));
        copy.setTooltip(new Tooltip("Copy the result, ready to paste into a message or a spreadsheet"));
        explain.setTooltip(new Tooltip("Have an AI explain the result, starting with the selected row"));
        show(explain, canExplain);
        show(related, false);

        choicesPanel.setHgap(12);
        choicesPanel.setVgap(4);
        show(choicesPanel, false);
        FlowPane act = row(asText, copy, explain, related);
        setTop(new VBox(6, row(category, operation, run, stop, reload), plain, choicesPanel, act, status));

        table.getSelectionModel().setSelectionMode(SelectionMode.SINGLE);
        table.setEmptyText(OperationsReport.EMPTY);
        table.getStyleClass().add("dense");
        text.setEditable(false);
        text.setStyle("-fx-font-family: monospace;");
        lineCount.setMinWidth(Region.USE_PREF_SIZE);
        HBox finder = new HBox(8, find, lineCount);
        finder.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(find, Priority.ALWAYS);
        BorderPane.setMargin(finder, new Insets(0, 0, 6, 0));
        textPane.setTop(finder);
        textPane.setVisible(false);
        BorderPane.setMargin(busy, new Insets(6, 0, 0, 0));
        setCenter(busy);

        wireUp();
        applyIcons();
        updateButtons();
    }

    private static Label wrapped(String words) {
        Label label = new Label(words);
        label.setWrapText(true);
        label.setMinHeight(Region.USE_PREF_SIZE);
        return label;
    }

    private static FlowPane row(Node... items) {
        FlowPane row = new FlowPane(8, 6, items);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    private static void show(Node node, boolean on) {
        node.setVisible(on);
        node.setManaged(on);
    }

    private void wireUp() {
        category.valueProperty().addListener((o, was, now) -> {
            if (!filling) {
                showCategory(null);
            }
        });
        operation.valueProperty().addListener((o, was, now) -> {
            if (!filling) {
                showOperation();
            }
        });
        run.setOnAction(e -> run());
        stop.setOnAction(e -> stop());
        reload.setOnAction(e -> load());
        asText.selectedProperty().addListener((o, was, now) -> showResult());
        related.setOnAction(e -> openRelated());
        find.onSearch(words -> showLines());
    }

    void applyIcons() {
        run.setGraphic(icon("run"));
        stop.setGraphic(icon("stop"));
        reload.setGraphic(icon("refresh"));
        copy.setGraphic(icon("copy"));
        explain.setGraphic(icon("ai-explanation"));
        related.setGraphic(icon(selected().filter(entry -> entry.operation().related().endsWith(".ports")).isPresent()
                ? "port-watch" : "app-manager"));
    }

    private static Node icon(String id) {
        return FxIcons.view(FxIcons.small(id, 16), 16);
    }

    // ---- choosing -------------------------------------------------------------------------------

    /** Reads the files and sees what can run here, in the background. */
    void load() {
        if (loading || running) {
            return;
        }
        loading = true;
        stale = false;
        updateButtons();
        busy.run(OperationsReport.LOADING, false,
                progress -> OperationMenu.of(OperationLibrary.load(userFolder, settings), commander), this::showMenu, error -> {
                    loading = false;
                    status.setText(OperationsReport.couldNotRun(error));
                    updateButtons();
                });
    }

    private void showMenu(OperationMenu read) {
        loading = false;
        String before = selected().map(entry -> entry.operation().id())
                .orElseGet(() -> context.preferences().get(LAST, ""));
        menu = read;
        filling = true;
        category.setItems(FXCollections.observableArrayList(menu.categories().keySet()));
        category.getSelectionModel().selectFirst();
        filling = false;
        if (menu.find(before).isPresent()) {
            select(before);
        } else {
            showCategory(null);
        }
        String why = selected().map(entry -> entry.readiness().reason()).orElse("");
        status.setText(why.isEmpty() || !menu.problems().isEmpty() ? OperationsReport.ready(menu, commander.os()) : why);
        String problems = OperationsReport.problems(menu, userFolder);
        if (!problems.isEmpty()) {
            result = null;
            asText.setSelected(true);
            showText(problems.lines().toList());
        }
        updateButtons();
    }

    /** Shows an operation by its id, if it's on the menu. */
    void select(String id) {
        menu.categories().forEach((name, entries) -> entries.stream().filter(entry -> entry.operation().id().equals(id))
                .findFirst().ifPresent(entry -> {
                    filling = true;
                    category.setValue(name);
                    filling = false;
                    showCategory(entry);
                }));
    }

    /** @param pick the operation to show, or {@code null} for the first that can run */
    private void showCategory(OperationMenu.Entry pick) {
        List<OperationMenu.Entry> entries = category.getValue() == null ? List.of()
                : menu.categories().getOrDefault(category.getValue(), List.of());
        filling = true;
        operation.setItems(FXCollections.observableArrayList(entries));
        operation.setValue(pick != null ? pick
                : entries.stream().filter(entry -> entry.readiness().ready()).findFirst().orElse(entries.isEmpty() ? null : entries.get(0)));
        filling = false;
        showOperation();
    }

    private void showOperation() {
        choicesPanel.getChildren().clear();
        switches.clear();
        values.clear();
        fields.clear();
        selected().ifPresent(entry -> {
            Operation chosen = entry.operation();
            Choices choices = remembered.getOrDefault(chosen.id(), Choices.DEFAULTS);
            chosen.inputs().forEach(input -> addInput(input, choices.value(input)));
            chosen.options().forEach(option -> addSwitch(option, choices.isOn(option)));
            plain.setText(chosen.plain());
            status.setText(entry.readiness().ready() ? " " : entry.readiness().reason());
            context.preferences().put(LAST, chosen.id());
        });
        show(choicesPanel, !choicesPanel.getChildren().isEmpty());
        Optional<String> label = selected().flatMap(entry -> OperationsReport.relatedLabel(entry.operation()))
                .filter(words -> context.canOpen(selected().orElseThrow().operation().related()));
        related.setText(label.orElse(""));
        show(related, label.isPresent());
        applyIcons();
        changed();
    }

    private void addSwitch(Operation.Option option, boolean on) {
        DToggleSwitch toggle = new DToggleSwitch(option.label(), on);
        toggle.setTooltip(new Tooltip(option.plain()));
        toggle.selectedProperty().addListener((o, was, now) -> changed());
        switches.put(option.id(), toggle::isSelected);
        addChoice(toggle, option.plain());
    }

    private void addInput(Operation.Input input, String value) {
        Label label = new Label(input.label());
        label.setMinWidth(Region.USE_PREF_SIZE);
        Region editor;
        if (input.rule() instanceof InputRule.Choice rule) {
            ComboBox<String> list = new ComboBox<>(FXCollections.observableArrayList(rule.choices()));
            list.setValue(value);
            list.valueProperty().addListener((o, was, now) -> changed());
            values.put(input.id(), list::getValue);
            editor = list;
        } else {
            DTextField field = new DTextField(value);
            boolean narrow = input.rule() instanceof InputRule.Number || input.rule() instanceof InputRule.Drive;
            field.setPrefWidth(narrow ? 70 : 170);
            field.setValidator(input.rule().validator());
            field.setOnAction(e -> run());
            field.textProperty().addListener((o, was, now) -> changed());
            values.put(input.id(), field::getText);
            fields.add(field);
            editor = field;
        }
        label.setLabelFor(editor);
        HBox box = new HBox(6, label, editor);
        box.setAlignment(Pos.CENTER_LEFT);
        addChoice(box, input.plain());
    }

    /** One line: the control, then what it does. */
    private void addChoice(Region control, String explanation) {
        control.setMinWidth(Region.USE_PREF_SIZE);
        Label words = wrapped(explanation);
        words.setOpacity(0.7);
        GridPane.setHgrow(words, Priority.ALWAYS);
        choicesPanel.addRow(choicesPanel.getChildren().size() / 2, control, words);
    }

    /** A switch was flipped, or something typed. */
    private void changed() {
        selected().ifPresent(entry -> remembered.put(entry.operation().id(), choices()));
        updateButtons();
        onChange.run();
    }

    private Choices choices() {
        Map<String, Boolean> on = new LinkedHashMap<>();
        switches.forEach((id, value) -> on.put(id, value.get()));
        Map<String, String> typed = new LinkedHashMap<>();
        values.forEach((id, value) -> typed.put(id, value.get()));
        return new Choices(on, typed);
    }

    Optional<OperationMenu.Entry> selected() {
        return Optional.ofNullable(operation.getValue());
    }

    /** The command Run would run, or {@code ""}. */
    String command() {
        return selected().map(entry -> OperationsReport.command(entry.operation(), choices(), commander.os())).orElse("");
    }

    // ---- running --------------------------------------------------------------------------------

    void run() {
        Optional<OperationMenu.Entry> entry = selected();
        if (running || loading || entry.isEmpty() || !entry.get().readiness().ready()) {
            return;
        }
        Operation chosen = entry.get().operation();
        Choices choices = choices();
        Optional<String> problem = chosen.problem(choices);
        if (problem.isPresent()) {
            fields.stream().filter(field -> !field.validateInput()).findFirst().ifPresent(DTextField::requestFocus);
            status.setText(problem.get());
            return;
        }
        Commander.Confirmation asked = commander.confirmation(chosen, choices).orElse(null);
        if (asked != null && !confirm.test(asked)) {
            status.setText(OperationsReport.NOT_RUN);
            return;
        }
        running = true;
        status.setText(OperationsReport.running(chosen));
        updateButtons();
        busy.run(OperationsReport.running(chosen), false, progress -> runAndRemember(chosen, choices, asked), this::show, error -> {
            running = false;
            status.setText(OperationsReport.couldNotRun(error));
            updateButtons();
        });
    }

    /** Shows exactly what would run, with Cancel as the default so a stray Enter runs nothing. */
    private boolean ask(Commander.Confirmation asked) {
        TextArea command = new TextArea(OperationsReport.confirmCommand(asked));
        command.setEditable(false);
        command.setWrapText(true);
        command.setPrefRowCount(5);
        command.setStyle("-fx-font-family: monospace;");
        command.setAccessibleText("The command");
        Label why = new Label(OperationsReport.confirmText(asked));
        why.setWrapText(true);
        why.setPrefWidth(520);
        why.setMinHeight(Region.USE_PREF_SIZE);
        ButtonType yes = new ButtonType(OperationsReport.CONFIRM_YES, ButtonBar.ButtonData.OTHER);
        ButtonType no = new ButtonType("Cancel", ButtonBar.ButtonData.CANCEL_CLOSE);
        Alert alert = new Alert(Alert.AlertType.WARNING, "", yes, no);
        alert.setTitle(OperationsReport.confirmTitle(asked));
        alert.setHeaderText(OperationsReport.confirmTitle(asked));
        alert.getDialogPane().setContent(new VBox(10, why, command));
        Button cancel = (Button) alert.getDialogPane().lookupButton(no);
        cancel.setDefaultButton(true);
        alert.setOnShown(e -> cancel.requestFocus());   // not the command, where Enter would do nothing
        alert.initOwner(getScene().getWindow());
        return alert.showAndWait().filter(answer -> answer == yes).isPresent();
    }

    /** In the background. What's remembered is that it ran, not what it printed. */
    private Commander.Result runAndRemember(Operation chosen, Choices choices, Commander.Confirmation confirmed)
            throws InterruptedException {
        Commander.Result finished = commander.run(chosen, choices, confirmed, settings.limits());
        try {
            history.add(PastRun.of(Instant.now(), commander.os(), choices, finished), settings.get(OsSettings.Setting.HISTORY));
            trouble = "";
        } catch (IOException | RuntimeException e) {
            trouble = " " + HistoryReport.trouble(e);   // the result still matters more
        }
        return finished;
    }

    /** Shows an earlier run's operation with the choices it had. */
    void open(PastRun past) {
        remembered.put(past.operation(), past.choices());
        select(past.operation());
    }

    OperationMenu menu() {
        return menu;
    }

    void stop() {
        if (running) {
            commander.stop();
        }
    }

    private void show(Commander.Result finished) {
        running = false;
        context.audit(OsInfo.RUN_ACTION, OperationsReport.details(finished));
        result = finished;
        tablePane.getSearchField().setText("");
        table.setFilterText("");
        find.setText("");
        finished.table().ifPresent(this::fill);
        asText.setSelected(false);
        showResult();
        status.setText(OperationsReport.finished(finished) + trouble);
        updateButtons();
        onChange.run();
    }

    private void fill(ResultTable read) {
        table.getSourceItems().clear();   // before the columns: an old row may be shorter than the new ones
        table.getSortOrder().clear();
        List<TableColumn<List<Cell>, ?>> columns = new ArrayList<>();
        double total = 0;
        for (int i = 0; i < read.columns().size(); i++) {
            int at = i;
            TableColumn<List<Cell>, Cell> column = DTableView.column(read.columns().get(i), row -> row.get(at));
            int longest = read.rows().stream().limit(200).mapToInt(row -> row.get(at).text().length()).max().orElse(0);
            boolean numbers = read.rows().stream().anyMatch(row -> row.get(at).number() != null);
            // The last is often a message or a command, so it can be as long as it likes.
            double width = Math.min(i == read.columns().size() - 1 ? 1500 : 420, Math.max(read.columns().get(i).length() + 2, longest) * LETTER + 24);
            column.setPrefWidth(width);
            if (numbers) {
                column.setStyle("-fx-alignment: CENTER-RIGHT;");
            }
            total += width;
            columns.add(column);
        }
        // Fills the space if there's room, and scrolls sideways if there isn't.
        table.setColumnResizePolicy(total < table.getWidth() || table.getWidth() == 0
                ? TableView.CONSTRAINED_RESIZE_POLICY_LAST_COLUMN : TableView.UNCONSTRAINED_RESIZE_POLICY);
        table.getColumns().setAll(columns);
        table.getSourceItems().setAll(read.rows());
    }

    /** Shows the result the way the As text switch says, if there's a choice. */
    private void showResult() {
        if (result != null && result.table().isPresent() && !asText.isSelected()) {
            tablePane.setVisible(true);
            textPane.setVisible(false);
        } else if (result != null) {
            showText(result.outcome().lines());
        }
    }

    private void showText(List<String> all) {
        lines = all;
        showLines();
        tablePane.setVisible(false);
        textPane.setVisible(true);
    }

    private void showLines() {
        List<String> matching = OperationsReport.matching(lines, find.getText());
        text.setText(String.join("\n", matching));
        text.positionCaret(0);
        lineCount.setText(OperationsReport.count(matching.size(), lines.size()));
    }

    /** The result as text: the table's rows, or what was printed. */
    Optional<String> copyable() {
        return result == null ? Optional.empty()
                : Optional.of(result.table().isPresent() && !asText.isSelected() ? result.table().get().asText() : result.text());
    }

    Optional<Commander.Result> result() {
        return Optional.ofNullable(result);
    }

    /** The selected row of the table, or {@code null}. */
    List<Cell> selectedRow() {
        return result == null || result.table().isEmpty() ? null : table.getSelectionModel().getSelectedItem();
    }

    private void openRelated() {
        selected().ifPresent(entry -> {
            boolean same = result != null && result.operation().id().equals(entry.operation().id());
            context.open(entry.operation().related(), OperationsReport.relatedRequest(entry.operation(),
                    same ? result.table().orElse(null) : null, same ? selectedRow() : null));
        });
    }

    private void updateButtons() {
        boolean ready = selected().map(entry -> entry.readiness().ready()).orElse(false);
        run.setDisable(!ready || running || loading);
        stop.setDisable(!running);
        reload.setDisable(running || loading);
        category.setDisable(running || loading);
        operation.setDisable(running || loading);
        asText.setDisable(result == null || result.table().isEmpty());
        copy.setDisable(result == null);
        explain.setDisable(result == null || running);
    }

    /** Called when the command, the choices or the result change. */
    void setOnChange(Runnable onChange) {
        this.onChange = onChange;
    }

    Button copyButton() {
        return copy;
    }

    Button explainButton() {
        return explain;
    }

    boolean isLoaded() {
        return menu != OperationMenu.NONE && !stale;
    }

    /** What can run may be different now, so it's worked out again when this tab or the history is next shown. */
    void safetyChanged() {
        stale = true;
    }

    void dispose() {
        commander.stop();
    }

    // ---- for tests ------------------------------------------------------------------------------

    boolean isBusy() {
        return running || loading;
    }

    boolean canRun() {
        return !run.isDisabled();
    }

    String statusText() {
        return status.getText();
    }

    String shownText() {
        return text.getText();
    }

    void type(String value) {
        fields.get(0).setText(value);
    }

    void flipFirstSwitch() {
        choicesPanel.getChildren().stream().filter(DToggleSwitch.class::isInstance).findFirst()
                .ifPresent(toggle -> ((DToggleSwitch) toggle).fire());
    }

    DTableView<List<Cell>> table() {
        return table;
    }

    void setAsText(boolean on) {
        asText.setSelected(on);
    }

    void copyTo(Consumer<String> destination) {
        copyable().ifPresent(destination);
    }

    /** Greys what can't run here. It can still be picked, to see why. */
    private static final class EntryCell extends ListCell<OperationMenu.Entry> {

        @Override
        protected void updateItem(OperationMenu.Entry entry, boolean empty) {
            super.updateItem(entry, empty);
            boolean ready = empty || entry == null || entry.readiness().ready();
            setText(empty || entry == null ? null : entry.toString());
            setOpacity(ready ? 1 : 0.5);
            setTooltip(ready ? null : new Tooltip(entry.readiness().reason()));
        }
    }
}
