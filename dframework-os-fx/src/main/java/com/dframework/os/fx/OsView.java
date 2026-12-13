package com.dframework.os.fx;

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
import com.dframework.fx.busy.DBusyPane;
import com.dframework.fx.exec.FxCommandPane;
import com.dframework.fx.layout.DCollapsiblePane;
import com.dframework.fx.layout.Splits;
import com.dframework.fx.notify.DToast;
import com.dframework.fx.plugin.FxPluginContext;
import com.dframework.fx.table.DTablePane;
import com.dframework.fx.table.DTableView;
import com.dframework.os.Fact;
import com.dframework.os.OsInfo;
import com.dframework.os.OsReport;
import com.dframework.os.SystemInfo;

/**
 * The OS Commander user interface for JavaFX: the facts about this computer,
 * and, under the hood, a command that shows the selected one. It mirrors the
 * Swing view; what it says and records comes from {@link OsReport}, so the two
 * read and audit alike.
 */
final class OsView extends BorderPane {

    private final FxPluginContext context;
    private final SystemInfo engine;

    private final Button refresh = new Button("Refresh");
    private final Button copy = new Button("Copy all");
    private final Label status = new Label(" ");
    private final DTableView<Fact> table = new DTableView<>();
    private final DBusyPane busy;
    private final Tab computerTab;
    private final FxCommandPane commandPane;
    private final DCollapsiblePane underTheHood;
    private Consumer<String> clipboard = text -> {
        ClipboardContent content = new ClipboardContent();
        content.putString(text);
        Clipboard.getSystemClipboard().setContent(content);
    };

    private boolean looking;
    private SystemInfo.Report last;

    OsView(FxPluginContext context, SystemInfo engine) {
        this.context = context;
        this.engine = engine;
        this.commandPane = new FxCommandPane(context.auditLog(), context.plugin().id(), OsInfo.INFO_ACTION);
        commandPane.setCaption(OsReport.CAPTION);
        setPadding(new Insets(4, 12, 12, 12));

        refresh.setTooltip(new Tooltip("Look at this computer again"));
        copy.setTooltip(new Tooltip("Copy every fact as plain text, to paste into a message or a note"));
        FlowPane buttons = new FlowPane(12, 6, refresh, copy);
        buttons.setAlignment(Pos.CENTER_LEFT);
        status.setWrapText(true);
        setTop(new VBox(6, buttons, status));

        busy = new DBusyPane(factsView());
        computerTab = new Tab("This computer", busy);
        TabPane tabs = new TabPane(computerTab);
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        underTheHood = new DCollapsiblePane("Under the hood", commandPane, false);   // so the facts can be read at a glance
        underTheHood.rememberState(context.preferences(), "underTheHood.expanded");
        SplitPane body = Splits.detailsBelow(tabs, underTheHood, 0.3);
        BorderPane.setMargin(body, new Insets(8, 0, 0, 0));
        setCenter(body);

        refresh.setOnAction(e -> refresh());
        copy.setOnAction(e -> copyAll());
        table.getSelectionModel().selectedItemProperty().addListener((o, was, now) -> {
            if (now != null) {
                commandPane.setCommand(now.check());
            }
        });
        applyIcons();
        FxIcons.onChange(this::applyIcons);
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

    void copyAll() {
        if (last != null) {
            clipboard.accept(OsReport.text(last));
            toast(DToast::success, OsReport.COPIED);
        }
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
        table.requestFocus();
    }

    void toggleUnderTheHood() {
        underTheHood.setExpanded(!underTheHood.isExpanded());
    }

    void copyCommand() {
        commandPane.copyCommand();
    }

    void dispose() {
        engine.cancel();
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
