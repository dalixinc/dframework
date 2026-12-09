package com.dframework.fxdemo;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import javafx.collections.FXCollections;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;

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

    static DTablePane<Call> create() {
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
        return new DTablePane<>(table);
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
