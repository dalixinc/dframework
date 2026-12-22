package com.dframework.connectors.swing;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.io.Serial;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.prefs.Preferences;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.SwingWorker;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import javax.swing.text.JTextComponent;

import com.dframework.connectors.ConnectorsDemoInfo;
import com.dframework.connectors.ConnectorsReport;
import com.dframework.connectors.DatabaseKind;
import com.dframework.connectors.DbTarget;
import com.dframework.connectors.QueryResult;
import com.dframework.connectors.SampleDatabase;
import com.dframework.connectors.Secrets;
import com.dframework.connectors.SqlProblem;
import com.dframework.swing.field.DTextField;
import com.dframework.swing.notify.DToast;
import com.dframework.swing.table.DTable;
import com.dframework.swing.util.SwingIcons;

/**
 * The SQL tab: which database, the query, and its rows. Read-only unless "Allow changes" is on, which it never is
 * when the tab opens. The password is never saved.
 */
final class SqlTab extends JPanel {

    @Serial
    private static final long serialVersionUID = 1L;

    // Settings: never the password, and never "Allow changes".
    static final String KIND = "sql.kind";
    static final String HOST = "sql.host";
    static final String PORT = "sql.port";
    static final String DATABASE = "sql.database";
    static final String USER = "sql.user";

