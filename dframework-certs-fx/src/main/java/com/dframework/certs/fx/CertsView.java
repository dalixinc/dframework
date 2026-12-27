package com.dframework.certs.fx;

import java.time.Clock;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.Function;

import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.Label;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.SplitPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.Tooltip;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import com.dframework.certs.CertInfo;
import com.dframework.certs.CertInspector;
import com.dframework.certs.CertTarget;
import com.dframework.certs.CertsAsk;
import com.dframework.certs.CertsExplainPrompt;
import com.dframework.certs.CertsInfo;
import com.dframework.certs.CertsReport;
import com.dframework.fx.FxIcons;
import com.dframework.fx.ai.FxExplainPane;
import com.dframework.fx.exec.FxCommandPane;
import com.dframework.fx.field.DTextField;
import com.dframework.fx.layout.DCollapsiblePane;
import com.dframework.fx.layout.Splits;
import com.dframework.fx.notify.DToast;
import com.dframework.fx.plugin.FxPluginContext;
import com.dframework.fx.table.DTableView;

/**
 * The Certificate Inspector user interface for JavaFX. It mirrors the Swing
 * view; what it says and records comes from {@link CertsReport}, so the two
 * read and audit alike.
 */
final class CertsView extends BorderPane {

    private static final String GOOD = "#27AE60";
    private static final String WARN = "#D08C00";
    private static final String BAD = "#E0443E";

    private final FxPluginContext context;
    private final CertInspector engine;
    private final ZoneId zone;

    private final DTextField address = new DTextField();
    private final Button inspect = new Button("Inspect");
    private final Button stop = new Button("Stop");
    private final MenuButton explain = new MenuButton("Explain with AI");
    private final Button copyPem = new Button("Copy certificate");
    private final Label status = new Label(" ");
    private final Label connection = new Label(" ");

    private final DTableView<CertInfo> chainTable = new DTableView<>();
    private final DTableView<Map.Entry<String, String>> detailTable = new DTableView<>();
    private final TabPane tabs = new TabPane();
    private final Tab chainTab;
    private final FxExplainPane explainPane;
    private final Tab explainTab;
    private final FxCommandPane commandPane;
    private final DCollapsiblePane underTheHood;

    private Task<CertInspector.Inspection> running;
    private CertInspector.Inspection last;

    CertsView(FxPluginContext context, CertInspector engine, Clock clock) {
        this.context = context;
        this.engine = engine;
        this.zone = clock.getZone();
        this.explainPane = context.ai()
                .map(ai -> new FxExplainPane(ai, context.auditLog(), context.plugin().id(), context.preferences()))
                .orElse(null);
        this.commandPane = new FxCommandPane(context.auditLog(), context.plugin().id(), CertsInfo.INSPECT_ACTION);
        commandPane.setCaption(CertsReport.CAPTION);
        setPadding(new Insets(4, 12, 12, 12));

        address.setInputFilter(CertTarget.filter());
        address.setValidator(CertTarget.validator());
        address.setPromptText("example.com, example.com:8443 or a URL");
        address.setTooltip(new Tooltip("The server to inspect. A URL works too; the port is 443 unless you give one."));
        inspect.setTooltip(new Tooltip("Connect and read the certificate chain (Enter)"));
        copyPem.setTooltip(new Tooltip("Copy the selected certificate in PEM form"));
        explain.setVisible(explainPane != null);
        explain.setManaged(explainPane != null);
        if (explainPane != null) {
            explain.setTooltip(new Tooltip("Have " + context.ai().orElseThrow().name()
                    + " explain the chain, find what's wrong, or say how to renew it"));
            for (CertsAsk ask : CertsAsk.values()) {
                MenuItem item = new MenuItem(ask.title());
                item.setOnAction(e -> ask(ask));
                explain.getItems().add(item);
            }
        }
        Label label = new Label("Server");
        label.setMinWidth(Region.USE_PREF_SIZE);
        for (ButtonBase b : List.<ButtonBase>of(inspect, stop, explain)) {
            b.setMinWidth(Region.USE_PREF_SIZE);
        }
        HBox form = new HBox(8, label, address, inspect, stop, explain);
        form.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(address, Priority.ALWAYS);
        status.setWrapText(true);
        setTop(new VBox(6, form, status));

        chainTab = new Tab("Chain", chainView());
        tabs.getTabs().add(chainTab);
        if (explainPane != null) {
            explainTab = new Tab("AI explanation", explainPane);
            tabs.getTabs().add(explainTab);
            explainPane.runningProperty().addListener((o, was, now) -> updateButtons());
        } else {
            explainTab = null;
        }
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);

