package com.dframework.certs.swing;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.io.Serial;
import java.time.Clock;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiFunction;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;

import com.dframework.certs.CertInfo;
import com.dframework.certs.CertInspector;
import com.dframework.certs.CertTarget;
import com.dframework.certs.CertsAsk;
import com.dframework.certs.CertsExplainPrompt;
import com.dframework.certs.CertsInfo;
import com.dframework.certs.CertsReport;
import com.dframework.swing.ai.DExplainPane;
import com.dframework.swing.exec.DCommandPane;
import com.dframework.swing.field.DTextField;
import com.dframework.swing.notify.DToast;
import com.dframework.swing.panel.DCollapsiblePane;
import com.dframework.swing.plugin.PluginContext;
import com.dframework.swing.table.DTable;
import com.dframework.swing.util.SwingIcons;

/**
 * The Certificate Inspector user interface: the server to inspect, the chain
 * it sent, the selected certificate's details, and "Under the hood". The
 * inspection runs on a background thread.
 */
final class CertsView extends JPanel {

    @Serial
    private static final long serialVersionUID = 1L;

    private static final Color GOOD = new Color(0x27AE60);
    private static final Color WARN = new Color(0xD08C00);
    private static final Color BAD = new Color(0xE0443E);

    private final transient PluginContext context;
    private final transient CertInspector engine;
    private final transient ZoneId zone;

    private final DTextField address = new DTextField(30);
    private final JButton inspect = new JButton("Inspect");
    private final JButton stop = new JButton("Stop");
    private final JButton explain = new JButton("Explain with AI \u25BE");
    private final JPopupMenu asks = new JPopupMenu();
    private final JButton copyPem = new JButton("Copy certificate");
    private final JLabel status = new JLabel(" ");
    private final JLabel connection = new JLabel(" ");

    private final ChainModel chainModel = new ChainModel();
    private final DTable chainTable = new DTable(chainModel);
    private final DetailModel detailModel = new DetailModel();
    private final DTable detailTable = new DTable(detailModel);
    private final JTabbedPane tabs = new JTabbedPane();
    private final transient DExplainPane explainPane;
    private final DCommandPane commandPane;
    private final DCollapsiblePane underTheHood;

    private transient SwingWorker<CertInspector.Inspection, Void> running;
    private transient CertInspector.Inspection last;