    private final ConnectorsDemoView view;
    private final transient Path sampleFile;
    private final JComboBox<DatabaseKind> kind = new JComboBox<>(DatabaseKind.values());
    private final DTextField host = new DTextField(12);
    private final DTextField port = new DTextField(5);
    private final DTextField database = new DTextField(10);
    private final DTextField user = new DTextField(9);
    private final JPasswordField password = new JPasswordField(10);
    private final JPanel serverRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
    private final JButton reset = new JButton("Reset sample database");
    private final JComboBox<SampleDatabase.Example> examples =
            new JComboBox<>(SampleDatabase.EXAMPLES.toArray(SampleDatabase.Example[]::new));
    private final JCheckBox allowChanges = new JCheckBox("Allow changes");
    private final JButton disconnect = new JButton("Disconnect");
    private final JLabel connection = new JLabel(" ");
    private final JTextArea query = ConnectorsDemoView.code(4, 60);
    private final JButton run = new JButton("Run");
    private final JButton stop = new JButton("Stop");
    private final JButton copy = new JButton("Copy rows");
    private final JButton clear = new JButton("Clear");
    private final JTextArea message = ConnectorsDemoView.sentence();
    private final JLabel summary = new JLabel(" ");
    private final DefaultTableModel results = new DefaultTableModel() {
        @Serial
        private static final long serialVersionUID = 1L;

        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private final DTable table = new DTable(results);
    private transient SwingWorker<?, ?> worker;
    private boolean busy;
    private transient QueryResult last;
    private boolean loading;

    SqlTab(ConnectorsDemoView view, Path sampleFile) {
        super(new BorderLayout(0, 6));
        this.view = view;
        this.sampleFile = sampleFile;
        setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        kind.setToolTipText("Which database to query. SQLite uses a small sample bookshop on this computer.");
        reset.setToolTipText("Make the sample database again, as it was at first");
        allowChanges.setToolTipText("<html>Off: only statements that read are run (SELECT, WITH, EXPLAIN, read-only "
                + "PRAGMA),<br>and the connection itself is read-only. On: statements run as typed, for this session "
                + "only.</html>");
        disconnect.setToolTipText("Close the connection. The next Run connects again.");
        host.putClientProperty("JTextField.placeholderText", "localhost");
        database.putClientProperty("JTextField.placeholderText", "database");
        user.putClientProperty("JTextField.placeholderText", "user");
        password.setToolTipText("Kept only while connected: never saved, shown or recorded");
        query.getAccessibleContext().setAccessibleName("SQL query");
        query.setLineWrap(true);
        query.setWrapStyleWord(true);
        run.setToolTipText("Run the statement (Ctrl+Enter)");
        stop.setToolTipText("Ask the database to stop the statement");
        copy.setToolTipText("Copy the rows shown, as tab-separated text");
        clear.setToolTipText("Clear the results. The SQL text stays as it is.");
        clear.getAccessibleContext().setAccessibleName("Clear results");
        connection.setEnabled(false);

        JPanel first = row();
        first.add(new JLabel("Database"));
        first.add(kind);
        first.add(reset);
        first.add(Box.createHorizontalStrut(12));
        first.add(allowChanges);
        first.add(disconnect);
        serverRow.add(new JLabel("Host"));
        serverRow.add(host);
        serverRow.add(new JLabel("Port"));
        serverRow.add(port);
        serverRow.add(new JLabel("Database"));
        serverRow.add(database);
        serverRow.add(new JLabel("User"));
        serverRow.add(user);
        serverRow.add(new JLabel("Password"));
        serverRow.add(password);
        JPanel third = row();
        third.add(new JLabel("Example"));
        third.add(examples);
        third.add(Box.createHorizontalStrut(12));
        third.add(connection);
        JPanel top = new JPanel();
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        for (JPanel p : List.of(first, serverRow, third)) {
            p.setAlignmentX(LEFT_ALIGNMENT);
            top.add(p);
            top.add(Box.createVerticalStrut(4));
        }
        add(top, BorderLayout.NORTH);

        JPanel buttons = row();
        buttons.add(run);
        buttons.add(stop);
        JPanel queryBox = new JPanel(new BorderLayout(0, 4));
        queryBox.add(new JScrollPane(query), BorderLayout.CENTER);
        JPanel under = new JPanel(new BorderLayout(8, 0));
        under.add(buttons, BorderLayout.WEST);
        under.add(message, BorderLayout.CENTER);
        queryBox.add(under, BorderLayout.SOUTH);

        table.setEmptyText("Run a query to see its rows here.");
        // Until there are columns the table fills its space, or it would be no width at all and its empty text
        // wouldn't show; with a result, each column keeps its own width and the table scrolls sideways.
        table.setAutoResizeMode(javax.swing.JTable.AUTO_RESIZE_SUBSEQUENT_COLUMNS);
        JPanel resultBox = new JPanel(new BorderLayout(0, 4));
        JPanel resultTop = new JPanel(new BorderLayout(8, 0));
        summary.setFont(summary.getFont().deriveFont(Font.BOLD));
        resultTop.add(summary, BorderLayout.CENTER);
        JPanel resultButtons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        resultButtons.add(copy);
        resultButtons.add(clear);
        resultTop.add(resultButtons, BorderLayout.EAST);
        resultBox.add(resultTop, BorderLayout.NORTH);
        resultBox.add(new JScrollPane(table), BorderLayout.CENTER);
        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, queryBox, resultBox);
        split.setResizeWeight(0.3);
        split.setBorder(BorderFactory.createEmptyBorder());
        add(split, BorderLayout.CENTER);

        load();
        kind.addActionListener(e -> kindChanged());
        examples.addActionListener(e -> {
            if (!loading && examples.getSelectedItem() instanceof SampleDatabase.Example ex) {
                query.setText(ex.sql());
                query.setCaretPosition(0);
            }
        });
        allowChanges.addActionListener(e -> allowChangesChanged());
        disconnect.addActionListener(e -> disconnect());
        reset.addActionListener(e -> askToReset());
        run.addActionListener(e -> run());
        stop.addActionListener(e -> stop());
        copy.addActionListener(e -> copyRows());
        clear.addActionListener(e -> clear());
        query.getInputMap().put(javax.swing.KeyStroke.getKeyStroke("ctrl ENTER"), "run");
        query.getActionMap().put("run", new javax.swing.AbstractAction() {
            @Serial
            private static final long serialVersionUID = 1L;

            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                run();
            }
        });
        for (JTextComponent t : List.of(host, port, database, user, password, query)) {
            t.getDocument().addDocumentListener(new DocumentListener() {
                @Override
                public void insertUpdate(DocumentEvent e) {
                    view.updateUnderTheHood();
                }

                @Override
                public void removeUpdate(DocumentEvent e) {
                    view.updateUnderTheHood();
                }

                @Override
                public void changedUpdate(DocumentEvent e) {
                    view.updateUnderTheHood();
                }
            });
        }
        busy(false);
    }

    private static JPanel row() {
        return new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
    }

    void applyIcons() {
        run.setIcon(SwingIcons.small("run", 16).orElse(null));
        stop.setIcon(SwingIcons.small("stop", 16).orElse(null));
        reset.setIcon(SwingIcons.small("refresh", 16).orElse(null));
        copy.setIcon(SwingIcons.small("copy", 16).orElse(null));
        clear.setIcon(SwingIcons.small("clear", 16).orElse(null));
        disconnect.setIcon(SwingIcons.small("close", 16).orElse(null));
    }

    private Preferences prefs() {
        return view.context.preferences();
    }

    private void load() {
        loading = true;
        DatabaseKind k;
        try {
            k = DatabaseKind.valueOf(prefs().get(KIND, DatabaseKind.SQLITE.name()));
        } catch (IllegalArgumentException e) {
            k = DatabaseKind.SQLITE;
        }
        kind.setSelectedItem(k);
        host.setText(prefs().get(HOST, "localhost"));
        port.setText(prefs().get(PORT, k.isServer() ? String.valueOf(k.defaultPort()) : ""));
        database.setText(prefs().get(DATABASE, ""));
        user.setText(prefs().get(USER, ""));
        examples.setSelectedIndex(0);
        query.setText(SampleDatabase.EXAMPLES.get(0).sql());
        allowChanges.setSelected(false);   // never remembered as on
        loading = false;
        showKind();
    }

    private void save() {
        DatabaseKind k = kind();
        prefs().put(KIND, k.name());
        if (k.isServer()) {
            prefs().put(HOST, host.getText().strip());
            prefs().put(PORT, port.getText().strip());
            prefs().put(DATABASE, database.getText().strip());
            prefs().put(USER, user.getText().strip());
        }
    }

    DatabaseKind kind() {
        return (DatabaseKind) kind.getSelectedItem();
    }

    private void kindChanged() {
        if (loading) {
            return;
        }
        DatabaseKind k = kind();
        if (k.isServer()) {
            String typed = port.getText().strip();
            boolean usual = typed.isEmpty() || Arrays.stream(DatabaseKind.values())
                    .anyMatch(d -> String.valueOf(d.defaultPort()).equals(typed));
            if (usual) {
                port.setText(String.valueOf(k.defaultPort()));
            }
        }
        disconnect();
        showKind();
    }

    private void showKind() {
        boolean server = kind().isServer();
        serverRow.setVisible(server);
        reset.setVisible(!server);
        examples.setToolTipText(server ? "Examples for the sample bookshop: they work on a database with the same "
                + "tables" : "Example queries for the sample bookshop");
        view.updateUnderTheHood();
        revalidate();
    }

    DbTarget target() {
        DatabaseKind k = kind();
        if (!k.isServer()) {
            return DbTarget.sqlite(sampleFile);
        }
        int p;
        try {
            p = Integer.parseInt(port.getText().strip());
        } catch (NumberFormatException e) {
            p = 0;
        }
        return DbTarget.server(k, host.getText(), p, database.getText(), user.getText());
    }

    private void allowChangesChanged() {
        if (allowChanges.isSelected()) {
            ConnectorsDemoView.say(message, ConnectorsDemoView.WARN, "Changes are allowed for now: statements run "
                    + "as typed, and can change or delete data. Turn it off to go back to read-only. It's off again "
                    + "next time.");
        } else {
            ConnectorsDemoView.say(message, null, "Read-only again.");
        }
        view.updateUnderTheHood();
    }

    // ---- running ---------------------------------------------------------------------------------

    void run() {
        if (isBusy()) {
            return;
        }
        DbTarget t = target();
        char[] pw = password.getPassword();
        boolean allow = allowChanges.isSelected();
        String sql = query.getText();
        save();
        ConnectorsDemoView.say(message, null, t.kind().isServer() && view.sqlDesk.connectedTo().isEmpty()
                ? "Connecting to " + t.describe() + "…" : "Running…");
        busy(true);
        worker = new SwingWorker<QueryResult, Void>() {
            @Override
            protected QueryResult doInBackground() throws Exception {
                return view.sqlDesk.run(t, pw, allow, sql);
            }

            @Override
            protected void done() {
                Arrays.fill(pw, '\0');
                try {
                    show(get());
                } catch (ExecutionException e) {
                    problem(e.getCause());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                } catch (java.util.concurrent.CancellationException e) {
                    ConnectorsDemoView.say(message, ConnectorsDemoView.WARN, "Stopped.");
                }
                busy(false);
            }
        };
        worker.execute();
    }

    private void show(QueryResult r) {
        last = r;
        table.setAutoResizeMode(r.columns().isEmpty() ? javax.swing.JTable.AUTO_RESIZE_SUBSEQUENT_COLUMNS
                : javax.swing.JTable.AUTO_RESIZE_OFF);
        results.setDataVector(r.rows().stream().map(row -> row.toArray()).toArray(Object[][]::new),
                r.columns().toArray());
        summary.setText(r.summary());
        summary.setForeground(r.limitReached() ? ConnectorsDemoView.WARN : new JLabel().getForeground());
        ConnectorsDemoView.say(message, ConnectorsDemoView.GOOD, r.updateCount() >= 0 ? "Done: " + r.summary()
                : "Done.");
        for (int c = 0; c < table.getColumnCount(); c++) {
            table.getColumnModel().getColumn(c).setPreferredWidth(Math.min(320,
                    Math.max(70, 9 * longest(r, c))));
        }
    }

    private static int longest(QueryResult r, int column) {
        int n = r.columns().get(column).length();
        for (List<String> row : r.rows()) {
            n = Math.max(n, Math.min(row.get(column).length(), 40));
        }
        return n;
    }

    private void problem(Throwable t) {
        if (t instanceof SqlProblem p) {
            ConnectorsDemoView.say(message, switch (p.kind()) {
                case REFUSED, STOPPED -> ConnectorsDemoView.WARN;
                case CONNECT, QUERY -> ConnectorsDemoView.BAD;
            }, p.getMessage());
        } else {
            ConnectorsDemoView.say(message, ConnectorsDemoView.BAD, "That didn't work: "
                    + (t.getMessage() == null ? t.getClass().getSimpleName() : t.getMessage()));
        }
    }

    void stop() {
        if (isBusy()) {
            view.sqlDesk.stop();
        }
    }

    private void disconnect() {
        if (!isBusy()) {
            view.sqlDesk.disconnect();
            busy(false);
        }
    }

    private void busy(boolean on) {
        busy = on;
        run.setEnabled(!on);
        stop.setEnabled(on);
        kind.setEnabled(!on);
        reset.setEnabled(!on);
        allowChanges.setEnabled(!on);
        copy.setEnabled(!on && last != null && !last.rows().isEmpty());
        clear.setEnabled(!on);
        disconnect.setEnabled(!on && view.sqlDesk.connectedTo().isPresent());
        connection.setText(view.sqlDesk.connectedTo().map(c -> "Connected to " + c
                + (allowChanges.isSelected() ? ", changes allowed." : ", read-only.")).orElse("Not connected."));
        view.updateUnderTheHood();
    }

    /** Busy until the result is on the screen, which is after the worker itself is done. */
    boolean isBusy() {
        return busy;
    }

    void askToReset() {
        if (isBusy() || kind().isServer()) {
            return;
        }
        int answer = JOptionPane.showConfirmDialog(this, "Make the sample database again, as it was at first?\n"
                + "Any changes you made to it are lost.", "Reset sample database", JOptionPane.OK_CANCEL_OPTION,
                JOptionPane.QUESTION_MESSAGE);
        if (answer == JOptionPane.OK_OPTION) {
            resetSample();
        }
    }

    /** Makes the sample database again, without asking. */
    void resetSample() {
        busy(true);
        worker = new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() throws Exception {
                view.sqlDesk.disconnect();
                SampleDatabase.reset(sampleFile);
                return null;
            }

            @Override
            protected void done() {
                try {
                    get();
                    view.context.audit(ConnectorsDemoInfo.RESET_ACTION, Map.of("file",
                            sampleFile.toAbsolutePath().toString(), "outcome", "made again"));
                    ConnectorsDemoView.say(message, ConnectorsDemoView.GOOD, "The sample database was made again, "
                            + "as it was at first.");
                    view.toast(DToast::success, "The sample database was made again.");
                } catch (ExecutionException e) {
                    ConnectorsDemoView.say(message, ConnectorsDemoView.BAD, "Couldn't make the sample database "
                            + "again: " + e.getCause().getMessage());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                busy(false);
            }
        };
        worker.execute();
    }

    /**
     * Empties the results: the table, the summary and the message, and forgets the last result. The SQL text, the
     * database and its details, the connection and "Allow changes" stay as they are. Nothing is recorded.
     */
    void clear() {
        if (isBusy()) {
            return;
        }
        last = null;
        results.setDataVector(new Object[0][], new Object[0]);
        table.setAutoResizeMode(javax.swing.JTable.AUTO_RESIZE_SUBSEQUENT_COLUMNS);
        summary.setText(" ");
        summary.setForeground(new JLabel().getForeground());
        ConnectorsDemoView.say(message, null, "");
        busy(false);
        query.requestFocusInWindow();
    }

    private void copyRows() {
        if (last == null) {
            return;
        }
        StringBuilder b = new StringBuilder(String.join("\t", last.columns())).append('\n');
        last.rows().forEach(r -> b.append(String.join("\t", r)).append('\n'));
        char[] pw = password.getPassword();
        String text = Secrets.scrub(b.toString(), pw);
        Arrays.fill(pw, '\0');
        Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(text), null);
        view.toast(DToast::info, "Copied " + last.rows().size() + " rows.");
    }

    // ---- under the hood --------------------------------------------------------------------------

    String caption() {
        return ConnectorsReport.SQL_CAPTION;
    }

    String commandLine() {
        char[] pw = password.getPassword();
        try {
            return Secrets.scrub(ConnectorsReport.oneLine(query.getText()), pw);
        } finally {
            Arrays.fill(pw, '\0');
        }
    }

    String underTheHood() {
        return ConnectorsReport.connection(target(), password.getPassword().length > 0, allowChanges.isSelected());
    }

    void focusFirst() {
        query.requestFocusInWindow();
    }

    void dispose() {
        stop();
    }

    // ---- for tests -------------------------------------------------------------------------------

    void setKind(DatabaseKind k) {
        kind.setSelectedItem(k);
    }

    void setServer(String h, String p, String db, String u, String pw) {
        host.setText(h);
        port.setText(p);
        database.setText(db);
        user.setText(u);
        password.setText(pw);
    }

    void setQuery(String sql) {
        query.setText(sql);
    }

    void setAllowChanges(boolean on) {
        if (allowChanges.isSelected() != on) {
            allowChanges.doClick();
        }
    }

    boolean allowsChanges() {
        return allowChanges.isSelected();
    }

    String message() {
        return message.getText();
    }

    String summary() {
        return summary.getText();
    }

    int rowCount() {
        return results.getRowCount();
    }

    int columnCount() {
        return results.getColumnCount();
    }

    String query() {
        return query.getText();
    }

    boolean canCopy() {
        return copy.isEnabled();
    }

    boolean canClear() {
        return clear.isEnabled();
    }

    /** Whether the empty table fills its space, so its "Run a query…" text can show. */
    boolean emptyTableFillsItsSpace() {
        return results.getRowCount() == 0 && table.getScrollableTracksViewportWidth();
    }

    JButton clearButton() {
        return clear;
    }

    boolean queryHasFocus() {
        return query.isFocusOwner();
    }

    Object cell(int row, int column) {
        return results.getValueAt(row, column);
    }

    String connectionText() {
        return connection.getText();
    }
}
