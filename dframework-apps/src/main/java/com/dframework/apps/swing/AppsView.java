package com.dframework.apps.swing;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Font;
import java.io.Serial;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.table.AbstractTableModel;

import com.dframework.apps.App;
import com.dframework.apps.AppData;
import com.dframework.apps.AppManager;
import com.dframework.apps.AppsExplainPrompt;
import com.dframework.apps.AppsInfo;
import com.dframework.apps.AppsReport;
import com.dframework.apps.Proc;
import com.dframework.apps.ResetBackup;
import com.dframework.apps.Service;
import com.dframework.swing.ai.DExplainPane;
import com.dframework.swing.button.DToggleSwitch;
import com.dframework.swing.exec.DCommandPane;
import com.dframework.swing.panel.DCollapsiblePane;
import com.dframework.swing.plugin.PluginContext;
import com.dframework.swing.table.DTable;
import com.dframework.swing.table.DTablePanel;
import com.dframework.swing.util.SwingIcons;

/**
 * App Manager's Swing view: the apps (with the chosen one's details,
 * actions and processes) and services in tabs, an optional AI explanation,
 * and "Under the hood". The engine does the work on a background thread;
 * this view asks before anything drastic, shows progress, and audits every
 * command.
 */
final class AppsView extends JPanel {

    @Serial
    private static final long serialVersionUID = 1L;

    private final transient PluginContext context;
    private final transient AppManager engine;
    private transient AppManager.Snapshot snapshot;
    private transient SwingWorker<?, ?> running;
    /** Asks the user a yes-or-no question; tests answer without a dialog. */
    private transient Predicate<String> confirm = this::askUser;
    /** Chooses which of the found items Reset moves; tests choose without a dialog. */
    private transient ItemChooser chooseItems = this::chooseItemsWithDialog;

    interface ItemChooser {
        Optional<List<AppData.Item>> choose(App app, List<AppData.Item> found);
    }

    private final JButton refresh = new JButton("Refresh");
    private final DToggleSwitch runningOnly = new DToggleSwitch("Running only", true);
    private final DToggleSwitch helpers = new DToggleSwitch("Show helpers");
    /** A process another plugin asked to see, until the apps are listed. */
    private Long wantedPid;
    private String wantedProgram;
    private final JLabel status = new JLabel(" ");
    private final JTabbedPane tabs = new JTabbedPane();

    private final AppTableModel appModel = new AppTableModel();
    private final DTable appTable = new DTable(appModel);
    private final JLabel appName = new JLabel(" ");
    private final JLabel appKind = new JLabel(" ");
    private final JLabel appSummary = new JLabel(" ");
    private final JLabel appComment = new JLabel(" ");
    private final JLabel appWarning = new JLabel(" ");
    private final JButton quit = new JButton("Quit");
    private final JButton forceQuit = new JButton("Force quit");
    private final JButton restart = new JButton("Restart");
    private final JButton resume = new JButton("Resume");
    private final JButton start = new JButton("Start");
    private final JButton reset = new JButton("Reset…");
    private final JButton restore = new JButton("Restore…");
    private final JButton explainApp = new JButton("Explain with AI");
    private final ProcTableModel procModel = new ProcTableModel();
    private final DTable procTable = new DTable(procModel);

    private final ServiceTableModel serviceModel = new ServiceTableModel();
    private final DTable serviceTable = new DTable(serviceModel);
    private final JButton restartService = new JButton("Restart");
    private final JButton stopService = new JButton("Stop");
    private final JButton startService = new JButton("Start");
    private final JButton explainService = new JButton("Explain with AI");

    private final transient DExplainPane explainPane;
    private final DCommandPane commandPane;
    private final DCollapsiblePane underTheHood;

