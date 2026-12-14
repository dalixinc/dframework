package com.dframework.os.swing;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.io.IOException;
import java.io.Serial;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.function.Supplier;

import javax.swing.BorderFactory;
import javax.swing.DefaultComboBoxModel;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.UIManager;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableColumn;

import com.dframework.os.Choices;
import com.dframework.os.Commander;
import com.dframework.os.HistoryReport;
import com.dframework.os.InputRule;
import com.dframework.os.Operation;
import com.dframework.os.OperationLibrary;
import com.dframework.os.OperationMenu;
import com.dframework.os.OperationsReport;
import com.dframework.os.OsInfo;
import com.dframework.os.OsSettings;
import com.dframework.os.PastRun;
import com.dframework.os.ResultTable;
import com.dframework.os.RunHistory;
import com.dframework.os.ResultTable.Cell;
import com.dframework.swing.busy.DBusyPanel;
import com.dframework.swing.button.DToggleSwitch;
import com.dframework.swing.field.DSearchField;
import com.dframework.swing.field.DTextField;
import com.dframework.swing.plugin.PluginContext;
import com.dframework.swing.table.DTable;
import com.dframework.swing.table.DTablePanel;
import com.dframework.swing.util.SwingIcons;
import com.dframework.swing.util.WrappedText;

/**
 * The Operations tab: pick one, set its switches, run it, and read what came
 * back as a table or as text. Everything it offers comes from data files.
 */
final class OperationsPane extends JPanel {

    @Serial
    private static final long serialVersionUID = 1L;

    private static final String TABLE = "table";
    private static final String TEXT = "text";
    private static final String LAST = "operations.last";
    private static final int WIDEST = 420;
    private static final int LONGEST = 1500;

    private final transient PluginContext context;
    private final transient Commander commander;
    private final transient Path userFolder;
    private final transient RunHistory history;
    private final transient OsSettings settings;
    private transient Runnable onChange = () -> { };

    private final JComboBox<String> category = new JComboBox<>();
    private final JComboBox<OperationMenu.Entry> operation = new JComboBox<>();
    private final JButton run = new JButton("Run");
    private final JButton stop = new JButton("Stop");
    private final JButton reload = new JButton();
    private final WrappedText plain = new WrappedText(" ");
    private final JPanel choicesPanel = new JPanel(new GridBagLayout());
    private final WrappedText status = new WrappedText(OperationsReport.LOADING);
    private final DToggleSwitch asText = new DToggleSwitch("As text");
    private final JButton copy = new JButton("Copy result");
    private final JButton explain = new JButton("Explain with AI");
    private final JButton related = new JButton();

    private final ResultModel model = new ResultModel();
    private final DTable table = new ResultTableView(model);
    private final DTablePanel tablePanel = new DTablePanel(table, OperationsReport.FILTER);
    private final JTextArea text = new JTextArea();
    private final DSearchField find = new DSearchField(OperationsReport.FIND);
    private final JLabel lineCount = new JLabel();
    private final CardLayout cards = new CardLayout();
    private final JPanel results = new JPanel(cards);
    private final DBusyPanel busy = new DBusyPanel(results);

    /** Reads each choice on show, by its id. */
    private final transient Map<String, Supplier<Boolean>> switches = new HashMap<>();
    private final transient Map<String, Supplier<String>> values = new HashMap<>();
    private final transient List<DTextField> fields = new ArrayList<>();
    /** What was chosen for each operation, so it's still there on coming back. */
    private final transient Map<String, Choices> remembered = new HashMap<>();

    private transient OperationMenu menu = OperationMenu.NONE;
    private transient Commander.Result result;
    private transient List<String> lines = List.of();
    private boolean loading;
    private volatile String trouble = "";
    private boolean running;
    private boolean stale;
    private boolean filling;
    /** Replaced in tests, which can't answer a dialog. */
    transient Predicate<Commander.Confirmation> confirm = this::ask;

