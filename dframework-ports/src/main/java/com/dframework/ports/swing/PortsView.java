package com.dframework.ports.swing;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.Serial;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.Timer;
import javax.swing.table.AbstractTableModel;

import com.dframework.ports.PortSocket;
import com.dframework.ports.PortWatch;
import com.dframework.ports.PortsExplainPrompt;
import com.dframework.ports.PortsInfo;
import com.dframework.ports.PortsReport;
import com.dframework.swing.ai.DExplainPane;
import com.dframework.swing.button.DToggleSwitch;
import com.dframework.swing.exec.DCommandPane;
import com.dframework.swing.notify.DToast;
import com.dframework.swing.panel.DCollapsiblePane;
import com.dframework.swing.plugin.PluginContext;
import com.dframework.swing.table.DTable;
import com.dframework.swing.table.DTablePanel;
import com.dframework.swing.util.SwingIcons;

/**
 * The Port Watch user interface: the sockets table, "Show in App Manager",
 * and "Under the hood". Looking runs on a background thread; Keep watching
 * looks again every few seconds and points out ports that start listening.
 */
final class PortsView extends JPanel {

    @Serial
    private static final long serialVersionUID = 1L;

    private final transient PluginContext context;
    private final transient PortWatch engine;

    private final JButton refresh = new JButton("Refresh");
    private final DToggleSwitch listeningOnly = new DToggleSwitch("Listening only", true);
    private final DToggleSwitch watching = new DToggleSwitch("Keep watching");
    private final JButton showOwner = new JButton("Show in App Manager");
    private final JButton explain = new JButton("Explain with AI");
    private final JLabel status = new JLabel(" ");

    private final SocketModel model = new SocketModel();
    private final DTable table = new DTable(model);
    private final JTabbedPane tabs = new JTabbedPane();
    private final transient DExplainPane explainPane;
    private final DCommandPane commandPane;
    private final DCollapsiblePane underTheHood;
    private final Timer timer = new Timer(PortsReport.WATCH_SECONDS * 1000, e -> look(false));

    private transient SwingWorker<PortWatch.Scan, Void> running;
    private transient PortWatch.Scan last;

    PortsView(PluginContext context, PortWatch engine) {
        super(new BorderLayout(0, 6));
        this.context = context;
        this.engine = engine;
        this.explainPane = context.ai()
                .map(ai -> new DExplainPane(ai, context.auditLog(), context.plugin().id(), context.preferences()))
                .orElse(null);
        this.commandPane = new DCommandPane(context.auditLog(), context.plugin().id(), PortsInfo.LIST_ACTION);
        commandPane.setCaption(PortsReport.caption(PortWatch.isWindows()));
        commandPane.setCommand(engine.display());
        setBorder(BorderFactory.createEmptyBorder(8, 10, 10, 10));

        listeningOnly.setSelected(context.preferences().getBoolean("listeningOnly", true));
        listeningOnly.setToolTipText("Only ports waiting for others to connect; off shows connections too");
        watching.setToolTipText("Look again every " + PortsReport.WATCH_SECONDS
                + " seconds, and point out ports that start listening");
        refresh.setToolTipText("Look at the ports again");
        showOwner.setToolTipText("Show the app this program belongs to in App Manager (or double-click the row)");
        showOwner.setVisible(context.canOpen(PortsInfo.APP_MANAGER_ID));
        explain.setVisible(explainPane != null);
        if (explainPane != null) {
            explain.setToolTipText("Have " + context.ai().orElseThrow().name()
                    + " explain the ports shown, starting with the selected one");
        }

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        buttons.add(refresh);
        buttons.add(listeningOnly);
        buttons.add(watching);
        buttons.add(showOwner);
        buttons.add(explain);
        JPanel top = new JPanel(new BorderLayout(0, 6));
        top.add(buttons, BorderLayout.NORTH);
        top.add(status, BorderLayout.SOUTH);
        add(top, BorderLayout.NORTH);

        table.setEmptyText(PortsReport.EMPTY);
        table.setAutoResizeMode(JTable.AUTO_RESIZE_LAST_COLUMN);
        table.getSelectionModel().setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        int[] widths = {45, 105, 50, 115, 125, 75, 130, 110, 75};
        for (int i = 0; i < widths.length; i++) {
            table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }
        tabs.addTab("Ports", new DTablePanel(table, "Filter ports  (try program:java or state:listening)"));
        if (explainPane != null) {
            tabs.addTab("AI explanation", explainPane);
            explainPane.setOnStateChange(this::updateButtons);
        }
        underTheHood = new DCollapsiblePane("Under the hood", commandPane);
        underTheHood.rememberState(context.preferences(), "underTheHood.expanded");
        add(DCollapsiblePane.splitBelow(tabs, underTheHood), BorderLayout.CENTER);

        wireUp();
        applyIcons();
        SwingIcons.onChange(this::applyIcons);
        if (!PortWatch.isSupported()) {
            status.setText("Port Watch needs ss (from iproute2) on Linux, or Windows.");
            refresh.setEnabled(false);
            watching.setEnabled(false);
        }
        updateButtons();
    }

