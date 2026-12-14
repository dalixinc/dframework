package com.dframework.os.swing;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.IOException;
import java.io.Serial;
import java.util.List;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;

import com.dframework.os.HistoryReport;
import com.dframework.os.OperatingSystem;
import com.dframework.os.OperationMenu;
import com.dframework.os.OperationsReport;
import com.dframework.os.PastRun;
import com.dframework.os.RunHistory;
import com.dframework.swing.busy.DBusyPanel;
import com.dframework.swing.table.DTable;
import com.dframework.swing.table.DTablePanel;
import com.dframework.swing.util.SwingIcons;
import com.dframework.swing.util.WrappedText;

/** The History tab: what was run, in this session and earlier ones, and running it again. */
final class HistoryPane extends JPanel {

    @Serial
    private static final long serialVersionUID = 1L;

    private final transient RunHistory history;
    private final transient OperatingSystem os;
    private final transient OperationsPane operations;

    private final JButton again = new JButton("Run again");
    private final JButton open = new JButton("Open in Operations");
    private final JButton clear = new JButton("Clear history…");
    private final WrappedText status = new WrappedText(" ");
    private final RunModel model = new RunModel();
    private final DTable table = new DTable(model);
    private final DBusyPanel busy = new DBusyPanel(new DTablePanel(table, HistoryReport.FILTER));
    private transient Runnable onSelect = () -> { };
    /** Replaced in tests, which can't answer a dialog. */
    transient BooleanSupplier confirm = () -> {
        Object[] answers = {"Clear", "Cancel"};
        return JOptionPane.showOptionDialog(this, HistoryReport.CLEAR_QUESTION, HistoryReport.CLEAR_TITLE,
                JOptionPane.DEFAULT_OPTION, JOptionPane.WARNING_MESSAGE, null, answers, answers[1]) == 0;
    };
    private boolean reading;

    /**
     * @param run  runs one again
     * @param show shows one in the Operations tab without running it
     */
    HistoryPane(RunHistory history, OperatingSystem os, OperationsPane operations, Consumer<PastRun> run, Consumer<PastRun> show) {
        super(new BorderLayout(0, 6));
        this.history = history;
        this.os = os;
        this.operations = operations;
        setBorder(BorderFactory.createEmptyBorder(8, 4, 0, 4));

        again.setToolTipText("Run it again with the same choices (or double-click the row)");
        open.setToolTipText("Show it in the Operations tab, to change its choices first");
        clear.setToolTipText("Forget every run listed here. The audit log isn't touched");
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        buttons.add(again);
        buttons.add(open);
        buttons.add(clear);
        JPanel words = new JPanel(new BorderLayout());
        words.setBorder(BorderFactory.createEmptyBorder(0, 8, 0, 8));
        words.add(status);
        JPanel top = new JPanel(new BorderLayout(0, 6));
        top.add(buttons, BorderLayout.NORTH);
        top.add(words, BorderLayout.SOUTH);
        add(top, BorderLayout.NORTH);
        add(busy, BorderLayout.CENTER);

        table.setEmptyText(HistoryReport.EMPTY);
        table.setAutoResizeMode(JTable.AUTO_RESIZE_LAST_COLUMN);
        table.getSelectionModel().setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setDefaultRenderer(String.class, new RunRenderer());
        for (int i = 0; i < HistoryReport.WIDTHS.size(); i++) {
            table.getColumnModel().getColumn(i).setPreferredWidth(HistoryReport.WIDTHS.get(i));
        }
        table.getSelectionModel().addListSelectionListener(e -> update());
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && SwingUtilities.isLeftMouseButton(e) && again.isEnabled()) {
                    again.doClick();
                }
            }
        });
        again.addActionListener(e -> selected().ifPresent(run));
        open.addActionListener(e -> selected().ifPresent(show));
        clear.addActionListener(e -> clear());
        applyIcons();
        update();
    }

    void applyIcons() {
        again.setIcon(SwingIcons.small("run", 16).orElse(null));
        open.setIcon(SwingIcons.small("terminal", 16).orElse(null));
        clear.setIcon(SwingIcons.small("delete", 16).orElse(null));
    }

    /** Reads the file again, in the background. */
    void load() {
        if (reading) {
            return;
        }
        reading = true;
        busy.run(OperationsReport.LOADING, false, progress -> history.runs(), runs -> {
            reading = false;
            model.rows = runs;
            model.fireTableDataChanged();
            if (!runs.isEmpty()) {
                table.setRowSelectionInterval(0, 0);
            }
            update();
        }, error -> {
            reading = false;
            status.setText(HistoryReport.trouble(error instanceof Exception e ? e : new IOException(error)));
        });
    }

    void clear() {
        if (!confirm.getAsBoolean()) {
            return;
        }
        try {
            history.clear();
            load();
        } catch (IOException e) {
            status.setText(HistoryReport.trouble(e));
        }
    }

    private void update() {
        String whyNot = selected().map(this::whyNot).orElse("");
        again.setEnabled(selected().isPresent() && whyNot.isEmpty());
        open.setEnabled(selected().filter(run -> run.family() == os.family() && operations.menu().find(run.operation()).isPresent())
                .isPresent());
        clear.setEnabled(!model.rows.isEmpty());
        status.setText(HistoryReport.status(model.rows.size(), whyNot));
        table.repaint();
        onSelect.run();
    }

    /** Called when the operations have been read: what can be run again may have changed. */
    void menuChanged() {
        update();
    }

    private String whyNot(PastRun run) {
        return operations.menu() == OperationMenu.NONE ? OperationsReport.LOADING : run.whyNot(operations.menu(), os);
    }

    Optional<PastRun> selected() {
        int row = table.getSelectedRow();
        return row < 0 ? Optional.empty() : Optional.of(model.rows.get(table.convertRowIndexToModel(row)));
    }

    /** Called when another run is selected. */
    void setOnSelect(Runnable onSelect) {
        this.onSelect = onSelect;
    }

    // ---- for tests ------------------------------------------------------------------------------

    boolean isBusy() {
        return reading;
    }

    List<PastRun> runs() {
        return model.rows;
    }

    void pick(int row) {
        table.setRowSelectionInterval(row, row);
    }

    boolean canRunAgain() {
        return again.isEnabled();
    }

    void runAgain() {
        again.doClick();
    }

    String statusText() {
        return status.getText();
    }

    /** Greys what can't be run again. */
    private final class RunRenderer extends DefaultTableCellRenderer {

        @Serial
        private static final long serialVersionUID = 1L;

        @Override
        public Component getTableCellRendererComponent(JTable t, Object value, boolean selected, boolean focused,
                int row, int column) {
            setForeground(null);
            super.getTableCellRendererComponent(t, value, selected, focused, row, column);
            if (!selected && !whyNot(model.rows.get(t.convertRowIndexToModel(row))).isEmpty()) {
                super.setForeground(UIManager.getColor("Label.disabledForeground"));
            }
            return this;
        }
    }

    private static final class RunModel extends AbstractTableModel {

        @Serial
        private static final long serialVersionUID = 1L;

        private transient List<PastRun> rows = List.of();

        @Override
        public int getRowCount() {
            return rows.size();
        }

        @Override
        public int getColumnCount() {
            return HistoryReport.COLUMNS.size();
        }

        @Override
        public String getColumnName(int column) {
            return HistoryReport.COLUMNS.get(column);
        }

        @Override
        public Class<?> getColumnClass(int column) {
            return String.class;
        }

        @Override
        public Object getValueAt(int row, int column) {
            return HistoryReport.field(rows.get(row), column);
        }
    }
}
