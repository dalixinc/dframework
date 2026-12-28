package com.dframework.dpaint.swing;

import com.dframework.dpaint.Layer;
import com.dframework.dpaint.Studio;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSlider;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.table.AbstractTableModel;

/** The picture's layers, the top one first, and what can be done with them. */
final class LayersPanel extends JPanel {

    private static final long serialVersionUID = 1L;

    /** What the screen does when something here is used. */
    interface Actions {
        void choose(int layer);

        void name(int layer, String name);

        void show(int layer, boolean visible);

        void fade(int layer, int opacity);

        void add();

        void copy();

        void remove();

        void move(int by);

        void merge();
    }

    private final transient Studio studio;
    private final transient Actions actions;
    private final Rows rows = new Rows();
    final JTable table = new JTable(rows);
    final JSlider opacity = new JSlider(0, 100, 100);
    private final JLabel faded = new JLabel();
    final JButton add;
    final JButton copy;
    final JButton remove;
    final JButton up;
    final JButton down;
    final JButton merge;
    private transient List<Layer> shown = List.of();
    private boolean setting;

    LayersPanel(Studio studio, Actions actions) {
        super(new BorderLayout(0, 5));
        this.studio = studio;
        this.actions = actions;
        setBorder(BorderFactory.createEmptyBorder(4, 6, 6, 6));
        setPreferredSize(new Dimension(186, 200));

        table.setTableHeader(null);
        table.setTransferHandler(null);   // so that Ctrl+C copies what's on the layer, not its name
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setShowGrid(false);
        table.setRowHeight(Math.max(24, table.getRowHeight()));
        table.putClientProperty("JTable.autoStartsEdit", Boolean.FALSE);
        table.putClientProperty("terminateEditOnFocusLost", Boolean.TRUE);
        table.getColumnModel().getColumn(0).setMaxWidth(28);
        table.setToolTipText("The top layer is first. Tick a layer to show it, and double-click its name to change it");
        table.getAccessibleContext().setAccessibleName("Layers");
        table.getSelectionModel().addListSelectionListener(e -> {
            int row = table.getSelectedRow();
            if (!setting && !e.getValueIsAdjusting() && row >= 0 && layer(row) != studio.layer()) {
                actions.choose(layer(row));
            }
        });

        add = button("Add", "Add an empty layer above this one", actions::add);
        copy = button("Copy", "Add a copy of this layer above it", actions::copy);
        remove = button("Delete", "Take this layer away", actions::remove);
        merge = button("Merge", "Make this layer and the one below it into one", actions::merge);
        up = button("Up", "Move this layer up", () -> actions.move(1));
        down = button("Down", "Move this layer down", () -> actions.move(-1));
        JPanel buttons = new JPanel(new GridLayout(0, 2, 4, 4));
        for (JButton each : List.of(add, copy, up, down, merge, remove)) {
            buttons.add(each);
        }
        opacity.getAccessibleContext().setAccessibleName("Opacity");
        opacity.setToolTipText("How solid this layer is");
        opacity.setPreferredSize(new Dimension(80, opacity.getPreferredSize().height));
        opacity.addChangeListener(e -> {
            if (!setting) {
                actions.fade(studio.layer(), opacity.getValue());
            }
        });
        JPanel fade = new JPanel(new BorderLayout());
        fade.add(faded, BorderLayout.NORTH);
        fade.add(opacity, BorderLayout.CENTER);
        JPanel below = new JPanel(new BorderLayout(0, 5));
        below.add(fade, BorderLayout.NORTH);
        below.add(buttons, BorderLayout.CENTER);

        add(new JLabel("Layers"), BorderLayout.NORTH);
        add(new JScrollPane(table), BorderLayout.CENTER);
        add(below, BorderLayout.SOUTH);
        refresh();
    }

    private static JButton button(String words, String hint, Runnable run) {
        JButton button = new JButton(words);
        button.setToolTipText(hint);
        button.addActionListener(e -> run.run());
        return button;
    }

    /** The top layer is on the first row. */
    private int layer(int row) {
        return shown.size() - 1 - row;
    }

    void refresh() {
        setting = true;
        List<Layer> now = studio.picture().layers();
        if (!now.equals(shown)) {
            if (table.isEditing()) {
                table.getCellEditor().cancelCellEditing();
            }
            shown = now;
            rows.fireTableDataChanged();
        }
        int layer = studio.layer();
        int row = shown.size() - 1 - layer;
        if (table.getSelectedRow() != row) {
            table.setRowSelectionInterval(row, row);
            table.scrollRectToVisible(table.getCellRect(row, 0, true));
        }
        opacity.setValue(shown.get(layer).opacity());
        faded.setText("Opacity: " + shown.get(layer).opacity() + "%");
        remove.setEnabled(shown.size() > 1);
        up.setEnabled(layer < shown.size() - 1);
        down.setEnabled(layer > 0);
        merge.setEnabled(layer > 0);
        setting = false;
    }

    private final class Rows extends AbstractTableModel {

        private static final long serialVersionUID = 1L;

        @Override
        public int getRowCount() {
            return shown == null ? 0 : shown.size();
        }

        @Override
        public int getColumnCount() {
            return 2;
        }

        @Override
        public Class<?> getColumnClass(int column) {
            return column == 0 ? Boolean.class : String.class;
        }

        @Override
        public boolean isCellEditable(int row, int column) {
            return true;
        }

        @Override
        public Object getValueAt(int row, int column) {
            Layer layer = shown.get(layer(row));
            return column == 0 ? (Object) layer.visible() : layer.name();
        }

        @Override
        public void setValueAt(Object value, int row, int column) {
            if (column == 0) {
                actions.show(layer(row), (Boolean) value);
            } else {
                actions.name(layer(row), (String) value);
            }
        }
    }
}
