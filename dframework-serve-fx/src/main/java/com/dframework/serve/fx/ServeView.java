package com.dframework.serve.fx;

import java.io.File;
import java.io.IOException;
import java.nio.file.Path;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Optional;
import java.util.function.BiFunction;

import javafx.application.Platform;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.SplitPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.Tooltip;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.DirectoryChooser;

import com.dframework.fx.FxIcons;
import com.dframework.fx.ai.FxExplainPane;
import com.dframework.fx.button.DToggleSwitch;
import com.dframework.fx.exec.FxCommandPane;
import com.dframework.fx.field.DTextField;
import com.dframework.fx.layout.DCollapsiblePane;
import com.dframework.fx.layout.Splits;
import com.dframework.fx.notify.DToast;
import com.dframework.fx.plugin.FxPluginContext;
import com.dframework.fx.table.DTablePane;
import com.dframework.fx.table.DTableView;
import com.dframework.serve.Browser;
import com.dframework.serve.DServer;
import com.dframework.serve.ServeCommand;
import com.dframework.serve.ServeExplainPrompt;
import com.dframework.serve.ServeInfo;
import com.dframework.serve.ServeInput;
import com.dframework.serve.ServeOptions;
import com.dframework.serve.ServeReport;
import com.dframework.serve.ServeRequest;

/**
 * The D Server user interface for JavaFX: the form, the requests, and "Under
 * the hood". It mirrors the Swing view; what it says and records comes from
 * {@link ServeReport}, so the two read and audit alike.
 */
final class ServeView extends BorderPane {

    private static final String GOOD = "#27AE60";
    private static final String WARN = "#D08C00";
    private static final String BAD = "#E0443E";
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm:ss")
            .withZone(ZoneId.systemDefault());

    /** Asks a yes-or-no question; a seam, so tests answer without a dialog. */
    @FunctionalInterface
    interface Ask {
        boolean ask(Node owner, String question, String title);
    }

    private final FxPluginContext context;
    Ask ask = (owner, question, title) -> {
        Alert alert = new Alert(Alert.AlertType.WARNING, question, ButtonType.OK, ButtonType.CANCEL);
        alert.setTitle(title);
        alert.setHeaderText(title);
        if (owner.getScene() != null) {
            alert.initOwner(owner.getScene().getWindow());
        }
        return alert.showAndWait().filter(ButtonType.OK::equals).isPresent();
    };

    private final DTextField folder = new DTextField();
    private final Button browse = new Button("Browse…");
    private final DTextField port = new DTextField();
    private final DToggleSwitch network = new DToggleSwitch("Share on my network");
    private final Button start = new Button("Start");
    private final Button stop = new Button("Stop");
    private final Button explain = new Button("Explain with AI");
    private final Button open = new Button("Open in browser");
    private final Button copyAddress = new Button("Copy address");
    private final Label status = new Label(" ");

    private final DTableView<ServeRequest> table = new DTableView<>();
    private final ObservableList<ServeRequest> requests = table.getSourceItems();
    private final TabPane results = new TabPane();
    private final Tab requestsTab;
    private final FxExplainPane explainPane;
    private final Tab explainTab;
    private final FxCommandPane commandPane;
    private final DCollapsiblePane underTheHood;

    private DServer server;
    private String display = "";

    ServeView(FxPluginContext context) {
        this.context = context;
        this.explainPane = context.ai()
                .map(ai -> new FxExplainPane(ai, context.auditLog(), context.plugin().id(), context.preferences()))
                .orElse(null);
        this.commandPane = new FxCommandPane(context.auditLog(), context.plugin().id(), ServeInfo.START_ACTION,
                ServeInfo.STOP_ACTION);
        commandPane.setCaption("The D Server uses the JDK's own file server. This command serves the same folder "
                + "the same way:");
        setPadding(new Insets(4, 12, 12, 12));

        Region gap = new Region();
        HBox.setHgrow(gap, Priority.ALWAYS);
        status.setWrapText(true);
        open.setMinWidth(Region.USE_PREF_SIZE);          // the status line wraps first
        copyAddress.setMinWidth(Region.USE_PREF_SIZE);
        HBox statusRow = new HBox(8, status, gap, open, copyAddress);
        statusRow.setAlignment(Pos.CENTER_LEFT);
        setTop(new VBox(6, form(), statusRow));

        requestsTab = new Tab("Requests", requestsView());
        results.getTabs().add(requestsTab);
        if (explainPane != null) {
            explainTab = new Tab("AI explanation", explainPane);
            results.getTabs().add(explainTab);
            explainPane.runningProperty().addListener((o, was, now) -> updateButtons());
        } else {
            explainTab = null;
        }
        results.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);