    CertsView(PluginContext context, CertInspector engine, Clock clock) {
        super(new BorderLayout(0, 6));
        this.context = context;
        this.engine = engine;
        this.zone = clock.getZone();
        this.explainPane = context.ai()
                .map(ai -> new DExplainPane(ai, context.auditLog(), context.plugin().id(), context.preferences()))
                .orElse(null);
        this.commandPane = new DCommandPane(context.auditLog(), context.plugin().id(), CertsInfo.INSPECT_ACTION);
        commandPane.setCaption(CertsReport.CAPTION);
        setBorder(BorderFactory.createEmptyBorder(8, 10, 10, 10));

        address.setInputFilter(CertTarget.filter());
        address.setValidator(CertTarget.validator());
        address.putClientProperty("JTextField.placeholderText", "example.com, example.com:8443 or a URL");
        address.setToolTipText("The server to inspect. A URL works too; the port is 443 unless you give one.");
        inspect.setToolTipText("Connect and read the certificate chain (Enter)");
        copyPem.setToolTipText("Copy the selected certificate in PEM form");

        JPanel form = new JPanel(new BorderLayout(8, 0));
        form.add(new JLabel("Server"), BorderLayout.WEST);
        form.add(address, BorderLayout.CENTER);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.LEADING, 6, 0));
        buttons.add(inspect);
        buttons.add(stop);
        buttons.add(explain);
        explain.setVisible(explainPane != null);
        if (explainPane != null) {
            explain.setToolTipText("Have " + context.ai().orElseThrow().name()
                    + " explain the chain, find what's wrong, or say how to renew it");
            for (CertsAsk ask : CertsAsk.values()) {
                JMenuItem item = new JMenuItem(ask.title());
                item.setToolTipText(ask.hint());
                item.addActionListener(e -> ask(ask));
                asks.add(item);
            }
        }
        form.add(buttons, BorderLayout.EAST);
        JPanel top = new JPanel(new BorderLayout(0, 6));
        top.add(form, BorderLayout.NORTH);
        top.add(status, BorderLayout.SOUTH);
        add(top, BorderLayout.NORTH);

        tabs.addTab("Chain", chainTab());
        if (explainPane != null) {
            tabs.addTab("AI explanation", explainPane);
            explainPane.setOnStateChange(this::updateButtons);
        }
        underTheHood = new DCollapsiblePane("Under the hood", commandPane);
        underTheHood.rememberState(context.preferences(), "underTheHood.expanded");
        add(DCollapsiblePane.splitBelow(tabs, underTheHood), BorderLayout.CENTER);

        address.setText(CertsReport.restore(context.preferences()));
        wireUp();
        applyIcons();
        SwingIcons.onChange(this::applyIcons);
        setStatus(CertsReport.IDLE);
        updatePreview();
        updateButtons();
    }

    private JPanel chainTab() {
        chainTable.setEmptyText("No chain yet. Type a server and press Inspect.");
        chainTable.setAutoResizeMode(JTable.AUTO_RESIZE_LAST_COLUMN);
        chainTable.getSelectionModel().setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        chainTable.getColumnModel().getColumn(3).setCellRenderer(new ExpiryRenderer());
        int[] widths = {150, 190, 190, 130, 70};
        for (int i = 0; i < widths.length; i++) {
            chainTable.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        }
        detailTable.setEmptyText("Choose a certificate to see its details.");
        detailTable.setAutoResizeMode(JTable.AUTO_RESIZE_LAST_COLUMN);
        detailTable.getColumnModel().getColumn(0).setPreferredWidth(110);
        detailTable.getColumnModel().getColumn(0).setMaxWidth(160);
        detailTable.getColumnModel().getColumn(1).setPreferredWidth(600);

        // The chain gets room for four certificates, a typical path to the root; the details take the rest.
        JScrollPane chainScroll = new JScrollPane(chainTable) {
            @Serial
            private static final long serialVersionUID = 1L;

            @Override
            public java.awt.Dimension getPreferredSize() {
                java.awt.Dimension size = super.getPreferredSize();
                int header = chainTable.getTableHeader().getPreferredSize().height;
                size.height = header + chainTable.getRowHeight() * 4 + getInsets().top + getInsets().bottom + 2;
                return size;
            }
        };
        JPanel tables = new JPanel(new BorderLayout(0, 6));
        tables.add(chainScroll, BorderLayout.NORTH);
        tables.add(new JScrollPane(detailTable), BorderLayout.CENTER);
        JPanel bottom = new JPanel(new BorderLayout(8, 0));
        bottom.add(connection, BorderLayout.CENTER);
        bottom.add(copyPem, BorderLayout.EAST);
        JPanel tab = new JPanel(new BorderLayout(0, 6));
        tab.setBorder(BorderFactory.createEmptyBorder(6, 0, 0, 0));
        tab.add(tables, BorderLayout.CENTER);
        tab.add(bottom, BorderLayout.SOUTH);
        return tab;
    }

    private void wireUp() {
        address.getDocument().addDocumentListener(new DocumentListener() {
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
        });
        address.addActionListener(e -> inspect());
        inspect.addActionListener(e -> inspect());
        stop.addActionListener(e -> stop());
        explain.addActionListener(e -> asks.show(explain, 0, explain.getHeight()));
        copyPem.addActionListener(e -> copyCertificate());
        chainTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                showSelected();
            }
        });
    }

    private void applyIcons() {
        inspect.setIcon(SwingIcons.small("search", 16).orElse(null));
        stop.setIcon(SwingIcons.small("stop", 16).orElse(null));
        explain.setIcon(SwingIcons.small("ai-explanation", 16).orElse(null));
        copyPem.setIcon(SwingIcons.small("copy", 16).orElse(null));
        tabs.setIconAt(0, SwingIcons.small("lock", 16).orElse(null));
        if (explainPane != null) {
            tabs.setIconAt(1, SwingIcons.small("ai-explanation", 16).orElse(null));
        }
    }

    // ---- behaviour ------------------------------------------------------------------------

    private void updatePreview() {
        if (running == null) {
            commandPane.setCommand(CertsReport.preview(address.getText()));
        }
    }

    /** Inspects the server typed in, in the background. */
    void inspect() {
        if (running != null || !address.validateInput()) {
            if (running == null) {
                address.requestFocusInWindow();
            }
            return;
        }
        CertTarget target = CertTarget.parse(address.getText()).orElseThrow();
        CertsReport.save(context.preferences(), address.getText());
        commandPane.setCommand(CertsReport.display(target));
        setStatus(new CertsReport.Status(CertsReport.Tone.NEUTRAL, "Connecting to " + target.display() + "…"));
        SwingWorker<CertInspector.Inspection, Void> worker = new SwingWorker<>() {
            @Override
            protected CertInspector.Inspection doInBackground() {
                return engine.inspect(target);
            }

            @Override
            protected void done() {
                running = null;
                try {
                    show(get());
                } catch (Exception e) {
                    setStatus(new CertsReport.Status(CertsReport.Tone.BAD, "Couldn't inspect: " + e.getMessage()));
                }
                updateButtons();
            }
        };
        running = worker;
        updateButtons();
        worker.execute();
    }

    /** Shows a finished inspection and records it; a seam for tests, which hand it a made-up one. */
    void show(CertInspector.Inspection inspection) {
        last = inspection;
        context.audit(CertsInfo.INSPECT_ACTION, CertsReport.details(inspection));
        CertsReport.Status s = CertsReport.status(inspection, zone);
        setStatus(s);
        connection.setText(inspection.connected() ? CertsReport.connection(inspection) : " ");
        chainModel.setRows(inspection.path());
        if (!inspection.path().isEmpty()) {
            chainTable.setRowSelectionInterval(0, 0);
        } else {
            detailModel.setRows(List.of());
        }
        if (s.tone() == CertsReport.Tone.BAD) {
            toast(DToast::error, s.text());
        }
        updateButtons();
    }

    /** Stops an inspection, or an explanation. */
    void stop() {
        if (running != null) {
            engine.cancel();
        } else if (explainPane != null) {
            explainPane.cancel();
        }
    }

    /** What the Explain with AI menu offers. */
    JPopupMenu asks() {
        return asks;
    }

    /** Asks the assistant this about the chain shown. */
    void ask(CertsAsk ask) {
        if (explainPane == null || explainPane.isRunning()) {
            return;
        }
        tabs.setSelectedComponent(explainPane);
        if (last == null || !last.connected()) {
            explainPane.showMessage("Nothing to explain yet: inspect a server first.");
            return;
        }
        explainPane.explain(CertsReport.display(last.target()), CertsExplainPrompt.build(last, ask));
    }

    void copyCertificate() {
        selected().ifPresent(c -> {
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(c.pem()), null);
            toast(DToast::info, "Copied " + c.subjectName() + "'s certificate");
        });
    }

    private void showSelected() {
        Optional<CertInfo> c = selected();
        detailModel.setRows(c.isPresent() && last != null ? CertsReport.details(last, c.get(), zone) : List.of());
        updateButtons();
    }

    Optional<CertInfo> selected() {
        int row = chainTable.getSelectedRow();
        return row < 0 ? Optional.empty() : Optional.of(chainModel.rows.get(chainTable.convertRowIndexToModel(row)));
    }

    void select(int index) {
        int row = chainTable.convertRowIndexToView(index);
        chainTable.setRowSelectionInterval(row, row);
    }

    boolean canExplain() {
        return explainPane != null;
    }

    boolean isRunning() {
        return running != null;
    }

    DTextField addressField() {
        return address;
    }

    ChainModel chain() {
        return chainModel;
    }

    DetailModel detail() {
        return detailModel;
    }

    String statusText() {
        return status.getText();
    }

    String connectionText() {
        return connection.getText();
    }

    private void updateButtons() {
        boolean busy = running != null;
        boolean explaining = explainPane != null && explainPane.isRunning();
        inspect.setEnabled(!busy);
        address.setEnabled(!busy);
        stop.setEnabled(busy || explaining);
        explain.setEnabled(!busy && !explaining && last != null && last.connected());
        copyPem.setEnabled(selected().isPresent());
    }

    void focusAddress() {
        address.requestFocusInWindow();
        address.selectAll();
    }

    void copyCommand() {
        commandPane.copyCommand();
    }

    void toggleUnderTheHood() {
        underTheHood.setExpanded(!underTheHood.isExpanded());
    }

    /** Stops an inspection and detaches from the audit log. */
    void dispose() {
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
    private void toast(BiFunction<Component, String, DToast> kind, String message) {
        if (SwingUtilities.getWindowAncestor(this) != null && isShowing()) {
            kind.apply(this, message);
        }
    }

    private void setStatus(CertsReport.Status s) {
        status.setForeground(colour(s.tone(), address.getForeground()));
        status.setText(s.text());
    }

    private static Color colour(CertsReport.Tone tone, Color neutral) {
        return switch (tone) {
            case NEUTRAL -> neutral;
            case GOOD -> GOOD;
            case WARNING -> WARN;
            case BAD -> BAD;
        };
    }

    // ---- the tables ------------------------------------------------------------------------------

    /** The chain: the server's certificate first, then up to the root. */
    final class ChainModel extends AbstractTableModel {

        @Serial
        private static final long serialVersionUID = 1L;

        private static final String[] COLUMNS = {"Role", "Issued to", "Issued by", "Expires", "Key"};
        transient List<CertInfo> rows = new ArrayList<>();

        void setRows(List<CertInfo> certs) {
            rows = new ArrayList<>(certs);
            fireTableDataChanged();
        }

        CertInfo row(int index) {
            return rows.get(index);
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
            CertInfo c = rows.get(row);
            return switch (column) {
                case 0 -> last == null ? "" : CertsReport.role(last, c);
                case 1 -> c.subjectName();
                case 2 -> c.issuerName();
                case 3 -> last == null ? "" : CertsReport.expiry(c, last.at());
                default -> c.key();
            };
        }
    }

    /** The selected certificate's fields. */
    static final class DetailModel extends AbstractTableModel {

        @Serial
        private static final long serialVersionUID = 1L;

        transient List<Map.Entry<String, String>> rows = List.of();

        void setRows(List<Map.Entry<String, String>> details) {
            rows = List.copyOf(details);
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
            return column == 0 ? "Field" : "Value";
        }

        @Override
        public Object getValueAt(int row, int column) {
            return column == 0 ? rows.get(row).getKey() : rows.get(row).getValue();
        }
    }

    /** Colours the Expires cell: red once expired, amber when it's soon. */
    private final class ExpiryRenderer extends DefaultTableCellRenderer {

        @Serial
        private static final long serialVersionUID = 1L;

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean isSelected,
                boolean hasFocus, int row, int column) {
            Component c = super.getTableCellRendererComponent(table, value, isSelected, hasFocus, row, column);
            if (!isSelected && last != null) {
                CertInfo cert = chainModel.row(table.convertRowIndexToModel(row));
                c.setForeground(colour(CertsReport.expiryTone(cert, last.at()), table.getForeground()));
            }
            return c;
        }
    }
}
