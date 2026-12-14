package com.dframework.swing.plugin;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.event.HierarchyEvent;
import java.io.Serial;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.prefs.Preferences;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.Scrollable;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;

import com.dframework.core.plugin.InstalledPlugins;
import com.dframework.core.plugin.PluginInfo;
import com.dframework.core.plugin.PluginManagerText;
import com.dframework.core.plugin.PluginSetting;
import com.dframework.swing.button.DToggleSwitch;
import com.dframework.swing.field.DTextField;
import com.dframework.swing.notify.DToast;
import com.dframework.swing.table.DTable;
import com.dframework.swing.table.DTablePanel;
import com.dframework.swing.util.SwingIcons;
import com.dframework.swing.util.WrappedText;

/**
 * The Plugin Manager: every installed plugin, with its version, where it came from and how it's getting on, a switch to
 * turn it on or off, and its settings. Everything it shows and does is the {@link InstalledPlugins} of its host, which
 * the JavaFX {@code FxPluginManager} shares.
 *
 * <pre>{@code
 * DPluginHost host = new DPluginHost();
 * host.addInstalled(bar, this::show);
 * admin.addItem("Plugins", icon, e -> show(new DPluginManager(host)));
 * }</pre>
 */
public final class DPluginManager extends JPanel {

    @Serial
    private static final long serialVersionUID = 1L;

    private final transient DPluginHost host;
    private final transient InstalledPlugins<DPlugin, DPluginPane> plugins;

    private final Model model = new Model();
    private final DTable table = new DTable(model);
    private final WrappedText summary = new WrappedText("");
    private final JLabel title = new JLabel();
    private final WrappedText about = new WrappedText("");
    private final DToggleSwitch on = new DToggleSwitch("On");
    private final JButton open = new JButton("Open");
    private final WrappedText effect = new WrappedText("");
    private final JPanel form = new JPanel(new GridBagLayout());
    private final JPanel details = new Details();
    /** The controls of the form now showing, by the setting's name. */
    private final transient Map<String, JComponent> fields = new HashMap<>();
    private String showing;
    private boolean refreshing;