    OperationsPane(PluginContext context, Commander commander, Path userFolder, RunHistory history, OsSettings settings,
            boolean canExplain) {
        super(new BorderLayout(0, 6));
        this.context = context;
        this.commander = commander;
        this.userFolder = userFolder;
        this.history = history;
        this.settings = settings;
        setBorder(BorderFactory.createEmptyBorder(8, 4, 0, 4));

        category.setToolTipText("What it's about");
        category.getAccessibleContext().setAccessibleName("Category");
        operation.setToolTipText("What to do. Grey ones can't run here: pick one to see why");
        operation.getAccessibleContext().setAccessibleName("Operation");
        operation.setRenderer(new EntryRenderer());
        operation.setMaximumRowCount(16);
        operation.setPreferredSize(new Dimension(270, operation.getPreferredSize().height));   // so Run stays put
        run.setToolTipText("Run it. Anything that changes the system asks first");
        stop.setToolTipText("Stop the operation that's running");
        reload.getAccessibleContext().setAccessibleName("Reload");
        reload.setToolTipText("Reload: read the operation files again, after changing your own in " + userFolder);
        asText.setToolTipText("Show exactly what the command printed, instead of a table");
        copy.setToolTipText("Copy the result, ready to paste into a message or a spreadsheet");
        explain.setToolTipText("Have an AI explain the result, starting with the selected row");
        explain.setVisible(canExplain);

        JPanel pick = row(category, operation, run, stop, reload);
        JPanel act = row(asText, copy, explain, related);
        JPanel top = new JPanel(new GridBagLayout());
        stack(top, pick, 0);
        stack(top, plain, 4);
        stack(top, choicesPanel, 2);
        stack(top, act, 6);
        stack(top, status, 4);
        add(top, BorderLayout.NORTH);

        table.setEmptyText(OperationsReport.EMPTY);
        table.setAutoResizeMode(JTable.AUTO_RESIZE_LAST_COLUMN);
        table.getSelectionModel().setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setDefaultRenderer(Cell.class, new CellRenderer());
        text.setEditable(false);
        JPanel finder = new JPanel(new BorderLayout(8, 0));
        finder.setBorder(BorderFactory.createEmptyBorder(0, 0, 4, 0));
        finder.add(find, BorderLayout.CENTER);
        finder.add(lineCount, BorderLayout.EAST);
        JPanel textPanel = new JPanel(new BorderLayout());
        textPanel.add(finder, BorderLayout.NORTH);
        textPanel.add(new JScrollPane(text), BorderLayout.CENTER);
        results.add(tablePanel, TABLE);
        results.add(textPanel, TEXT);
        add(busy, BorderLayout.CENTER);

        wireUp();
        applyIcons();
        updateButtons();
    }

    private static JPanel row(JComponent... items) {
        JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        for (JComponent item : items) {
            row.add(item);
        }
        return row;
    }

    private static void stack(JPanel panel, JComponent item, int gap) {
        GridBagConstraints at = new GridBagConstraints();
        at.gridx = 0;
        at.weightx = 1;
        at.fill = GridBagConstraints.HORIZONTAL;
        at.insets = new Insets(gap, item instanceof WrappedText ? 8 : 0, 0, 8);
        panel.add(item, at);
    }

    private void wireUp() {
        category.addActionListener(e -> {
            if (!filling) {
                showCategory(null);
            }
        });
        operation.addActionListener(e -> {
            if (!filling) {
                showOperation();
            }
        });
        run.addActionListener(e -> run());
        stop.addActionListener(e -> stop());
        reload.addActionListener(e -> load());
        asText.addActionListener(e -> showResult());
        related.addActionListener(e -> openRelated());
        find.onSearch(words -> showLines());
        table.getSelectionModel().addListSelectionListener(e -> updateButtons());
    }

    void applyIcons() {
        run.setIcon(SwingIcons.small("run", 16).orElse(null));
        stop.setIcon(SwingIcons.small("stop", 16).orElse(null));
        reload.setIcon(SwingIcons.small("refresh", 16).orElse(null));
        copy.setIcon(SwingIcons.small("copy", 16).orElse(null));
        explain.setIcon(SwingIcons.small("ai-explanation", 16).orElse(null));
        related.setIcon(selected().map(entry -> entry.operation().related()).filter(id -> !id.isEmpty())
                .flatMap(id -> SwingIcons.small(id.endsWith(".ports") ? "port-watch" : "app-manager", 16)).orElse(null));
    }

