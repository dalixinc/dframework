package com.dframework.tracker.swing;

import com.dframework.kb.swing.HelpWindow;
import com.dframework.swing.table.DTable;
import com.dframework.swing.table.DTablePanel;
import com.dframework.tracker.Help;
import com.dframework.tracker.data.Choice;
import com.dframework.tracker.page.Action;
import com.dframework.tracker.page.Column;
import com.dframework.tracker.page.Field;
import com.dframework.tracker.page.Formats;
import com.dframework.tracker.page.Kind;
import com.dframework.tracker.page.Outcome;
import com.dframework.tracker.page.Page;
import com.dframework.tracker.page.Row;
import com.dframework.tracker.page.Section;
import com.dframework.tracker.page.Table;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.HierarchyEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultComboBoxModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JSeparator;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableRowSorter;
import javax.swing.table.TableStringConverter;
import javax.swing.text.JTextComponent;

/**
 * Draws one of Tracker Three's {@link Page}s in Swing: its heading, its fields in sections, its tables, its buttons
 * and a line for messages. The same page draws in JavaFX through that toolkit's own view.
 */
public final class PageView extends JPanel {

    private static final long serialVersionUID = 1L;

    private final transient Page page;
    private final transient Consumer<Outcome> after;
    private final transient Map<String, Widget> widgets = new LinkedHashMap<>();
    private final transient Map<String, TableWidget> tables = new LinkedHashMap<>();
    private final transient Map<String, JButton> buttons = new LinkedHashMap<>();
    private final JLabel intro = new JLabel();
    private final JLabel message = new JLabel(" ");
    private JButton primary;
    private boolean refreshing;

