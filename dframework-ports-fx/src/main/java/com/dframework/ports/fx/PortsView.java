package com.dframework.ports.fx;

import java.util.List;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.Function;

import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.SplitPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.Tooltip;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import com.dframework.fx.FxIcons;
import com.dframework.fx.ai.FxExplainPane;
import com.dframework.fx.button.DToggleSwitch;
import com.dframework.fx.exec.FxCommandPane;
import com.dframework.fx.layout.DCollapsiblePane;
import com.dframework.fx.layout.Splits;
import com.dframework.fx.notify.DToast;
import com.dframework.fx.plugin.FxPluginContext;
import com.dframework.fx.table.DTablePane;
import com.dframework.fx.table.DTableView;
import com.dframework.ports.PortSocket;
import com.dframework.ports.PortWatch;
import com.dframework.ports.PortsExplainPrompt;
import com.dframework.ports.PortsInfo;
import com.dframework.ports.PortsReport;

/**
 * The Port Watch user interface for JavaFX: the sockets table, "Show in App
 * Manager", and "Under the hood". It mirrors the Swing view; what it says and
 * records comes from {@link PortsReport}, so the two read and audit alike.
 */
final class PortsView extends BorderPane {

    private final FxPluginContext context;
    private final PortWatch engine;

    private final Button refresh = new Button("Refresh");
    private final DToggleSwitch listeningOnly = new DToggleSwitch("Listening only");
    private final DToggleSwitch watching = new DToggleSwitch("Keep watching");
    private final Button showOwner = new Button("Show in App Manager");
    private final Button explain = new Button("Explain with AI");
    private final Label status = new Label(" ");

    private final DTableView<PortSocket> table = new DTableView<>();
    private final TabPane tabs = new TabPane();
    private final Tab portsTab;
    private final FxExplainPane explainPane;
    private final Tab explainTab;
    private final FxCommandPane commandPane;
    private final DCollapsiblePane underTheHood;
    private final Timeline timer = new Timeline(new KeyFrame(Duration.seconds(PortsReport.WATCH_SECONDS),
            e -> look(false)));

    private Task<PortWatch.Scan> running;
    private PortWatch.Scan last;

    PortsView(FxPluginContext context, PortWatch engine) {
        this.context = context;
        this.engine = engine;
        this.explainPane = context.ai()
                .map(ai -> new FxExplainPane(ai, context.auditLog(), context.plugin().id(), context.preferences()))
                .orElse(null);
        this.commandPane = new FxCommandPane(context.auditLog(), context.plugin().id(), PortsInfo.LIST_ACTION);
        commandPane.setCaption(PortsReport.caption(PortWatch.isWindows()));
        commandPane.setCommand(engine.display());
        timer.setCycleCount(Animation.INDEFINITE);
        setPadding(new Insets(4, 12, 12, 12));

        listeningOnly.setSelected(context.preferences().getBoolean("listeningOnly", true));
        listeningOnly.setTooltip(new Tooltip("Only ports waiting for others to connect; off shows connections too"));
        watching.setTooltip(new Tooltip("Look again every " + PortsReport.WATCH_SECONDS
                + " seconds, and point out ports that start listening"));
        refresh.setTooltip(new Tooltip("Look at the ports again"));
        showOwner.setTooltip(new Tooltip("Show the app this program belongs to in App Manager (or double-click the row)"));
        boolean appManager = context.canOpen(PortsInfo.APP_MANAGER_ID);
        showOwner.setVisible(appManager);
        showOwner.setManaged(appManager);
        explain.setVisible(explainPane != null);
        explain.setManaged(explainPane != null);
        if (explainPane != null) {
            explain.setTooltip(new Tooltip("Have " + context.ai().orElseThrow().name()
                    + " explain the ports shown, starting with the selected one"));
        }
        FlowPane buttons = new FlowPane(12, 6, refresh, listeningOnly, watching, showOwner, explain);
        buttons.setAlignment(Pos.CENTER_LEFT);
        status.setWrapText(true);
        setTop(new VBox(6, buttons, status));

        portsTab = new Tab("Ports", portsView());
        tabs.getTabs().add(portsTab);
        if (explainPane != null) {
            explainTab = new Tab("AI explanation", explainPane);
            tabs.getTabs().add(explainTab);
            explainPane.runningProperty().addListener((o, was, now) -> updateButtons());
        } else {
            explainTab = null;
        }
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);

