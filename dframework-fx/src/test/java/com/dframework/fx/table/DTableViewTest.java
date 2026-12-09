package com.dframework.fx.table;

import static com.dframework.fx.FxToolkit.onFx;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.Labeled;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.text.Text;
import javafx.stage.Stage;
import javafx.util.Duration;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.dframework.fx.FxToolkit;
import com.dframework.fx.field.DSearchField;
import com.dframework.fx.theme.FxTheme;
import com.dframework.fx.theme.FxThemeManager;

class DTableViewTest {

    record Call(int number, String customer, String summary, String status) {
    }

    private static final List<Call> CALLS = List.of(
            new Call(1001, "Acme Ltd", "Printer fault, reception", "Open"),
            new Call(1002, "Bolt & Co", "VPN dropping", "Closed"),
            new Call(1003, "Acme Ltd", "Password reset", "Closed"),
            new Call(1004, "Cobalt plc", "Printer jam, floor 2", "On hold"));

    @BeforeAll
    static void startJavaFx() {
        FxToolkit.start();
    }

    private static DTableView<Call> table() {
        DTableView<Call> table = new DTableView<>(FXCollections.observableArrayList(CALLS));
        table.getColumns().add(DTableView.column("Call", Call::number));
        table.getColumns().add(DTableView.column("Customer", Call::customer));
        table.getColumns().add(DTableView.column("Summary", Call::summary));
        table.getColumns().add(DTableView.column("Status", Call::status));
        return table;
    }

    private static List<Integer> shown(DTableView<Call> table) {
        return table.getItems().stream().map(Call::number).toList();
    }

    @Test
    void filtersWithTheSharedSyntax() throws Exception {
        onFx(() -> {
            DTableView<Call> table = table();

            table.setFilterText("acme");
            assertThat(shown(table)).containsExactly(1001, 1003);
            table.setFilterText("printer -acme");
            assertThat(shown(table)).containsExactly(1004);
            table.setFilterText("status:closed");
            assertThat(shown(table)).containsExactly(1002, 1003);
            table.setFilterText("\"printer fault\"");
            assertThat(shown(table)).containsExactly(1001);
            table.setFilterText("cust:\"bolt &\"");
            assertThat(shown(table)).containsExactly(1002);
            assertThat(table.getMatchingRowCount()).isEqualTo(1);
            assertThat(table.getTotalRowCount()).isEqualTo(4);

            table.setFilterText("  ");
            assertThat(table.getFilterText()).isEmpty();
            assertThat(shown(table)).hasSize(4);
        });
    }

    @Test
    void sortsByHeaderAndKeepsFilteringRowsAddedLater() throws Exception {
        onFx(() -> {
            DTableView<Call> table = table();
            table.setFilterText("acme");
            @SuppressWarnings("unchecked")
            TableColumn<Call, Integer> number = (TableColumn<Call, Integer>) table.getColumns().get(0);
            number.setSortType(TableColumn.SortType.DESCENDING);
            table.getSortOrder().add(number);
            assertThat(shown(table)).containsExactly(1003, 1001);

            table.getSourceItems().add(new Call(1005, "Acme Ltd", "New starter laptop", "Open"));
            table.getSourceItems().add(new Call(1006, "Juniper Schools", "Backup failed", "Open"));

            assertThat(shown(table)).containsExactly(1005, 1003, 1001);
            assertThat(table.getTotalRowCount()).isEqualTo(6);

            ObservableList<Call> other = FXCollections.observableArrayList(CALLS.get(1), CALLS.get(2));
            table.setSourceItems(other);
            assertThat(shown(table)).as("filter and sort survive new rows").containsExactly(1003);
        });
    }

    @Test
    void saysWhetherItIsEmptyOrJustFilteredOut() throws Exception {
        onFx(() -> {
            DTableView<Call> table = new DTableView<>();
            table.getColumns().add(DTableView.column("Customer", Call::customer));
            table.setEmptyText("No calls yet");
            assertThat(table.getPlaceholderText()).isEqualTo("No calls yet");

            table.getSourceItems().setAll(CALLS);
            table.setFilterText("zebra");
            assertThat(table.getPlaceholderText()).isEqualTo("No matching rows");
        });
    }

    @Test
    void marksMatchesInTheShownCells() throws Exception {
        onFx(() -> {
            DTableView<Call> table = table();
            Stage stage = new Stage();
            stage.setScene(new Scene(table, 700, 300));
            stage.show();
            try {
                table.setFilterText("printer status:open");
                table.layout();

                List<String> marks = table.lookupAll(".d-match").stream().map(n -> ((Label) n).getText()).toList();
                assertThat(marks).as("'printer' in Summary, 'open' only in Status")
                        .containsExactlyInAnyOrder("Printer", "Open");
                TableCell<?, ?> summary = cellShowing(table, "Printer fault, reception");
                assertThat(summary.getAccessibleText()).isEqualTo("Printer fault, reception");

                FxTheme before = FxThemeManager.current().orElse(FxTheme.PRIMER_LIGHT);
                try {
                    FxThemeManager.apply(FxTheme.PRIMER_LIGHT);
                    table.layout();
                    assertThat(table.lookup(".d-match").getStyle()).contains("#FFE873");
                    FxThemeManager.apply(FxTheme.DRACULA);
                    table.layout();
                    assertThat(table.lookup(".d-match").getStyle()).as("re-marked for the dark theme").contains("#806A00");
                } finally {
                    FxThemeManager.apply(before);
                }

                table.setHighlightMatches(false);
                table.layout();
                assertThat(table.lookupAll(".d-match")).isEmpty();
            } finally {
                stage.close();
            }
        });
    }

