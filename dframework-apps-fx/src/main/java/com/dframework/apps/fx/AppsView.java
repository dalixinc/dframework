package com.dframework.apps.fx;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Orientation;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ChoiceDialog;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.SplitPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import com.dframework.apps.App;
import com.dframework.apps.AppData;
import com.dframework.apps.AppManager;
import com.dframework.apps.AppsExplainPrompt;
import com.dframework.apps.AppsInfo;
import com.dframework.apps.AppsReport;
import com.dframework.apps.Proc;
import com.dframework.apps.ResetBackup;
import com.dframework.apps.Service;
import com.dframework.fx.FxIcons;
import com.dframework.fx.ai.FxExplainPane;
import com.dframework.fx.button.DToggleSwitch;
import com.dframework.fx.exec.FxCommandPane;
import com.dframework.fx.layout.DCollapsiblePane;
import com.dframework.fx.layout.Splits;
import com.dframework.fx.plugin.FxPluginContext;
import com.dframework.fx.table.DTablePane;
import com.dframework.fx.table.DTableView;

/**
 * App Manager's JavaFX view: the apps (with the chosen one's details,
 * actions and processes) and services in tabs, an optional AI explanation,
 * and "Under the hood". It mirrors the Swing view: the engine does the work
 * on a background thread; this view asks before anything drastic, shows
 * progress, and audits every command.
 */
final class AppsView extends BorderPane {

    private static final String WARN = "#B45309";

    private final FxPluginContext context;
    private final AppManager engine;
    private AppManager.Snapshot snapshot;
    private Task<?> running;
    private AppManager.Result lastResult;
    /** Asks the user a yes-or-no question; tests answer without a dialog. */
    private Predicate<String> confirm = this::askUser;
    /** Chooses which of the found items Reset moves; tests choose without a dialog. */
    private ItemChooser chooseItems = this::chooseItemsWithDialog;

    interface ItemChooser {
        Optional<List<AppData.Item>> choose(App app, List<AppData.Item> found);
    }

    private final Button refresh = new Button("Refresh");
    private final DToggleSwitch runningOnly = new DToggleSwitch("Running only", true);
    /** A process another plugin asked to see, until the apps are listed. */
    private Long wantedPid;
    private String wantedProgram;
    private final DToggleSwitch helpers = new DToggleSwitch("Show helpers");
    private final Label status = new Label(" ");
    private final TabPane tabs = new TabPane();
    private final Tab appsTab;
    private final Tab servicesTab;
    private final Tab explainTab;

    private final DTableView<App> appTable = new DTableView<>();
    private final Label appName = new Label(" ");
    private final Label appKind = new Label(" ");
    private final Label appSummary = new Label(" ");
    private final Label appComment = new Label(" ");
    private final Label appWarning = new Label(" ");
    private final Button quit = new Button("Quit");
    private final Button forceQuit = new Button("Force quit");
    private final Button restart = new Button("Restart");
    private final Button resume = new Button("Resume");
    private final Button start = new Button("Start");
    private final Button reset = new Button("Reset…");
    private final Button restore = new Button("Restore…");
    private final Button explainApp = new Button("Explain with AI");
    private final DTableView<ProcRow> procTable = new DTableView<>();

    private final DTableView<Service> serviceTable = new DTableView<>();
    private final Button restartService = new Button("Restart");
    private final Button stopService = new Button("Stop");
    private final Button startService = new Button("Start");
    private final Button explainService = new Button("Explain with AI");

    private final FxExplainPane explainPane;
    private final FxCommandPane commandPane;
    private final DCollapsiblePane underTheHood;

