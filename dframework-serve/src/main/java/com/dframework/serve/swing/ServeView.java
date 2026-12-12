package com.dframework.serve.swing;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.io.IOException;
import java.io.Serial;
import java.nio.file.Path;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.AbstractTableModel;

import com.dframework.serve.Browser;
import com.dframework.serve.DServer;
import com.dframework.serve.ServeCommand;
import com.dframework.serve.ServeExplainPrompt;
import com.dframework.serve.ServeInfo;
import com.dframework.serve.ServeInput;
import com.dframework.serve.ServeOptions;
import com.dframework.serve.ServeReport;
import com.dframework.serve.ServeRequest;
import com.dframework.swing.ai.DExplainPane;
import com.dframework.swing.button.DToggleSwitch;
import com.dframework.swing.exec.DCommandPane;
import com.dframework.swing.field.DTextField;
import com.dframework.swing.notify.DToast;
import com.dframework.swing.panel.DCollapsiblePane;
import com.dframework.swing.plugin.PluginContext;
import com.dframework.swing.table.DTable;
import com.dframework.swing.table.DTablePanel;
import com.dframework.swing.util.SwingIcons;

/** The D Server user interface: the form, the requests, and "Under the hood". */
final class ServeView extends JPanel {

    @Serial
    private static final long serialVersionUID = 1L;

    private static final Color GOOD = new Color(0x27AE60);
    private static final Color WARN = new Color(0xD08C00);
    private static final Color BAD = new Color(0xE0443E);

    /** Asks a yes-or-no question; a seam, so tests answer without a dialog. */
    @FunctionalInterface
    interface Ask {
        boolean ask(Component parent, String question, String title);
    }

    private final transient PluginContext context;
    transient Ask ask = (parent, question, title) -> JOptionPane.showConfirmDialog(parent, question, title,
            JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE) == JOptionPane.OK_OPTION;

    private final DTextField folder = new DTextField(30);
    private final JButton browse = new JButton("Browse…");
    private final DTextField port = new DTextField(6);
    private final DToggleSwitch network = new DToggleSwitch("Share on my network");
    private final JButton start = new JButton("Start");
    private final JButton stop = new JButton("Stop");
    private final JButton explain = new JButton("Explain with AI");
    private final JButton open = new JButton("Open in browser");
    private final JButton copyAddress = new JButton("Copy address");
    private final JLabel status = new JLabel(" ");

    private final RequestModel requests = new RequestModel();
    private final DTable table = new DTable(requests);
    private final JTabbedPane results = new JTabbedPane();
    private final transient DExplainPane explainPanel;
    private final DCommandPane commandPane;
    private final DCollapsiblePane underTheHood;

    private transient DServer server;
    private String display = "";

    ServeView(PluginContext context) {
        super(new BorderLayout(0, 8));
        this.context = context;
        this.explainPanel = context.ai()
                .map(ai -> new DExplainPane(ai, context.auditLog(), context.plugin().id(), context.preferences()))
                .orElse(null);
        this.commandPane = new DCommandPane(context.auditLog(), context.plugin().id(), ServeInfo.START_ACTION,
                ServeInfo.STOP_ACTION);
        commandPane.setCaption("The D Server uses the JDK's own file server. This command serves the same folder "
                + "the same way:");
        setBorder(BorderFactory.createEmptyBorder(4, 12, 12, 12));

        JPanel top = new JPanel(new BorderLayout(0, 6));
        top.add(form(), BorderLayout.CENTER);
        JPanel statusRow = new JPanel(new BorderLayout(8, 0));
        statusRow.add(status, BorderLayout.CENTER);
        JPanel links = new JPanel(new FlowLayout(FlowLayout.TRAILING, 6, 0));
        links.add(open);
        links.add(copyAddress);
        statusRow.add(links, BorderLayout.EAST);
        top.add(statusRow, BorderLayout.SOUTH);
        add(top, BorderLayout.NORTH);

        table.setEmptyText("No requests yet. Press Start, then open the address in a browser.");
        table.setAutoResizeMode(JTable.AUTO_RESIZE_LAST_COLUMN);
        results.addTab("Requests", new DTablePanel(table, "Filter requests  (try status:404)"));
        if (explainPanel != null) {
            results.addTab("AI explanation", explainPanel);
            explainPanel.setOnStateChange(this::updateButtons);
        }
        underTheHood = new DCollapsiblePane("Under the hood", commandPane);
        underTheHood.rememberState(context.preferences(), "underTheHood.expanded");
        add(DCollapsiblePane.splitBelow(results, underTheHood), BorderLayout.CENTER);

        restoreSettings();
        wireUp();
        applyIcons();
        SwingIcons.onChange(this::applyIcons);
        setStatus(ServeReport.IDLE);
        updatePreview();
        updateButtons();
    }

    // ---- building the form -------------------------------------------------------------

