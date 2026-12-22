package com.dframework.connectors.fx;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.prefs.Preferences;

import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.concurrent.Task;
import javafx.geometry.Insets;
import javafx.geometry.Orientation;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextArea;
import javafx.scene.control.Tooltip;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import com.dframework.connectors.ConnectorsDemoInfo;
import com.dframework.connectors.ConnectorsReport;
import com.dframework.connectors.DatabaseKind;
import com.dframework.connectors.DbTarget;
import com.dframework.connectors.QueryResult;
import com.dframework.connectors.SampleDatabase;
import com.dframework.connectors.Secrets;
import com.dframework.connectors.SqlProblem;
import com.dframework.fx.field.DTextField;
import com.dframework.fx.notify.DToast;

/**
 * The SQL tab for JavaFX: which database, the query, and its rows. Read-only unless "Allow changes" is on, which it
 * never is when the tab opens. The password is never saved.
 */
final class SqlTab extends BorderPane {

    // Settings, as the Swing tab names them: never the password, and never "Allow changes".
    static final String KIND = "sql.kind";
    static final String HOST = "sql.host";
    static final String PORT = "sql.port";
    static final String DATABASE = "sql.database";
    static final String USER = "sql.user";

    private final ConnectorsDemoView view;
    private final Path sampleFile;
    private final ComboBox<DatabaseKind> kind = new ComboBox<>();
    private final DTextField host = new DTextField();
    private final DTextField port = new DTextField();
    private final DTextField database = new DTextField();
    private final DTextField user = new DTextField();
    private final PasswordField password = new PasswordField();
    private final FlowPane serverRow = new FlowPane(6, 4);
    private final Button reset = new Button("Reset sample database");
    private final ComboBox<SampleDatabase.Example> examples = new ComboBox<>();
    private final CheckBox allowChanges = new CheckBox("Allow changes");
    private final Button disconnect = new Button("Disconnect");
    private final Label connection = new Label("Not connected.");
    private final TextArea query = ConnectorsDemoView.code(3);
    private final Button run = new Button("Run");
    private final Button stop = new Button("Stop");
    private final Button copy = new Button("Copy rows");
    private final Button clear = new Button("Clear");
    private final Label message = ConnectorsDemoView.sentence();
    private final Label summary = new Label(" ");
    private final TableView<List<String>> table = new TableView<>();
    private QueryResult last;
    private boolean busy;
    private boolean loading;

