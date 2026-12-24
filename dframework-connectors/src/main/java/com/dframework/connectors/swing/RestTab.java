package com.dframework.connectors.swing;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Font;
import java.io.IOException;
import java.io.Serial;
import java.util.List;
import java.util.concurrent.ExecutionException;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTextArea;
import javax.swing.SwingWorker;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import javax.swing.text.JTextComponent;

import com.dframework.connectors.ConnectorsReport;
import com.dframework.connectors.RestCall;
import com.dframework.connectors.SampleApi;
import com.dframework.connectors.Secrets;
import com.dframework.swing.field.DTextField;
import com.dframework.swing.notify.DToast;
import com.dframework.swing.table.DTable;
import com.dframework.swing.util.SwingIcons;

/**
 * The REST API tab: the sample API to start and stop, the request (method, address, headers and body), and what
 * came back.
 */
final class RestTab extends JPanel {

    @Serial
    private static final long serialVersionUID = 1L;

    /** Setting: the last address sent to. */
    static final String ADDRESS = "rest.address";

    /** A request to try, against the sample API. */
    record Example(String name, String method, String path, String body) {
        Example(String name, String method, String path) {
            this(name, method, path, "");
        }

        @Override
        public String toString() {
            return name;
        }
    }

    static final List<Example> EXAMPLES = List.of(
            new Example("All books", "GET", "books"),
            new Example("One book", "GET", "books/1"),
            new Example("A book that isn't there (404)", "GET", "books/999"),
            new Example("All authors", "GET", "authors"),
            new Example("Health check", "GET", "health"),
            new Example("A POST it refuses (405)", "POST", "books"),
            new Example("Books in one genre (a query in the address)", "GET", "books?genre=Mystery"),
            new Example("A POST it accepts (201, the body comes back)", "POST", "echo",
                    "{\"title\": \"Emma\", \"author\": \"Jane Austen\", \"year\": 1815}"));

    private final ConnectorsDemoView view;
    private final JLabel apiStatus = new JLabel(" ");
    private final DTextField apiPort = new DTextField(5);
    private final JButton startApi = new JButton("Start sample API");
    private final JButton stopApi = new JButton("Stop sample API");
    private final JComboBox<Example> examples = new JComboBox<>(EXAMPLES.toArray(Example[]::new));
    private final JComboBox<String> method = new JComboBox<>(RestCall.METHODS.toArray(String[]::new));
    private final DTextField address = new DTextField(40);
    private final JButton send = new JButton("Send");
    private final JTextArea headers = ConnectorsDemoView.code(4, 30);
    private final JTextArea body = ConnectorsDemoView.code(4, 30);
    private final JTextArea message = ConnectorsDemoView.sentence();
    private final JLabel status = new JLabel(" ");
    private final JButton clearRequest = new JButton("Clear request");
    private final JButton clear = new JButton("Clear response");
    private final JButton clearAll = new JButton("Clear all");
    private final JTextArea responseBody = ConnectorsDemoView.code(10, 40);
    private final DefaultTableModel responseHeaders = new DefaultTableModel(new Object[] {"Header", "Value"}, 0) {
        @Serial
        private static final long serialVersionUID = 1L;

        @Override
        public boolean isCellEditable(int row, int column) {
            return false;
        }
    };
    private transient SwingWorker<?, ?> worker;
    private boolean busy;
    private transient RestCall.Response last;