    private JComponent form() {
        folder.setValidator(ServeInput.folderValidator());
        folder.putClientProperty("JTextField.placeholderText", "~/my-site");
        folder.setToolTipText("The folder to serve. ~ is your home folder.");
        port.setInputFilter(ServeInput.portFilter());
        port.setValidator(ServeInput.portValidator());
        network.setToolTipText("Off: only this computer can see it. On: every device on your network can.");
        start.setToolTipText("Start serving the folder (Enter)");

        JPanel grid = new JPanel(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(3, 0, 3, 8);
        c.anchor = GridBagConstraints.WEST;
        c.gridy = 0;
        grid.add(new JLabel("Folder"), c);
        c.fill = GridBagConstraints.HORIZONTAL;
        c.weightx = 1;
        c.gridwidth = 4;
        grid.add(folder, c);
        c.fill = GridBagConstraints.NONE;
        c.weightx = 0;
        c.gridwidth = 1;
        grid.add(browse, c);

        c.gridy = 1;
        grid.add(new JLabel("Port"), c);
        grid.add(port, c);
        grid.add(network, c);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEADING, 6, 0));
        buttons.add(start);
        buttons.add(stop);
        if (explainPanel != null) {
            explain.setToolTipText("Have " + context.ai().orElseThrow().name()
                    + " explain the requests so far, such as why a page wasn't found");
            buttons.add(explain);
        }
        c.gridwidth = GridBagConstraints.REMAINDER;
        grid.add(buttons, c);
        return grid;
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
        folder.getDocument().addDocumentListener(preview);
        port.getDocument().addDocumentListener(preview);
        network.addItemListener(e -> updatePreview());
        folder.addActionListener(e -> start());
        port.addActionListener(e -> start());
        browse.addActionListener(e -> browse());
        start.addActionListener(e -> start());
        stop.addActionListener(e -> stop());
        explain.addActionListener(e -> explainRequests());
        open.addActionListener(e -> openInBrowser());
        copyAddress.addActionListener(e -> copyAddress());
    }

    private void applyIcons() {
        start.setIcon(SwingIcons.small("run", 16).orElse(null));
        stop.setIcon(SwingIcons.small("stop", 16).orElse(null));
        browse.setIcon(SwingIcons.small("folder", 16).orElse(null));
        explain.setIcon(SwingIcons.small("ai-explanation", 16).orElse(null));
        open.setIcon(SwingIcons.small("open", 16).orElse(null));
        copyAddress.setIcon(SwingIcons.small("copy", 16).orElse(null));
        results.setIconAt(0, SwingIcons.small("logs", 16).orElse(null));
    }

    // ---- behaviour ------------------------------------------------------------------------

    private void browse() {
        JFileChooser chooser = new JFileChooser();
        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        chooser.setDialogTitle("Choose the folder to serve");
        if (!folder.getText().isBlank()) {
            try {
                chooser.setCurrentDirectory(ServeInput.resolve(folder.getText()).toFile());
            } catch (RuntimeException ignored) {
                // a half-typed path: start from the default
            }
        }
        if (chooser.showDialog(this, "Serve this folder") == JFileChooser.APPROVE_OPTION) {
            folder.setText(chooser.getSelectedFile().getAbsolutePath());
            folder.validateInput();
        }
    }

    ServeOptions currentOptions() {
        int p;
        try {
            p = Integer.parseInt(port.getText().strip());
        } catch (NumberFormatException e) {
            p = ServeOptions.DEFAULT_PORT;
        }
        return new ServeOptions(folder.getText().strip(), p, network.isSelected());
    }

    private void updatePreview() {
        commandPane.setCommand(ServeReport.preview(folder.getText().strip(), port.getText(), network.isSelected()));
    }

    /** Starts serving the form's folder, after checking the form and asking about anything risky. */
    void start() {
        if (server != null) {
            return;
        }
        boolean folderOk = folder.validateInput();
        boolean portOk = port.validateInput();
        if (!folderOk || !portOk) {
            (folderOk ? port : folder).requestFocusInWindow();
            return;
        }
        ServeOptions options = currentOptions();
        Path path = ServeInput.resolve(options.folder());
        Optional<String> warning = ServeReport.folderWarning(path);
        if (warning.isPresent() && !ask.ask(this, warning.get() + "\n\nServe it anyway?", "Serve " + path + "?")) {
            return;
        }
        if (options.network() && !ask.ask(this, ServeReport.networkQuestion(path), "Share on your network?")) {
            return;
        }
        display = ServeCommand.display(ServeCommand.arguments(options));
        ServeReport.save(context.preferences(), options);
        try {
            server = DServer.start(options, request -> SwingUtilities.invokeLater(() -> requests.add(request)));
        } catch (IOException | RuntimeException e) {
            String message = ServeReport.couldNotStart(options, e);
            setStatus(new ServeReport.Status(ServeReport.Tone.BAD, message));
            toast(DToast::error, message);
            context.audit(ServeInfo.START_ACTION, ServeReport.startFailedDetails(display, options, e));
            return;
        }
        commandPane.setCommand(display);
        setStatus(ServeReport.serving(server));
        toast(DToast::success, "Serving at " + server.url());
        context.audit(ServeInfo.START_ACTION, ServeReport.startDetails(display, server));
        updateButtons();
    }

    /** Stops serving, if it is. */
    void stop() {
        DServer current = server;
        if (current == null) {
            if (explainPanel != null) {
                explainPanel.cancel();
            }
            return;
        }
        current.stop();
        server = null;
        setStatus(ServeReport.stopped(current));
        context.audit(ServeInfo.STOP_ACTION, ServeReport.stopDetails(display, current));
        updatePreview();
        updateButtons();
    }

    void openInBrowser() {
        if (server == null) {
            return;
        }
        String url = server.url();
        if (Browser.open(url)) {
            return;
        }
        copyAddress();
        toast(DToast::info, "Couldn't open a browser here, so the address is on the clipboard: " + url);
    }

    void copyAddress() {
        if (server != null) {
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(server.url()), null);
            toast(DToast::info, "Copied " + server.url());
        }
    }

    /** Asks the AI assistant to explain the requests so far. */
    void explainRequests() {
        if (explainPanel == null || explainPanel.isRunning()) {
            return;
        }
        results.setSelectedComponent(explainPanel);
        try {
            explainPanel.explain(display.isEmpty() ? commandPane.getCommand() : display,
                    ServeExplainPrompt.build(display.isEmpty() ? commandPane.getCommand() : display, requests.all()));
        } catch (IllegalArgumentException nothingYet) {
            explainPanel.showMessage(nothingYet.getMessage());
        }
    }

    boolean canExplain() {
        return explainPanel != null;
    }

    boolean isServing() {
        return server != null;
    }

    Optional<DServer> server() {
        return Optional.ofNullable(server);
    }

    RequestModel requests() {
        return requests;
    }

    private void updateButtons() {
        boolean serving = server != null;
        boolean explaining = explainPanel != null && explainPanel.isRunning();
        start.setEnabled(!serving);
        stop.setEnabled(serving || explaining);
        folder.setEnabled(!serving);
        browse.setEnabled(!serving);
        port.setEnabled(!serving);
        network.setEnabled(!serving);
        open.setEnabled(serving);
        copyAddress.setEnabled(serving);
        explain.setEnabled(requests.getRowCount() > 0 && !explaining);
    }

    /** Stops serving and detaches from the audit log. */
    void dispose() {
        stop();
        if (explainPanel != null) {
            explainPanel.cancel();
        }
        commandPane.dispose();
    }

    void copyCommand() {
        commandPane.copyCommand();
    }

    void toggleUnderTheHood() {
        underTheHood.setExpanded(!underTheHood.isExpanded());
    }

    void focusFolder() {
        (server == null ? folder : table).requestFocusInWindow();
    }

    DTextField folderField() {
        return folder;
    }

    DTextField portField() {
        return port;
    }

    DToggleSwitch networkSwitch() {
        return network;
    }

    String statusText() {
        return status.getText();
    }

    /** Shows a toast, if the view is in a window (it isn't in some tests). */
    private void toast(java.util.function.BiFunction<Component, String, DToast> kind, String message) {
        if (SwingUtilities.getWindowAncestor(this) != null) {
            kind.apply(this, message);
        }
    }

    private void setStatus(ServeReport.Status s) {
        status.setForeground(switch (s.tone()) {
            case NEUTRAL -> folder.getForeground();
            case GOOD -> GOOD;
            case WARNING -> WARN;
            case BAD -> BAD;
        });
        status.setText(s.text());
    }

    private void restoreSettings() {
        ServeOptions saved = ServeReport.restore(context.preferences());
        folder.setText(saved.folder());
        port.setText(String.valueOf(saved.port()));
        network.setSelected(saved.network());
    }

    // ---- the requests table ---------------------------------------------------------------------

    /** The Requests table: newest at the bottom, at most {@link ServeReport#MAX_ROWS}. */
    final class RequestModel extends AbstractTableModel {

        @Serial
        private static final long serialVersionUID = 1L;

        private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm:ss")
                .withZone(ZoneId.systemDefault());
        private static final String[] COLUMNS = {"Time", "From", "Method", "Path", "Status", "Size", "ms"};
        private final transient List<ServeRequest> rows = new ArrayList<>();

        void add(ServeRequest request) {
            if (rows.size() >= ServeReport.MAX_ROWS) {
                rows.remove(0);
                fireTableRowsDeleted(0, 0);
            }
            rows.add(request);
            fireTableRowsInserted(rows.size() - 1, rows.size() - 1);
            updateButtons();
        }

        List<ServeRequest> all() {
            return List.copyOf(rows);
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
            return column == 6 ? Long.class : String.class;
        }

        @Override
        public Object getValueAt(int row, int column) {
            ServeRequest r = rows.get(row);
            return switch (column) {
                case 0 -> CLOCK.format(r.time());
                case 1 -> r.client();
                case 2 -> r.method();
                case 3 -> r.path();
                case 4 -> r.statusText();
                case 5 -> ServeReport.size(r.bytes());
                default -> r.durationMs();
            };
        }
    }
}