    private void wireUp() {
        refresh.addActionListener(e -> refresh());
        listeningOnly.addActionListener(e -> {
            context.preferences().putBoolean("listeningOnly", listeningOnly.isSelected());
            showSockets();
        });
        watching.addActionListener(e -> setWatching(watching.isSelected()));
        showOwner.addActionListener(e -> showSelectedOwner());
        explain.addActionListener(e -> explainPorts());
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                updateButtons();
            }
        });
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && SwingUtilities.isLeftMouseButton(e) && showOwner.isVisible()) {
                    showSelectedOwner();
                }
            }
        });
    }

    private void applyIcons() {
        refresh.setIcon(SwingIcons.small("refresh", 16).orElse(null));
        showOwner.setIcon(SwingIcons.small("app-manager", 16).orElse(null));
        explain.setIcon(SwingIcons.small("ai-explanation", 16).orElse(null));
        tabs.setIconAt(0, SwingIcons.small("network", 16).orElse(null));
        if (explainPane != null) {
            tabs.setIconAt(1, SwingIcons.small("ai-explanation", 16).orElse(null));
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
        SwingWorker<PortWatch.Scan, Void> worker = new SwingWorker<>() {
            @Override
            protected PortWatch.Scan doInBackground() throws Exception {
                return engine.scan();
            }

            @Override
            protected void done() {
                running = null;
                try {
                    show(get(), asked);
                } catch (Exception e) {
                    if (!isCancelled()) {
                        status.setText("Couldn't list ports: " + e.getMessage());
                    }
                }
                updateButtons();
            }
        };
        running = worker;
        updateButtons();
        worker.execute();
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
        model.setRows(PortsReport.shown(last.sockets(), listeningOnly.isSelected()));
        selected.ifPresent(this::select);
        updateButtons();
    }

    void setWatching(boolean on) {
        watching.setSelected(on);
        if (on) {
            timer.start();
            look(false);
        } else {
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
        boolean understood = context.open(PortsInfo.APP_MANAGER_ID, PortsReport.appManagerRequest(socket));
        if (!understood) {
            status.setText(PortsReport.askedAppManager(socket, false));
        }
    }

    /** Asks the AI assistant about the ports shown. */
    void explainPorts() {
        if (explainPane == null || explainPane.isRunning()) {
            return;
        }
        tabs.setSelectedComponent(explainPane);
        try {
            explainPane.explain(engine.display(), PortsExplainPrompt.build(model.rows, selected().orElse(null)));
        } catch (IllegalArgumentException nothingYet) {
            explainPane.showMessage(nothingYet.getMessage());
        }
    }

    boolean canExplain() {
        return explainPane != null;
    }

    Optional<PortSocket> selected() {
        int row = table.getSelectedRow();
        return row < 0 ? Optional.empty() : Optional.of(model.rows.get(table.convertRowIndexToModel(row)));
    }

    void select(PortSocket socket) {
        int index = model.rows.indexOf(socket);
        if (index >= 0) {
            int row = table.convertRowIndexToView(index);
            if (row >= 0) {
                table.setRowSelectionInterval(row, row);
                table.scrollRectToVisible(table.getCellRect(row, 0, true));
            }
        }
    }

    List<PortSocket> shownSockets() {
        return List.copyOf(model.rows);
    }

    DToggleSwitch listeningOnlySwitch() {
        return listeningOnly;
    }

    boolean isWatching() {
        return timer.isRunning();
    }

    boolean isShowOwnerVisible() {
        return showOwner.isVisible();
    }

    String statusText() {
        return status.getText();
    }

    private void updateButtons() {
        boolean explaining = explainPane != null && explainPane.isRunning();
        refresh.setEnabled(running == null && PortWatch.isSupported());
        showOwner.setEnabled(selected().map(PortSocket::hasOwner).orElse(false));
        explain.setEnabled(!model.rows.isEmpty() && !explaining);
    }

    void onShow() {
        if (last == null) {
            refresh();
        }
        table.requestFocusInWindow();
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
    private void toast(java.util.function.BiFunction<Component, String, DToast> kind, String message) {
        if (SwingUtilities.getWindowAncestor(this) != null && isShowing()) {
            kind.apply(this, message);
        }
    }

    // ---- the table ------------------------------------------------------------------------------

    /** The Ports table. */
    static final class SocketModel extends AbstractTableModel {

        @Serial
        private static final long serialVersionUID = 1L;

        static final String[] COLUMNS = {"Proto", "Address", "Port", "Usual use", "Who can reach it", "State",
            "Remote", "Program", "PID"};
        transient List<PortSocket> rows = new ArrayList<>();

        void setRows(List<PortSocket> sockets) {
            rows = new ArrayList<>(sockets);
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
            return column == 2 || column == 8 ? Long.class : String.class;
        }

        @Override
        public Object getValueAt(int row, int column) {
            PortSocket s = rows.get(row);
            return switch (column) {
                case 0 -> s.protocol();
                case 1 -> s.localAddress();
                case 2 -> (long) s.localPort();
                case 3 -> PortsReport.usualUse(s);
                case 4 -> s.isListening() ? PortsReport.reach(s) : "";
                case 5 -> PortsReport.state(s);
                case 6 -> s.remote();
                case 7 -> PortsReport.program(s);
                default -> s.hasOwner() ? s.pid() : null;
            };
        }
    }
}
