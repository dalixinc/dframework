package com.dframework.fxdemo;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.TitledPane;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import com.dframework.fx.busy.DBusyPane;
import com.dframework.fx.nav.DBreadcrumbBar;
import com.dframework.fx.nav.DBreadcrumbBar.Crumb;
import com.dframework.fx.notify.DToast;
import com.dframework.fx.table.DTablePane;
import com.dframework.fx.table.DTableView;

/**
 * The showcase's searchable table: a made-up Tracker 2 style call log, the
 * same 300 calls as the Swing demo (same seed), so the two can be compared.
 */
final class CallsPage {

    /** An enum rather than text, so sorting gives High, Medium, Low instead of alphabetical order. */
    enum Priority {
        HIGH("High"), MEDIUM("Medium"), LOW("Low");

        private final String label;

        Priority(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    record Call(int number, LocalDate logged, String customer, String summary,
            Priority priority, String status, String engineer) {
    }

    private static final int CALLS = 300;
    private static final String[] CUSTOMERS = {"Acme Ltd", "Bolt & Co", "Cobalt plc", "Dunmore Estates",
            "Ellis Freight", "Fenwick Dental", "Greystone Legal", "Harbour Cafe", "Ionic Labs", "Juniper Schools"};
    private static final String[] PROBLEMS = {"Printer fault", "Email not syncing", "Password reset",
            "New starter laptop", "VPN dropping", "Monitor flickering", "Backup failed", "Slow network",
            "Software licence", "Phone system down", "Printer jam", "Shared drive missing", "Virus warning",
            "Wi-Fi in meeting room", "Spreadsheet macro error"};
    private static final String[] WHERE = {"reception", "floor 2", "accounts", "warehouse", "the MD's office",
            "meeting room B", "home worker", "branch office"};
    private static final Priority[] PRIORITIES = {Priority.HIGH, Priority.MEDIUM, Priority.MEDIUM, Priority.LOW,
            Priority.LOW};
    private static final String[] STATUSES = {"Open", "Open", "On hold", "Closed", "Closed", "Closed"};
    private static final String[] ENGINEERS = {"Dale", "Priya", "Tom", "Megan", "Sam"};

    private CallsPage() {
    }

    /** The call log; double-click a call to open it, with a crumb for it on {@code crumbs}. */
    static StackPane create(DBreadcrumbBar crumbs) {
        DTableView<Call> table = new DTableView<>(FXCollections.observableArrayList(calls(CALLS)));
        List<TableColumn<Call, ?>> columns = List.of(
                DTableView.column("Call", Call::number),
                DTableView.column("Logged", Call::logged),
                DTableView.column("Customer", Call::customer),
                DTableView.column("Summary", Call::summary),
                DTableView.column("Priority", Call::priority),
                DTableView.column("Status", Call::status),
                DTableView.column("Engineer", Call::engineer));
        table.getColumns().setAll(columns);
        table.setColumnResizePolicy(TableView.UNCONSTRAINED_RESIZE_POLICY);
        table.packColumns(320);
        DTablePane<Call> tablePane = new DTablePane<>(table);
        DBusyPane busy = new DBusyPane(tablePane);
        Button refresh = new Button("Refresh");
        refresh.setTooltip(new Tooltip("Pretend to reload from the Tracker 2 database"));
        refresh.setOnAction(e -> busy.run("Loading calls from tracker2sqlb…", true, progress -> {
            for (int step = 0; step <= 20; step++) {
                if (progress.isCancelled()) {
                    return null;
                }
                progress.setProgress(step * 5);
                Thread.sleep(80);
            }
            return CALLS;
        }, count -> DToast.success(refresh, "Refreshed " + count + " calls."),
                error -> DToast.error(refresh, "Refresh failed: " + error.getMessage())));
        Label hint = new Label("Double-click a call to open it");
        hint.setDisable(true);
        HBox toolbar = new HBox(8, refresh, hint);
        toolbar.setAlignment(Pos.CENTER_LEFT);
        toolbar.setPadding(new Insets(8, 8, 0, 8));
        VBox.setVgrow(busy, javafx.scene.layout.Priority.ALWAYS);   // not our Priority enum
        VBox list = new VBox(toolbar, busy);
        StackPane screen = new StackPane(list);

        Crumb[] open = new Crumb[1];
        table.setRowFactory(v -> {
            TableRow<Call> row = new TableRow<>();
            row.setOnMouseClicked(e -> {
                if (e.getClickCount() == 2 && !row.isEmpty()) {
                    Call call = row.getItem();
                    screen.getChildren().setAll(detail(call, crumbs));
                    open[0] = Crumb.of("Call #" + call.number());
                    crumbs.push(open[0]);
                }
            });
            return row;
        });
        // Back to the list whenever the call's crumb leaves the trail (clicked away, or another screen chosen).
        crumbs.pathProperty().addListener((o, was, now) -> {
            if (open[0] != null && !now.contains(open[0])) {
                open[0] = null;
                screen.getChildren().setAll(list);
            }
        });
        return screen;
    }

    private static Node detail(Call call, DBreadcrumbBar crumbs) {
        GridPane form = new GridPane();
        form.setHgap(16);
        form.setVgap(8);
        String[][] fields = {
                {"Logged", call.logged().toString()}, {"Customer", call.customer()}, {"Summary", call.summary()},
                {"Priority", call.priority().toString()}, {"Status", call.status()}, {"Engineer", call.engineer()}};
        for (int i = 0; i < fields.length; i++) {
            Label name = new Label(fields[i][0]);
            name.setStyle("-fx-opacity: 0.65;");
            Label value = new Label(fields[i][1]);
            value.setStyle("-fx-font-weight: bold;");
            form.addRow(i, name, value);
        }
        Button back = new Button("← Back to calls");
        back.setOnAction(e -> crumbs.pop());
        form.add(back, 1, fields.length);

        TitledPane box = new TitledPane("Call #" + call.number(), form);
        box.setCollapsible(false);
        VBox page = new VBox(box);
        page.setPadding(new Insets(12));
        return page;
    }

    /** Generated from a fixed seed, exactly as the Swing demo's {@code CallLog} does. */
    static List<Call> calls(int count) {
        Random random = new Random(2005);   // Tracker 2's vintage
        LocalDate day = LocalDate.of(2026, 10, 10);
        List<Call> calls = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            calls.add(new Call(
                    1000 + count - i,
                    day.minusDays(i / 4),
                    pick(random, CUSTOMERS),
                    pick(random, PROBLEMS) + ", " + pick(random, WHERE),
                    PRIORITIES[random.nextInt(PRIORITIES.length)],
                    i < 20 ? "Open" : pick(random, STATUSES),
                    pick(random, ENGINEERS)));
        }
        return calls;
    }

    private static String pick(Random random, String[] options) {
        return options[random.nextInt(options.length)];
    }
}