    AppsView(FxPluginContext context, AppManager engine) {
        this.context = context;
        this.engine = engine;
        this.explainPane = context.ai()
                .map(ai -> new FxExplainPane(ai, context.auditLog(), context.plugin().id(), context.preferences()))
                .orElse(null);
        // Listing runs often, so the history shows the actions; listings are still audited.
        this.commandPane = new FxCommandPane(context.auditLog(), context.plugin().id(), AppsInfo.QUIT_ACTION,
                AppsInfo.FORCE_QUIT_ACTION, AppsInfo.RESUME_ACTION, AppsInfo.RESTART_ACTION,
                AppsInfo.LAUNCH_ACTION, AppsInfo.RESET_ACTION, AppsInfo.RESTORE_ACTION, AppsInfo.SERVICE_ACTION);
        commandPane.setCaption(AppsReport.COMMAND_CAPTION);
        setPadding(new Insets(4, 12, 12, 12));

        runningOnly.setSelected(context.preferences().getBoolean("runningOnly", true));
        helpers.setSelected(context.preferences().getBoolean("helpers", false));
        runningOnly.setTooltip(new Tooltip("Only apps with processes running"));
        helpers.setTooltip(new Tooltip("Include entries hidden from menus: portals, handlers and other helpers"));
        runningOnly.selectedProperty().addListener((o, was, now) -> {
            context.preferences().putBoolean("runningOnly", now);
            showApps();
        });
        helpers.selectedProperty().addListener((o, was, now) -> {
            context.preferences().putBoolean("helpers", now);
            showApps();
        });
        refresh.setOnAction(e -> refresh());
        refresh.setTooltip(new Tooltip("List apps and services again"));
        HBox top = new HBox(12, refresh, runningOnly, helpers, status);
        top.setAlignment(Pos.CENTER_LEFT);
        setTop(top);

        appsTab = new Tab("Apps", appsTab());
        servicesTab = new Tab("Services", servicesTab());
        tabs.getTabs().addAll(appsTab, servicesTab);
        if (explainPane != null) {
            explainTab = new Tab("AI explanation", explainPane);
            tabs.getTabs().add(explainTab);
            explainPane.runningProperty().addListener((o, was, now) -> updateButtons());
        } else {
            explainTab = null;
        }
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        tabs.getSelectionModel().selectedItemProperty().addListener((o, was, now) -> previewCommand());

        applyIcons();
        FxIcons.onChange(this::applyIcons);
        underTheHood = new DCollapsiblePane("Under the hood", commandPane, true);
        underTheHood.rememberState(context.preferences(), "underTheHood.expanded");
        // Less room below than Dig gives it: here the tables are the point.
        SplitPane body = Splits.detailsBelow(tabs, underTheHood, 0.3);
        BorderPane.setMargin(body, new Insets(8, 0, 0, 0));
        setCenter(body);

        if (!AppManager.isSupported()) {
            status.setText(AppsReport.NOT_SUPPORTED);
        }
        showSelectedApp();
        updateButtons();
    }

    // ---- layout ---------------------------------------------------------------------------------

