package com.dframework.os.fx;

import java.nio.file.Path;
import java.util.List;
import java.util.StringJoiner;
import java.util.function.BiFunction;
import java.util.function.Consumer;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.SplitPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.Tooltip;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;
import javafx.stage.Screen;

import com.dframework.fx.FxIcons;
import com.dframework.fx.ai.FxExplainPane;
import com.dframework.fx.busy.DBusyPane;
import com.dframework.fx.exec.FxCommandPane;
import com.dframework.fx.layout.DCollapsiblePane;
import com.dframework.fx.layout.Splits;
import com.dframework.fx.notify.DToast;
import com.dframework.fx.plugin.FxPluginContext;
import com.dframework.fx.table.DTablePane;
import com.dframework.fx.table.DTableView;
import com.dframework.os.Commander;
import com.dframework.os.Fact;
import com.dframework.os.HistoryReport;
import com.dframework.os.Operation;
import com.dframework.os.OperationMenu;
import com.dframework.os.OperationsReport;
import com.dframework.os.OsExplainPrompt;
import com.dframework.os.OsInfo;
import com.dframework.os.OsReport;
import com.dframework.os.OsSettings;
import com.dframework.os.PastRun;
import com.dframework.os.RunHistory;
import com.dframework.os.SystemInfo;

/**
 * The OS Commander user interface for JavaFX: the facts about this computer,
 * the operations, an AI's explanation of a result, and, under the hood, the
 * command behind whichever is showing. It mirrors the Swing view; what it says and records comes from {@link OsReport}, so the two
 * read and audit alike.
 */
final class OsView extends BorderPane {

    private final FxPluginContext context;
    private final SystemInfo engine;
    private final Commander commander;

    private final Button refresh = new Button("Refresh");
    private final Button copy = new Button("Copy all");
    private final Label status = new Label(" ");
    private final DTableView<Fact> table = new DTableView<>();
    private final DBusyPane busy;
    private final TabPane tabs = new TabPane();
    private final Tab computerTab;
    private final Tab operationsTab;
    private final Tab historyTab;
    private final Tab settingsTab;
    private final Tab explainTab;
    private final OperationsPane operations;
    private final HistoryPane history;
    private final SettingsPane settingsPane;
    private final FxExplainPane explainPane;
    private final FxCommandPane commandPane;
    private final DCollapsiblePane underTheHood;
    private Consumer<String> clipboard = text -> {
        ClipboardContent content = new ClipboardContent();
        content.putString(text);
        Clipboard.getSystemClipboard().setContent(content);
    };

    private boolean looking;
    private SystemInfo.Report last;

    OsView(FxPluginContext context, SystemInfo engine, Commander commander, Path folder) {
        this.context = context;
        this.engine = engine;
        this.commander = commander;
        OsSettings settings = new OsSettings(context);
        RunHistory runs = new RunHistory(OsInfo.historyFile(folder));
        this.explainPane = context.ai()
                .map(ai -> new FxExplainPane(ai, context.auditLog(), context.plugin().id(), context.preferences()))
                .orElse(null);
        this.operations = new OperationsPane(context, commander, OsInfo.operationsFolder(folder), runs, settings,
                explainPane != null);
        this.history = new HistoryPane(runs, commander.os(), operations, this::runAgain, this::openAgain);
        this.settingsPane = new SettingsPane(settings, folder, operations::menu, operations::safetyChanged);
        this.commandPane = new FxCommandPane(context.auditLog(), context.plugin().id(), OsInfo.INFO_ACTION,
                OsInfo.RUN_ACTION);
        setPadding(new Insets(4, 12, 12, 12));

        refresh.setTooltip(new Tooltip("Look at this computer again"));
        copy.setTooltip(new Tooltip("Copy every fact as plain text, to paste into a message or a note"));
        FlowPane buttons = new FlowPane(12, 6, refresh, copy);
        buttons.setAlignment(Pos.CENTER_LEFT);
        status.setWrapText(true);
        busy = new DBusyPane(factsView());
        BorderPane computer = new BorderPane(busy);
        VBox top = new VBox(6, buttons, status);
        top.setPadding(new Insets(8, 0, 6, 0));
        computer.setTop(top);

        computerTab = new Tab("This computer", computer);
        operationsTab = new Tab("Operations", operations);
        historyTab = new Tab("History", history);
        settingsTab = new Tab("Settings", settingsPane);
        tabs.getTabs().addAll(computerTab, operationsTab, historyTab);
        if (explainPane != null) {
            explainTab = new Tab("AI explanation", explainPane);
            tabs.getTabs().add(explainTab);
        } else {
            explainTab = null;
        }
        tabs.getTabs().add(settingsTab);
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        underTheHood = new DCollapsiblePane("Under the hood", commandPane, false);   // so the facts can be read at a glance
        underTheHood.rememberState(context.preferences(), "underTheHood.expanded");
        SplitPane body = Splits.detailsBelow(tabs, underTheHood, 0.3);
        BorderPane.setMargin(body, new Insets(8, 0, 0, 0));
        setCenter(body);

        refresh.setOnAction(e -> refresh());
        copy.setOnAction(e -> copyAll());
        table.getSelectionModel().selectedItemProperty().addListener((o, was, now) -> showCommand());
        tabs.getSelectionModel().selectedItemProperty().addListener((o, was, now) -> tabChanged());
        operations.setOnChange(this::operationsChanged);
        history.setOnSelect(this::showCommand);
        operations.copyButton().setOnAction(e -> copyResult());
        operations.explainButton().setOnAction(e -> explain());
        applyIcons();
        FxIcons.onChange(this::applyIcons);
        showCommand();
        updateButtons();
    }

