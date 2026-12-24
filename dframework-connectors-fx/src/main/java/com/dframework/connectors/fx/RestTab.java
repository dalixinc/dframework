package com.dframework.connectors.fx;

import java.io.IOException;
import java.util.List;

import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.SplitPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import com.dframework.connectors.ConnectorsReport;
import com.dframework.connectors.RestCall;
import com.dframework.connectors.SampleApi;
import com.dframework.connectors.Secrets;
import com.dframework.fx.field.DTextField;
import com.dframework.fx.notify.DToast;

/**
 * The REST API tab for JavaFX: the sample API to start and stop, the request (method, address, headers and body),
 * and what came back.
 */
final class RestTab extends BorderPane {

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
    private final Label apiStatus = new Label(" ");
    private final DTextField apiPort = new DTextField();
    private final Button startApi = new Button("Start sample API");
    private final Button stopApi = new Button("Stop sample API");
    private final ComboBox<Example> examples = new ComboBox<>();
    private final ComboBox<String> method = new ComboBox<>();
    private final DTextField address = new DTextField();
    private final Button send = new Button("Send");
    private final TextArea headers = ConnectorsDemoView.code(4);
    private final TextArea body = ConnectorsDemoView.code(4);
    private final Label message = ConnectorsDemoView.sentence();
    private final Label status = new Label(" ");
    private final Button clearRequest = new Button("Clear request");
    private final Button clear = new Button("Clear response");
    private final Button clearAll = new Button("Clear all");
    private final TextArea responseBody = ConnectorsDemoView.code(10);
    private final TableView<RestCall.Header> responseHeaders = new TableView<>();
    private RestCall.Response last;
    private boolean busy;