    private static TableCell<?, ?> cellShowing(DTableView<?> table, String text) {
        for (Node node : table.lookupAll(".table-cell")) {
            if (node instanceof TableCell<?, ?> cell && cell.getItem() != null && text.equals(cell.getItem().toString())) {
                return cell;
            }
        }
        throw new AssertionError("no cell shows " + text);
    }

    @Test
    void stripesByStyleClass() throws Exception {
        onFx(() -> {
            DTableView<Call> table = table();
            assertThat(table.getStyleClass()).contains("striped").doesNotContain("unstriped");
            table.setStriped(false);
            assertThat(table.getStyleClass()).contains("unstriped").doesNotContain("striped");
        });
    }

    @Test
    void packsColumnsToTheirContentWithinTheCap() throws Exception {
        onFx(() -> {
            DTableView<Call> table = table();
            table.packColumns(400);   // not shown yet: waits for the theme's font
            Stage stage = new Stage();
            stage.setScene(new Scene(table, 900, 300));
            stage.show();
            try {
                table.layout();
                double call = table.getColumns().get(0).getPrefWidth();
                double summary = table.getColumns().get(2).getPrefWidth();
                assertThat(summary).as("packed on first layout").isGreaterThan(call).isLessThanOrEqualTo(400);
                Text widest = new Text("Printer fault, reception");
                widest.setFont(((Labeled) table.lookup(".table-row-cell .table-cell")).getFont());
                assertThat(summary).isGreaterThan(widest.getLayoutBounds().getWidth());

                table.packColumns(60);
                assertThat(table.getColumns().get(2).getPrefWidth()).as("shown: packs at once").isEqualTo(60);
            } finally {
                stage.close();
            }
        });
    }

    @Test
    void paneCountsRowsAndKeepsTheSearchBoxInStep() throws Exception {
        onFx(() -> {
            DTablePane<Call> pane = new DTablePane<>(table());
            DSearchField search = pane.getSearchField();
            search.setSearchDelay(Duration.ZERO);
            assertThat(pane.getCountText()).isEqualTo("4 rows");

            search.setText("acme");
            assertThat(pane.getTable().getFilterText()).isEqualTo("acme");
            assertThat(pane.getCountText()).isEqualTo("2 of 4 rows");

            pane.getTable().setFilterText("printer");
            assertThat(search.getText()).isEqualTo("printer");
            assertThat(pane.getCountText()).isEqualTo("2 of 4 rows");

            pane.getTable().getSourceItems().remove(3);
            assertThat(pane.getCountText()).isEqualTo("1 of 3 rows");
        });
    }

    @Test
    void paneCanShrinkAfterBeingLaidOutWide() throws Exception {
        onFx(() -> {
            DTablePane<Call> pane = new DTablePane<>(table());
            pane.getTable().setColumnResizePolicy(javafx.scene.control.TableView.UNCONSTRAINED_RESIZE_POLICY);
            new Scene(pane, 900, 300);
            pane.applyCss();
            pane.getTable().packColumns(320);
            pane.layout();

            assertThat(pane.getSearchField().getWidth()).isGreaterThan(700);
            assertThat(pane.getSearchField().minWidth(-1)).as("the search box doesn't hold its width")
                    .isLessThan(200);
            assertThat(pane.minWidth(-1)).as("nor do wide columns").isLessThan(300);
        });
    }

    @Test
    void searchFieldWaitsForAPauseButEnterAndEscActAtOnce() throws Exception {
        AtomicReference<String> heard = new AtomicReference<>();
        DSearchField search = onFx(() -> {
            DSearchField field = new DSearchField("Search calls");
            field.setSearchDelay(Duration.millis(100));
            field.onSearch(heard::set);
            field.setText("acm");
            return field;
        });
        assertThat(heard.get()).as("debounced").isNull();
        Thread.sleep(400);
        assertThat(heard.get()).isEqualTo("acm");

        onFx(() -> {
            search.setText("acme");
            search.fireEvent(new javafx.event.ActionEvent());
            assertThat(heard.get()).as("Enter fires straight away").isEqualTo("acme");

            KeyEvent esc = new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.ESCAPE, false, false, false, false);
            search.fireEvent(esc);
            assertThat(search.getText()).isEmpty();
            assertThat(heard.get()).as("clearing fires straight away").isEmpty();
        });
    }
}