    RestTab(ConnectorsDemoView view) {
        super(new BorderLayout(0, 6));
        this.view = view;
        setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));

        apiPort.setText(String.valueOf(SampleApi.DEFAULT_PORT));
        apiPort.setToolTipText("The port the sample API listens on, on 127.0.0.1 only");
        startApi.setToolTipText("Start the sample bookshop API on this computer. Only this computer can reach it.");
        stopApi.setToolTipText("Stop the sample API. It stops by itself when Connectors Demo closes.");
        examples.setToolTipText("A request to try against the sample API");
        method.setToolTipText("The HTTP method");
        address.setText(view.context.preferences().get(ADDRESS, RestCall.DEFAULT_ADDRESS));
        address.getAccessibleContext().setAccessibleName("Address");
        send.setToolTipText("Send the request, waiting " + RestCall.TIMEOUT_SECONDS + " seconds at most");
        headers.setToolTipText("One header a line, such as Accept: application/json. Authorization, cookies, keys "
                + "and tokens are hidden in Under the hood and never recorded.");
        body.setToolTipText("The body, for POST, PUT or DELETE. JSON unless a Content-Type header says otherwise.");
        responseBody.setEditable(false);
        clearRequest.setToolTipText(ConnectorsReport.CLEAR_REQUEST_TIP);
        clearRequest.getAccessibleContext().setAccessibleName("Clear request");
        clearRequest.getAccessibleContext().setAccessibleDescription(ConnectorsReport.CLEAR_REQUEST_TIP);
        clear.setToolTipText(ConnectorsReport.CLEAR_RESPONSE_TIP);
        clear.getAccessibleContext().setAccessibleName("Clear response");
        clear.getAccessibleContext().setAccessibleDescription(ConnectorsReport.CLEAR_RESPONSE_TIP);
        clearAll.setToolTipText(ConnectorsReport.CLEAR_ALL_TIP);
        clearAll.getAccessibleContext().setAccessibleName("Clear all");
        clearAll.getAccessibleContext().setAccessibleDescription(ConnectorsReport.CLEAR_ALL_TIP);
        status.setFont(status.getFont().deriveFont(Font.BOLD, status.getFont().getSize2D() * 1.3f));

        JPanel apiRow = row();
        apiRow.add(new JLabel("Sample API"));
        apiRow.add(apiStatus);
        apiRow.add(Box.createHorizontalStrut(8));
        apiRow.add(new JLabel("Port"));
        apiRow.add(apiPort);
        apiRow.add(startApi);
        apiRow.add(stopApi);
        // Try on the left; the three Clears on the right, just above Send, where the request row has no room for them.
        JPanel tryRow = new JPanel(new BorderLayout(6, 0));
        JPanel tryLeft = row();
        tryLeft.add(new JLabel("Try"));
        tryLeft.add(examples);
        tryRow.add(tryLeft, BorderLayout.WEST);
        JPanel clears = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        clears.setName("clears");
        clears.add(clearRequest);
        clears.add(clear);
        clears.add(clearAll);
        tryRow.add(clears, BorderLayout.EAST);
        JPanel requestRow = new JPanel(new BorderLayout(6, 0));
        requestRow.add(method, BorderLayout.WEST);
        requestRow.add(address, BorderLayout.CENTER);
        requestRow.add(send, BorderLayout.EAST);
        JPanel top = new JPanel();
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        tryRow.setMaximumSize(new java.awt.Dimension(Integer.MAX_VALUE, tryRow.getPreferredSize().height));
        for (JPanel p : List.of(apiRow, tryRow, requestRow)) {
            p.setAlignmentX(LEFT_ALIGNMENT);
            top.add(p);
            top.add(Box.createVerticalStrut(4));
        }
        message.setAlignmentX(LEFT_ALIGNMENT);
        top.add(message);
        add(top, BorderLayout.NORTH);

        JTabbedPane request = new JTabbedPane();
        request.addTab("Headers", new JScrollPane(headers));
        request.addTab("Body", new JScrollPane(body));
        JTabbedPane response = new JTabbedPane();
        response.addTab("Body", new JScrollPane(responseBody));
        DTable headerTable = new DTable(responseHeaders);
        headerTable.setEmptyText("The response's headers appear here.");
        response.addTab("Headers", new JScrollPane(headerTable));
        JPanel responseBox = new JPanel(new BorderLayout(0, 4));
        responseBox.add(status, BorderLayout.NORTH);
        responseBox.add(response, BorderLayout.CENTER);
        JPanel requestBox = new JPanel(new BorderLayout(0, 4));
        requestBox.add(new JLabel("Request"), BorderLayout.NORTH);
        requestBox.add(request, BorderLayout.CENTER);
        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, requestBox, responseBox);
        split.setResizeWeight(0.35);
        split.setBorder(BorderFactory.createEmptyBorder());
        add(split, BorderLayout.CENTER);

        startApi.addActionListener(e -> startApi());
        stopApi.addActionListener(e -> stopApi());
        examples.addActionListener(e -> {
            if (examples.getSelectedItem() instanceof Example ex) {
                method.setSelectedItem(ex.method());
                address.setText(sampleBase() + ex.path());
                if (!ex.body().isEmpty()) {
                    body.setText(ex.body());
                }
            }
        });
        method.addActionListener(e -> view.updateUnderTheHood());
        send.addActionListener(e -> send());
        clearRequest.addActionListener(e -> clearRequest());
        clear.addActionListener(e -> clear());
        clearAll.addActionListener(e -> clearAll());
        address.addActionListener(e -> send());
        for (JTextComponent t : List.of(address, headers, body)) {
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
        showApi();
        busy(false);
    }

    private static JPanel row() {
        return new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
    }

    void applyIcons() {
        startApi.setIcon(SwingIcons.small("run", 16).orElse(null));
        stopApi.setIcon(SwingIcons.small("stop", 16).orElse(null));
        send.setIcon(SwingIcons.small("upload", 16).orElse(null));
        for (JButton b : List.of(clearRequest, clear, clearAll)) {
            b.setIcon(SwingIcons.small("clear", 16).orElse(null));
        }
    }

    private String sampleBase() {
        return view.apiDesk.sampleApi().map(SampleApi::base)
                .orElse("http://127.0.0.1:" + apiPort.getText().strip() + "/api/");
    }

    // ---- the sample API --------------------------------------------------------------------------

    void startApi() {
        int port;
        try {
            port = Integer.parseInt(apiPort.getText().strip());
        } catch (NumberFormatException e) {
            ConnectorsDemoView.say(message, ConnectorsDemoView.BAD, "The port should be a number, such as "
                    + SampleApi.DEFAULT_PORT + ".");
            return;
        }
        try {
            SampleApi api = view.apiDesk.startSampleApi(port);
            ConnectorsDemoView.say(message, ConnectorsDemoView.GOOD, "The sample API is running at " + api.base()
                    + ". Pick a request under Try, or type one, and press Send.");
            if (address.getText().isBlank() || address.getText().equals(RestCall.DEFAULT_ADDRESS)) {
                address.setText(api.base() + "books");
            }
        } catch (IOException e) {
            ConnectorsDemoView.say(message, ConnectorsDemoView.BAD, e.getMessage());
        }
        showApi();
    }

    void stopApi() {
        if (view.apiDesk.sampleApi().isPresent()) {
            view.apiDesk.stopSampleApi();
            ConnectorsDemoView.say(message, null, "The sample API has stopped.");
        }
        showApi();
    }

    private void showApi() {
        boolean running = view.apiDesk.sampleApi().isPresent();
        apiStatus.setText(running ? "running at " + view.apiDesk.sampleApi().get().base() : "not running");
        apiStatus.setForeground(running ? ConnectorsDemoView.GOOD : new JLabel().getForeground());
        startApi.setEnabled(!running);
        stopApi.setEnabled(running);
        apiPort.setEnabled(!running);
    }

    // ---- sending ---------------------------------------------------------------------------------

    void send() {
        if (isBusy()) {
            return;
        }
        RestCall call;
        try {
            call = call();
        } catch (RestCall.Problem p) {
            ConnectorsDemoView.say(message, ConnectorsDemoView.BAD, p.getMessage());
            return;
        }
        view.context.preferences().put(ADDRESS, address.getText().strip());
        ConnectorsDemoView.say(message, null, "Sending…");
        busy(true);
        worker = new SwingWorker<RestCall.Response, Void>() {
            @Override
            protected RestCall.Response doInBackground() throws Exception {
                return view.apiDesk.send(call);
            }

            @Override
            protected void done() {
                try {
                    show(get());
                } catch (ExecutionException e) {
                    ConnectorsDemoView.say(message, ConnectorsDemoView.BAD, e.getCause().getMessage());
                    status.setText(" ");
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
                busy(false);
            }
        };
        worker.execute();
    }

    private RestCall call() throws RestCall.Problem {
        return new RestCall((String) method.getSelectedItem(), address.getText(), RestCall.parseHeaders(headers.getText()),
                body.getText());
    }

    private void show(RestCall.Response r) {
        last = r;
        status.setText(r.summary());
        status.setForeground(r.status() < 300 ? ConnectorsDemoView.GOOD
                : r.status() < 400 ? new JLabel().getForeground() : ConnectorsDemoView.BAD);
        responseBody.setText(r.body() + (r.bodyCut() ? "\n\n(Only the first " + RestCall.BODY_LIMIT
                + " characters are shown.)" : ""));
        responseBody.setCaretPosition(0);
        responseHeaders.setRowCount(0);
        r.headers().forEach(h -> responseHeaders.addRow(new Object[] {h.name(),
                Secrets.headerValue(h.name(), h.value())}));
        ConnectorsDemoView.say(message, null, "");
        view.toast(r.status() < 400 ? DToast::success : DToast::warning, r.summary());
    }

    /**
     * Empties the response: the status line, the body, the headers and the message above the request. The
     * request (method, address, headers and body) and the sample API stay as they are. Nothing is recorded.
     */
    void clear() {
        if (isBusy()) {
            return;
        }
        last = null;
        status.setText(" ");
        status.setForeground(new JLabel().getForeground());
        responseBody.setText("");
        responseHeaders.setRowCount(0);
        ConnectorsDemoView.say(message, null, "");
        address.requestFocusInWindow();
    }

    /**
     * Empties the request's headers and body. The method and the address stay, so the next request can go to the
     * same place, and so does the response. Nothing is recorded.
     */
    void clearRequest() {
        if (isBusy()) {
            return;
        }
        headers.setText("");
        body.setText("");
        address.requestFocusInWindow();
    }

    /** Clear request and Clear response in one: everything but the method, the address and the sample API. */
    void clearAll() {
        if (isBusy()) {
            return;
        }
        clearRequest();
        clear();
    }

    private void busy(boolean on) {
        busy = on;
        send.setEnabled(!on);
        for (JButton b : List.of(clearRequest, clear, clearAll)) {
            b.setEnabled(!on);
        }
        view.updateUnderTheHood();
    }

    /** Busy until the result is on the screen, which is after the worker itself is done. */
    boolean isBusy() {
        return busy;
    }

    // ---- under the hood --------------------------------------------------------------------------

    String caption() {
        return ConnectorsReport.REST_CAPTION;
    }

    String commandLine() {
        return method.getSelectedItem() + " " + Secrets.address(address.getText().strip());
    }

    String underTheHood() {
        try {
            return call().underTheHood();
        } catch (RestCall.Problem p) {
            return "(" + p.getMessage() + ")";
        }
    }

    void focusFirst() {
        address.requestFocusInWindow();
    }

    // ---- for tests -------------------------------------------------------------------------------

    void setApiPort(int port) {
        apiPort.setText(String.valueOf(port));
    }

    void setRequest(String m, String a, String h, String b) {
        method.setSelectedItem(m);
        address.setText(a);
        headers.setText(h);
        body.setText(b);
    }

    void pick(int example) {
        examples.setSelectedIndex(example);
    }

    String address() {
        return address.getText();
    }

    String message() {
        return message.getText();
    }

    String status() {
        return status.getText();
    }

    String responseBody() {
        return responseBody.getText();
    }

    int responseHeaderCount() {
        return responseHeaders.getRowCount();
    }

    String method() {
        return (String) method.getSelectedItem();
    }

    String requestHeaders() {
        return headers.getText();
    }

    String requestBody() {
        return body.getText();
    }

    boolean canClear() {
        return clear.isEnabled() && clearRequest.isEnabled() && clearAll.isEnabled();
    }

    /** Whether any of the three Clear buttons can be pressed. */
    boolean canClearAny() {
        return clear.isEnabled() || clearRequest.isEnabled() || clearAll.isEnabled();
    }

    JButton clearButton() {
        return clear;
    }

    JButton clearRequestButton() {
        return clearRequest;
    }

    JButton clearAllButton() {
        return clearAll;
    }

    JButton sendButton() {
        return send;
    }

    boolean addressHasFocus() {
        return address.isFocusOwner();
    }

    String apiStatus() {
        return apiStatus.getText();
    }

    RestCall.Response last() {
        return last;
    }
}