    // ---- choosing -------------------------------------------------------------------------------

    /** Reads the files and sees what can run here, in the background. */
    void load() {
        if (loading || running) {
            return;
        }
        loading = true;
        stale = false;
        updateButtons();
        busy.run(OperationsReport.LOADING, false,
                progress -> OperationMenu.of(OperationLibrary.load(userFolder, settings), commander), this::showMenu, error -> {
                    loading = false;
                    status.setText(OperationsReport.couldNotRun(error));
                    updateButtons();
                });
    }

    private void showMenu(OperationMenu read) {
        loading = false;
        String before = selected().map(entry -> entry.operation().id())
                .orElseGet(() -> context.preferences().get(LAST, ""));
        menu = read;
        filling = true;
        category.setModel(new DefaultComboBoxModel<>(menu.categories().keySet().toArray(String[]::new)));
        filling = false;
        if (menu.find(before).isPresent()) {
            select(before);
        } else {
            showCategory(null);
        }
        String why = selected().map(entry -> entry.readiness().reason()).orElse("");
        status.setText(why.isEmpty() || !menu.problems().isEmpty() ? OperationsReport.ready(menu, commander.os()) : why);
        String problems = OperationsReport.problems(menu, userFolder);
        if (!problems.isEmpty()) {
            result = null;
            asText.setSelected(true);
            showText(problems.lines().toList());
        }
        updateButtons();
    }

    /** Shows an operation by its id, if it's on the menu. */
    void select(String id) {
        menu.categories().forEach((name, entries) -> entries.stream().filter(entry -> entry.operation().id().equals(id))
                .findFirst().ifPresent(entry -> {
                    filling = true;
                    category.setSelectedItem(name);
                    filling = false;
                    showCategory(entry);
                }));
    }

    /** @param pick the operation to show, or {@code null} for the first that can run */
    private void showCategory(OperationMenu.Entry pick) {
        List<OperationMenu.Entry> entries = menu.categories().getOrDefault((String) category.getSelectedItem(), List.of());
        filling = true;
        operation.setModel(new DefaultComboBoxModel<>(entries.toArray(OperationMenu.Entry[]::new)));
        operation.setSelectedItem(pick != null ? pick
                : entries.stream().filter(entry -> entry.readiness().ready()).findFirst().orElse(entries.isEmpty() ? null : entries.get(0)));
        filling = false;
        showOperation();
    }

    private void showOperation() {
        choicesPanel.removeAll();
        switches.clear();
        values.clear();
        fields.clear();
        selected().ifPresent(entry -> {
            Operation chosen = entry.operation();
            Choices choices = remembered.getOrDefault(chosen.id(), Choices.DEFAULTS);
            chosen.inputs().forEach(input -> addInput(input, choices.value(input)));
            chosen.options().forEach(option -> addSwitch(option, choices.isOn(option)));
            plain.setText(chosen.plain());
            status.setText(entry.readiness().ready() ? " " : entry.readiness().reason());
            context.preferences().put(LAST, chosen.id());
        });
        Optional<String> label = selected().flatMap(entry -> OperationsReport.relatedLabel(entry.operation()))
                .filter(words -> context.canOpen(selected().orElseThrow().operation().related()));
        related.setText(label.orElse(""));
        related.setVisible(label.isPresent());
        applyIcons();
        revalidate();
        repaint();
        changed();
    }

    private void addSwitch(Operation.Option option, boolean on) {
        DToggleSwitch toggle = new DToggleSwitch(option.label(), on);
        toggle.setToolTipText(option.plain());
        toggle.addActionListener(e -> changed());
        switches.put(option.id(), toggle::isSelected);
        addChoice(toggle, option.plain());
    }