    AppsView(PluginContext context, AppManager engine) {
        super(new BorderLayout(0, 6));
        this.context = context;
        this.engine = engine;
        this.explainPane = context.ai()
                .map(ai -> new DExplainPane(ai, context.auditLog(), context.plugin().id(), context.preferences()))
                .orElse(null);
        // Listing runs often, so the history shows the actions; listings are still audited.
        this.commandPane = new DCommandPane(context.auditLog(), context.plugin().id(), AppsInfo.QUIT_ACTION,
                AppsInfo.FORCE_QUIT_ACTION, AppsInfo.RESUME_ACTION, AppsInfo.RESTART_ACTION,
                AppsInfo.LAUNCH_ACTION, AppsInfo.RESET_ACTION, AppsInfo.RESTORE_ACTION, AppsInfo.SERVICE_ACTION);
        commandPane.setCaption(AppsReport.COMMAND_CAPTION);
        setBorder(BorderFactory.createEmptyBorder(8, 10, 10, 10));

        runningOnly.setSelected(context.preferences().getBoolean("runningOnly", true));
        helpers.setSelected(context.preferences().getBoolean("helpers", false));
        runningOnly.setToolTipText("Only apps with processes running");
        helpers.setToolTipText("Include entries hidden from menus: portals, handlers and other helpers");
        runningOnly.addActionListener(e -> {
            context.preferences().putBoolean("runningOnly", runningOnly.isSelected());
            showApps();
        });
        helpers.addActionListener(e -> {
            context.preferences().putBoolean("helpers", helpers.isSelected());
            showApps();
        });
        refresh.addActionListener(e -> refresh());
        refresh.setToolTipText("List apps and services again");
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        top.add(refresh);
        top.add(runningOnly);
        top.add(helpers);
        top.add(status);
        add(top, BorderLayout.NORTH);

        tabs.addTab("Apps", appsTab());
        tabs.addTab("Services", servicesTab());
        if (explainPane != null) {
            tabs.addTab("AI explanation", explainPane);
            explainPane.setOnStateChange(this::updateButtons);
        }
        tabs.addChangeListener(e -> previewCommand());
        applyIcons();
        SwingIcons.onChange(this::applyIcons);
        underTheHood = new DCollapsiblePane("Under the hood", commandPane);
        underTheHood.rememberState(context.preferences(), "underTheHood.expanded");
        add(DCollapsiblePane.splitBelow(tabs, underTheHood), BorderLayout.CENTER);

        if (!AppManager.isSupported()) {
            status.setText(AppsReport.NOT_SUPPORTED);
            refresh.setEnabled(false);
        }
        showSelectedApp();
        updateButtons();
    }

    // ---- layout ---------------------------------------------------------------------------------

