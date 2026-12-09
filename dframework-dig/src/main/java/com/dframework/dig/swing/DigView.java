package com.dframework.dig.swing;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.io.Serial;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingWorker;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.AbstractTableModel;

import com.dframework.dig.DigCommand;
import com.dframework.dig.DigExplainPrompt;
import com.dframework.dig.DigInfo;
import com.dframework.dig.DigInput;
import com.dframework.dig.DigOptions;
import com.dframework.dig.DigOutput;
import com.dframework.dig.DigReport;
import com.dframework.swing.ai.DExplainPane;
import com.dframework.swing.button.DToggleSwitch;
import com.dframework.core.exec.CommandRunner;
import com.dframework.swing.exec.DCommandPane;
import com.dframework.swing.field.DTextField;
import com.dframework.swing.notify.DToast;
import com.dframework.swing.panel.DCollapsiblePane;
import com.dframework.swing.plugin.PluginContext;
import com.dframework.swing.table.DTable;
import com.dframework.swing.table.DTablePanel;

/** The DNS Dig user interface: the form, the results, and "Under the hood". */
final class DigView extends JPanel {

    @Serial
    private static final long serialVersionUID = 1L;

    private static final Color GOOD = new Color(0x27AE60);
    private static final Color WARN = new Color(0xD08C00);
    private static final Color BAD = new Color(0xE0443E);

    private final transient PluginContext context;
    private final boolean digAvailable;

    private final DTextField name = new DTextField(26);
    private final JComboBox<String> type = new JComboBox<>(DigOptions.TYPES.toArray(String[]::new));
    private final DTextField server = new DTextField(16);
    private final JSpinner timeout = new JSpinner(new SpinnerNumberModel(DigOptions.DEFAULT_TIMEOUT, 1, 30, 1));
    private final transient Map<DigOptions.Flag, DToggleSwitch> switches = new EnumMap<>(DigOptions.Flag.class);
    private final JButton run = new JButton("Dig");
    private final JButton stop = new JButton("Stop");
    private final JButton explain = new JButton("Explain with AI");
    private final transient DExplainPane explainPanel;
    /** The last finished run, for explaining: display command, exit code, output. */
    private transient LastRun lastRun;

    private record LastRun(String command, int exitCode, List<String> lines) {
    }

    private final JLabel status = new JLabel(" ");
    private final RecordModel records = new RecordModel();
    private final DTable answers = new DTable(records);
    private final JTextArea raw = new JTextArea();
    private final JTabbedPane results = new JTabbedPane();

    private final DCommandPane commandPane;
    private final DCollapsiblePane underTheHood;

    private transient CommandRunner runner;

    DigView(PluginContext context) {
        super(new BorderLayout(0, 8));
        this.context = context;
        this.digAvailable = CommandRunner.locate(DigCommand.EXECUTABLE).isPresent();
        this.explainPanel = context.ai()
                .map(ai -> new DExplainPane(ai, context.auditLog(), context.plugin().id(), context.preferences()))
                .orElse(null);
        this.commandPane = new DCommandPane(context.auditLog(), context.plugin().id(), DigInfo.RUN_ACTION);
        commandPane.setCaption("This is the command that runs when you press Dig:");
        setBorder(BorderFactory.createEmptyBorder(4, 12, 12, 12));

        JPanel top = new JPanel(new BorderLayout(0, 6));
        if (!digAvailable) {
            top.add(missingDigBanner(), BorderLayout.NORTH);
        }
        top.add(form(), BorderLayout.CENTER);
        top.add(status, BorderLayout.SOUTH);
        add(top, BorderLayout.NORTH);

        raw.setEditable(false);
        raw.setFont(monospace(raw.getFont()));
        answers.setEmptyText("No records yet. Enter a name and press Dig.");
        answers.setAutoResizeMode(JTable.AUTO_RESIZE_LAST_COLUMN);   // the Data column takes what's left
        results.addTab("Answers", new DTablePanel(answers, "Filter answers"));
        results.addTab("Raw output", new JScrollPane(raw));
        if (explainPanel != null) {
            results.addTab("AI explanation", explainPanel);
            explainPanel.setOnStateChange(this::updateButtons);
        }
        add(results, BorderLayout.CENTER);

        underTheHood = new DCollapsiblePane("Under the hood", commandPane);
        underTheHood.rememberState(context.preferences(), "underTheHood.expanded");
        // A split, so the details never squeeze the results; collapsing gives the room back.
        remove(results);
        add(DCollapsiblePane.splitBelow(results, underTheHood), BorderLayout.CENTER);

        restoreSettings();
        wireUp();
        updatePreview();
    }