    private SplitPane appsTab() {
        appTable.getColumns().add(column("Name", App::name, 150));
        appTable.getColumns().add(column("State", (App a) -> AppsReport.state(a.state()), 90));
        appTable.getColumns().add(column("Memory", (App a) -> new Memory(a.memoryKb()), 80));
        appTable.getColumns().add(column("Processes", (App a) -> a.own().size(), 85));
        appTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        appTable.getStyleClass().add("dense");
        appTable.setEmptyText("No apps to show. Turn off \"Running only\" to see every installed app.");
        appTable.getSelectionModel().selectedItemProperty().addListener((o, was, now) -> showSelectedApp());
        DTablePane<App> list = new DTablePane<>(appTable, "Filter apps  (try  state:stopped  memory:GB)");
        list.setPadding(new Insets(6, 0, 0, 0));
        list.setMinWidth(220);

        appName.setStyle("-fx-font-size: 1.35em; -fx-font-weight: bold;");
        appComment.setStyle("-fx-font-style: italic;");
        appWarning.setStyle("-fx-text-fill: " + WARN + ";");
        appWarning.setWrapText(true);
        quit.setOnAction(e -> quitSelected());
        forceQuit.setOnAction(e -> forceQuitSelected());
        restart.setOnAction(e -> restartSelected());
        resume.setOnAction(e -> resumeSelected());
        start.setOnAction(e -> startSelected());
        reset.setOnAction(e -> resetSelected());
        restore.setOnAction(e -> restoreSelected());
        explainApp.setOnAction(e -> explainSelected());
        quit.setTooltip(new Tooltip("Ask it to quit, as closing its windows would. It may save first."));
        forceQuit.setTooltip(new Tooltip("End it at once, with everything it started. Unsaved work is lost."));
        restart.setTooltip(new Tooltip("Quit it, forcing it if it won't go, and start it again"));
        resume.setTooltip(new Tooltip("Unfreeze a stopped app"));
        reset.setTooltip(new Tooltip("Clear its settings, cache and data so it starts as if new (on Linux, into a backup)"));
        restore.setTooltip(new Tooltip("Put back what a Reset moved aside"));
        explainApp.setVisible(explainPane != null);
        explainApp.setManaged(explainPane != null);

        // Wraps onto a second row when the details are narrow.
        FlowPane actions = new FlowPane(6, 6, quit, forceQuit, restart, resume, start, reset, restore, explainApp);
        VBox header = new VBox(2, appName, appKind, appSummary, appComment, appWarning, actions);
        VBox.setMargin(actions, new Insets(6, 0, 0, 0));

        procTable.getColumns().add(column("PID", ProcRow::pid, 75));
        procTable.getColumns().add(column("State", ProcRow::state, 60));
        procTable.getColumns().add(column("Memory", ProcRow::memory, 80));
        procTable.getColumns().add(column("CPU", ProcRow::cpu, 55));
        procTable.getColumns().add(column("Running for", ProcRow::runningFor, 100));
        procTable.getColumns().add(column("Command", ProcRow::command, 600));
        procTable.getStyleClass().add("dense");
        procTable.setEmptyText("Not running.");
        // Command lines are long: scroll sideways rather than squeeze every column.
        procTable.setColumnResizePolicy(TableView.UNCONSTRAINED_RESIZE_POLICY);
        BorderPane details = new BorderPane(procTable);
        details.setTop(header);
        BorderPane.setMargin(procTable, new Insets(8, 0, 0, 0));
        details.setPadding(new Insets(6, 0, 0, 10));
        details.setMinWidth(240);

        SplitPane split = new SplitPane(list, details);
        split.setOrientation(Orientation.HORIZONTAL);
        split.setDividerPositions(0.48);
        return split;
    }

