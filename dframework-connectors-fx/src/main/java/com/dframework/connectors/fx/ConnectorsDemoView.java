package com.dframework.connectors.fx;

import java.nio.file.Path;
import java.util.function.BiFunction;

import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.SplitPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextArea;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import com.dframework.connectors.ApiDesk;
import com.dframework.connectors.ConnectorsDemoInfo;
import com.dframework.connectors.SqlDesk;
import com.dframework.fx.FxIcons;
import com.dframework.fx.exec.FxCommandPane;
import com.dframework.fx.layout.DCollapsiblePane;
import com.dframework.fx.layout.Splits;
import com.dframework.fx.notify.DToast;
import com.dframework.fx.plugin.FxPluginContext;

/**
 * Connectors Demo's user interface for JavaFX. It mirrors the Swing view: two tabs, SQL and REST API, and "Under
 * the hood", which shows how the query connects or the request that's sent (with the password and secret headers
 * hidden), and what was run this session. What it says and records comes from the shared engine, so the two read
 * and audit alike.
 */
final class ConnectorsDemoView extends BorderPane {

    static final String GOOD = "#27AE60";
    static final String WARN = "#D08C00";
    static final String BAD = "#E0443E";

    final FxPluginContext context;
    final SqlDesk sqlDesk;
    final ApiDesk apiDesk;
    private final TabPane tabs = new TabPane();
    final SqlTab sql;
    final RestTab rest;
    private final Tab sqlTab;
    private final Tab restTab;
    private final TextArea details = new TextArea();
    private final FxCommandPane commandPane;
    private final DCollapsiblePane underTheHood;

    ConnectorsDemoView(FxPluginContext context, Path sampleFile) {
        this.context = context;
        sqlDesk = new SqlDesk(context);
        apiDesk = new ApiDesk(context);
        setPadding(new Insets(4, 12, 12, 12));
        commandPane = new FxCommandPane(context.auditLog(), context.plugin().id(), ConnectorsDemoInfo.CONNECT_ACTION,
                ConnectorsDemoInfo.QUERY_ACTION, ConnectorsDemoInfo.REQUEST_ACTION);

        sql = new SqlTab(this, sampleFile);
        rest = new RestTab(this);
        sqlTab = new Tab("SQL", sql);
        restTab = new Tab("REST API", rest);
        tabs.getTabs().addAll(sqlTab, restTab);
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);

        details.setEditable(false);
        details.setPrefRowCount(5);
        details.setMinHeight(50);
        details.setWrapText(true);
        details.setStyle("-fx-font-family: monospace;");
        details.setAccessibleText("How it connects");
        VBox hood = new VBox(4, details, commandPane);
        VBox.setMargin(details, new Insets(0, 0, 0, 14));
        VBox.setVgrow(commandPane, Priority.ALWAYS);
        // In a scroll pane, so in a small window Under the hood takes only its share and scrolls, leaving the
        // query and its rows room.
        ScrollPane hoodScroll = new ScrollPane(hood);
        hoodScroll.setFitToWidth(true);
        hoodScroll.setStyle("-fx-background-color: transparent; -fx-background-insets: 0; -fx-padding: 0;");
        hood.setPadding(new Insets(0, 6, 0, 0));
        underTheHood = new DCollapsiblePane("Under the hood", hoodScroll, true);
        underTheHood.rememberState(context.preferences(), "underTheHood.expanded");
        SplitPane body = Splits.detailsBelow(tabs, underTheHood, 0.3);
        BorderPane.setMargin(body, new Insets(8, 0, 0, 0));
        setCenter(body);

        tabs.getSelectionModel().selectedItemProperty().addListener((o, was, now) -> updateUnderTheHood());
        applyIcons();
        FxIcons.onChange(this::applyIcons);
        updateUnderTheHood();
    }

    private void applyIcons() {
        sqlTab.setGraphic(icon("database"));
        restTab.setGraphic(icon("network"));
        sql.applyIcons();
        rest.applyIcons();
    }

    static Node icon(String id) {
        return FxIcons.view(FxIcons.small(id, 16), 16);
    }

    void updateUnderTheHood() {
        if (sql == null || rest == null) {
            return;   // still being built
        }
        if (tabs.getSelectionModel().getSelectedItem() == restTab) {
            commandPane.setCaption(rest.caption());
            commandPane.setCommand(rest.commandLine());
            details.setText(rest.underTheHood());
        } else {
            commandPane.setCaption(sql.caption());
            commandPane.setCommand(sql.commandLine());
            details.setText(sql.underTheHood());
        }
    }

    String underTheHoodText() {
        return details.getText() + "\n" + commandPane.getCommand();
    }

    int historySize() {
        return commandPane.getHistoryTable().getItems().size();
    }

    void selectTab(int index) {
        tabs.getSelectionModel().select(index);
    }

    int selectedTab() {
        return tabs.getSelectionModel().getSelectedIndex();
    }

    /** Shows a toast, if the view is in a window (it isn't in some tests). */
    void toast(BiFunction<Node, String, DToast> kind, String message) {
        if (getScene() != null && getScene().getWindow() != null && getScene().getWindow().isShowing()) {
            kind.apply(this, message);
        }
    }

    static void background(Task<?> task, String name) {
        Thread thread = new Thread(task, name);
        thread.setDaemon(true);
        thread.start();
    }

    /** A sentence that wraps: for results and notes. */
    static Label sentence() {
        Label l = new Label();
        l.setWrapText(true);
        l.setMaxWidth(Double.MAX_VALUE);
        l.setMinHeight(Region.USE_PREF_SIZE);
        show(l, false);
        return l;
    }

    /** Shows a sentence in its colour (null for the usual one), hiding it while there's nothing to say. */
    static void say(Label l, String colour, String text) {
        l.setStyle(colour == null ? "" : "-fx-text-fill: " + colour + ";");
        l.setText(text);
        show(l, !text.isBlank());
    }

    static void show(Node n, boolean shown) {
        n.setVisible(shown);
        n.setManaged(shown);
    }

    /** Text for typing code or JSON. */
    static TextArea code(int rows) {
        TextArea t = new TextArea();
        t.setPrefRowCount(rows);
        t.setStyle("-fx-font-family: monospace;");
        return t;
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
        if (tabs.getSelectionModel().getSelectedItem() == restTab) {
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
        sql.stop();
        sqlDesk.close();
        apiDesk.close();
        commandPane.dispose();
    }
}