        underTheHood = new DCollapsiblePane("Under the hood", commandPane, true);
        underTheHood.rememberState(context.preferences(), "underTheHood.expanded");
        // A split, so the details never squeeze the requests; collapsing gives the room back.
        SplitPane body = Splits.detailsBelow(results, underTheHood, 0.4);
        BorderPane.setMargin(body, new Insets(8, 0, 0, 0));
        setCenter(body);

        restoreSettings();
        wireUp();
        applyIcons();
        FxIcons.onChange(this::applyIcons);
        setStatus(ServeReport.IDLE);
        updatePreview();
        updateButtons();
    }

    // ---- building the form -------------------------------------------------------------

    private GridPane form() {
        folder.setValidator(ServeInput.folderValidator());
        folder.setPromptText("~/my-site");
        folder.setTooltip(new Tooltip("The folder to serve. ~ is your home folder."));
        port.setInputFilter(ServeInput.portFilter());
        port.setValidator(ServeInput.portValidator());
        port.setPrefColumnCount(6);
        network.setTooltip(new Tooltip("Off: only this computer can see it. On: every device on your network can."));
        start.setTooltip(new Tooltip("Start serving the folder (Enter)"));

        GridPane grid = new GridPane();
        grid.setHgap(8);
        grid.setVgap(6);
        ColumnConstraints labels = new ColumnConstraints();
        ColumnConstraints fields = new ColumnConstraints();
        fields.setHgrow(Priority.ALWAYS);
        grid.getColumnConstraints().addAll(labels, fields);

        HBox folderRow = new HBox(8, folder, browse);
        folderRow.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(folder, Priority.ALWAYS);
        grid.add(label("Folder"), 0, 0);
        grid.add(folderRow, 1, 0);

        FlowPane portRow = new FlowPane(12, 6, port, network, start, stop);
        portRow.setAlignment(Pos.CENTER_LEFT);
        if (explainPane != null) {
            explain.setTooltip(new Tooltip("Have " + context.ai().orElseThrow().name()
                    + " explain the requests so far, such as why a page wasn't found"));
            portRow.getChildren().add(explain);
        }
        grid.add(label("Port"), 0, 1);
        grid.add(portRow, 1, 1);
        return grid;
    }

    private static Label label(String text) {
        Label label = new Label(text);
        label.setMinWidth(Region.USE_PREF_SIZE);
        return label;
    }

    private DTablePane<ServeRequest> requestsView() {
        table.getColumns().add(column("Time", r -> CLOCK.format(r.time()), 70));
        table.getColumns().add(column("From", ServeRequest::client, 110));
        table.getColumns().add(column("Method", ServeRequest::method, 70));
        table.getColumns().add(column("Path", ServeRequest::path, 260));
        table.getColumns().add(column("Status", ServeRequest::statusText, 120));
        table.getColumns().add(column("Size", r -> ServeReport.size(r.bytes()), 80));
        table.getColumns().add(column("ms", ServeRequest::durationMs, 60));
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_LAST_COLUMN);
        table.setEmptyText("No requests yet. Press Start, then open the address in a browser.");
        return new DTablePane<>(table, "Filter requests  (try  status:404)");
    }

    private static <V> TableColumn<ServeRequest, V> column(String title, java.util.function.Function<ServeRequest, V> value,
            double width) {
        TableColumn<ServeRequest, V> column = DTableView.column(title, value);
        column.setPrefWidth(width);
        return column;
    }

    private void wireUp() {
        folder.textProperty().addListener(o -> updatePreview());
        port.textProperty().addListener(o -> updatePreview());
        network.selectedProperty().addListener(o -> updatePreview());
        folder.setOnAction(e -> start());
        port.setOnAction(e -> start());
        browse.setOnAction(e -> browse());
        start.setOnAction(e -> start());
        stop.setOnAction(e -> stop());
        explain.setOnAction(e -> explainRequests());
        open.setOnAction(e -> openInBrowser());
        copyAddress.setOnAction(e -> copyAddress());
    }

    private void applyIcons() {
        start.setGraphic(FxIcons.view(FxIcons.small("run", 16), 16));
        stop.setGraphic(FxIcons.view(FxIcons.small("stop", 16), 16));
        browse.setGraphic(FxIcons.view(FxIcons.small("folder", 16), 16));
        explain.setGraphic(FxIcons.view(FxIcons.small("ai-explanation", 16), 16));
        open.setGraphic(FxIcons.view(FxIcons.small("open", 16), 16));
        copyAddress.setGraphic(FxIcons.view(FxIcons.small("copy", 16), 16));
        requestsTab.setGraphic(FxIcons.view(FxIcons.small("logs", 16), 16));
        if (explainTab != null) {
            explainTab.setGraphic(FxIcons.view(FxIcons.small("ai-explanation", 16), 16));
        }
    }

    // ---- behaviour ------------------------------------------------------------------------

    private void browse() {
        DirectoryChooser chooser = new DirectoryChooser();
        chooser.setTitle("Choose the folder to serve");
        if (!folder.getText().isBlank()) {
            try {
                File current = ServeInput.resolve(folder.getText()).toFile();
                if (current.isDirectory()) {
                    chooser.setInitialDirectory(current);
                }
            } catch (RuntimeException ignored) {
                // a half-typed path: start from the default
            }
        }
        File chosen = chooser.showDialog(getScene() == null ? null : getScene().getWindow());
        if (chosen != null) {
            folder.setText(chosen.getAbsolutePath());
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
        if (server == null) {
            commandPane.setCommand(ServeReport.preview(folder.getText().strip(), port.getText(), network.isSelected()));
        }
    }

    /** Starts serving the form's folder, after checking the form and asking about anything risky. */
    void start() {
        if (server != null) {
            return;
        }
        boolean folderOk = folder.validateInput();
        boolean portOk = port.validateInput();
        if (!folderOk || !portOk) {
            (folderOk ? port : folder).requestFocus();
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
            server = DServer.start(options, request -> Platform.runLater(() -> add(request)));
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

    private void add(ServeRequest request) {
        if (requests.size() >= ServeReport.MAX_ROWS) {
            requests.remove(0);
        }
        requests.add(request);
        updateButtons();
    }

    /** Stops serving, if it is; otherwise stops an explanation. */
    void stop() {
        DServer current = server;
        if (current == null) {
            if (explainPane != null) {
                explainPane.cancel();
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
        if (!Browser.open(url)) {
            copyAddress();
            toast(DToast::info, "Couldn't open a browser here, so the address is on the clipboard: " + url);
        }
    }

    void copyAddress() {
        if (server != null) {
            ClipboardContent content = new ClipboardContent();
            content.putString(server.url());
            Clipboard.getSystemClipboard().setContent(content);
            toast(DToast::info, "Copied " + server.url());
        }
    }

    /** Asks the AI assistant to explain the requests so far. */
    void explainRequests() {
        if (explainPane == null || explainPane.isRunning()) {
            return;
        }
        results.getSelectionModel().select(explainTab);
        String command = display.isEmpty() ? commandPane.getCommand() : display;
        try {
            explainPane.explain(command, ServeExplainPrompt.build(command, List.copyOf(requests)));
        } catch (IllegalArgumentException nothingYet) {
            explainPane.showMessage(nothingYet.getMessage());
        }
    }

    boolean canExplain() {
        return explainPane != null;
    }

    boolean isServing() {
        return server != null;
    }

    ObservableList<ServeRequest> requests() {
        return requests;
    }

    private void updateButtons() {
        boolean serving = server != null;
        boolean explaining = explainPane != null && explainPane.isRunning();
        start.setDisable(serving);
        stop.setDisable(!serving && !explaining);
        folder.setDisable(serving);
        browse.setDisable(serving);
        port.setDisable(serving);
        network.setDisable(serving);
        open.setDisable(!serving);
        copyAddress.setDisable(!serving);
        explain.setDisable(requests.isEmpty() || explaining);
    }

    /** Stops serving and detaches from the audit log. */
    void dispose() {
        stop();
        if (explainPane != null) {
            explainPane.cancel();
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
        (server == null ? folder : table).requestFocus();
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
    private void toast(BiFunction<Node, String, DToast> kind, String message) {
        if (getScene() != null && getScene().getWindow() != null) {
            kind.apply(this, message);
        }
    }

    private void setStatus(ServeReport.Status s) {
        status.setStyle(switch (s.tone()) {
            case NEUTRAL -> "";
            case GOOD -> "-fx-text-fill: " + GOOD + ";";
            case WARNING -> "-fx-text-fill: " + WARN + ";";
            case BAD -> "-fx-text-fill: " + BAD + ";";
        });
        status.setText(s.text());
    }

    private void restoreSettings() {
        ServeOptions saved = ServeReport.restore(context.preferences());
        folder.setText(saved.folder());
        port.setText(String.valueOf(saved.port()));
        network.setSelected(saved.network());
    }
}