        underTheHood = new DCollapsiblePane("Under the hood", commandPane, true);
        underTheHood.rememberState(context.preferences(), "underTheHood.expanded");
        SplitPane body = Splits.detailsBelow(tabs, underTheHood, 0.3);
        BorderPane.setMargin(body, new Insets(8, 0, 0, 0));
        setCenter(body);

        address.setText(CertsReport.restore(context.preferences()));
        wireUp();
        applyIcons();
        FxIcons.onChange(this::applyIcons);
        setStatus(CertsReport.IDLE);
        updatePreview();
        updateButtons();
    }

    private Node chainView() {
        chainTable.getColumns().add(column("Role", c -> last == null ? "" : CertsReport.role(last, c), 150));
        chainTable.getColumns().add(column("Issued to", CertInfo::subjectName, 190));
        chainTable.getColumns().add(column("Issued by", CertInfo::issuerName, 190));
        TableColumn<CertInfo, String> expires = column("Expires",
                c -> last == null ? "" : CertsReport.expiry(c, last.at()), 130);
        expires.setCellFactory(col -> new ExpiryCell());
        chainTable.getColumns().add(expires);
        chainTable.getColumns().add(column("Key", CertInfo::key, 70));
        chainTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_LAST_COLUMN);
        chainTable.getSelectionModel().setSelectionMode(SelectionMode.SINGLE);
        chainTable.setEmptyText("No chain yet. Type a server and press Inspect.");

        TableColumn<Map.Entry<String, String>, String> field = DTableView.column("Field", Map.Entry::getKey);
        field.setPrefWidth(120);
        TableColumn<Map.Entry<String, String>, String> value = DTableView.column("Value", Map.Entry::getValue);
        value.setPrefWidth(600);
        detailTable.getColumns().add(field);
        detailTable.getColumns().add(value);
        detailTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_LAST_COLUMN);
        detailTable.setEmptyText("Choose a certificate to see its details.");

        // The chain gets room for four certificates, a typical path to the root; the details take the rest.
        // Rows are a fixed height, and the header's room allows for themes with tall headers (Cupertino).
        chainTable.setFixedCellSize(28);
        chainTable.setPrefHeight(28 * 4 + 46);
        detailTable.setFixedCellSize(28);
        // Short of room (a small window with "Under the hood" open), it gives up rows down to
        // two, sharing the squeeze with the details rather than leaving them one row.
        chainTable.setMinHeight(28 * 2 + 46);
        chainTable.setMaxHeight(Region.USE_PREF_SIZE);
        detailTable.setMinHeight(28 * 2 + 46);
        detailTable.setPrefHeight(28 * 2 + 46);   // it grows into whatever's left; asking for more squeezed the chain
        Region gap = new Region();
        HBox.setHgrow(gap, Priority.ALWAYS);
        copyPem.setMinWidth(Region.USE_PREF_SIZE);
        HBox bottom = new HBox(8, connection, gap, copyPem);
        bottom.setAlignment(Pos.CENTER_LEFT);
        VBox tab = new VBox(6, chainTable, detailTable, bottom);
        VBox.setVgrow(detailTable, Priority.ALWAYS);
        tab.setPadding(new Insets(6, 0, 0, 0));
        return tab;
    }

    private static <V> TableColumn<CertInfo, V> column(String title, Function<CertInfo, V> value, double width) {
        TableColumn<CertInfo, V> column = DTableView.column(title, value);
        column.setPrefWidth(width);
        return column;
    }

    private void wireUp() {
        address.textProperty().addListener(o -> updatePreview());
        address.setOnAction(e -> inspect());
        inspect.setOnAction(e -> inspect());
        stop.setOnAction(e -> stop());
        copyPem.setOnAction(e -> copyCertificate());
        chainTable.getSelectionModel().selectedItemProperty().addListener((o, was, now) -> showSelected());
    }

    private void applyIcons() {
        inspect.setGraphic(FxIcons.view(FxIcons.small("search", 16), 16));
        stop.setGraphic(FxIcons.view(FxIcons.small("stop", 16), 16));
        explain.setGraphic(FxIcons.view(FxIcons.small("ai-explanation", 16), 16));
        copyPem.setGraphic(FxIcons.view(FxIcons.small("copy", 16), 16));
        chainTab.setGraphic(FxIcons.view(FxIcons.small("lock", 16), 16));
        if (explainTab != null) {
            explainTab.setGraphic(FxIcons.view(FxIcons.small("ai-explanation", 16), 16));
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
        if (running != null) {
            return;
        }
        if (!address.validateInput()) {
            address.requestFocus();
            return;
        }
        CertTarget target = CertTarget.parse(address.getText()).orElseThrow();
        CertsReport.save(context.preferences(), address.getText());
        commandPane.setCommand(CertsReport.display(target));
        setStatus(new CertsReport.Status(CertsReport.Tone.NEUTRAL, "Connecting to " + target.display() + "…"));
        Task<CertInspector.Inspection> task = new Task<>() {
            @Override
            protected CertInspector.Inspection call() {
                return engine.inspect(target);
            }
        };
        task.setOnSucceeded(e -> {
            running = null;
            show(task.getValue());
        });
        task.setOnFailed(e -> {
            running = null;
            setStatus(new CertsReport.Status(CertsReport.Tone.BAD,
                    "Couldn't inspect: " + task.getException().getMessage()));
            updateButtons();
        });
        running = task;
        updateButtons();
        Thread thread = new Thread(task, "dframework-certs");
        thread.setDaemon(true);
        thread.start();
    }

    /** Shows a finished inspection and records it; a seam for tests, which hand it a made-up one. */
    void show(CertInspector.Inspection inspection) {
        last = inspection;
        context.audit(CertsInfo.INSPECT_ACTION, CertsReport.details(inspection));
        CertsReport.Status s = CertsReport.status(inspection, zone);
        setStatus(s);
        connection.setText(inspection.connected() ? CertsReport.connection(inspection) : " ");
        chainTable.getSourceItems().setAll(inspection.path());
        if (inspection.path().isEmpty()) {
            detailTable.getSourceItems().clear();
        } else {
            chainTable.getSelectionModel().select(0);
        }
        chainTable.refresh();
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
    List<MenuItem> asks() {
        return explain.getItems();
    }

    /** Asks the assistant this about the chain shown. */
    void ask(CertsAsk ask) {
        if (explainPane == null || explainPane.isRunning()) {
            return;
        }
        tabs.getSelectionModel().select(explainTab);
        if (last == null || !last.connected()) {
            explainPane.showMessage("Nothing to explain yet: inspect a server first.");
            return;
        }
        explainPane.explain(CertsReport.display(last.target()), CertsExplainPrompt.build(last, ask));
    }

    void copyCertificate() {
        selected().ifPresent(c -> {
            ClipboardContent content = new ClipboardContent();
            content.putString(c.pem());
            Clipboard.getSystemClipboard().setContent(content);
            toast(DToast::info, "Copied " + c.subjectName() + "'s certificate");
        });
    }

    private void showSelected() {
        Optional<CertInfo> c = selected();
        if (c.isPresent() && last != null) {
            detailTable.getSourceItems().setAll(CertsReport.details(last, c.get(), zone));
        } else {
            detailTable.getSourceItems().clear();
        }
        updateButtons();
    }

    Optional<CertInfo> selected() {
        return Optional.ofNullable(chainTable.getSelectionModel().getSelectedItem());
    }

    void select(int index) {
        chainTable.getSelectionModel().select(index);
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

    List<CertInfo> chainRows() {
        return List.copyOf(chainTable.getSourceItems());
    }

    String role(int row) {
        return CertsReport.role(last, chainTable.getSourceItems().get(row));
    }

    List<Map.Entry<String, String>> detailRows() {
        return List.copyOf(detailTable.getSourceItems());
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
        inspect.setDisable(busy);
        address.setDisable(busy);
        stop.setDisable(!busy && !explaining);
        explain.setDisable(busy || explaining || last == null || !last.connected());
        copyPem.setDisable(selected().isEmpty());
    }

    void focusAddress() {
        address.requestFocus();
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
    private void toast(BiFunction<Node, String, DToast> kind, String message) {
        if (getScene() != null && getScene().getWindow() != null && getScene().getWindow().isShowing()) {
            kind.apply(this, message);
        }
    }

    private void setStatus(CertsReport.Status s) {
        status.setStyle(style(s.tone()));
        status.setText(s.text());
    }

    private static String style(CertsReport.Tone tone) {
        return switch (tone) {
            case NEUTRAL -> "";
            case GOOD -> "-fx-text-fill: " + GOOD + ";";
            case WARNING -> "-fx-text-fill: " + WARN + ";";
            case BAD -> "-fx-text-fill: " + BAD + ";";
        };
    }

    /** Colours the Expires cell: red once expired, amber when it's soon. */
    private final class ExpiryCell extends TableCell<CertInfo, String> {
        @Override
        protected void updateItem(String text, boolean empty) {
            super.updateItem(text, empty);
            CertInfo cert = empty || getTableRow() == null ? null : getTableRow().getItem();
            setText(empty ? null : text);
            setStyle(cert == null || last == null ? "" : style(CertsReport.expiryTone(cert, last.at())));
        }
    }
}