    private JComponent appsTab() {
        appTable.setEmptyText("No apps to show. Turn off \"Running only\" to see every installed app.");
        appTable.getSelectionModel().setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        appTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                showSelectedApp();
            }
        });
        DTablePanel list = new DTablePanel(appTable, "Filter apps (try state:stopped or memory:GB)");
        widths(appTable, 170, 80, 70, 80);
        widths(procTable, 60, 70, 70, 50, 80, 320);

        appName.setFont(appName.getFont().deriveFont(Font.BOLD, appName.getFont().getSize2D() + 4));
        appComment.setFont(appComment.getFont().deriveFont(Font.ITALIC));
        appWarning.setForeground(new java.awt.Color(0xB45309));
        quit.addActionListener(e -> quitSelected());
        forceQuit.addActionListener(e -> forceQuitSelected());
        restart.addActionListener(e -> restartSelected());
        resume.addActionListener(e -> resumeSelected());
        start.addActionListener(e -> startSelected());
        reset.addActionListener(e -> resetSelected());
        restore.addActionListener(e -> restoreSelected());
        explainApp.addActionListener(e -> explainSelected());
        quit.setToolTipText("Ask it to quit, as closing its windows would. It may save first.");
        forceQuit.setToolTipText("End it at once, with everything it started. Unsaved work is lost.");
        restart.setToolTipText("Quit it, forcing it if it won't go, and start it again");
        resume.setToolTipText("Unfreeze a stopped app");
        reset.setToolTipText("Clear its settings, cache and data so it starts as if new (on Linux, into a backup)");
        restore.setToolTipText("Put back what a Reset moved aside");
        explainApp.setVisible(explainPane != null);

        // Two rows: what acts on the running app, then what acts on its data, so the details stay narrow.
        JPanel running = buttonRow(quit, forceQuit, restart, resume, start);
        JPanel data = buttonRow(reset, restore, explainApp);

        JPanel header = new JPanel();
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));
        for (JComponent c : List.of(appName, appKind, appSummary, appComment, appWarning)) {
            c.setAlignmentX(Component.LEFT_ALIGNMENT);
            header.add(c);
            header.add(Box.createVerticalStrut(2));
        }
        header.add(Box.createVerticalStrut(6));
        header.add(running);
        header.add(Box.createVerticalStrut(4));
        header.add(data);

        procTable.setEmptyText("Not running.");
        JPanel details = new JPanel(new BorderLayout(0, 8));
        details.setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 0));
        details.setMinimumSize(new java.awt.Dimension(240, 0));
        list.setMinimumSize(new java.awt.Dimension(220, 0));
        list.setPreferredSize(new java.awt.Dimension(360, 0));
        details.add(header, BorderLayout.NORTH);
        details.add(new JScrollPane(procTable), BorderLayout.CENTER);

        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, list, details);
        split.setResizeWeight(0.45);
        split.setBorder(null);
        return split;
    }

    /** Starting widths: the table shares out any extra in proportion. */
    private static void widths(DTable table, int... widths) {
        for (int i = 0; i < widths.length && i < table.getColumnCount(); i++) {
            table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }
    }

    private static JPanel buttonRow(JButton... buttons) {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        for (JButton b : buttons) {
            row.add(b);
        }
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        row.setMaximumSize(new java.awt.Dimension(Integer.MAX_VALUE, row.getPreferredSize().height));
        return row;
    }

    private JComponent servicesTab() {
        serviceTable.setEmptyText("No services listed.");
        serviceTable.getSelectionModel().setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        serviceTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                updateButtons();
                previewCommand();
            }
        });
        restartService.addActionListener(e -> serviceAction(AppManager.ServiceAction.RESTART));
        stopService.addActionListener(e -> serviceAction(AppManager.ServiceAction.STOP));
        startService.addActionListener(e -> serviceAction(AppManager.ServiceAction.START));
        explainService.addActionListener(e -> explainService());
        explainService.setVisible(explainPane != null);
        restartService.setToolTipText("Restart it: the usual fix when sound, the clipboard or a portal stops working");
        JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        for (JButton b : List.of(restartService, stopService, startService, explainService)) {
            actions.add(b);
        }
        widths(serviceTable, 240, 120, 360);
        JPanel panel = new JPanel(new BorderLayout(0, 6));
        panel.add(new DTablePanel(serviceTable, "Filter services (try state:failed)"), BorderLayout.CENTER);
        panel.add(actions, BorderLayout.SOUTH);
        return panel;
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
        SwingWorker<AppManager.Snapshot, Void> worker = new SwingWorker<>() {
            @Override
            protected AppManager.Snapshot doInBackground() {
                return engine.snapshot(AppManager.QUIET);
            }

            @Override
            protected void done() {
                running = null;
                try {
                    AppManager.Snapshot s = get();
                    for (AppManager.Step step : s.steps()) {
                        context.audit(AppsInfo.LIST_ACTION, AppsReport.stepDetails("apps and services", step));
                    }
                    show(s);
                    if (!keepStatus) {
                        status.setText(" ");
                    }
                    showWantedProcess();
                } catch (Exception e) {
                    status.setText("Couldn't list apps: " + rootMessage(e));
                }
                updateButtons();
            }
        };
        running = worker;
        updateButtons();
        worker.execute();
    }

    private void show(AppManager.Snapshot s) {
        snapshot = s;
        showApps();
        String selected = selectedService().map(Service::unit).orElse(null);
        serviceModel.setRows(s.services());
        if (selected != null) {
            selectRow(serviceTable, serviceModel.rows, sv -> sv.unit().equals(selected));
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
        appModel.setRows(rows);
        if (selected != null) {
            selectRow(appTable, appModel.rows, a -> a.entry().id().equals(selected));
        }
        showSelectedApp();
    }

    private static <T> void selectRow(DTable table, List<T> rows, Predicate<T> wanted) {
        for (int i = 0; i < rows.size(); i++) {
            if (wanted.test(rows.get(i))) {
                int view = table.convertRowIndexToView(i);
                if (view >= 0) {
                    table.getSelectionModel().setSelectionInterval(view, view);
                    table.scrollRectToVisible(table.getCellRect(view, 0, true));
                }
                return;
            }
        }
    }

    Optional<App> selectedApp() {
        int row = appTable.getSelectedRow();
        return row < 0 ? Optional.empty() : Optional.of(appModel.rows.get(appTable.convertRowIndexToModel(row)));
    }

    Optional<Service> selectedService() {
        int row = serviceTable.getSelectedRow();
        return row < 0 ? Optional.empty()
                : Optional.of(serviceModel.rows.get(serviceTable.convertRowIndexToModel(row)));
    }

    private void showSelectedApp() {
        Optional<App> app = selectedApp();
        if (app.isEmpty()) {
            appName.setText(" ");
            appSummary.setText(AppsReport.NOTHING_SELECTED);
            for (JLabel l : List.of(appKind, appComment, appWarning)) {
                l.setText(" ");
            }
            appWarning.setToolTipText(null);
            procModel.setRows(List.of());
        } else {
            App a = app.get();
            appName.setText(a.name());
            appKind.setText(AppsReport.kind(a.entry()) + " · " + a.entry().id());
            appSummary.setText(AppsReport.summary(a));
            appComment.setText(a.entry().comment().isEmpty() ? " " : a.entry().comment());
            appWarning.setText(a.isSessionCritical() ? "Part of the desktop itself: App Manager won't quit it."
                    : AppsReport.quitWarning(a, engine.selfPid()).orElse(" "));
            appWarning.setToolTipText(appWarning.getText().isBlank() ? null : appWarning.getText());
            List<Proc> procs = new ArrayList<>(a.own());
            procs.addAll(a.started());
            procModel.setRows(procs, a.started());
        }
        updateButtons();
        previewCommand();
    }

    /** Shows under the hood what the chosen thing's main action would run. */
    private void previewCommand() {
        boolean onServices = tabs.getSelectedIndex() == 1;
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
        quit.setEnabled(idle && isRunning && !desktop);
        forceQuit.setEnabled(idle && isRunning && !desktop);
        restart.setEnabled(idle && isRunning && !desktop);
        resume.setEnabled(idle && app.map(a -> a.state() == App.State.STOPPED).orElse(false));
        start.setEnabled(idle && app.isPresent() && !isRunning);
        reset.setEnabled(idle && app.isPresent() && !desktop);
        restore.setEnabled(idle && app.isPresent() && !desktop);
        boolean explaining = explainPane != null && explainPane.isRunning();
        explainApp.setEnabled(explainPane != null && app.isPresent() && !explaining);
        Optional<Service> service = selectedService();
        restartService.setEnabled(idle && service.isPresent());
        stopService.setEnabled(idle && service.map(s -> s.isRunning() && !s.isSessionCritical()).orElse(false));
        startService.setEnabled(idle && service.map(s -> !s.isRunning()).orElse(false));
        explainService.setEnabled(explainPane != null && service.isPresent() && !explaining);
        refresh.setEnabled(idle);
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
        if (selected.isEmpty()) {
            return;
        }
        App app = selected.get();
        if (app.isRunning()) {
            status.setText("Quit " + app.name() + " first: while it runs, it would write its settings straight back.");
            return;
        }
        // Finding dconf settings runs commands, so it's done in the background too.
        perform("Looking for what " + app.name() + " keeps…", l -> {
            AppManager.Found found = engine.findData(app.entry(), l);
            List<AppData.Item> chosen = onEventThread(() -> found.items().isEmpty() ? Optional.<List<AppData.Item>>empty()
                    : chooseItems.choose(app, found.items())).orElse(List.of());
            if (chosen.isEmpty()) {
                return new AppManager.Result(AppsInfo.RESET_ACTION, app.name(), false, found.items().isEmpty()
                        ? AppsReport.nothingToReset(app) : "Reset cancelled.",
                        found.steps(), Optional.empty());
            }
            AppManager.Result result = engine.reset(app, chosen, l);
            List<AppManager.Step> steps = new ArrayList<>(found.steps());
            steps.addAll(result.steps());
            return new AppManager.Result(result.action(), result.subject(), result.succeeded(), result.summary(),
                    steps, result.backup());
        });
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
        JComboBox<String> choice = new JComboBox<>(backups.stream().map(AppsView::describe).toArray(String[]::new));
        JPanel panel = new JPanel(new BorderLayout(0, 8));
        panel.add(new JLabel("Put back which of " + app.name() + "'s backups? What it has now is kept in a new one."),
                BorderLayout.NORTH);
        panel.add(choice, BorderLayout.CENTER);
        int answer = JOptionPane.showConfirmDialog(this, panel, "Restore " + app.name(), JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.QUESTION_MESSAGE);
        if (answer == JOptionPane.OK_OPTION) {
            ResetBackup backup = backups.get(choice.getSelectedIndex());
            perform("Restoring " + app.name() + "…", l -> engine.restore(app, backup, l));
        }
    }

    private static String describe(ResetBackup b) {
        return java.time.format.DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm:ss")
                .withZone(java.time.ZoneId.systemDefault()).format(b.taken())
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

    /**
     * Runs an action in the background, showing its progress, then audits
     * each command it ran and how it went, and lists everything again.
     */
    private void perform(String message, Action action) {
        if (running != null) {
            return;
        }
        status.setText(message);
        SwingWorker<AppManager.Result, String> worker = new SwingWorker<>() {
            @Override
            protected AppManager.Result doInBackground() throws Exception {
                return action.run(new AppManager.Listener() {
                    @Override
                    public void started(String purpose, String commandLine) {
                        publish(purpose + ": " + commandLine);
                    }

                    @Override
                    public void note(String text) {
                        publish(text);
                    }
                });
            }

            @Override
            protected void process(List<String> chunks) {
                status.setText(chunks.get(chunks.size() - 1));
            }

            @Override
            protected void done() {
                running = null;
                try {
                    AppManager.Result result = get();
                    for (AppManager.Step step : result.steps()) {
                        context.audit(step.purpose().startsWith("Look") || step.purpose().startsWith("Check")
                                ? AppsInfo.LIST_ACTION : result.action(), AppsReport.stepDetails(result.subject(), step));
                    }
                    context.audit(AppsReport.resultAction(result), AppsReport.resultDetails(result));
                    status.setText(result.summary());
                    lastResult = result;
                } catch (Exception e) {
                    status.setText("That didn't work: " + rootMessage(e));
                }
                updateButtons();
                refresh(true);
            }
        };
        running = worker;
        updateButtons();
        worker.execute();
    }

    private transient AppManager.Result lastResult;

    private static String rootMessage(Throwable e) {
        Throwable t = e;
        while (t.getCause() != null) {
            t = t.getCause();
        }
        return t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage();
    }

    /** Runs {@code work} on the event thread from a background one, and returns its result. */
    private static <T> T onEventThread(java.util.concurrent.Callable<T> work) throws Exception {
        if (SwingUtilities.isEventDispatchThread()) {
            return work.call();
        }
        java.util.concurrent.FutureTask<T> task = new java.util.concurrent.FutureTask<>(work);
        SwingUtilities.invokeAndWait(task);
        return task.get();
    }

    private Optional<List<AppData.Item>> chooseItemsWithDialog(App app, List<AppData.Item> found) {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        for (String line : AppsReport.resetIntro(app, found).split("\n")) {
            panel.add(new JLabel(line));
        }
        panel.add(Box.createVerticalStrut(8));
        List<JCheckBox> boxes = new ArrayList<>();
        for (AppData.Item item : found) {
            JCheckBox box = new JCheckBox(AppsReport.itemLabel(item), true);
            boxes.add(box);
            panel.add(box);
        }
        int answer = JOptionPane.showConfirmDialog(this, panel, "Reset " + app.name(), JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.WARNING_MESSAGE);
        if (answer != JOptionPane.OK_OPTION) {
            return Optional.empty();
        }
        List<AppData.Item> chosen = new ArrayList<>();
        for (int i = 0; i < found.size(); i++) {
            if (boxes.get(i).isSelected()) {
                chosen.add(found.get(i));
            }
        }
        return chosen.isEmpty() ? Optional.empty() : Optional.of(chosen);
    }

    private boolean askUser(String question) {
        return JOptionPane.showConfirmDialog(this, question, AppsInfo.NAME, JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.WARNING_MESSAGE) == JOptionPane.OK_OPTION;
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
            tabs.setSelectedComponent(explainPane);
            explainPane.explain(app.name(), AppsExplainPrompt.app(app));
        });
    }

    private void explainService() {
        if (explainPane == null || explainPane.isRunning()) {
            return;
        }
        selectedService().ifPresent(service -> perform("Reading " + service.unit() + "'s log…", l -> {
            Optional<AppManager.Step> log = engine.serviceLog(service, l);
            List<String> lines = log.filter(AppManager.Step::succeeded).map(s -> s.outcome().lines()).orElse(List.of());
            SwingUtilities.invokeLater(() -> {
                tabs.setSelectedComponent(explainPane);
                explainPane.explain(service.unit(), AppsExplainPrompt.service(service, lines));
            });
            return new AppManager.Result(AppsInfo.LIST_ACTION, service.unit(), log.isPresent(),
                    "Asked about " + service.unit() + ".", log.map(List::of).orElse(List.of()), Optional.empty());
        }));
    }

    // ---- small things ---------------------------------------------------------------------------

    void showServices() {
        tabs.setSelectedIndex(1);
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
        tabs.setSelectedIndex(0);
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
        return List.copyOf(appModel.rows);
    }

    void select(String desktopId) {
        selectRow(appTable, appModel.rows, a -> a.entry().id().equals(desktopId));
    }

    void setRunningOnly(boolean on) {
        runningOnly.setSelected(on);
        showApps();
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

    // ---- table models ---------------------------------------------------------------------------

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

    private static final class AppTableModel extends AbstractTableModel {
        @Serial
        private static final long serialVersionUID = 1L;
        private static final String[] COLUMNS = {"Name", "State", "Memory", "Processes"};
        private transient List<App> rows = List.of();

        void setRows(List<App> rows) {
            this.rows = List.copyOf(rows);
            fireTableDataChanged();
        }

        @Override
        public int getRowCount() {
            return rows.size();
        }

        @Override
        public int getColumnCount() {
            return COLUMNS.length;
        }

        @Override
        public String getColumnName(int column) {
            return COLUMNS[column];
        }

        @Override
        public Class<?> getColumnClass(int column) {
            return switch (column) {
                case 2 -> Memory.class;
                case 3 -> Integer.class;
                default -> String.class;
            };
        }

        @Override
        public Object getValueAt(int row, int column) {
            App a = rows.get(row);
            return switch (column) {
                case 0 -> a.name();
                case 1 -> AppsReport.state(a.state());
                case 2 -> new Memory(a.memoryKb());
                default -> a.own().size();
            };
        }
    }

    private static final class ProcTableModel extends AbstractTableModel {
        @Serial
        private static final long serialVersionUID = 1L;
        private static final String[] COLUMNS = {"PID", "State", "Memory", "CPU", "Running for", "Command"};
        private transient List<Proc> rows = List.of();
        private transient List<Proc> started = List.of();

        void setRows(List<Proc> rows) {
            setRows(rows, List.of());
        }

        void setRows(List<Proc> rows, List<Proc> started) {
            this.rows = List.copyOf(rows);
            this.started = List.copyOf(started);
            fireTableDataChanged();
        }

        @Override
        public int getRowCount() {
            return rows.size();
        }

        @Override
        public int getColumnCount() {
            return COLUMNS.length;
        }

        @Override
        public String getColumnName(int column) {
            return COLUMNS[column];
        }

        @Override
        public Class<?> getColumnClass(int column) {
            return switch (column) {
                case 0 -> Long.class;
                case 2 -> Memory.class;
                default -> String.class;
            };
        }

        @Override
        public Object getValueAt(int row, int column) {
            Proc p = rows.get(row);
            return switch (column) {
                case 0 -> p.pid();
                case 1 -> p.state() + (started.contains(p) ? " (started by it)" : "");
                case 2 -> new Memory(p.rssKb());
                case 3 -> AppsReport.cpu(p.cpuPercent());
                case 4 -> AppsReport.uptime(p.elapsedSec());
                default -> p.args();
            };
        }
    }

    private static final class ServiceTableModel extends AbstractTableModel {
        @Serial
        private static final long serialVersionUID = 1L;
        private static final String[] COLUMNS = {"Service", "State", "Description"};
        private transient List<Service> rows = List.of();

        void setRows(List<Service> rows) {
            this.rows = List.copyOf(rows);
            fireTableDataChanged();
        }

        @Override
        public int getRowCount() {
            return rows.size();
        }

        @Override
        public int getColumnCount() {
            return COLUMNS.length;
        }

        @Override
        public String getColumnName(int column) {
            return COLUMNS[column];
        }

        @Override
        public Object getValueAt(int row, int column) {
            Service s = rows.get(row);
            return switch (column) {
                case 0 -> s.unit();
                case 1 -> AppsReport.serviceState(s);
                default -> s.description();
            };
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
        tabs.setIconAt(1, SwingIcons.small("services", 16).orElse(null));
        if (tabs.getTabCount() > 2) {
            tabs.setIconAt(2, SwingIcons.small("ai-explanation", 16).orElse(null));
        }
    }

    private static void icon(JButton button, String id) {
        button.setIcon(SwingIcons.small(id, 16).orElse(null));
    }
}