    private void addInput(Operation.Input input, String value) {
        JPanel box = new JPanel(new BorderLayout(6, 0));
        JLabel label = new JLabel(input.label());
        JComponent editor;
        if (input.rule() instanceof InputRule.Choice rule) {
            JComboBox<String> list = new JComboBox<>(rule.choices().toArray(String[]::new));
            list.setSelectedItem(value);
            list.addActionListener(e -> changed());
            values.put(input.id(), () -> (String) list.getSelectedItem());
            editor = list;
        } else {
            DTextField field = new DTextField(value, input.rule() instanceof InputRule.Number
                    || input.rule() instanceof InputRule.Drive ? 5 : 14);
            field.setValidator(input.rule().validator());
            field.addActionListener(e -> run());
            field.getDocument().addDocumentListener(new DocumentListener() {
                @Override
                public void insertUpdate(DocumentEvent e) {
                    changed();
                }

                @Override
                public void removeUpdate(DocumentEvent e) {
                    changed();
                }

                @Override
                public void changedUpdate(DocumentEvent e) {
                    changed();
                }
            });
            values.put(input.id(), field::getText);
            fields.add(field);
            editor = field;
        }
        label.setLabelFor(editor);
        box.add(label, BorderLayout.WEST);
        box.add(editor, BorderLayout.CENTER);
        addChoice(box, input.plain());
    }

    /** One line: the control, then what it does. */
    private void addChoice(JComponent control, String explanation) {
        GridBagConstraints at = new GridBagConstraints();
        at.gridx = 0;
        at.gridy = choicesPanel.getComponentCount() / 2;
        at.anchor = GridBagConstraints.WEST;
        at.insets = new Insets(2, 8, 0, 12);
        choicesPanel.add(control, at);
        WrappedText words = new WrappedText(explanation);
        words.setForeground(UIManager.getColor("Label.disabledForeground"));
        at.gridx = 1;
        at.weightx = 1;
        at.fill = GridBagConstraints.HORIZONTAL;
        at.insets = new Insets(2, 0, 0, 0);
        choicesPanel.add(words, at);
    }

    /** A switch was flipped, or something typed. */
    private void changed() {
        selected().ifPresent(entry -> remembered.put(entry.operation().id(), choices()));
        updateButtons();
        onChange.run();
    }

    private Choices choices() {
        Map<String, Boolean> on = new LinkedHashMap<>();
        switches.forEach((id, value) -> on.put(id, value.get()));
        Map<String, String> typed = new LinkedHashMap<>();
        values.forEach((id, value) -> typed.put(id, value.get()));
        return new Choices(on, typed);
    }

    Optional<OperationMenu.Entry> selected() {
        return Optional.ofNullable((OperationMenu.Entry) operation.getSelectedItem());
    }

    /** The command Run would run, or {@code ""}. */
    String command() {
        return selected().map(entry -> OperationsReport.command(entry.operation(), choices(), commander.os())).orElse("");
    }

    // ---- running --------------------------------------------------------------------------------

    void run() {
        Optional<OperationMenu.Entry> entry = selected();
        if (running || loading || entry.isEmpty() || !entry.get().readiness().ready()) {
            return;
        }
        Operation chosen = entry.get().operation();
        Choices choices = choices();
        Optional<String> problem = chosen.problem(choices);
        if (problem.isPresent()) {
            fields.stream().filter(field -> !field.validateInput()).findFirst().ifPresent(DTextField::requestFocusInWindow);
            status.setText(problem.get());
            return;
        }
        Commander.Confirmation asked = commander.confirmation(chosen, choices).orElse(null);
        if (asked != null && !confirm.test(asked)) {
            status.setText(OperationsReport.NOT_RUN);
            return;
        }
        running = true;
        status.setText(OperationsReport.running(chosen));
        updateButtons();
        busy.run(OperationsReport.running(chosen), false, progress -> runAndRemember(chosen, choices, asked), this::show, error -> {
            running = false;
            status.setText(OperationsReport.couldNotRun(error));
            updateButtons();
        });
    }