    // ---- building the form -------------------------------------------------------------

    private JComponent form() {
        name.setInputFilter(DigInput.nameFilter());
        name.setValidator(DigInput.nameValidator(this::isReverse));
        name.putClientProperty("JTextField.placeholderText", "example.com");
        server.setInputFilter(DigInput.serverFilter());
        server.setValidator(DigInput.serverValidator());
        server.putClientProperty("JTextField.placeholderText", "system resolver");
        stop.setEnabled(false);
        run.setEnabled(digAvailable);
        run.setToolTipText("Run dig (Enter)");

        JButton presets = new JButton("▾");
        presets.setToolTipText("Choose a public DNS server");
        presets.addActionListener(e -> {
            JPopupMenu menu = new JPopupMenu();
            for (Map.Entry<String, String> preset : DigReport.SERVERS) {
                JMenuItem item = new JMenuItem(preset.getKey());
                item.addActionListener(ev -> server.setText(preset.getValue()));
                menu.add(item);
            }
            menu.show(presets, 0, presets.getHeight());
        });

        JPanel grid = new JPanel(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(3, 0, 3, 8);
        c.anchor = GridBagConstraints.WEST;
        c.gridy = 0;
        grid.add(new JLabel("Name"), c);
        c.fill = GridBagConstraints.HORIZONTAL;
        c.weightx = 1;
        grid.add(name, c);
        c.fill = GridBagConstraints.NONE;
        c.weightx = 0;
        grid.add(new JLabel("Type"), c);
        grid.add(type, c);
        grid.add(run, c);
        grid.add(stop, c);
        if (context.ai().isPresent()) {
            explain.setEnabled(false);
            explain.setToolTipText("Have " + context.ai().get().name() + " explain the last result in plain English");
            grid.add(explain, c);
        }

        c.gridy = 1;
        grid.add(new JLabel("Server"), c);
        JPanel serverRow = new JPanel(new BorderLayout(4, 0));
        serverRow.add(server, BorderLayout.CENTER);
        serverRow.add(presets, BorderLayout.EAST);
        c.fill = GridBagConstraints.HORIZONTAL;
        grid.add(serverRow, c);
        c.fill = GridBagConstraints.NONE;
        grid.add(new JLabel("Timeout"), c);
        JPanel timeoutRow = new JPanel(new FlowLayout(FlowLayout.LEADING, 4, 0));
        timeoutRow.add(timeout);
        timeoutRow.add(new JLabel("s"));
        c.gridwidth = 3;
        grid.add(timeoutRow, c);
        c.gridwidth = 1;

        JPanel options = new JPanel(new FlowLayout(FlowLayout.LEADING, 14, 2));
        for (DigOptions.Flag flag : DigOptions.Flag.values()) {
            DToggleSwitch toggle = new DToggleSwitch(flag.label());
            toggle.setToolTipText(flag.description());
            switches.put(flag, toggle);
            options.add(toggle);
        }
        c.gridy = 2;
        c.gridx = 0;
        c.gridwidth = GridBagConstraints.REMAINDER;
        c.fill = GridBagConstraints.HORIZONTAL;
        grid.add(options, c);
        return grid;
    }

    private JComponent missingDigBanner() {
        String text = DigReport.missingDig(s -> "<b>" + s + "</b>", s -> "<code>" + s + "</code>");
        JLabel banner = new JLabel("<html>" + text + "</html>");
        banner.setForeground(BAD);
        banner.setBorder(BorderFactory.createEmptyBorder(4, 0, 4, 0));
        return banner;
    }

    private void wireUp() {
        DocumentListener preview = new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                updatePreview();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                updatePreview();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                updatePreview();
            }
        };
        name.getDocument().addDocumentListener(preview);
        server.getDocument().addDocumentListener(preview);
        type.addActionListener(e -> updatePreview());
        timeout.addChangeListener(e -> updatePreview());
        switches.forEach((flag, toggle) -> toggle.addItemListener(e -> {
            if (flag == DigOptions.Flag.REVERSE) {
                type.setEnabled(!toggle.isSelected());
                name.setValidator(DigInput.nameValidator(this::isReverse));   // re-check with the new rule
                name.putClientProperty("JTextField.placeholderText", toggle.isSelected() ? "8.8.8.8" : "example.com");
            }
            if (flag == DigOptions.Flag.SHORT) {
                switches.get(DigOptions.Flag.ANSWER_ONLY).setEnabled(!toggle.isSelected());
            }
            updatePreview();
        }));
        name.addActionListener(e -> run());
        server.addActionListener(e -> run());
        run.addActionListener(e -> run());
        stop.addActionListener(e -> cancel());
        explain.addActionListener(e -> explainResult());
    }

    // ---- behaviour ------------------------------------------------------------------------

    private boolean isReverse() {
        DToggleSwitch reverse = switches.get(DigOptions.Flag.REVERSE);
        return reverse != null && reverse.isSelected();
    }

    DigOptions currentOptions() {
        Set<DigOptions.Flag> flags = EnumSet.noneOf(DigOptions.Flag.class);
        switches.forEach((flag, toggle) -> {
            if (toggle.isSelected()) {
                flags.add(flag);
            }
        });
        return new DigOptions(name.getText(), (String) type.getSelectedItem(), server.getText(), flags,
                (Integer) timeout.getValue());
    }

    /** The command as it stands, for the preview. "NAME" stands in until a name is typed. */
    String previewCommand() {
        return DigReport.preview(currentOptions());
    }

    private void updatePreview() {
        commandPane.setCommand(previewCommand());
    }

    /** Runs dig with the form's current options. */
    void run() {
        if (runner != null || !digAvailable) {
            return;
        }
        boolean nameOk = name.validateInput();
        boolean serverOk = server.validateInput();
        if (!nameOk || !serverOk) {
            (nameOk ? server : name).requestFocusInWindow();
            return;
        }
        DigOptions options = currentOptions();
        List<String> command = DigCommand.arguments(options);
        String display = DigCommand.display(command);
        DigReport.save(context.preferences(), options);

        raw.setText("$ " + display + "\n\n");
        records.setRecords(List.of());
        setStatus(DigReport.running(display));
        CommandRunner current = new CommandRunner();
        runner = current;
        updateButtons();
        new SwingWorker<CommandRunner.Outcome, String>() {
            @Override
            protected CommandRunner.Outcome doInBackground() throws Exception {
                return current.run(command, this::publish);
            }

            @Override
            protected void process(List<String> lines) {
                lines.forEach(line -> raw.append(line + "\n"));
            }

            @Override
            protected void done() {
                runner = null;
                try {
                    finished(options, display, get());
                } catch (ExecutionException e) {
                    failed(options, display, e.getCause());
                } catch (InterruptedException | CancellationException e) {
                    failed(options, display, e);
                }
                updateButtons();
            }
        }.execute();
    }

    void cancel() {
        CommandRunner current = runner;
        if (current != null) {
            current.cancel();
        }
        if (explainPanel != null) {
            explainPanel.cancel();
        }
    }

    /** Asks the AI assistant to explain the last result. */
    void explainResult() {
        if (explainPanel == null || lastRun == null || explainPanel.isRunning()) {
            return;
        }
        results.setSelectedComponent(explainPanel);
        try {
            explainPanel.explain(lastRun.command(),
                    DigExplainPrompt.build(lastRun.command(), lastRun.exitCode(), lastRun.lines()));
        } catch (IllegalArgumentException tooLong) {
            explainPanel.showMessage(tooLong.getMessage());
        }
    }

    boolean canExplain() {
        return explainPanel != null;
    }

    private void updateButtons() {
        boolean digging = runner != null;
        boolean explaining = explainPanel != null && explainPanel.isRunning();
        run.setEnabled(digAvailable && !digging);
        stop.setEnabled(digging || explaining);
        explain.setEnabled(lastRun != null && !digging && !explaining);
    }

    /** Stops any running lookup and detaches from the audit log. */
    void dispose() {
        cancel();
        commandPane.dispose();
    }

    void copyCommand() {
        commandPane.copyCommand();
    }

    void toggleUnderTheHood() {
        underTheHood.setExpanded(!underTheHood.isExpanded());
    }

    void focusName() {
        name.requestFocusInWindow();
    }

    private void finished(DigOptions options, String display, CommandRunner.Outcome outcome) {
        lastRun = outcome.cancelled() ? null : new LastRun(display, outcome.exitCode(), outcome.lines());
        DigOutput.Result result = DigOutput.parse(outcome.lines(), options);
        records.setRecords(result.records());
        answers.packColumns(420);   // size columns to this result, so long values like MX hosts fit
        setStatus(DigReport.finished(outcome, result.summary()));
        if (!outcome.cancelled() && outcome.exitCode() != 0) {
            DToast.error(this, "dig failed: " + DigReport.failureReason(result.summary()));
        }
        results.setSelectedIndex(result.records().isEmpty() ? 1 : 0);
        context.audit(DigInfo.RUN_ACTION, DigReport.auditDetails(options, display, outcome, result));
    }

    private void failed(DigOptions options, String display, Throwable error) {
        lastRun = null;   // nothing (new) to explain
        String message = DigReport.couldNotRun(error);
        setStatus(new DigReport.Status(DigReport.Tone.BAD, message));
        raw.append("\n" + DigReport.errorText(error) + "\n");
        DToast.error(this, message);
        context.audit(DigInfo.RUN_ACTION, DigReport.auditDetails(options, display, error));
    }

    private void setStatus(DigReport.Status status) {
        this.status.setForeground(switch (status.tone()) {
            case NEUTRAL -> name.getForeground();
            case GOOD -> GOOD;
            case WARNING -> WARN;
            case BAD -> BAD;
        });
        this.status.setText(status.text());
    }

    // ---- remembered settings ---------------------------------------------------------------

    private void restoreSettings() {
        DigOptions saved = DigReport.restore(context.preferences());
        name.setText(saved.name());
        type.setSelectedItem(saved.type());
        server.setText(saved.server());
        timeout.setValue(Math.min(30, saved.timeoutSeconds()));
        switches.forEach((flag, toggle) -> toggle.setSelected(saved.has(flag)));
        type.setEnabled(!isReverse());
        switches.get(DigOptions.Flag.ANSWER_ONLY).setEnabled(!switches.get(DigOptions.Flag.SHORT).isSelected());
    }

    private static Font monospace(Font base) {
        return new Font(Font.MONOSPACED, Font.PLAIN, base.getSize());
    }

    // ---- table models ---------------------------------------------------------------------------

    /** The Answers table. */
    static final class RecordModel extends AbstractTableModel {

        @Serial
        private static final long serialVersionUID = 1L;

        private static final String[] COLUMNS = {"Section", "Name", "TTL", "Class", "Type", "Data"};
        private transient List<DigOutput.DnsRecord> rows = List.of();

        void setRecords(List<DigOutput.DnsRecord> records) {
            rows = List.copyOf(records);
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
            return column == 2 ? Integer.class : String.class;
        }

        @Override
        public Object getValueAt(int row, int column) {
            DigOutput.DnsRecord r = rows.get(row);
            return switch (column) {
                case 0 -> r.section();
                case 1 -> r.name();
                case 2 -> r.ttl();
                case 3 -> r.dnsClass();
                case 4 -> r.type();
                default -> r.data();
            };
        }
    }
}