    RestTab(ConnectorsDemoView view) {
        this.view = view;
        setPadding(new Insets(8));

        apiPort.setText(String.valueOf(SampleApi.DEFAULT_PORT));
        apiPort.setPrefColumnCount(5);
        apiPort.setTooltip(new Tooltip("The port the sample API listens on, on 127.0.0.1 only"));
        startApi.setTooltip(new Tooltip("Start the sample bookshop API on this computer. Only this computer can reach it."));
        stopApi.setTooltip(new Tooltip("Stop the sample API. It stops by itself when Connectors Demo closes."));
        examples.getItems().setAll(EXAMPLES);
        examples.setPromptText("A request to try");
        examples.setTooltip(new Tooltip("A request to try against the sample API"));
        method.getItems().setAll(RestCall.METHODS);
        method.setValue("GET");
        address.setText(view.context.preferences().get(ADDRESS, RestCall.DEFAULT_ADDRESS));
        address.setAccessibleText("Address");
        send.setTooltip(new Tooltip("Send the request, waiting " + RestCall.TIMEOUT_SECONDS + " seconds at most"));
        headers.setPromptText("Accept: application/json");
        headers.setTooltip(new Tooltip("One header a line, such as Accept: application/json. Authorization, cookies, "
                + "keys and tokens are hidden in Under the hood and never recorded."));
        body.setTooltip(new Tooltip("The body, for POST, PUT or DELETE. JSON unless a Content-Type header says otherwise."));
        responseBody.setEditable(false);
        // The same words as the Swing tab's.
        clearRequest.setTooltip(new Tooltip(ConnectorsReport.CLEAR_REQUEST_TIP));
        clearRequest.setAccessibleText("Clear request");
        clearRequest.setAccessibleHelp(ConnectorsReport.CLEAR_REQUEST_TIP);
        clear.setTooltip(new Tooltip(ConnectorsReport.CLEAR_RESPONSE_TIP));
        clear.setAccessibleText("Clear response");
        clear.setAccessibleHelp(ConnectorsReport.CLEAR_RESPONSE_TIP);
        clearAll.setTooltip(new Tooltip(ConnectorsReport.CLEAR_ALL_TIP));
        clearAll.setAccessibleText("Clear all");
        clearAll.setAccessibleHelp(ConnectorsReport.CLEAR_ALL_TIP);
        for (Button b : List.of(clearRequest, clear, clearAll)) {
            b.setMinWidth(Region.USE_PREF_SIZE);
        }
        status.setStyle("-fx-font-size: 1.3em; -fx-font-weight: bold;");

        for (Button b : List.of(startApi, stopApi, send)) {
            b.setMinWidth(Region.USE_PREF_SIZE);
        }
        responseBody.setMinHeight(90);
        HBox apiRow = row(new Label("Sample API"), apiStatus, new Label("Port"), apiPort, startApi, stopApi);
        // Try on the left; the three Clears on the right, just above Send, where the request row has no room for them.
        Region gap = new Region();
        HBox.setHgrow(gap, Priority.ALWAYS);
        HBox tryRow = row(new Label("Try"), examples, gap, clearRequest, clear, clearAll);
        HBox requestRow = row(method, address, send);
        HBox.setHgrow(address, Priority.ALWAYS);
        VBox top = new VBox(6, apiRow, tryRow, requestRow, message);
        setTop(top);

        TabPane request = new TabPane(new Tab("Headers", headers), new Tab("Body", body));
        request.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        TableColumn<RestCall.Header, String> name = new TableColumn<>("Header");
        name.setCellValueFactory(c -> new ReadOnlyStringWrapper(c.getValue().name()));
        name.setPrefWidth(160);
        TableColumn<RestCall.Header, String> value = new TableColumn<>("Value");
        value.setCellValueFactory(c -> new ReadOnlyStringWrapper(Secrets.headerValue(c.getValue().name(),
                c.getValue().value())));
        value.setPrefWidth(300);
        responseHeaders.getColumns().add(name);
        responseHeaders.getColumns().add(value);
        responseHeaders.setPlaceholder(new Label("The response's headers appear here."));
        TabPane response = new TabPane(new Tab("Body", responseBody), new Tab("Headers", responseHeaders));
        response.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        VBox requestBox = new VBox(4, new Label("Request"), request);
        VBox.setVgrow(request, Priority.ALWAYS);
        VBox responseBox = new VBox(4, status, response);
        VBox.setVgrow(response, Priority.ALWAYS);
        SplitPane split = new SplitPane(requestBox, responseBox);
        split.setDividerPositions(0.35);
        BorderPane.setMargin(split, new Insets(8, 0, 0, 0));
        setCenter(split);

        startApi.setOnAction(e -> startApi());
        stopApi.setOnAction(e -> stopApi());
        examples.valueProperty().addListener((o, was, ex) -> {
            if (ex != null) {
                method.setValue(ex.method());
                address.setText(sampleBase() + ex.path());
                if (!ex.body().isEmpty()) {
                    body.setText(ex.body());
                }
            }
        });
        method.valueProperty().addListener(o -> view.updateUnderTheHood());
        send.setOnAction(e -> send());
        clearRequest.setOnAction(e -> clearRequest());
        clear.setOnAction(e -> clear());
        clearAll.setOnAction(e -> clearAll());
        address.setOnAction(e -> send());
        for (javafx.scene.control.TextInputControl t : List.of(address, headers, body)) {
            t.textProperty().addListener(o -> view.updateUnderTheHood());
        }
        showApi();
        busy(false);
    }

    private static HBox row(javafx.scene.Node... nodes) {
        HBox h = new HBox(6, nodes);
        h.setAlignment(Pos.CENTER_LEFT);
        return h;
    }

    void applyIcons() {
        startApi.setGraphic(ConnectorsDemoView.icon("run"));
        stopApi.setGraphic(ConnectorsDemoView.icon("stop"));
        send.setGraphic(ConnectorsDemoView.icon("upload"));
        clearRequest.setGraphic(ConnectorsDemoView.icon("clear"));
        clear.setGraphic(ConnectorsDemoView.icon("clear"));
        clearAll.setGraphic(ConnectorsDemoView.icon("clear"));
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
        apiStatus.setStyle(running ? "-fx-text-fill: " + ConnectorsDemoView.GOOD + ";" : "");
        startApi.setDisable(running);
        stopApi.setDisable(!running);
        apiPort.setDisable(running);
    }

    // ---- sending ---------------------------------------------------------------------------------