    /** Shows exactly what would run, with Cancel as the default so a stray Enter runs nothing. */
    private boolean ask(Commander.Confirmation asked) {
        JTextArea command = new JTextArea(OperationsReport.confirmCommand(asked), 5, 56);
        command.setEditable(false);
        command.setLineWrap(true);
        command.setFont(new Font(Font.MONOSPACED, Font.PLAIN, table.getFont().getSize()));
        command.setCaretPosition(0);
        command.getAccessibleContext().setAccessibleName("The command");
        JPanel question = new JPanel(new BorderLayout(0, 10));
        question.add(new WrappedText(OperationsReport.confirmText(asked)), BorderLayout.NORTH);
        question.add(new JScrollPane(command), BorderLayout.CENTER);
        Object[] answers = {OperationsReport.CONFIRM_YES, "Cancel"};
        return JOptionPane.showOptionDialog(this, question, OperationsReport.confirmTitle(asked), JOptionPane.DEFAULT_OPTION,
                JOptionPane.WARNING_MESSAGE, null, answers, answers[1]) == 0;
    }

    /** In the background. What's remembered is that it ran, not what it printed. */
    private Commander.Result runAndRemember(Operation chosen, Choices choices, Commander.Confirmation confirmed)
            throws InterruptedException {
        Commander.Result finished = commander.run(chosen, choices, confirmed, settings.limits());
        try {
            history.add(PastRun.of(Instant.now(), commander.os(), choices, finished), settings.get(OsSettings.Setting.HISTORY));
            trouble = "";
        } catch (IOException | RuntimeException e) {
            trouble = " " + HistoryReport.trouble(e);   // the result still matters more
        }
        return finished;
    }

    /** Shows an earlier run's operation with the choices it had. */
    void open(PastRun past) {
        remembered.put(past.operation(), past.choices());
        select(past.operation());
    }

    OperationMenu menu() {
        return menu;
    }

    void stop() {
        if (running) {
            commander.stop();
        }
    }

    private void show(Commander.Result finished) {
        running = false;
        context.audit(OsInfo.RUN_ACTION, OperationsReport.details(finished));
        result = finished;
        tablePanel.getSearchField().setText("");
        table.setFilterText("");
        find.setText("");
        asText.setSelected(false);
        finished.table().ifPresent(read -> {
            model.show(read);
            packColumns();
        });
        showResult();
        status.setText(OperationsReport.finished(finished) + trouble);
        updateButtons();
        onChange.run();
    }

    /** As wide as what's in them, up to a point; the last, often a message or a command, as wide as it likes. */
    private void packColumns() {
        table.packColumns(LONGEST);
        for (int i = 0; i < table.getColumnCount() - 1; i++) {
            TableColumn column = table.getColumnModel().getColumn(i);
            column.setPreferredWidth(Math.min(WIDEST, column.getPreferredWidth()));
        }
    }

    /** Shows the result the way the As text switch says, if there's a choice. */
    private void showResult() {
        if (result != null && result.table().isPresent() && !asText.isSelected()) {
            cards.show(results, TABLE);
        } else if (result != null) {
            showText(result.outcome().lines());
        }
    }

    private void showText(List<String> all) {
        lines = all;
        showLines();
        cards.show(results, TEXT);
    }

    private void showLines() {
        List<String> matching = OperationsReport.matching(lines, find.getText());
        text.setFont(new Font(Font.MONOSPACED, Font.PLAIN, table.getFont().getSize()));
        text.setText(String.join("\n", matching));
        text.setCaretPosition(0);
        lineCount.setText(OperationsReport.count(matching.size(), lines.size()));
    }

    /** The result as text: the table's rows, or what was printed. */
    Optional<String> copyable() {
        return result == null ? Optional.empty()
                : Optional.of(result.table().isPresent() && !asText.isSelected() ? result.table().get().asText() : result.text());
    }

    Optional<Commander.Result> result() {
        return Optional.ofNullable(result);
    }

    /** The selected row of the table, or {@code null}. */
    List<Cell> selectedRow() {
        int row = table.getSelectedRow();
        return row < 0 || result == null || result.table().isEmpty() ? null : model.rows.get(table.convertRowIndexToModel(row));
    }

    private void openRelated() {
        selected().ifPresent(entry -> {
            boolean same = result != null && result.operation().id().equals(entry.operation().id());
            context.open(entry.operation().related(), OperationsReport.relatedRequest(entry.operation(),
                    same ? result.table().orElse(null) : null, same ? selectedRow() : null));
        });
    }