    private BorderPane servicesTab() {
        serviceTable.getColumns().add(column("Service", Service::unit, 240));
        serviceTable.getColumns().add(column("State", AppsReport::serviceState, 120));
        serviceTable.getColumns().add(column("Description", Service::description, 360));
        serviceTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_LAST_COLUMN);
        serviceTable.getStyleClass().add("dense");
        serviceTable.setEmptyText("No services listed.");
        serviceTable.getSelectionModel().selectedItemProperty().addListener((o, was, now) -> {
            updateButtons();
            previewCommand();
        });
        restartService.setOnAction(e -> serviceAction(AppManager.ServiceAction.RESTART));
        stopService.setOnAction(e -> serviceAction(AppManager.ServiceAction.STOP));
        startService.setOnAction(e -> serviceAction(AppManager.ServiceAction.START));
        explainService.setOnAction(e -> explainService());
        explainService.setVisible(explainPane != null);
        explainService.setManaged(explainPane != null);
        restartService.setTooltip(
                new Tooltip("Restart it: the usual fix when sound, the clipboard or a portal stops working"));
        HBox actions = new HBox(6, restartService, stopService, startService, explainService);
        BorderPane pane = new BorderPane(new DTablePane<>(serviceTable, "Filter services  (try  state:failed)"));
        pane.setBottom(actions);
        BorderPane.setMargin(actions, new Insets(6, 0, 0, 0));
        pane.setPadding(new Insets(6, 0, 0, 0));
        return pane;
    }

    private static <T, V> TableColumn<T, V> column(String title, Function<T, V> value, double width) {
        TableColumn<T, V> column = DTableView.column(title, value);
        column.setPrefWidth(width);
        return column;
    }

    // ---- listing --------------------------------------------------------------------------------

    void onShow() {
        if (snapshot == null && AppManager.isSupported()) {
            refresh();
        }
    }

    /** Lists apps and services again, in the background. */
    void refresh() {
        refresh(false);
    }

    /** @param keepStatus whether the status line keeps what it says: an action's result, after one */
    private void refresh(boolean keepStatus) {
        if (running != null || !AppManager.isSupported()) {
            return;
        }
        if (!keepStatus) {
            status.setText("Listing apps…");
        }
        background(() -> engine.snapshot(AppManager.QUIET), s -> {
            for (AppManager.Step step : s.steps()) {
                context.audit(AppsInfo.LIST_ACTION, AppsReport.stepDetails("apps and services", step));
            }
            show(s);
            if (!keepStatus) {
                status.setText(" ");
            }
            showWantedProcess();
        }, "Couldn't list apps: ");
    }

    private void show(AppManager.Snapshot s) {
        snapshot = s;
        showApps();
        String selected = selectedService().map(Service::unit).orElse(null);
        serviceTable.getSourceItems().setAll(s.services());
        if (selected != null) {
            select(serviceTable, sv -> sv.unit().equals(selected));
        }
    }

    private void showApps() {
        if (snapshot == null) {
            return;
        }
        String selected = selectedApp().map(a -> a.entry().id()).orElse(null);
        List<App> rows = snapshot.apps().stream()
                .filter(a -> !runningOnly.isSelected() || a.isRunning())
                .filter(a -> helpers.isSelected() || !a.entry().noDisplay())
                .sorted((a, b) -> a.name().compareToIgnoreCase(b.name()))
                .toList();
        appTable.getSourceItems().setAll(rows);
        if (selected != null) {
            select(appTable, a -> a.entry().id().equals(selected));
        }
        showSelectedApp();
    }

    private static <T> void select(TableView<T> table, Predicate<T> wanted) {
        for (T row : table.getItems()) {
            if (wanted.test(row)) {
                table.getSelectionModel().select(row);
                table.scrollTo(row);
                return;
            }
        }
    }

    Optional<App> selectedApp() {
        return Optional.ofNullable(appTable.getSelectionModel().getSelectedItem());
    }

    Optional<Service> selectedService() {
        return Optional.ofNullable(serviceTable.getSelectionModel().getSelectedItem());
    }

    private void showSelectedApp() {
        Optional<App> app = selectedApp();
        if (app.isEmpty()) {
            appName.setText(" ");
            appSummary.setText(AppsReport.NOTHING_SELECTED);
            for (Label l : List.of(appKind, appComment, appWarning)) {
                l.setText(" ");
            }
            procTable.getSourceItems().clear();
        } else {
            App a = app.get();
            appName.setText(a.name());
            appKind.setText(AppsReport.kind(a.entry()) + " · " + a.entry().id());
            appSummary.setText(AppsReport.summary(a));
            appComment.setText(a.entry().comment().isEmpty() ? " " : a.entry().comment());
            appWarning.setText(a.isSessionCritical() ? "Part of the desktop itself: App Manager won't quit it."
                    : AppsReport.quitWarning(a, engine.selfPid()).orElse(" "));
            List<ProcRow> rows = new ArrayList<>();
            a.own().forEach(p -> rows.add(ProcRow.of(p, false)));
            a.started().forEach(p -> rows.add(ProcRow.of(p, true)));
            procTable.getSourceItems().setAll(rows);
        }
        updateButtons();
        previewCommand();
    }

    /** Shows under the hood what the chosen thing's main action would run. */
    private void previewCommand() {
        boolean onServices = tabs.getSelectionModel().getSelectedItem() == servicesTab;
        if (onServices && selectedService().isPresent()) {
            commandPane.setCommand(engine.previewService(selectedService().get()));
            return;
        }
        Optional<App> app = selectedApp();
        if (app.isPresent() && app.get().isRunning() && !app.get().isSessionCritical()) {
            commandPane.setCommand(engine.previewQuit(app.get()));
        } else if (app.isPresent() && !app.get().isRunning()) {
            commandPane.setCommand(engine.previewLaunch(app.get().entry()));
        } else {
            commandPane.setCommand(engine.previewListing());
        }
    }

    private void updateButtons() {
        boolean idle = running == null && AppManager.isSupported();
        Optional<App> app = selectedApp();
        boolean isRunning = app.map(App::isRunning).orElse(false);
        boolean desktop = app.map(App::isSessionCritical).orElse(false);
        quit.setDisable(!(idle && isRunning && !desktop));
        forceQuit.setDisable(!(idle && isRunning && !desktop));
        restart.setDisable(!(idle && isRunning && !desktop));
        resume.setDisable(!(idle && app.map(a -> a.state() == App.State.STOPPED).orElse(false)));
        start.setDisable(!(idle && app.isPresent() && !isRunning));
        reset.setDisable(!(idle && app.isPresent() && !desktop));
        restore.setDisable(!(idle && app.isPresent() && !desktop));
        boolean explaining = explainPane != null && explainPane.isRunning();
        explainApp.setDisable(!(explainPane != null && app.isPresent() && !explaining));
        Optional<Service> service = selectedService();
        restartService.setDisable(!(idle && service.isPresent()));
        stopService.setDisable(!(idle && service.map(s -> s.isRunning() && !s.isSessionCritical()).orElse(false)));
        startService.setDisable(!(idle && service.map(s -> !s.isRunning()).orElse(false)));
        explainService.setDisable(!(explainPane != null && service.isPresent() && !explaining));
        refresh.setDisable(!idle);
    }

    // ---- actions --------------------------------------------------------------------------------

    void quitSelected() {
        selectedApp().filter(App::isRunning).ifPresent(app -> {
            Optional<String> warning = AppsReport.quitWarning(app, engine.selfPid());
            if (warning.isEmpty() || confirm.test("Quit " + app.name() + "?\n\n" + warning.get())) {
                perform("Quitting " + app.name() + "…", l -> engine.quit(app, l));
            }
        });
    }

    void forceQuitSelected() {
        selectedApp().filter(App::isRunning).ifPresent(app -> {
            String question = AppsReport.forceQuitQuestion(app)
                    + AppsReport.quitWarning(app, engine.selfPid()).map(w -> "\n\n" + w).orElse("");
            if (confirm.test(question)) {
                perform("Ending " + app.name() + "…", l -> engine.forceQuit(app, l));
            }
        });
    }

    void restartSelected() {
        selectedApp().filter(App::isRunning).ifPresent(app -> {
            Optional<String> warning = AppsReport.quitWarning(app, engine.selfPid());
            if (warning.isEmpty() || confirm.test("Restart " + app.name() + "?\n\n" + warning.get())) {
                perform("Restarting " + app.name() + "…", l -> engine.restart(app, l));
            }
        });
    }

    private void resumeSelected() {
        selectedApp().ifPresent(app -> perform("Resuming " + app.name() + "…", l -> engine.resume(app, l)));
    }

    void startSelected() {
        selectedApp().ifPresent(app -> perform("Starting " + app.name() + "…", l -> engine.launch(app.entry(), l)));
    }

    void resetSelected() {
        Optional<App> selected = selectedApp();
        if (selected.isEmpty() || running != null) {
            return;
        }
        App app = selected.get();
        if (app.isRunning()) {
            status.setText("Quit " + app.name() + " first: while it runs, it would write its settings straight back.");
            return;
        }
        // Finding dconf settings runs commands, so it's done in the background; the choosing isn't.
        status.setText("Looking for what " + app.name() + " keeps…");
        background(() -> engine.findData(app.entry(), AppManager.QUIET), found -> {
            for (AppManager.Step step : found.steps()) {
                context.audit(AppsInfo.LIST_ACTION, AppsReport.stepDetails(app.name(), step));
            }
            if (found.items().isEmpty()) {
                status.setText(AppsReport.nothingToReset(app));
                return;
            }
            Optional<List<AppData.Item>> chosen = chooseItems.choose(app, found.items());
            if (chosen.isEmpty() || chosen.get().isEmpty()) {
                status.setText("Reset cancelled.");
                return;
            }
            // After this task's done(), so the next one can start.
            Platform.runLater(() -> perform("Resetting " + app.name() + "…", l -> engine.reset(app, chosen.get(), l)));
        }, "Couldn't look for " + app.name() + "'s data: ");
    }

    void restoreSelected() {
        Optional<App> selected = selectedApp();
        if (selected.isEmpty()) {
            return;
        }
        App app = selected.get();
        List<ResetBackup> backups = engine.backups(app.entry());
        if (backups.isEmpty()) {
            status.setText(app.name() + " has no backups to restore.");
            return;
        }
        if (app.isRunning()) {
            status.setText("Quit " + app.name() + " first: while it runs, it would overwrite what's restored.");
            return;
        }
        List<String> labels = backups.stream().map(AppsView::describe).toList();
        ChoiceDialog<String> dialog = new ChoiceDialog<>(labels.get(0), labels);
        dialog.setTitle("Restore " + app.name());
        dialog.setHeaderText("Put back which of " + app.name() + "'s backups?");
        dialog.setContentText("What it has now is kept in a new one.");
        own(dialog);
        dialog.showAndWait().ifPresent(label -> {
            ResetBackup backup = backups.get(labels.indexOf(label));
            perform("Restoring " + app.name() + "…", l -> engine.restore(app, backup, l));
        });
    }

    private static String describe(ResetBackup b) {
        return DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm:ss").withZone(ZoneId.systemDefault()).format(b.taken())
                + " · " + b.items().size() + (b.items().size() == 1 ? " item" : " items");
    }

    private void serviceAction(AppManager.ServiceAction action) {
        selectedService().ifPresent(service -> {
            Optional<String> warning = AppsReport.serviceWarning(action, service);
            if (warning.isEmpty() || confirm.test(warning.get())) {
                perform(switch (action) {
                    case RESTART -> "Restarting ";
                    case STOP -> "Stopping ";
                    case START -> "Starting ";
                } + service.unit() + "…", l -> engine.service(action, service, l));
            }
        });
    }

    private interface Action {
        AppManager.Result run(AppManager.Listener listener) throws Exception;
    }

    private interface Work<T> {
        T run() throws Exception;
    }

    /**
     * Runs an action in the background, showing its progress, then audits
     * each command it ran and how it went, and lists everything again.
     */
    private void perform(String message, Action action) {
        if (running != null) {
            return;
        }
        status.setText(message);
        AppManager.Listener listener = new AppManager.Listener() {
            @Override
            public void started(String purpose, String commandLine) {
                Platform.runLater(() -> status.setText(purpose + ": " + commandLine));
            }

            @Override
            public void note(String text) {
                Platform.runLater(() -> status.setText(text));
            }
        };
        background(() -> action.run(listener), result -> {
            for (AppManager.Step step : result.steps()) {
                context.audit(step.purpose().startsWith("Look") || step.purpose().startsWith("Check")
                        ? AppsInfo.LIST_ACTION : result.action(), AppsReport.stepDetails(result.subject(), step));
            }
            context.audit(AppsReport.resultAction(result), AppsReport.resultDetails(result));
            lastResult = result;
            // Listener notes queued before the end mustn't overwrite the result.
            Platform.runLater(() -> {
                status.setText(result.summary());
                refresh(true);
            });
        }, "That didn't work: ");
    }

    /** Runs {@code work} on a background thread, then {@code then} with its result on the FX thread. */
    private <T> void background(Work<T> work, Consumer<T> then, String failurePrefix) {
        Task<T> task = new Task<>() {
            @Override
            protected T call() throws Exception {
                return work.run();
            }
        };
        task.setOnSucceeded(e -> {
            running = null;
            then.accept(task.getValue());
            updateButtons();
        });
        task.setOnFailed(e -> {
            running = null;
            status.setText(failurePrefix + rootMessage(task.getException()));
            updateButtons();
        });
        running = task;
        updateButtons();
        Thread thread = new Thread(task, "dframework-apps");
        thread.setDaemon(true);
        thread.start();
    }

    private static String rootMessage(Throwable e) {
        Throwable t = e;
        while (t.getCause() != null) {
            t = t.getCause();
        }
        return t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage();
    }

    private Optional<List<AppData.Item>> chooseItemsWithDialog(App app, List<AppData.Item> found) {
        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Reset " + app.name());
        dialog.setHeaderText(AppsReport.resetIntro(app, found));
        VBox boxes = new VBox(6);
        List<CheckBox> checks = new ArrayList<>();
        for (AppData.Item item : found) {
            CheckBox box = new CheckBox(AppsReport.itemLabel(item));
            box.setSelected(true);
            checks.add(box);
            boxes.getChildren().add(box);
        }
        dialog.getDialogPane().setContent(boxes);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);
        own(dialog);
        if (dialog.showAndWait().filter(b -> b == ButtonType.OK).isEmpty()) {
            return Optional.empty();
        }
        List<AppData.Item> chosen = new ArrayList<>();
        for (int i = 0; i < found.size(); i++) {
            if (checks.get(i).isSelected()) {
                chosen.add(found.get(i));
            }
        }
        return Optional.of(chosen);
    }

    private boolean askUser(String question) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION, question, ButtonType.OK, ButtonType.CANCEL);
        alert.setTitle(AppsInfo.NAME);
        alert.setHeaderText(null);
        own(alert);
        return alert.showAndWait().filter(b -> b == ButtonType.OK).isPresent();
    }

    /** Centres a dialog on this view's window and gives it the same stylesheets. */
    private void own(Dialog<?> dialog) {
        if (getScene() != null) {
            dialog.initOwner(getScene().getWindow());
            dialog.getDialogPane().getStylesheets().addAll(getScene().getStylesheets());
        }
    }

    // ---- AI -------------------------------------------------------------------------------------

    boolean canExplain() {
        return explainPane != null;
    }

    void explainSelected() {
        if (explainPane == null || explainPane.isRunning()) {
            return;
        }
        selectedApp().ifPresent(app -> {
            tabs.getSelectionModel().select(explainTab);
            explainPane.explain(app.name(), AppsExplainPrompt.app(app));
        });
    }

    private void explainService() {
        if (explainPane == null || explainPane.isRunning() || running != null) {
            return;
        }
        selectedService().ifPresent(service -> {
            status.setText("Reading " + service.unit() + "'s log…");
            background(() -> engine.serviceLog(service, AppManager.QUIET), log -> {
                log.ifPresent(step -> context.audit(AppsInfo.LIST_ACTION, AppsReport.stepDetails(service.unit(), step)));
                List<String> lines = log.filter(AppManager.Step::succeeded).map(s -> s.outcome().lines())
                        .orElse(List.of());
                status.setText(" ");
                tabs.getSelectionModel().select(explainTab);
                explainPane.explain(service.unit(), AppsExplainPrompt.service(service, lines));
            }, "Couldn't read " + service.unit() + "'s log: ");
        });
    }

    // ---- small things ---------------------------------------------------------------------------

    void showServices() {
        tabs.getSelectionModel().select(servicesTab);
    }

    void toggleUnderTheHood() {
        underTheHood.setExpanded(!underTheHood.isExpanded());
    }

    void dispose() {
        engine.cancel();
        if (explainPane != null) {
            explainPane.cancel();
        }
        commandPane.dispose();
    }

    // ---- for tests ------------------------------------------------------------------------------

    boolean isBusy() {
        return running != null;
    }

    Optional<AppManager.Result> lastResult() {
        return Optional.ofNullable(lastResult);
    }

    /**
     * Shows the app that owns a process, for another plugin such as Port
     * Watch: lists the apps again (the process may be new), then selects it.
     *
     * @return false where App Manager doesn't work
     */
    boolean showProcess(long pid, String program) {
        if (!AppManager.isSupported()) {
            return false;
        }
        wantedPid = pid;
        wantedProgram = program;
        tabs.getSelectionModel().select(0);
        status.setText("Finding process " + pid + "…");
        refresh(true);
        return true;
    }

    /** Selects the app a {@link #showProcess} asked for, once the apps are listed. */
    private void showWantedProcess() {
        if (wantedPid == null || snapshot == null) {
            return;
        }
        long pid = wantedPid;
        String program = wantedProgram;
        wantedPid = null;
        Optional<App> owner = AppsReport.owner(snapshot.apps(), pid);
        if (owner.isEmpty()) {
            status.setText(AppsReport.noOwner(pid, program));
            return;
        }
        App app = owner.get();
        if (app.entry().noDisplay() && !helpers.isSelected()) {
            helpers.setSelected(true);   // it's a helper: show helpers, or it can't be selected
        }
        showApps();
        select(app.entry().id());
        status.setText(AppsReport.ownerFound(app, pid, program));
    }

    List<App> shownApps() {
        return List.copyOf(appTable.getSourceItems());
    }

    void select(String desktopId) {
        select(appTable, a -> a.entry().id().equals(desktopId));
    }

    void setRunningOnly(boolean on) {
        runningOnly.setSelected(on);
    }

    void answerQuestionsWith(Predicate<String> answer, ItemChooser chooser) {
        this.confirm = answer;
        this.chooseItems = chooser;
    }

    String statusText() {
        return status.getText();
    }

    String commandPreview() {
        return commandPane.getCommand();
    }

    // ---- rows -----------------------------------------------------------------------------------

    /** Memory that sorts as a number and reads (and filters) as {@code 340 MB}. */
    record Memory(long kb) implements Comparable<Memory> {
        @Override
        public int compareTo(Memory other) {
            return Long.compare(kb, other.kb);
        }

        @Override
        public String toString() {
            return kb == 0 ? "" : AppsReport.memory(kb);
        }
    }

    /** One process, as the details table shows it. */
    record ProcRow(long pid, String state, Memory memory, String cpu, String runningFor, String command) {
        static ProcRow of(Proc p, boolean startedByIt) {
            return new ProcRow(p.pid(), p.state() + (startedByIt ? " (started by it)" : ""), new Memory(p.rssKb()),
                    AppsReport.cpu(p.cpuPercent()), AppsReport.uptime(p.elapsedSec()), p.args());
        }
    }

    /**
     * Erin's flat icons on the buttons and the Services tab, light or dark to
     * suit the theme; none under the Classic icon set. Reset and Restore have
     * no icon in the set, so they stay as text.
     */
    private void applyIcons() {
        icon(refresh, "refresh");
        icon(quit, "exit");
        icon(forceQuit, "exit");
        icon(restart, "refresh");
        icon(resume, "run");
        icon(start, "run");
        icon(explainApp, "ai-explanation");
        icon(restartService, "refresh");
        icon(stopService, "stop");
        icon(startService, "run");
        icon(explainService, "ai-explanation");
        servicesTab.setGraphic(FxIcons.view(FxIcons.small("services", 16), 16));
        if (explainTab != null) {
            explainTab.setGraphic(FxIcons.view(FxIcons.small("ai-explanation", 16), 16));
        }
    }

    private static void icon(Button button, String id) {
        button.setGraphic(FxIcons.view(FxIcons.small(id, 16), 16));
    }
}
