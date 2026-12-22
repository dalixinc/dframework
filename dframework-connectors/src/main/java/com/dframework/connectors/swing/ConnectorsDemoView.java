package com.dframework.connectors.swing;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Font;
import java.io.Serial;
import java.nio.file.Path;
import java.util.function.BiFunction;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;

import com.dframework.connectors.ApiDesk;
import com.dframework.connectors.ConnectorsDemoInfo;
import com.dframework.connectors.SqlDesk;
import com.dframework.swing.exec.DCommandPane;
import com.dframework.swing.notify.DToast;
import com.dframework.swing.panel.DCollapsiblePane;
import com.dframework.swing.plugin.PluginContext;
import com.dframework.swing.util.SwingIcons;

/**
 * Connectors Demo's user interface: two tabs, SQL and REST API, and "Under the hood", which shows how the query
 * connects or the request that's sent (with the password and secret headers hidden), and what was run this session.
 */
final class ConnectorsDemoView extends JPanel {

    @Serial
    private static final long serialVersionUID = 1L;

    static final Color GOOD = new Color(0x27AE60);
    static final Color WARN = new Color(0xD08C00);
    static final Color BAD = new Color(0xE0443E);

    final transient PluginContext context;
    final transient SqlDesk sqlDesk;
    final transient ApiDesk apiDesk;
    private final JTabbedPane tabs = new JTabbedPane();
    final SqlTab sql;
    final RestTab rest;
    private final JTextArea details = new JTextArea(5, 60);
    private final DCommandPane commandPane;
    private final DCollapsiblePane underTheHood;

    ConnectorsDemoView(PluginContext context, Path sampleFile) {
        super(new BorderLayout(0, 6));
        this.context = context;
        sqlDesk = new SqlDesk(context);
        apiDesk = new ApiDesk(context);
        setBorder(BorderFactory.createEmptyBorder(8, 10, 10, 10));
        commandPane = new DCommandPane(context.auditLog(), context.plugin().id(), ConnectorsDemoInfo.CONNECT_ACTION,
                ConnectorsDemoInfo.QUERY_ACTION, ConnectorsDemoInfo.REQUEST_ACTION);

        sql = new SqlTab(this, sampleFile);
        rest = new RestTab(this);
        tabs.addTab("SQL", sql);
        tabs.addTab("REST API", rest);

        details.setEditable(false);
        details.setLineWrap(true);
        details.setFont(new Font(Font.MONOSPACED, Font.PLAIN, details.getFont().getSize()));
        details.getAccessibleContext().setAccessibleName("How it connects");
        details.setBorder(BorderFactory.createEmptyBorder(2, 4, 2, 4));
        JPanel hood = new JPanel(new BorderLayout(0, 4));
        JPanel detailsBox = new JPanel(new BorderLayout());
        detailsBox.setBorder(BorderFactory.createEmptyBorder(4, 18, 0, 4));
        javax.swing.JScrollPane detailsScroll = new javax.swing.JScrollPane(details);
        detailsScroll.setBorder(BorderFactory.createEmptyBorder());
        detailsBox.add(detailsScroll, BorderLayout.CENTER);
        hood.add(detailsBox, BorderLayout.NORTH);
        hood.add(commandPane, BorderLayout.CENTER);
        underTheHood = new DCollapsiblePane("Under the hood", hood);
        underTheHood.rememberState(context.preferences(), "underTheHood.expanded");
        add(DCollapsiblePane.splitBelow(tabs, underTheHood), BorderLayout.CENTER);

        tabs.addChangeListener(e -> updateUnderTheHood());
        applyIcons();
        SwingIcons.onChange(this::applyIcons);
        updateUnderTheHood();
    }

    private void applyIcons() {
        tabs.setIconAt(0, SwingIcons.small("database", 16).orElse(null));
        tabs.setIconAt(1, SwingIcons.small("network", 16).orElse(null));
        sql.applyIcons();
        rest.applyIcons();
    }

    void updateUnderTheHood() {
        if (sql == null || rest == null) {
            return;   // still being built
        }
        if (tabs.getSelectedComponent() == rest) {
            commandPane.setCaption(rest.caption());
            commandPane.setCommand(rest.commandLine());
            details.setText(rest.underTheHood());
        } else {
            commandPane.setCaption(sql.caption());
            commandPane.setCommand(sql.commandLine());
            details.setText(sql.underTheHood());
        }
        details.setCaretPosition(0);
    }

    String underTheHoodText() {
        return details.getText() + "\n" + commandPane.getCommand();
    }

    int historySize() {
        return commandPane.getHistorySize();
    }

    void selectTab(int index) {
        tabs.setSelectedIndex(index);
    }

    int selectedTab() {
        return tabs.getSelectedIndex();
    }

    /** Shows a toast, if the view is in a window (it isn't in some tests). */
    void toast(BiFunction<Component, String, DToast> kind, String message) {
        if (SwingUtilities.getWindowAncestor(this) != null && isShowing()) {
            kind.apply(this, message);
        }
    }

    /** A sentence that wraps to the width it's given, looking like a label: for results and notes. */
    static JTextArea sentence() {
        JTextArea t = new JTextArea();
        t.setEditable(false);
        t.setFocusable(false);
        t.setLineWrap(true);
        t.setWrapStyleWord(true);
        t.setOpaque(false);
        t.setBorder(BorderFactory.createEmptyBorder());
        t.setFont(new JLabel().getFont());
        return t;
    }

    static void say(JTextArea t, Color colour, String text) {
        t.setForeground(colour == null ? new JLabel().getForeground() : colour);
        t.setText(text);
        t.setVisible(!text.isBlank());
    }

    /** Text for typing code or JSON. */
    static JTextArea code(int rows, int columns) {
        JTextArea t = new JTextArea(rows, columns);
        t.setFont(new Font(Font.MONOSPACED, Font.PLAIN, t.getFont().getSize()));
        t.setTabSize(2);
        return t;
    }

    static JComponent quiet(JComponent c) {
        c.setEnabled(false);
        return c;
    }

    // ---- commands ----------------------------------------------------------------------------------

    void runQuery() {
        selectTab(0);
        sql.run();
    }

    void stopQuery() {
        sql.stop();
    }

    void askToResetSample() {
        selectTab(0);
        sql.askToReset();
    }

    void sendRequest() {
        selectTab(1);
        rest.send();
    }

    void startSampleApi() {
        selectTab(1);
        rest.startApi();
    }

    void stopSampleApi() {
        rest.stopApi();
    }

    void toggleUnderTheHood() {
        underTheHood.setExpanded(!underTheHood.isExpanded());
    }

    void focusFirst() {
        if (tabs.getSelectedComponent() == rest) {
            rest.focusFirst();
        } else {
            sql.focusFirst();
        }
    }

    boolean isBusy() {
        return sql.isBusy() || rest.isBusy();
    }

    /** Stops the query, closes the connection, stops the sample API, and detaches from the audit log. */
    void dispose() {
        sql.dispose();
        sqlDesk.close();
        apiDesk.close();
        commandPane.dispose();
    }
}