        underTheHood = new DCollapsiblePane("Under the hood", commandPane, true);
        underTheHood.rememberState(context.preferences(), "underTheHood.expanded");
        SplitPane body = Splits.detailsBelow(tabs, underTheHood, 0.3);
        BorderPane.setMargin(body, new Insets(8, 0, 0, 0));
        setCenter(body);

        wireUp();
        applyIcons();
        FxIcons.onChange(this::applyIcons);
        if (!PortWatch.isSupported()) {
            status.setText("Port Watch needs ss (from iproute2) on Linux, or Windows.");
            watching.setDisable(true);
        }
        updateButtons();
    }

    private DTablePane<PortSocket> portsView() {
        table.getColumns().add(column("Proto", PortSocket::protocol, 50));
        table.getColumns().add(column("Address", PortSocket::localAddress, 105));
        table.getColumns().add(column("Port", PortSocket::localPort, 50));
        table.getColumns().add(column("Usual use", PortsReport::usualUse, 115));
        table.getColumns().add(column("Who can reach it", s -> s.isListening() ? PortsReport.reach(s) : "", 125));
        table.getColumns().add(column("State", PortsReport::state, 75));
        table.getColumns().add(column("Remote", PortSocket::remote, 130));
        table.getColumns().add(column("Program", PortsReport::program, 110));
        table.getColumns().add(column("PID", s -> s.hasOwner() ? s.pid() : null, 75));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_LAST_COLUMN);
        table.getSelectionModel().setSelectionMode(SelectionMode.SINGLE);
        table.setEmptyText(PortsReport.EMPTY);
        return new DTablePane<>(table, "Filter ports  (try  program:java  or  state:listening)");
    }

    private static <V> TableColumn<PortSocket, V> column(String title, Function<PortSocket, V> value, double width) {
        TableColumn<PortSocket, V> column = DTableView.column(title, value);
        column.setPrefWidth(width);
        return column;
    }

    private void wireUp() {
        refresh.setOnAction(e -> refresh());
        listeningOnly.selectedProperty().addListener((o, was, now) -> {
            context.preferences().putBoolean("listeningOnly", now);
            showSockets();
        });
        watching.selectedProperty().addListener((o, was, now) -> applyWatching(now));
        showOwner.setOnAction(e -> showSelectedOwner());
        explain.setOnAction(e -> explainPorts());
        table.getSelectionModel().selectedItemProperty().addListener((o, was, now) -> updateButtons());
        table.setOnMouseClicked(e -> {
            if (e.getButton() == MouseButton.PRIMARY && e.getClickCount() == 2 && showOwner.isVisible()) {
                showSelectedOwner();
            }
        });
    }

    private void applyIcons() {
        refresh.setGraphic(FxIcons.view(FxIcons.small("refresh", 16), 16));
        showOwner.setGraphic(FxIcons.view(FxIcons.small("app-manager", 16), 16));
        explain.setGraphic(FxIcons.view(FxIcons.small("ai-explanation", 16), 16));
        portsTab.setGraphic(FxIcons.view(FxIcons.small("network", 16), 16));
        if (explainTab != null) {
            explainTab.setGraphic(FxIcons.view(FxIcons.small("ai-explanation", 16), 16));
        }
    }

    // ---- looking ----------------------------------------------------------------------------

    /** Looks at the ports again, and records the command in the audit log. */
    void refresh() {
        look(true);
    }

    /** @param asked whether someone asked (audited), or Keep watching did (not, or the log would fill) */
    private void look(boolean asked) {
        if (running != null || !PortWatch.isSupported()) {
            return;
        }
        if (last == null) {
            status.setText("Looking at the ports…");
        }
        Task<PortWatch.Scan> task = new Task<>() {
            @Override
            protected PortWatch.Scan call() throws Exception {
                return engine.scan();
            }
        };
        task.setOnSucceeded(e -> {
            running = null;
            show(task.getValue(), asked);
            updateButtons();
        });
        task.setOnFailed(e -> {
            running = null;
            status.setText("Couldn't list ports: " + task.getException().getMessage());
            updateButtons();
        });
        task.setOnCancelled(e -> running = null);
        running = task;
        updateButtons();
        Thread thread = new Thread(task, "dframework-ports");
        thread.setDaemon(true);
        thread.start();
    }

    /** Shows a finished look; a seam for tests, which hand it a canned scan. */
    void show(PortWatch.Scan scan, boolean asked) {
        if (asked) {
            context.audit(PortsInfo.LIST_ACTION, PortsReport.scanDetails(scan));
        }
        if (!scan.succeeded()) {
            status.setText(PortsReport.couldNotList(scan));
            return;
        }
        PortWatch.Scan before = last;
        last = scan;
        showSockets();
        String fresh = before == null ? "" : PortsReport.announce(PortsReport.newListeners(before.sockets(),
                scan.sockets()));
        status.setText(PortsReport.summary(scan) + (fresh.isEmpty() ? "" : "  " + fresh));
        if (!fresh.isEmpty() && !asked) {
            toast(DToast::info, fresh);
        }
    }

    /** Fills the table from the last look, keeping the selected socket selected. */
    private void showSockets() {
        if (last == null) {
            return;
        }
        Optional<PortSocket> selected = selected();
        table.getSourceItems().setAll(PortsReport.shown(last.sockets(), listeningOnly.isSelected()));
        selected.ifPresent(this::select);
        updateButtons();
    }

    void setWatching(boolean on) {
        watching.setSelected(on);
        applyWatching(on);
    }

    private void applyWatching(boolean on) {
        if (on && timer.getStatus() != Animation.Status.RUNNING) {
            timer.play();
            look(false);
        } else if (!on) {
            timer.stop();
        }
    }

    // ---- acting on a socket -----------------------------------------------------------------------

    /** Asks App Manager to show the app the selected socket's program belongs to. */
    void showSelectedOwner() {
        Optional<PortSocket> s = selected();
        if (s.isEmpty() || !context.canOpen(PortsInfo.APP_MANAGER_ID)) {
            return;
        }
        if (!s.get().hasOwner()) {
            status.setText(PortsReport.NO_OWNER);
            return;
        }
        PortSocket socket = s.get();
        if (!context.open(PortsInfo.APP_MANAGER_ID, PortsReport.appManagerRequest(socket))) {
            status.setText(PortsReport.askedAppManager(socket, false));
        }
    }

    /** Asks the AI assistant about the ports shown. */
    void explainPorts() {
        if (explainPane == null || explainPane.isRunning()) {
            return;
        }
        tabs.getSelectionModel().select(explainTab);
        try {
            explainPane.explain(engine.display(),
                    PortsExplainPrompt.build(List.copyOf(table.getSourceItems()), selected().orElse(null)));
        } catch (IllegalArgumentException nothingYet) {
            explainPane.showMessage(nothingYet.getMessage());
        }
    }

    boolean canExplain() {
        return explainPane != null;
    }

    Optional<PortSocket> selected() {
        return Optional.ofNullable(table.getSelectionModel().getSelectedItem());
    }

    void select(PortSocket socket) {
        if (table.getItems().contains(socket)) {
            table.getSelectionModel().select(socket);
            table.scrollTo(socket);
        }
    }

    List<PortSocket> shownSockets() {
        return List.copyOf(table.getSourceItems());
    }

    DToggleSwitch listeningOnlySwitch() {
        return listeningOnly;
    }

    boolean isWatching() {
        return timer.getStatus() == Animation.Status.RUNNING;
    }

    boolean isShowOwnerVisible() {
        return showOwner.isVisible();
    }

    String statusText() {
        return status.getText();
    }

    private void updateButtons() {
        boolean explaining = explainPane != null && explainPane.isRunning();
        refresh.setDisable(running != null || !PortWatch.isSupported());
        showOwner.setDisable(!selected().map(PortSocket::hasOwner).orElse(false));
        explain.setDisable(table.getSourceItems().isEmpty() || explaining);
    }

    void onShow() {
        if (last == null) {
            refresh();
        }
        table.requestFocus();
    }

    void onHide() {
        // Watching is for while you're looking; it starts again when asked.
        setWatching(false);
    }

    void toggleUnderTheHood() {
        underTheHood.setExpanded(!underTheHood.isExpanded());
    }

    void copyCommand() {
        commandPane.copyCommand();
    }

    /** Stops watching, cancels a look and detaches from the audit log. */
    void dispose() {
        timer.stop();
        engine.cancel();
        if (running != null) {
            running.cancel(true);
        }
        if (explainPane != null) {
            explainPane.cancel();
        }
        commandPane.dispose();
    }

    /** Shows a toast, if the view is in a window (it isn't in some tests). */
    private void toast(BiFunction<Node, String, DToast> kind, String message) {
        if (getScene() != null && getScene().getWindow() != null && getScene().getWindow().isShowing()) {
            kind.apply(this, message);
        }
    }
}