    private void updateButtons() {
        boolean ready = selected().map(entry -> entry.readiness().ready()).orElse(false);
        run.setEnabled(ready && !running && !loading);
        stop.setEnabled(running);
        reload.setEnabled(!running && !loading);
        category.setEnabled(!running && !loading);
        operation.setEnabled(!running && !loading);
        asText.setEnabled(result != null && result.table().isPresent());
        copy.setEnabled(result != null);
        explain.setEnabled(result != null && !running);
    }

    /** Called when the command, the choices or the result change. */
    void setOnChange(Runnable onChange) {
        this.onChange = onChange;
    }

    JButton copyButton() {
        return copy;
    }

    JButton explainButton() {
        return explain;
    }

    boolean isLoaded() {
        return menu != OperationMenu.NONE && !stale;
    }

    /** What can run may be different now, so it's worked out again when this tab or the history is next shown. */
    void safetyChanged() {
        stale = true;
    }

    void dispose() {
        commander.stop();
    }

    // ---- for tests ------------------------------------------------------------------------------

    boolean isBusy() {
        return running || loading;
    }

    boolean canRun() {
        return run.isEnabled();
    }

    String statusText() {
        return status.getText();
    }

    String shownText() {
        return text.getText();
    }

    void type(String value) {
        fields.get(0).setText(value);
    }

    void flipFirstSwitch() {
        for (Component child : choicesPanel.getComponents()) {
            if (child instanceof DToggleSwitch toggle) {
                toggle.doClick();
                return;
            }
        }
    }

    JTable table() {
        return table;
    }

    void setAsText(boolean on) {
        asText.setSelected(on);
        showResult();
    }

    void copyTo(Consumer<String> destination) {
        copyable().ifPresent(destination);
    }

    // ---- the menus and the table ----------------------------------------------------------------

    /** Greys what can't run here. It can still be picked, to see why. */
    private static final class EntryRenderer extends DefaultListCellRenderer {

        @Serial
        private static final long serialVersionUID = 1L;

        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean selected, boolean focused) {
            super.getListCellRendererComponent(list, value, index, selected, focused);
            if (value instanceof OperationMenu.Entry entry && !entry.readiness().ready()) {
                if (!selected) {
                    setForeground(UIManager.getColor("Label.disabledForeground"));
                }
                setToolTipText(entry.readiness().reason());
            } else {
                setToolTipText(null);
            }
            return this;
        }
    }

    /** Numbers and sizes line up on the right. */
    private static final class CellRenderer extends DefaultTableCellRenderer {

        @Serial
        private static final long serialVersionUID = 1L;

        @Override
        public Component getTableCellRendererComponent(JTable t, Object value, boolean selected, boolean focused,
                int row, int column) {
            super.getTableCellRendererComponent(t, value, selected, focused, row, column);
            setHorizontalAlignment(value instanceof Cell cell && cell.number() != null ? SwingConstants.RIGHT : SwingConstants.LEFT);
            return this;
        }
    }

    /** Fills the space if there's room, and scrolls sideways if there isn't. */
    private static final class ResultTableView extends DTable {

        @Serial
        private static final long serialVersionUID = 1L;

        ResultTableView(ResultModel model) {
            super(model);
        }

        @Override
        public boolean getScrollableTracksViewportWidth() {
            return getParent() == null || getPreferredSize().width < getParent().getWidth();
        }

        @Override
        public Dimension getPreferredScrollableViewportSize() {
            return new Dimension(400, 120);
        }
    }

    private static final class ResultModel extends AbstractTableModel {

        @Serial
        private static final long serialVersionUID = 1L;

        private transient List<String> columns = List.of();
        private transient List<List<Cell>> rows = List.of();

        void show(ResultTable table) {
            columns = table.columns();
            rows = table.rows();
            fireTableStructureChanged();
        }

        @Override
        public int getRowCount() {
            return rows.size();
        }

        @Override
        public int getColumnCount() {
            return columns.size();
        }

        @Override
        public String getColumnName(int column) {
            return columns.get(column);
        }

        @Override
        public Class<?> getColumnClass(int column) {
            return Cell.class;
        }

        @Override
        public Object getValueAt(int row, int column) {
            return rows.get(row).get(column);
        }
    }
}