    void send() {
        if (busy) {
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
        Task<RestCall.Response> task = new Task<>() {
            @Override
            protected RestCall.Response call() throws Exception {
                return view.apiDesk.send(call);
            }
        };
        task.setOnSucceeded(e -> {
            show(task.getValue());
            busy(false);
        });
        task.setOnFailed(e -> {
            Throwable t = task.getException();
            ConnectorsDemoView.say(message, ConnectorsDemoView.BAD, t == null ? "That didn't work." : t.getMessage());
            status.setText(" ");
            busy(false);
        });
        ConnectorsDemoView.background(task, "dframework-connectors-request");
    }

    private RestCall call() throws RestCall.Problem {
        return new RestCall(method.getValue(), address.getText() == null ? "" : address.getText(),
                RestCall.parseHeaders(headers.getText() == null ? "" : headers.getText()), body.getText());
    }

    private void show(RestCall.Response r) {
        last = r;
        status.setText(r.summary());
        status.setStyle("-fx-font-size: 1.3em; -fx-font-weight: bold;" + (r.status() < 300
                ? " -fx-text-fill: " + ConnectorsDemoView.GOOD + ";"
                : r.status() < 400 ? "" : " -fx-text-fill: " + ConnectorsDemoView.BAD + ";"));
        responseBody.setText(r.body() + (r.bodyCut() ? "\n\n(Only the first " + RestCall.BODY_LIMIT
                + " characters are shown.)" : ""));
        responseHeaders.getItems().setAll(r.headers());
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
        status.setStyle("-fx-font-size: 1.3em; -fx-font-weight: bold;");
        responseBody.clear();
        responseHeaders.getItems().clear();
        ConnectorsDemoView.say(message, null, "");
        address.requestFocus();
    }

    /**
     * Empties the request's headers and body. The method and the address stay, so the next request can go to the
     * same place, and so does the response. Nothing is recorded.
     */
    void clearRequest() {
        if (isBusy()) {
            return;
        }
        headers.clear();
        body.clear();
        address.requestFocus();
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
        send.setDisable(on);
        for (Button b : List.of(clearRequest, clear, clearAll)) {
            b.setDisable(on);
        }
        view.updateUnderTheHood();
    }

    /** Busy until the result is on the screen. */
    boolean isBusy() {
        return busy;
    }

    // ---- under the hood --------------------------------------------------------------------------

    String caption() {
        return ConnectorsReport.REST_CAPTION;
    }

    String commandLine() {
        return method.getValue() + " " + Secrets.address(address.getText() == null ? "" : address.getText().strip());
    }

    String underTheHood() {
        try {
            return call().underTheHood();
        } catch (RestCall.Problem p) {
            return "(" + p.getMessage() + ")";
        }
    }

    void focusFirst() {
        address.requestFocus();
    }

    // ---- for tests -------------------------------------------------------------------------------

    void setApiPort(int port) {
        apiPort.setText(String.valueOf(port));
    }

    void setRequest(String m, String a, String h, String b) {
        method.setValue(m);
        address.setText(a);
        headers.setText(h);
        body.setText(b);
    }

    void pick(int example) {
        examples.getSelectionModel().select(example);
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
        return responseHeaders.getItems().size();
    }

    String method() {
        return method.getValue();
    }

    String requestHeaders() {
        return headers.getText();
    }

    String requestBody() {
        return body.getText();
    }

    boolean canClear() {
        return !clear.isDisabled() && !clearRequest.isDisabled() && !clearAll.isDisabled();
    }

    /** Whether any of the three Clear buttons can be pressed. */
    boolean canClearAny() {
        return !clear.isDisabled() || !clearRequest.isDisabled() || !clearAll.isDisabled();
    }

    Button clearButton() {
        return clear;
    }

    Button clearRequestButton() {
        return clearRequest;
    }

    Button clearAllButton() {
        return clearAll;
    }

    Button sendButton() {
        return send;
    }

    /** Whether the address is its window's focus owner, whether or not that window is the active one. */
    boolean addressHasFocus() {
        return address.getScene() != null && address.getScene().getFocusOwner() == address;
    }

    String apiStatus() {
        return apiStatus.getText();
    }

    RestCall.Response last() {
        return last;
    }
}