    private DTablePane<Fact> factsView() {
        TableColumn<Fact, String> name = DTableView.column("What", Fact::name);
        name.setPrefWidth(190);
        name.setMinWidth(165);   // "Operating system" and its icon
        name.setCellFactory(column -> new TableCell<>() {
            @Override
            protected void updateItem(String text, boolean empty) {
                super.updateItem(text, empty);
                Fact fact = empty || getTableRow() == null ? null : getTableRow().getItem();
                setText(empty ? null : text);
                setGraphic(fact == null ? null : FxIcons.view(FxIcons.small(fact.iconId(), 16), 16));
                setGraphicTextGap(8);
            }
        });
        TableColumn<Fact, String> value = DTableView.column("This computer", Fact::text);
        value.setPrefWidth(560);
        table.getColumns().setAll(List.of(name, value));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_LAST_COLUMN);
        table.getSelectionModel().setSelectionMode(SelectionMode.SINGLE);
        table.setEmptyText(OsReport.EMPTY);
        table.getStyleClass().add("dense");   // AtlantaFX's short rows: most facts fit without scrolling
        return new DTablePane<>(table, OsReport.FILTER);
    }

    private void applyIcons() {
        refresh.setGraphic(FxIcons.view(FxIcons.small("refresh", 16), 16));
        copy.setGraphic(FxIcons.view(FxIcons.small("copy", 16), 16));
        computerTab.setGraphic(FxIcons.view(FxIcons.small("system-info", 16), 16));
        operationsTab.setGraphic(FxIcons.view(FxIcons.small("terminal", 16), 16));
        historyTab.setGraphic(FxIcons.view(FxIcons.small("history", 16), 16));
        settingsTab.setGraphic(FxIcons.view(FxIcons.small("settings", 16), 16));
        if (explainTab != null) {
            explainTab.setGraphic(FxIcons.view(FxIcons.small("ai-explanation", 16), 16));
        }
        operations.applyIcons();
        history.applyIcons();
        table.refresh();
    }

    /** Looks at the computer again, in the background. */
    void refresh() {
        if (looking) {
            return;
        }
        looking = true;
        updateButtons();
        String screens = screens();
        busy.run(OsReport.LOOKING, false, progress -> engine.gather(screens), report -> {
            looking = false;
            show(report);
        }, error -> {
            looking = false;
            status.setText(OsReport.couldNotLook(error));
            updateButtons();
        });
    }

    /** Shows a finished look and records what it ran. */
    private void show(SystemInfo.Report report) {
        int selected = table.getSelectionModel().getSelectedIndex();
        report.ran().forEach(ran -> context.audit(OsInfo.INFO_ACTION, OsReport.details(ran)));
        last = report;
        table.getSourceItems().setAll(report.facts());
        status.setText(OsReport.summary(report));
        if (!table.getItems().isEmpty()) {
            table.getSelectionModel().clearAndSelect(Math.min(Math.max(selected, 0), table.getItems().size() - 1));
        }
        updateButtons();
    }

    private void tabChanged() {
        // For Settings too, which says if a name on the Never run list isn't one of them.
        if (selectedTab() != computerTab && !operations.isLoaded()) {
            operations.load();
        }
        if (isOnHistory()) {
            history.load();
        }
        showCommand();
    }

    /** Under the hood: the selected fact's command, or the one Run would run. */
    private void showCommand() {
        if (selectedTab() == computerTab) {
            Fact fact = table.getSelectionModel().getSelectedItem();
            commandPane.setCaption(OsReport.CAPTION);
            commandPane.setCommand(fact == null ? "" : fact.check());
        } else if (isOnHistory()) {
            commandPane.setCaption(HistoryReport.CAPTION);
            commandPane.setCommand(history.selected().map(PastRun::command).orElse(""));
        } else {
            Operation showing = operations.selected().map(OperationMenu.Entry::operation).orElse(null);
            commandPane.setCaption(OperationsReport.caption(showing, showing == null || commander.allows(showing), commander.os()));
            commandPane.setCommand(operations.command());
        }
    }

    /** Not {@link Tab#isSelected}, which is still the old answer while listeners hear about the new one. */
    private Tab selectedTab() {
        return tabs.getSelectionModel().getSelectedItem();
    }

    private void operationsChanged() {
        history.menuChanged();
        showCommand();
    }

    /** Runs an earlier run's operation again, through the same checks as the first time. */
    private void runAgain(PastRun past) {
        openAgain(past);
        operations.run();
    }

    private void openAgain(PastRun past) {
        showOperations();
        operations.open(past);
    }

    HistoryPane history() {
        return history;
    }

    SettingsPane settings() {
        return settingsPane;
    }

    boolean isOnOperations() {
        return selectedTab() == operationsTab;
    }

    private boolean isOnHistory() {
        return selectedTab() == historyTab;
    }

    void showHistory() {
        tabs.getSelectionModel().select(historyTab);
    }

    void showOperations() {
        tabs.getSelectionModel().select(operationsTab);
    }

    OperationsPane operations() {
        return operations;
    }

    void runOperation() {
        showOperations();
        operations.run();
    }

    /** Asks the AI assistant about the last result. */
    void explain() {
        if (explainPane == null || explainPane.isRunning()) {
            return;
        }
        tabs.getSelectionModel().select(explainTab);
        operations.result().ifPresentOrElse(
                result -> explainPane.explain(result.prepared().exactly(),
                        OsExplainPrompt.build(commander.os(), result, operations.selectedRow())),
                () -> explainPane.showMessage("Nothing to explain yet: run an operation first."));
    }

    boolean canExplain() {
        return explainPane != null;
    }

    void copyResult() {
        operations.copyable().ifPresent(result -> copy(result, OperationsReport.COPIED));
    }

    void copyAll() {
        if (last != null) {
            copy(OsReport.text(last), OsReport.COPIED);
        }
    }

    private void copy(String text, String done) {
        clipboard.accept(text);
        toast(DToast::success, done);
    }

    private static String screens() {
        StringJoiner words = new StringJoiner("; ");
        for (Screen screen : Screen.getScreens()) {
            words.add(OsReport.screen(Math.round(screen.getBounds().getWidth() * screen.getOutputScaleX()),
                    Math.round(screen.getBounds().getHeight() * screen.getOutputScaleY()), screen.getOutputScaleX()));
        }
        return words.toString();
    }

    private void updateButtons() {
        refresh.setDisable(looking);
        copy.setDisable(last == null);
    }

    void onShow() {
        if (last == null) {
            refresh();
        }
        if (selectedTab() != computerTab && !operations.isLoaded()) {
            operations.load();   // what's allowed was changed elsewhere, by the Plugin Manager
        }
        if (!isOnOperations()) {
            table.requestFocus();
        }
    }

    void toggleUnderTheHood() {
        underTheHood.setExpanded(!underTheHood.isExpanded());
    }

    void copyCommand() {
        commandPane.copyCommand();
    }

    void dispose() {
        engine.cancel();
        operations.dispose();
        if (explainPane != null) {
            explainPane.cancel();
        }
        commandPane.dispose();
    }

    private void toast(BiFunction<Node, String, DToast> kind, String message) {
        if (getScene() != null && getScene().getWindow() != null && getScene().getWindow().isShowing()) {
            kind.apply(this, message);
        }
    }

    // ---- for tests ------------------------------------------------------------------------------

    void copyTo(Consumer<String> destination) {
        clipboard = destination;
    }

    List<Fact> shownFacts() {
        return List.copyOf(table.getSourceItems());
    }

    void select(String factName) {
        table.getItems().stream().filter(fact -> fact.name().equals(factName)).findFirst()
                .ifPresent(table.getSelectionModel()::select);
    }

    String commandShown() {
        return commandPane.getCommand();
    }

    String statusText() {
        return status.getText();
    }
}
