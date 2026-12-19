package com.dframework.os.swing;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.DisplayMode;
import java.awt.FlowLayout;
import java.awt.GraphicsDevice;
import java.awt.GraphicsEnvironment;
import java.awt.HeadlessException;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.io.Serial;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.StringJoiner;
import java.util.function.BiFunction;
import java.util.function.Consumer;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;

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
import com.dframework.swing.ai.DExplainPane;
import com.dframework.swing.busy.DBusyPanel;
import com.dframework.swing.exec.DCommandPane;
import com.dframework.swing.notify.DToast;
import com.dframework.swing.panel.DCollapsiblePane;
import com.dframework.swing.plugin.PluginContext;
import com.dframework.swing.table.DTable;
import com.dframework.swing.table.DTablePanel;
import com.dframework.swing.util.SwingIcons;

/**
 * The OS Commander user interface: the facts about this computer, the
 * operations, an AI's explanation of a result, and, under the hood, the command
 * behind whichever is showing. Everything slow runs on a background thread.
 */
final class OsView extends JPanel {

    @Serial
    private static final long serialVersionUID = 1L;

    private final transient PluginContext context;
    private final transient SystemInfo engine;
    private final transient Commander commander;

    private final JButton refresh = new JButton("Refresh");
    private final JButton copy = new JButton("Copy all");
    private final JLabel status = new JLabel(" ");
    private final FactModel model = new FactModel();
    private final DTable table = new DTable(model);
    private final DBusyPanel busy = new DBusyPanel(new DTablePanel(table, OsReport.FILTER));
    private final JTabbedPane tabs = new JTabbedPane();
    private final OperationsPane operations;
    private final HistoryPane history;
    private final SettingsPane settingsPane;
    private final transient DExplainPane explainPane;
    private final DCommandPane commandPane;
    private final DCollapsiblePane underTheHood;
    private transient Consumer<String> clipboard =
            text -> Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(text), null);

    private boolean looking;
    private transient SystemInfo.Report last;

    OsView(PluginContext context, SystemInfo engine, Commander commander, Path folder) {
        super(new BorderLayout(0, 6));
        this.context = context;
        this.engine = engine;
        this.commander = commander;
        OsSettings settings = new OsSettings(context);
        RunHistory runs = new RunHistory(OsInfo.historyFile(folder));
        this.explainPane = context.ai()
                .map(ai -> new DExplainPane(ai, context.auditLog(), context.plugin().id(), context.preferences()))
                .orElse(null);
        this.operations = new OperationsPane(context, commander, OsInfo.operationsFolder(folder), runs, settings,
                explainPane != null);
        this.history = new HistoryPane(runs, commander.os(), operations, this::runAgain, this::openAgain);
        this.settingsPane = new SettingsPane(settings, folder, operations::menu, operations::safetyChanged);
        this.commandPane = new DCommandPane(context.auditLog(), context.plugin().id(), OsInfo.INFO_ACTION, OsInfo.RUN_ACTION);
        setBorder(BorderFactory.createEmptyBorder(8, 10, 10, 10));

        refresh.setToolTipText("Look at this computer again");
        copy.setToolTipText("Copy every fact as plain text, to paste into a message or a note");
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        buttons.add(refresh);
        buttons.add(copy);
        JPanel top = new JPanel(new BorderLayout(0, 6));
        top.add(buttons, BorderLayout.NORTH);
        top.add(status, BorderLayout.SOUTH);
        JPanel computer = new JPanel(new BorderLayout(0, 6));
        computer.setBorder(BorderFactory.createEmptyBorder(8, 0, 0, 0));
        computer.add(top, BorderLayout.NORTH);
        computer.add(busy, BorderLayout.CENTER);

        table.setEmptyText(OsReport.EMPTY);
        table.setAutoResizeMode(JTable.AUTO_RESIZE_LAST_COLUMN);
        table.getSelectionModel().setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setRowHeight(Math.max(table.getRowHeight(), 24));   // room for the icons
        table.getColumnModel().getColumn(0).setPreferredWidth(190);
        table.getColumnModel().getColumn(1).setPreferredWidth(560);
        table.getColumnModel().getColumn(0).setCellRenderer(new NameRenderer());
        tabs.addTab("This computer", computer);
        tabs.addTab("Operations", operations);
        tabs.addTab("History", history);
        if (explainPane != null) {
            tabs.addTab("AI explanation", explainPane);
        }
        tabs.addTab("Settings", settingsPane);
        underTheHood = new DCollapsiblePane("Under the hood", commandPane);
        underTheHood.setExpanded(false);   // so the facts can be read at a glance
        underTheHood.rememberState(context.preferences(), "underTheHood.expanded");
        add(DCollapsiblePane.splitBelow(tabs, underTheHood), BorderLayout.CENTER);

        refresh.addActionListener(e -> refresh());
        copy.addActionListener(e -> copyAll());
        table.getSelectionModel().addListSelectionListener(e -> showCommand());
        tabs.addChangeListener(e -> tabChanged());
        operations.setOnChange(this::operationsChanged);
        history.setOnSelect(this::showCommand);
        operations.copyButton().addActionListener(e -> copyResult());
        operations.explainButton().addActionListener(e -> explain());
        applyIcons();
        SwingIcons.onChange(this::applyIcons);
        showCommand();
        updateButtons();
    }

    private void applyIcons() {
        refresh.setIcon(SwingIcons.small("refresh", 16).orElse(null));
        copy.setIcon(SwingIcons.small("copy", 16).orElse(null));
        tabs.setIconAt(0, SwingIcons.small("system-info", 16).orElse(null));
        tabs.setIconAt(1, SwingIcons.small("terminal", 16).orElse(null));
        tabs.setIconAt(2, SwingIcons.small("history", 16).orElse(null));
        if (explainPane != null) {
            tabs.setIconAt(3, SwingIcons.small("ai-explanation", 16).orElse(null));
        }
        tabs.setIconAt(tabs.getTabCount() - 1, SwingIcons.small("settings", 16).orElse(null));
        operations.applyIcons();
        history.applyIcons();
        table.repaint();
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
        int selected = table.getSelectedRow();
        report.ran().forEach(ran -> context.audit(OsInfo.INFO_ACTION, OsReport.details(ran)));
        last = report;
        model.setRows(report.facts());
        status.setText(OsReport.summary(report));
        if (table.getRowCount() > 0) {
            int row = Math.min(Math.max(selected, 0), table.getRowCount() - 1);
            table.setRowSelectionInterval(row, row);
        }
        updateButtons();
    }

    private void tabChanged() {
        // For Settings too, which says if a name on the Never run list isn't one of them.
        if (tabs.getSelectedIndex() != 0 && !operations.isLoaded()) {
            operations.load();
        }
        if (isOnHistory()) {
            history.load();
        }
        showCommand();
    }

    /** Under the hood: the selected fact's command, or the one Run would run. */
    private void showCommand() {
        if (tabs.getSelectedIndex() == 0) {
            int row = table.getSelectedRow();
            commandPane.setCaption(OsReport.CAPTION);
            commandPane.setCommand(row < 0 ? "" : model.rows.get(table.convertRowIndexToModel(row)).check());
        } else if (isOnHistory()) {
            commandPane.setCaption(HistoryReport.CAPTION);
            commandPane.setCommand(history.selected().map(PastRun::command).orElse(""));
        } else {
            Operation showing = operations.selected().map(OperationMenu.Entry::operation).orElse(null);
            commandPane.setCaption(OperationsReport.caption(showing, showing == null || commander.allows(showing), commander.os()));
            commandPane.setCommand(operations.command());
        }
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
        return tabs.getSelectedComponent() == operations;
    }

    private boolean isOnHistory() {
        return tabs.getSelectedComponent() == history;
    }

    void showHistory() {
        tabs.setSelectedComponent(history);
    }

    void showOperations() {
        tabs.setSelectedComponent(operations);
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
        tabs.setSelectedComponent(explainPane);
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
        try {
            clipboard.accept(text);
            toast(DToast::success, done);
        } catch (IllegalStateException busyClipboard) {
            toast(DToast::error, "The clipboard is busy. Try again.");
        }
    }

    private static String screens() {
        StringJoiner words = new StringJoiner("; ");
        try {
            for (GraphicsDevice screen : GraphicsEnvironment.getLocalGraphicsEnvironment().getScreenDevices()) {
                DisplayMode mode = screen.getDisplayMode();
                words.add(OsReport.screen(mode.getWidth(), mode.getHeight(),
                        screen.getDefaultConfiguration().getDefaultTransform().getScaleX()));
            }
        } catch (HeadlessException noScreen) {
            return "";
        }
        return words.toString();
    }

    private void updateButtons() {
        refresh.setEnabled(!looking);
        copy.setEnabled(last != null);
    }

    void onShow() {
        if (last == null) {
            refresh();
        }
        if (tabs.getSelectedIndex() != 0 && !operations.isLoaded()) {
            operations.load();   // what's allowed was changed elsewhere, by the Plugin Manager
        }
        if (!isOnOperations()) {
            table.requestFocusInWindow();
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

    private void toast(BiFunction<Component, String, DToast> kind, String message) {
        if (SwingUtilities.getWindowAncestor(this) != null && isShowing()) {
            kind.apply(this, message);
        }
    }

    // ---- for tests ------------------------------------------------------------------------------

    void copyTo(Consumer<String> destination) {
        clipboard = destination;
    }

    List<Fact> shownFacts() {
        return List.copyOf(model.rows);
    }

    void select(String factName) {
        for (int i = 0; i < model.rows.size(); i++) {
            if (model.rows.get(i).name().equals(factName)) {
                int row = table.convertRowIndexToView(i);
                table.setRowSelectionInterval(row, row);
            }
        }
    }

    String commandShown() {
        return commandPane.getCommand();
    }

    String statusText() {
        return status.getText();
    }

    // ---- the table ------------------------------------------------------------------------------

    /** The fact's name with its icon. */
    private final class NameRenderer extends DefaultTableCellRenderer {

        @Serial
        private static final long serialVersionUID = 1L;

        @Override
        public Component getTableCellRendererComponent(JTable t, Object value, boolean selected, boolean focused,
                int row, int column) {
            super.getTableCellRendererComponent(t, value, selected, focused, row, column);
            Fact fact = model.rows.get(t.convertRowIndexToModel(row));
            setIcon(SwingIcons.small(fact.iconId(), 16).orElse(null));
            setIconTextGap(8);
            return this;
        }
    }

    private static final class FactModel extends AbstractTableModel {

        @Serial
        private static final long serialVersionUID = 1L;

        private transient List<Fact> rows = new ArrayList<>();

        void setRows(List<Fact> facts) {
            rows = new ArrayList<>(facts);
            fireTableDataChanged();
        }

        @Override
        public int getRowCount() {
            return rows.size();
        }

        @Override
        public int getColumnCount() {
            return 2;
        }

        @Override
        public String getColumnName(int column) {
            return column == 0 ? "What" : "This computer";
        }

        @Override
        public Object getValueAt(int row, int column) {
            Fact fact = rows.get(row);
            return column == 0 ? fact.name() : fact.text();
        }
    }
}
