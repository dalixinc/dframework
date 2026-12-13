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
import java.util.ArrayList;
import java.util.List;
import java.util.StringJoiner;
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

import com.dframework.os.Fact;
import com.dframework.os.OsInfo;
import com.dframework.os.OsReport;
import com.dframework.os.SystemInfo;
import com.dframework.swing.busy.DBusyPanel;
import com.dframework.swing.exec.DCommandPane;
import com.dframework.swing.notify.DToast;
import com.dframework.swing.panel.DCollapsiblePane;
import com.dframework.swing.plugin.PluginContext;
import com.dframework.swing.table.DTable;
import com.dframework.swing.table.DTablePanel;
import com.dframework.swing.util.SwingIcons;

/**
 * The OS Commander user interface: the facts about this computer, and, under
 * the hood, a command that shows the selected one. Looking runs on a
 * background thread.
 */
final class OsView extends JPanel {

    @Serial
    private static final long serialVersionUID = 1L;

    private final transient PluginContext context;
    private final transient SystemInfo engine;

    private final JButton refresh = new JButton("Refresh");
    private final JButton copy = new JButton("Copy all");
    private final JLabel status = new JLabel(" ");
    private final FactModel model = new FactModel();
    private final DTable table = new DTable(model);
    private final DBusyPanel busy = new DBusyPanel(new DTablePanel(table, OsReport.FILTER));
    private final JTabbedPane tabs = new JTabbedPane();
    private final DCommandPane commandPane;
    private final DCollapsiblePane underTheHood;
    private transient Consumer<String> clipboard =
            text -> Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(text), null);

    private boolean looking;
    private transient SystemInfo.Report last;

    OsView(PluginContext context, SystemInfo engine) {
        super(new BorderLayout(0, 6));
        this.context = context;
        this.engine = engine;
        this.commandPane = new DCommandPane(context.auditLog(), context.plugin().id(), OsInfo.INFO_ACTION);
        commandPane.setCaption(OsReport.CAPTION);
        setBorder(BorderFactory.createEmptyBorder(8, 10, 10, 10));

        refresh.setToolTipText("Look at this computer again");
        copy.setToolTipText("Copy every fact as plain text, to paste into a message or a note");
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        buttons.add(refresh);
        buttons.add(copy);
        JPanel top = new JPanel(new BorderLayout(0, 6));
        top.add(buttons, BorderLayout.NORTH);
        top.add(status, BorderLayout.SOUTH);
        add(top, BorderLayout.NORTH);

        table.setEmptyText(OsReport.EMPTY);
        table.setAutoResizeMode(JTable.AUTO_RESIZE_LAST_COLUMN);
        table.getSelectionModel().setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setRowHeight(Math.max(table.getRowHeight(), 24));   // room for the icons
        table.getColumnModel().getColumn(0).setPreferredWidth(190);
        table.getColumnModel().getColumn(1).setPreferredWidth(560);
        table.getColumnModel().getColumn(0).setCellRenderer(new NameRenderer());
        tabs.addTab("This computer", busy);
        underTheHood = new DCollapsiblePane("Under the hood", commandPane);
        underTheHood.setExpanded(false);   // so the facts can be read at a glance
        underTheHood.rememberState(context.preferences(), "underTheHood.expanded");
        add(DCollapsiblePane.splitBelow(tabs, underTheHood), BorderLayout.CENTER);

        refresh.addActionListener(e -> refresh());
        copy.addActionListener(e -> copyAll());
        table.getSelectionModel().addListSelectionListener(e -> showCheck());
        applyIcons();
        SwingIcons.onChange(this::applyIcons);
        updateButtons();
    }

    private void applyIcons() {
        refresh.setIcon(SwingIcons.small("refresh", 16).orElse(null));
        copy.setIcon(SwingIcons.small("copy", 16).orElse(null));
        tabs.setIconAt(0, SwingIcons.small("system-info", 16).orElse(null));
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

    private void showCheck() {
        int row = table.getSelectedRow();
        if (row >= 0) {
            commandPane.setCommand(model.rows.get(table.convertRowIndexToModel(row)).check());
        }
    }

    void copyAll() {
        if (last == null) {
            return;
        }
        try {
            clipboard.accept(OsReport.text(last));
            toast(DToast::success, OsReport.COPIED);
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
        table.requestFocusInWindow();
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

    private void toast(java.util.function.BiFunction<Component, String, DToast> kind, String message) {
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