    /** @throws IllegalStateException if {@code host} hasn't had {@link DPluginHost#addInstalled} called */
    public DPluginManager(DPluginHost host) {
        super(new BorderLayout(0, 8));
        this.host = host;
        this.plugins = host.getInstalled().orElseThrow(() -> new IllegalStateException("Call addInstalled on the host first"));
        setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));

        table.setEmptyText(PluginManagerText.EMPTY);
        table.getSelectionModel().setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setAutoResizeMode(JTable.AUTO_RESIZE_SUBSEQUENT_COLUMNS);
        table.setRowHeight(Math.max(table.getRowHeight(), 26));   // room for the icons
        table.getColumnModel().getColumn(0).setPreferredWidth(170);
        table.getColumnModel().getColumn(1).setPreferredWidth(60);
        table.getColumnModel().getColumn(2).setPreferredWidth(90);
        table.getColumnModel().getColumn(0).setCellRenderer(new NameRenderer());
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && !refreshing) {
                showDetails();
            }
        });

        title.setFont(title.getFont().deriveFont(Font.BOLD, title.getFont().getSize2D() * 1.2f));
        title.setIconTextGap(8);
        on.addActionListener(e -> turn(on.isSelected()));
        open.addActionListener(e -> selected().ifPresent(plugin -> host.open(plugin.id(), Map.of())));
        open.setToolTipText("Go to this plugin");
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        buttons.add(on);
        buttons.add(Box.createHorizontalStrut(16));
        buttons.add(open);
        details.setBorder(BorderFactory.createEmptyBorder(4, 12, 8, 8));
        int row = 0;
        for (JComponent part : List.of(title, about, buttons, effect, form)) {
            GridBagConstraints at = new GridBagConstraints();
            at.gridy = row++;
            at.weightx = 1;
            at.fill = GridBagConstraints.HORIZONTAL;
            at.insets = new Insets(0, 0, 10, 0);
            details.add(part, at);
        }
        GridBagConstraints rest = new GridBagConstraints();
        rest.gridy = row;
        rest.weighty = 1;
        details.add(Box.createGlue(), rest);

        JScrollPane scroller = new JScrollPane(details, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
                JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
        scroller.setBorder(BorderFactory.createEmptyBorder());
        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, new DTablePanel(table, PluginManagerText.FILTER), scroller);
        split.setDividerLocation(390);
        split.setBorder(BorderFactory.createEmptyBorder());
        add(summary, BorderLayout.NORTH);
        add(split, BorderLayout.CENTER);

        SwingIcons.onChange(this::applyIcons);
        // A plugin may have started, or had its settings changed, while something else was on screen.
        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0 && isShowing()) {
                refresh();
            }
        });
        refresh();
    }

    /** Looks at the plugins again. Called whenever this is shown. */
    public void refresh() {
        String id = selected().map(PluginInfo::id).orElse(showing);
        refreshing = true;
        try {
            model.setRows(plugins.list());
            int row = id == null ? -1 : model.indexOf(id);
            int shown = row < 0 ? -1 : table.convertRowIndexToView(row);
            if (shown < 0 && id == null && table.getRowCount() > 0) {
                shown = 0;
            }
            if (shown >= 0) {
                table.setRowSelectionInterval(shown, shown);
            }
        } finally {
            refreshing = false;
        }
        summary.setText(PluginManagerText.summary(model.rows, plugins.skipped()));
        showDetails();
    }

    private Optional<PluginInfo> selected() {
        int row = table.getSelectedRow();
        return row < 0 ? Optional.empty() : Optional.of(model.rows.get(table.convertRowIndexToModel(row)));
    }

    private void turn(boolean nowOn) {
        selected().ifPresent(plugin -> {
            if (!plugins.setOn(plugin.id(), nowOn)) {
                DToast.warning(this, PluginManagerText.GONE);
            }
            refresh();
        });
    }

    private void showDetails() {
        Optional<PluginInfo> selected = selected();
        details.setVisible(selected.isPresent());
        selected.ifPresent(plugin -> {
            title.setText(plugin.name());
            about.setText(PluginManagerText.about(plugin));
            on.setSelected(plugin.isOn());
            open.setEnabled(plugin.isOn());
            effect.setText(plugin.isOn() ? PluginManagerText.TURN_OFF : PluginManagerText.OFF);
            showSettings(plugin);
            if (!plugin.id().equals(showing)) {
                // Start at its name, once the new text fields have each scrolled to their own caret.
                SwingUtilities.invokeLater(() -> details.scrollRectToVisible(new Rectangle(0, 0, 1, 1)));
            }
            showing = plugin.id();
        });
        applyIcons();
        details.revalidate();
        details.repaint();
    }

    private void showSettings(PluginInfo plugin) {
        form.removeAll();
        fields.clear();
        JLabel heading = new JLabel("Settings");
        heading.setFont(heading.getFont().deriveFont(Font.BOLD));
        place(heading, 0, 0, 2);
        if (plugin.changeable().isEmpty()) {
            place(new WrappedText(PluginManagerText.NO_SETTINGS), 0, 1, 2);
        }
        Preferences saved = plugins.settings(plugin.id());
        int row = 1;
        for (PluginSetting setting : plugin.changeable()) {
            JComponent field = field(plugin.id(), setting, setting.read(saved));
            fields.put(setting.name(), field);
            JLabel label = new JLabel(setting.label());
            label.setLabelFor(field);
            place(label, 0, row, 1);
            place(field, 1, row++, 1);
            place(new WrappedText(setting.plain()), 1, row++, 1);
        }
    }

    /** A control for {@code setting} that saves each change that's allowed as it's made. */
    private JComponent field(String id, PluginSetting setting, String value) {
        if (setting.kind() instanceof PluginSetting.Choice choice) {
            List<String> words = List.copyOf(choice.options().keySet());
            JComboBox<String> box = new JComboBox<>(choice.options().values().toArray(String[]::new));
            box.setSelectedIndex(words.indexOf(value));
            box.addActionListener(e -> plugins.change(id, setting, words.get(box.getSelectedIndex())));
            return box;
        }
        DTextField field = new DTextField(value, setting.kind() instanceof PluginSetting.Whole ? 7 : 20);
        field.setValidator(setting::typedProblem);
        field.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                plugins.change(id, setting, field.getText());
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                plugins.change(id, setting, field.getText());
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                // only the style changed
            }
        });
        return field;
    }

    private void place(JComponent part, int column, int row, int width) {
        GridBagConstraints at = new GridBagConstraints();
        at.gridx = column;
        at.gridy = row;
        at.gridwidth = width;
        at.anchor = GridBagConstraints.LINE_START;
        boolean words = part instanceof WrappedText;
        at.weightx = column == 1 || width == 2 ? 1 : 0;
        at.fill = words ? GridBagConstraints.HORIZONTAL : GridBagConstraints.NONE;
        at.insets = new Insets(words || row == 0 ? 2 : 8, 0, 0, 12);
        form.add(part, at);
    }

    private void applyIcons() {
        open.setIcon(SwingIcons.small("open", 16).orElse(null));
        title.setIcon(selected().map(plugin -> icon(plugin, 24)).orElse(null));
        table.repaint();
    }

    private static Icon icon(PluginInfo plugin, int size) {
        return Optional.ofNullable(plugin.iconId()).flatMap(id -> SwingIcons.small(id, size))
                .or(() -> SwingIcons.small("plugins", size)).orElse(null);
    }

    /** For tests. */
    DTable table() {
        return table;
    }

    /** For tests. */
    DToggleSwitch onSwitch() {
        return on;
    }

    /** For tests. */
    JComponent field(String setting) {
        return fields.get(setting);
    }

    /** For tests. */
    String words() {
        return summary.getText() + "\n" + title.getText() + "\n" + about.getText();
    }

    private static final class Model extends AbstractTableModel {

        @Serial
        private static final long serialVersionUID = 1L;
        private static final String[] COLUMNS = {"Plugin", "Version", "Now"};

        private transient List<PluginInfo> rows = new ArrayList<>();

        void setRows(List<PluginInfo> rows) {
            this.rows = rows;
            fireTableDataChanged();
        }

        int indexOf(String id) {
            return rows.stream().map(PluginInfo::id).toList().indexOf(id);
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
            PluginInfo plugin = rows.get(row);
            return switch (column) {
                case 0 -> plugin.name();
                case 1 -> plugin.version();
                default -> plugin.state().label();
            };
        }
    }

    private final class NameRenderer extends DefaultTableCellRenderer {

        @Serial
        private static final long serialVersionUID = 1L;

        @Override
        public Component getTableCellRendererComponent(JTable in, Object value, boolean selected, boolean focused, int row, int column) {
            super.getTableCellRendererComponent(in, value, selected, focused, row, column);
            setIcon(icon(model.rows.get(in.convertRowIndexToModel(row)), 16));
            setIconTextGap(8);
            return this;
        }
    }

    /** As wide as the space there is, so its words wrap, and scrolling only down. */
    private static final class Details extends JPanel implements Scrollable {

        @Serial
        private static final long serialVersionUID = 1L;

        Details() {
            super(new GridBagLayout());
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return getPreferredSize();
        }

        @Override
        public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) {
            return 16;
        }

        @Override
        public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) {
            return visible.height;
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return true;
        }

        @Override
        public boolean getScrollableTracksViewportHeight() {
            return false;
        }
    }
}