    SqlTab(ConnectorsDemoView view, Path sampleFile) {
        this.view = view;
        this.sampleFile = sampleFile;
        setPadding(new Insets(8));

        kind.getItems().setAll(DatabaseKind.values());
        kind.setTooltip(new Tooltip("Which database to query. SQLite uses a small sample bookshop on this computer."));
        reset.setTooltip(new Tooltip("Make the sample database again, as it was at first"));
        allowChanges.setTooltip(new Tooltip("Off: only statements that read are run (SELECT, WITH, EXPLAIN, read-only "
                + "PRAGMA),\nand the connection itself is read-only. On: statements run as typed, for this session only."));
        disconnect.setTooltip(new Tooltip("Close the connection. The next Run connects again."));
        host.setPromptText("localhost");
        host.setPrefColumnCount(10);
        port.setPrefColumnCount(5);
        database.setPromptText("database");
        database.setPrefColumnCount(9);
        user.setPromptText("user");
        user.setPrefColumnCount(8);
        password.setPrefColumnCount(9);
        password.setTooltip(new Tooltip("Kept only while connected: never saved, shown or recorded"));
        examples.getItems().setAll(SampleDatabase.EXAMPLES);
        query.setWrapText(true);
        query.setAccessibleText("SQL query");
        run.setTooltip(new Tooltip("Run the statement (Ctrl+Enter)"));
        stop.setTooltip(new Tooltip("Ask the database to stop the statement"));
        copy.setTooltip(new Tooltip("Copy the rows shown, as tab-separated text"));
        clear.setTooltip(new Tooltip("Clear the results. The SQL text stays as it is."));
        clear.setAccessibleText("Clear results");
        connection.setDisable(true);

        HBox first = row(new Label("Database"), kind, reset, gap(), allowChanges, disconnect);
        serverRow.getChildren().addAll(new Label("Host"), host, new Label("Port"), port, new Label("Database"),
                database, new Label("User"), user, new Label("Password"), password);
        serverRow.setAlignment(Pos.CENTER_LEFT);
        HBox third = row(new Label("Example"), examples, gap(), connection);
        VBox top = new VBox(6, first, serverRow, third);
        setTop(top);

        for (Button b : List.of(run, stop, copy, clear, reset, disconnect)) {
            b.setMinWidth(Region.USE_PREF_SIZE);
        }
        query.setMinHeight(56);
        table.setMinHeight(110);
        table.setFixedCellSize(26);
        HBox buttons = row(run, stop);
        buttons.setMinWidth(Region.USE_PREF_SIZE);
        HBox under = new HBox(8, buttons, message);
        under.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(message, Priority.ALWAYS);
        VBox queryBox = new VBox(4, query, under);
        VBox.setVgrow(query, Priority.ALWAYS);

        table.setPlaceholder(new Label("Run a query to see its rows here."));
        summary.setStyle("-fx-font-weight: bold;");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox resultTop = new HBox(8, summary, spacer, copy, clear);
        resultTop.setAlignment(Pos.CENTER_LEFT);
        VBox resultBox = new VBox(4, resultTop, table);
        resultBox.setMinHeight(140);
        VBox.setVgrow(table, Priority.ALWAYS);
        SplitPane split = new SplitPane(queryBox, resultBox);
        split.setOrientation(Orientation.VERTICAL);
        split.setDividerPositions(0.25);
        BorderPane.setMargin(split, new Insets(8, 0, 0, 0));
        setCenter(split);

        load();
        kind.valueProperty().addListener((o, was, now) -> kindChanged());
        examples.valueProperty().addListener((o, was, now) -> {
            if (!loading && now != null) {
                query.setText(now.sql());
            }
        });
        allowChanges.selectedProperty().addListener((o, was, now) -> allowChangesChanged());
        disconnect.setOnAction(e -> disconnect());
        reset.setOnAction(e -> askToReset());
        run.setOnAction(e -> run());
        stop.setOnAction(e -> stop());
        copy.setOnAction(e -> copyRows());
        clear.setOnAction(e -> clear());
        query.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER && e.isShortcutDown()) {
                e.consume();
                run();
            }
        });
        for (javafx.scene.control.TextInputControl t : List.of(host, port, database, user, password, query)) {
            t.textProperty().addListener(o -> view.updateUnderTheHood());
        }
        busy(false);
    }

    private static HBox row(javafx.scene.Node... nodes) {
        HBox h = new HBox(6, nodes);
        h.setAlignment(Pos.CENTER_LEFT);
        return h;
    }

    private static Region gap() {
        Region r = new Region();
        r.setMinWidth(12);
        return r;
    }

    void applyIcons() {
        run.setGraphic(ConnectorsDemoView.icon("run"));
        stop.setGraphic(ConnectorsDemoView.icon("stop"));
        reset.setGraphic(ConnectorsDemoView.icon("refresh"));
        copy.setGraphic(ConnectorsDemoView.icon("copy"));
        clear.setGraphic(ConnectorsDemoView.icon("clear"));
        disconnect.setGraphic(ConnectorsDemoView.icon("close"));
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
        kind.setValue(k);
        host.setText(prefs().get(HOST, "localhost"));
        port.setText(prefs().get(PORT, k.isServer() ? String.valueOf(k.defaultPort()) : ""));
        database.setText(prefs().get(DATABASE, ""));
        user.setText(prefs().get(USER, ""));
        examples.getSelectionModel().select(0);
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
        return kind.getValue();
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
        ConnectorsDemoView.show(serverRow, server);
        ConnectorsDemoView.show(reset, !server);
        view.updateUnderTheHood();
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
        if (loading) {
            return;
        }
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
        if (busy) {
            return;
        }
        DbTarget t = target();
        char[] pw = password.getText().toCharArray();
        boolean allow = allowChanges.isSelected();
        String sql = query.getText();
        save();
        ConnectorsDemoView.say(message, null, t.kind().isServer() && view.sqlDesk.connectedTo().isEmpty()
                ? "Connecting to " + t.describe() + "…" : "Running…");
        busy(true);
        Task<QueryResult> task = new Task<>() {
            @Override
            protected QueryResult call() throws Exception {
                return view.sqlDesk.run(t, pw, allow, sql);
            }
        };
        task.setOnSucceeded(e -> {
            Arrays.fill(pw, '\0');
            show(task.getValue());
            busy(false);
        });
        task.setOnFailed(e -> {
            Arrays.fill(pw, '\0');
            problem(task.getException());
            busy(false);
        });
        ConnectorsDemoView.background(task, "dframework-connectors-query");
    }

    private void show(QueryResult r) {
        last = r;
        table.getColumns().clear();
        List<String> columns = r.columns();
        for (int c = 0; c < columns.size(); c++) {
            int i = c;
            TableColumn<List<String>, String> col = new TableColumn<>(columns.get(c));
            col.setCellValueFactory(cell -> new ReadOnlyStringWrapper(cell.getValue().get(i)));
            col.setPrefWidth(Math.min(320, Math.max(70, 8 * longest(r, c))));
            table.getColumns().add(col);
        }
        table.getItems().setAll(new ArrayList<>(r.rows()));
        summary.setText(r.summary());
        summary.setStyle("-fx-font-weight: bold;" + (r.limitReached() ? " -fx-text-fill: " + ConnectorsDemoView.WARN
                + ";" : ""));
        ConnectorsDemoView.say(message, ConnectorsDemoView.GOOD, r.updateCount() >= 0 ? "Done: " + r.summary()
                : "Done.");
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
                    + (t == null || t.getMessage() == null ? "no reason given" : t.getMessage()));
        }
    }

    void stop() {
        if (busy) {
            view.sqlDesk.stop();
        }
    }

    private void disconnect() {
        if (!busy) {
            view.sqlDesk.disconnect();
            busy(false);
        }
    }

    private void busy(boolean on) {
        busy = on;
        run.setDisable(on);
        stop.setDisable(!on);
        kind.setDisable(on);
        reset.setDisable(on);
        allowChanges.setDisable(on);
        copy.setDisable(on || last == null || last.rows().isEmpty());
        clear.setDisable(on);
        disconnect.setDisable(on || view.sqlDesk.connectedTo().isEmpty());
        connection.setText(view.sqlDesk.connectedTo().map(c -> "Connected to " + c
                + (allowChanges.isSelected() ? ", changes allowed." : ", read-only.")).orElse("Not connected."));
        view.updateUnderTheHood();
    }

    /** Busy until the result is on the screen. */
    boolean isBusy() {
        return busy;
    }

    void askToReset() {
        if (busy || kind().isServer()) {
            return;
        }
        Alert ask = new Alert(Alert.AlertType.CONFIRMATION, "Any changes you made to it are lost.", ButtonType.OK,
                ButtonType.CANCEL);
        ask.setTitle("Reset sample database");
        ask.setHeaderText("Make the sample database again, as it was at first?");
        if (getScene() != null) {
            ask.initOwner(getScene().getWindow());
        }
        if (ask.showAndWait().filter(b -> b == ButtonType.OK).isPresent()) {
            resetSample();
        }
    }

    /** Makes the sample database again, without asking. */
    void resetSample() {
        busy(true);
        Task<Void> task = new Task<>() {
            @Override
            protected Void call() throws Exception {
                view.sqlDesk.disconnect();
                SampleDatabase.reset(sampleFile);
                return null;
            }
        };
        task.setOnSucceeded(e -> {
            view.context.audit(ConnectorsDemoInfo.RESET_ACTION, Map.of("file", sampleFile.toAbsolutePath().toString(),
                    "outcome", "made again"));
            ConnectorsDemoView.say(message, ConnectorsDemoView.GOOD, "The sample database was made again, as it was "
                    + "at first.");
            view.toast(DToast::success, "The sample database was made again.");
            busy(false);
        });
        task.setOnFailed(e -> {
            ConnectorsDemoView.say(message, ConnectorsDemoView.BAD, "Couldn't make the sample database again: "
                    + task.getException().getMessage());
            busy(false);
        });
        ConnectorsDemoView.background(task, "dframework-connectors-reset");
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
        table.getItems().clear();
        table.getColumns().clear();
        summary.setText(" ");
        summary.setStyle("-fx-font-weight: bold;");
        ConnectorsDemoView.say(message, null, "");
        busy(false);
        query.requestFocus();
    }

    private void copyRows() {
        if (last == null) {
            return;
        }
        StringBuilder b = new StringBuilder(String.join("\t", last.columns())).append('\n');
        last.rows().forEach(r -> b.append(String.join("\t", r)).append('\n'));
        ClipboardContent content = new ClipboardContent();
        content.putString(Secrets.scrub(b.toString(), password.getText().toCharArray()));
        Clipboard.getSystemClipboard().setContent(content);
        view.toast(DToast::info, "Copied " + last.rows().size() + " rows.");
    }

    // ---- under the hood --------------------------------------------------------------------------

    String caption() {
        return ConnectorsReport.SQL_CAPTION;
    }

    String commandLine() {
        return Secrets.scrub(ConnectorsReport.oneLine(query.getText() == null ? "" : query.getText()),
                password.getText() == null ? new char[0] : password.getText().toCharArray());
    }

    String underTheHood() {
        return ConnectorsReport.connection(target(), password.getText() != null && !password.getText().isEmpty(),
                allowChanges.isSelected());
    }

    void focusFirst() {
        query.requestFocus();
    }

    // ---- for tests -------------------------------------------------------------------------------

    void setKind(DatabaseKind k) {
        kind.setValue(k);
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
        allowChanges.setSelected(on);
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
        return table.getItems().size();
    }

    int columnCount() {
        return table.getColumns().size();
    }

    String query() {
        return query.getText();
    }

    boolean canCopy() {
        return !copy.isDisabled();
    }

    boolean canClear() {
        return !clear.isDisabled();
    }

    Button clearButton() {
        return clear;
    }

    /** Whether the SQL text is its window's focus owner, whether or not that window is the active one. */
    boolean queryHasFocus() {
        return query.getScene() != null && query.getScene().getFocusOwner() == query;
    }

    String cell(int row, int column) {
        return table.getItems().get(row).get(column);
    }

    String connectionText() {
        return connection.getText();
    }
}