    /**
     * @param after told every outcome after it's shown here, to open another screen or show a report
     */
    public PageView(Page page, Consumer<Outcome> after) {
        super(new BorderLayout(0, 6));
        this.page = Objects.requireNonNull(page);
        this.after = Objects.requireNonNull(after);
        setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));

        JLabel title = new JLabel(page.title());
        title.setFont(title.getFont().deriveFont(Font.BOLD, title.getFont().getSize2D() + 5f));
        JPanel top = new JPanel();
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        JPanel head = new JPanel(new BorderLayout());
        head.add(title, BorderLayout.CENTER);
        head.add(HelpWindow.button(Help.DECK), BorderLayout.EAST);
        head.setAlignmentX(LEFT_ALIGNMENT);
        head.setMaximumSize(new Dimension(Integer.MAX_VALUE, head.getPreferredSize().height));
        intro.setAlignmentX(LEFT_ALIGNMENT);
        top.add(head);
        top.add(Box.createVerticalStrut(3));
        top.add(intro);
        for (Section section : page.header()) {
            JComponent drawn = section(section);
            drawn.setAlignmentX(LEFT_ALIGNMENT);
            top.add(Box.createVerticalStrut(4));
            top.add(drawn);
        }
        add(top, BorderLayout.NORTH);

        List<Page.Tab> tabs = page.tabs();
        if (tabs.size() == 1) {
            add(tab(tabs.get(0)), BorderLayout.CENTER);
        } else {
            JTabbedPane pane = new JTabbedPane();
            for (Page.Tab tab : tabs) {
                pane.addTab(tab.title(), tab(tab));
            }
            add(pane, BorderLayout.CENTER);
        }

        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        for (Action action : page.actions()) {
            JButton button = new JButton(action.label());
            button.setName(action.key());
            button.addActionListener(e -> run(action.key()));
            if (action.style() == Action.Style.PRIMARY && primary == null) {
                primary = button;
            }
            if (!buttons.isEmpty()) {
                row.add(Box.createHorizontalStrut(6));
            }
            row.add(button);
            buttons.put(action.key(), button);
        }
        JPanel bottom = new JPanel(new BorderLayout(0, 4));
        message.setName("message");
        bottom.add(message, BorderLayout.NORTH);
        bottom.add(row, BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);

        // Enter presses the main button of whichever page is showing.
        addHierarchyListener(e -> {
            if ((e.getChangeFlags() & HierarchyEvent.SHOWING_CHANGED) != 0 && isShowing() && primary != null
                    && getRootPane() != null) {
                getRootPane().setDefaultButton(primary);
            }
        });
    }

    public Page page() {
        return page;
    }

    /** Fills the page in, the first time it's shown. */
    public void start() {
        guarded(() -> {
            page.opened();
            return Outcome.NOTHING;
        });
    }

    /** Passes on another screen's request, such as {@code {"call": 12}}. */
    public void request(Map<String, Object> request) {
        guarded(() -> page.request(request));
    }

    /** Presses a button, as a click would. */
    public void run(String key) {
        Action action = page.actions().stream().filter(a -> a.key().equals(key)).findFirst().orElse(null);
        if (action == null || !buttons.get(key).isEnabled()) {
            return;
        }
        if (!action.confirm().isEmpty() && JOptionPane.showConfirmDialog(this, action.confirm(), page.title(),
                JOptionPane.YES_NO_OPTION, JOptionPane.QUESTION_MESSAGE) != JOptionPane.YES_OPTION) {
            return;
        }
        Cursor old = getCursor();
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        try {
            guarded(() -> action.run().run(page.values()), true);
        } finally {
            setCursor(old);
        }
    }

    /** For the tests and the app: a field's component, by its key. */
    public JComponent field(String key) {
        Widget widget = widgets.get(key);
        return widget == null ? null : widget.component;
    }

    /** For the tests: a table, by its key. */
    public JTable table(String key) {
        TableWidget widget = tables.get(key);
        return widget == null ? null : widget.table;
    }

    /** For the tests: a button, by its action's key. */
    public JButton button(String key) {
        return buttons.get(key);
    }

    /** What the message line says. */
    public String message() {
        return message.getText().strip();
    }

    /** Shows everything again from the page. */
    public void refresh() {
        refreshing = true;
        try {
            for (TableWidget table : tables.values()) {
                table.reload();
            }
            Set<String> locked = page.locked();
            for (Widget widget : widgets.values()) {
                if (widget.field.kind() == Kind.CHOICE) {
                    widget.choices(widget.field.choices().choices(page.values()));
                }
                widget.show(page.values().get(widget.field.key()));
                widget.lock(locked.contains(widget.field.key()));
            }
            Set<String> disabled = page.disabled();
            for (Action action : page.actions()) {
                JButton button = buttons.get(action.key());
                if (button != null) {
                    button.setText(action.label());
                    button.setEnabled(!disabled.contains(action.key()));
                }
            }
            intro.setText(html(page.intro()));
        } catch (Exception e) {
            say(Outcome.failed("Something went wrong: " + e.getMessage()));
        } finally {
            refreshing = false;
        }
    }

    // ---------------------------------------------------------------- drawing

    private JComponent tab(Page.Tab tab) {
        JPanel sections = new JPanel();
        sections.setLayout(new BoxLayout(sections, BoxLayout.Y_AXIS));
        for (Section section : tab.sections()) {
            JComponent drawn = section(section);
            drawn.setAlignmentX(LEFT_ALIGNMENT);
            sections.add(drawn);
            sections.add(Box.createVerticalStrut(6));
        }
        if (tab.tables().isEmpty()) {
            JPanel top = new JPanel(new BorderLayout());
            top.add(sections, BorderLayout.NORTH);
            JScrollPane scroll = new JScrollPane(top);
            scroll.setBorder(BorderFactory.createEmptyBorder());
            scroll.getVerticalScrollBar().setUnitIncrement(16);
            return scroll;
        }
        JPanel panel = new JPanel(new BorderLayout(0, 4));
        panel.add(sections, BorderLayout.NORTH);
        JPanel grid = new JPanel(new GridLayout(tab.tables().size(), 1, 0, 6));
        for (Table table : tab.tables()) {
            TableWidget widget = new TableWidget(table);
            tables.put(table.key(), widget);
            grid.add(widget.panel);
        }
        panel.add(grid, BorderLayout.CENTER);
        return panel;
    }

    private JComponent section(Section section) {
        JPanel panel = new JPanel(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(2, 0, 2, 8);
        c.anchor = GridBagConstraints.WEST;
        int y = 0;
        if (!section.title().isEmpty()) {
            JLabel heading = new JLabel(section.title());
            heading.setFont(heading.getFont().deriveFont(Font.BOLD));
            c.gridx = 0;
            c.gridy = y++;
            c.gridwidth = section.columns() * 2;
            c.fill = GridBagConstraints.HORIZONTAL;
            JPanel line = new JPanel(new BorderLayout(6, 0));
            line.add(heading, BorderLayout.WEST);
            line.add(new JSeparator(), BorderLayout.CENTER);
            panel.add(line, c);
        }
        int column = 0;
        for (Field field : section.fields()) {
            if (field.isSpace()) {
                if (++column >= section.columns()) {
                    column = 0;
                    y++;
                }
                continue;
            }
            Widget widget = new Widget(field);
            widgets.put(field.key(), widget);
            boolean wide = field.kind() == Kind.LONG_TEXT;
            if (wide && column > 0) {
                column = 0;
                y++;
            }
            c.gridy = y;
            c.gridwidth = 1;
            c.weightx = 0;
            c.fill = GridBagConstraints.NONE;
            c.gridx = column * 2;
            c.anchor = wide ? GridBagConstraints.NORTHWEST : GridBagConstraints.WEST;
            if (field.kind() != Kind.CHECK) {
                JLabel label = new JLabel(field.label().isEmpty() ? "" : field.label() + (field.mandatory() ? " *" : ""));
                label.setLabelFor(widget.component);
                panel.add(label, c);
            }
            c.gridx = column * 2 + 1;
            c.gridwidth = wide ? section.columns() * 2 - 1 : 1;
            c.weightx = 1;
            c.fill = GridBagConstraints.HORIZONTAL;
            panel.add(widget.outer, c);
            if (wide || ++column >= section.columns()) {
                column = 0;
                y++;
            }
        }
        return panel;
    }

    // ---------------------------------------------------------------- running

    @FunctionalInterface
    private interface Step {
        Outcome run() throws Exception;
    }

    private void guarded(Step step) {
        guarded(step, false);
    }

    /** Runs a step, then refreshes, and says what came of it: a button always, a change only if it has news. */
    private void guarded(Step step, boolean pressed) {
        Outcome outcome;
        try {
            outcome = step.run();
        } catch (Exception e) {
            outcome = Outcome.failed("Something went wrong: " + (e.getMessage() == null ? e.toString() : e.getMessage()));
        }
        refresh();
        if (pressed || !outcome.message().isEmpty()) {
            say(outcome);
        }
        if (outcome.open() != null || outcome.report() != null) {
            after.accept(outcome);
        }
    }

    private void changed(String key) {
        if (!refreshing) {
            guarded(() -> page.changed(key));
        }
    }

    private void say(Outcome outcome) {
        if (outcome.message().isEmpty()) {
            message.setText(" ");
            return;
        }
        message.setText(outcome.message());
        message.setForeground(switch (outcome.tone()) {
            case SUCCESS -> new Color(0x2E7D32);
            case WARNING -> new Color(0xB85C00);
            case ERROR -> new Color(0xC62828);
            case INFO -> UIManager.getColor("Label.foreground");
        });
    }

    private static String html(String text) {
        return "<html>" + text.replace("&", "&amp;").replace("<", "&lt;") + "</html>";
    }

    // ---------------------------------------------------------------- fields

    /** One field's component, and how it shows and gives back its value. */
    private final class Widget {
        final Field field;
        final JComponent component;
        final JComponent outer;
        private List<Choice> choices = List.of();
        private boolean bad;

        Widget(Field field) {
            this.field = field;
            switch (field.kind()) {
                case LONG_TEXT -> {
                    JTextArea area = new JTextArea(3, 40);
                    area.setLineWrap(true);
                    area.setWrapStyleWord(true);
                    area.setFocusTraversalKeys(java.awt.KeyboardFocusManager.FORWARD_TRAVERSAL_KEYS, null);
                    area.setFocusTraversalKeys(java.awt.KeyboardFocusManager.BACKWARD_TRAVERSAL_KEYS, null);
                    listen(area);
                    component = area;
                    outer = new JScrollPane(area);
                }
                case PASSWORD -> {
                    JPasswordField password = new JPasswordField(18);
                    listen(password);
                    component = password;
                    outer = password;
                }
                case CHOICE -> {
                    JComboBox<Choice> box = new JComboBox<>();
                    box.setPrototypeDisplayValue(new Choice(0, "A customer with a long name"));
                    box.addActionListener(e -> {
                        if (!refreshing && box.getSelectedItem() instanceof Choice choice) {
                            page.values().put(field.key(), choice.id());
                            changed(field.key());
                        }
                    });
                    component = box;
                    outer = box;
                }
                case CHECK -> {
                    JCheckBox check = new JCheckBox(field.label());
                    check.addActionListener(e -> {
                        if (!refreshing) {
                            page.values().put(field.key(), check.isSelected());
                            changed(field.key());
                        }
                    });
                    component = check;
                    outer = check;
                }
                default -> {
                    JTextField text = new JTextField(field.kind() == Kind.TEXT || field.kind() == Kind.SHOWN ? 18 : 12);
                    if (field.kind() == Kind.SHOWN) {
                        text.setEditable(false);
                    } else {
                        listen(text);
                    }
                    component = text;
                    outer = text;
                }
            }
            component.setName(field.key());
            if (!field.hint().isEmpty()) {
                component.putClientProperty("JTextField.placeholderText", field.hint());
                component.setToolTipText(field.hint());
            }
        }

        private void listen(JTextComponent text) {
            text.getDocument().addDocumentListener(new DocumentListener() {
                @Override
                public void insertUpdate(DocumentEvent e) {
                    typed();
                }

                @Override
                public void removeUpdate(DocumentEvent e) {
                    typed();
                }

                @Override
                public void changedUpdate(DocumentEvent e) {
                    typed();
                }
            });
            text.addFocusListener(new FocusAdapter() {
                @Override
                public void focusLost(FocusEvent e) {
                    if (field.kind() != Kind.PASSWORD) {
                        changed(field.key());
                    }
                }
            });
        }

        private void typed() {
            if (refreshing) {
                return;
            }
            if (component instanceof JPasswordField password) {
                page.values().put(field.key(), password.getPassword());
                return;
            }
            String text = ((JTextComponent) component).getText();
            try {
                page.values().put(field.key(), Formats.read(field.kind(), text));
                mark(false, field.hint());
            } catch (IllegalArgumentException e) {
                page.values().put(field.key(), null);
                mark(true, e.getMessage());
            }
        }

        private void mark(boolean wrong, String tip) {
            bad = wrong;
            component.putClientProperty("JComponent.outline", wrong ? "error" : null);
            component.setToolTipText(tip == null || tip.isEmpty() ? null : tip);
        }

        void choices(List<Choice> fresh) {
            if (fresh.equals(choices)) {
                return;
            }
            choices = List.copyOf(fresh);
            @SuppressWarnings("unchecked")
            JComboBox<Choice> box = (JComboBox<Choice>) component;
            box.setModel(new DefaultComboBoxModel<>(choices.toArray(Choice[]::new)));
        }

        void show(Object value) {
            switch (component) {
                case JComboBox<?> box -> {
                    int id = value instanceof Integer i ? i : 0;
                    Choice chosen = choices.stream().filter(choice -> choice.id() == id).findFirst()
                            .orElse(choices.isEmpty() ? null : choices.get(0));
                    box.setSelectedItem(chosen);
                    if (chosen != null && !Objects.equals(value, chosen.id())) {
                        page.values().put(field.key(), chosen.id());
                    }
                }
                case JCheckBox check -> check.setSelected(Boolean.TRUE.equals(value));
                case JPasswordField password -> {
                    if (value == null && password.getPassword().length > 0) {
                        password.setText("");
                    }
                }
                case JTextComponent text -> {
                    if (bad && value == null) {
                        return;
                    }
                    String shown = value instanceof String s ? s : Formats.show(value);
                    if (!shown.equals(text.getText())) {
                        text.setText(shown);
                        text.setCaretPosition(0);
                    }
                    mark(false, field.hint());
                }
                default -> {
                }
            }
        }

        void lock(boolean locked) {
            if (component instanceof JTextComponent text && field.kind() != Kind.SHOWN) {
                text.setEditable(!locked);
                text.setFocusable(!locked);
            } else {
                component.setEnabled(!locked);
            }
        }
    }

    // ---------------------------------------------------------------- tables

    /** A table, with its search box and count, and the rows it shows. */
    private final class TableWidget {
        final Table definition;
        final DTable table;
        final JComponent panel;
        private final DefaultTableModel model;
        private List<Row> rows = List.of();

        TableWidget(Table definition) {
            this.definition = definition;
            model = new DefaultTableModel(definition.columns().stream().map(Column::title).toArray(), 0) {
                private static final long serialVersionUID = 1L;

                @Override
                public boolean isCellEditable(int row, int column) {
                    return false;
                }
            };
            table = new DTable(model);
            table.setName(definition.key());
            table.setEmptyText(definition.empty());
            table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
            table.setAutoResizeMode(JTable.AUTO_RESIZE_SUBSEQUENT_COLUMNS);
            for (int i = 0; i < definition.columns().size(); i++) {
                table.getColumnModel().getColumn(i).setPreferredWidth(definition.columns().get(i).width() * 7);
            }
            if (table.getRowSorter() instanceof TableRowSorter<?> sorter) {
                sorter.setStringConverter(new TableStringConverter() {
                    @Override
                    public String toString(javax.swing.table.TableModel m, int row, int column) {
                        return Formats.show(m.getValueAt(row, column));
                    }
                });
                for (int i = 0; i < definition.columns().size(); i++) {
                    sorter.setComparator(i, ORDER);
                }
            }
            table.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
                private static final long serialVersionUID = 1L;

                @Override
                public Component getTableCellRendererComponent(JTable t, Object value, boolean selected, boolean focus,
                        int row, int column) {
                    super.getTableCellRendererComponent(t, Formats.show(value), selected, focus, row, column);
                    int at = t.convertRowIndexToModel(row);
                    Row shown = at < rows.size() ? rows.get(at) : null;
                    setFont(getFont().deriveFont(shown != null && shown.bold() ? Font.BOLD : Font.PLAIN));
                    if (!selected) {
                        setForeground(shown != null && !shown.colour().isEmpty() ? Color.decode(shown.colour())
                                : t.getForeground());
                    }
                    return this;
                }
            });
            table.getSelectionModel().addListSelectionListener(e -> {
                if (!e.getValueIsAdjusting() && !refreshing) {
                    int view = table.getSelectedRow();
                    int id = view < 0 ? 0 : rows.get(table.convertRowIndexToModel(view)).id();
                    if (page.values().id(definition.key()) != id) {
                        page.values().put(definition.key(), id);
                        changed(definition.key());
                    }
                }
            });
            if (!definition.opens().isEmpty()) {
                table.addMouseListener(new MouseAdapter() {
                    @Override
                    public void mouseClicked(MouseEvent e) {
                        if (e.getClickCount() == 2 && table.rowAtPoint(e.getPoint()) >= 0) {
                            run(definition.opens());
                        }
                    }
                });
                table.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT)
                        .put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "open");
                table.getActionMap().put("open", new javax.swing.AbstractAction() {
                    private static final long serialVersionUID = 1L;

                    @Override
                    public void actionPerformed(java.awt.event.ActionEvent e) {
                        run(definition.opens());
                    }
                });
            }
            DTablePanel wrapped = new DTablePanel(table, "Search");
            if (definition.title().isEmpty()) {
                panel = wrapped;
            } else {
                JPanel titled = new JPanel(new BorderLayout(0, 2));
                JLabel heading = new JLabel(definition.title());
                heading.setFont(heading.getFont().deriveFont(Font.BOLD));
                titled.add(heading, BorderLayout.NORTH);
                titled.add(wrapped, BorderLayout.CENTER);
                panel = titled;
            }
        }

        void reload() throws Exception {
            List<Row> fresh = definition.rows().rows(page.values());
            rows = new ArrayList<>(fresh);
            model.setRowCount(0);
            for (Row row : rows) {
                model.addRow(definition.columns().stream().map(column -> row.get(column.key())).toArray());
            }
            int chosen = page.values().id(definition.key());
            table.clearSelection();
            for (int i = 0; i < rows.size(); i++) {
                if (rows.get(i).id() == chosen && chosen != 0) {
                    int view = table.convertRowIndexToView(i);
                    if (view >= 0) {
                        table.setRowSelectionInterval(view, view);
                        table.scrollRectToVisible(table.getCellRect(view, 0, true));
                    }
                    return;
                }
            }
            if (chosen != 0) {
                page.values().put(definition.key(), 0);
            }
        }
    }

    /** Numbers, dates and times as themselves, text without regard to case, blanks last. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    private static final Comparator<Object> ORDER = (a, b) -> {
        boolean aBlank = a == null || "".equals(a), bBlank = b == null || "".equals(b);
        if (aBlank || bBlank) {
            return Boolean.compare(aBlank, bBlank);
        }
        if (a.getClass() == b.getClass() && a instanceof Comparable c && !(a instanceof String)) {
            return c.compareTo(b);
        }
        return Formats.show(a).compareToIgnoreCase(Formats.show(b));
    };

    /** Puts the focus in the first field that can be typed in, after the page is shown. */
    public void focusFirst() {
        SwingUtilities.invokeLater(() -> widgets.values().stream()
                .filter(w -> w.component.isShowing() && w.component.isEnabled() && w.component.isFocusable()
                        && !(w.component instanceof JTextField t && !t.isEditable()))
                .findFirst().ifPresent(w -> w.component.requestFocusInWindow()));
    }
}
