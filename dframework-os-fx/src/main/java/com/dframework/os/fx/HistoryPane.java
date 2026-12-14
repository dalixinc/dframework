package com.dframework.os.fx;

import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.Tooltip;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.VBox;

import com.dframework.fx.FxIcons;
import com.dframework.fx.busy.DBusyPane;
import com.dframework.fx.table.DTablePane;
import com.dframework.fx.table.DTableView;
import com.dframework.os.HistoryReport;
import com.dframework.os.OperatingSystem;
import com.dframework.os.OperationMenu;
import com.dframework.os.OperationsReport;
import com.dframework.os.PastRun;
import com.dframework.os.RunHistory;

/**
 * The History tab for JavaFX: what was run, in this session and earlier ones,
 * and running it again. It mirrors the Swing one.
 */
final class HistoryPane extends BorderPane {

    private final RunHistory history;
    private final OperatingSystem os;
    private final OperationsPane operations;

    private final Button again = new Button("Run again");
    private final Button open = new Button("Open in Operations");
    private final Button clear = new Button("Clear history…");
    private final Label status = new Label(" ");
    private final DTableView<PastRun> table = new DTableView<>();
    private final DBusyPane busy;
    private Runnable onSelect = () -> { };
    /** Replaced in tests, which can't answer a dialog. */
    BooleanSupplier confirm = this::ask;
    private boolean reading;

    /**
     * @param run  runs one again
     * @param show shows one in the Operations tab without running it
     */
    HistoryPane(RunHistory history, OperatingSystem os, OperationsPane operations, Consumer<PastRun> run, Consumer<PastRun> show) {
        this.history = history;
        this.os = os;
        this.operations = operations;
        setPadding(new Insets(8, 0, 0, 0));

        again.setTooltip(new Tooltip("Run it again with the same choices (or double-click the row)"));
        open.setTooltip(new Tooltip("Show it in the Operations tab, to change its choices first"));
        clear.setTooltip(new Tooltip("Forget every run listed here. The audit log isn't touched"));
        FlowPane buttons = new FlowPane(8, 6, again, open, clear);
        buttons.setAlignment(Pos.CENTER_LEFT);
        status.setWrapText(true);
        VBox top = new VBox(6, buttons, status);
        top.setPadding(new Insets(0, 0, 6, 0));
        setTop(top);

        for (int i = 0; i < HistoryReport.COLUMNS.size(); i++) {
            int at = i;
            TableColumn<PastRun, String> column = DTableView.column(HistoryReport.COLUMNS.get(i), past -> HistoryReport.field(past, at));
            column.setPrefWidth(HistoryReport.WIDTHS.get(i));
            table.getColumns().add(column);
        }
        table.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_LAST_COLUMN);
        table.getSelectionModel().setSelectionMode(SelectionMode.SINGLE);
        table.setEmptyText(HistoryReport.EMPTY);
        table.getStyleClass().add("dense");
        table.setRowFactory(view -> new TableRow<>() {
            @Override
            protected void updateItem(PastRun past, boolean empty) {
                super.updateItem(past, empty);
                setOpacity(empty || past == null || whyNot(past).isEmpty() ? 1 : 0.55);
            }
        });
        busy = new DBusyPane(new DTablePane<>(table, HistoryReport.FILTER));
        setCenter(busy);

        table.getSelectionModel().selectedItemProperty().addListener((o, was, now) -> update());
        table.setOnMouseClicked(e -> {
            if (e.getButton() == MouseButton.PRIMARY && e.getClickCount() == 2) {
                again.fire();   // does nothing while disabled
            }
        });
        again.setOnAction(e -> selected().ifPresent(run));
        open.setOnAction(e -> selected().ifPresent(show));
        clear.setOnAction(e -> clear());
        applyIcons();
        update();
    }

    private boolean ask() {
        ButtonType yes = new ButtonType("Clear", ButtonBar.ButtonData.OTHER);   // so Cancel is the default
        ButtonType no = new ButtonType("Cancel", ButtonBar.ButtonData.CANCEL_CLOSE);
        Alert alert = new Alert(Alert.AlertType.WARNING, HistoryReport.CLEAR_QUESTION, yes, no);
        alert.setHeaderText(HistoryReport.CLEAR_TITLE);
        alert.setTitle(HistoryReport.CLEAR_TITLE);
        ((Button) alert.getDialogPane().lookupButton(no)).setDefaultButton(true);
        alert.initOwner(getScene().getWindow());
        return alert.showAndWait().filter(answer -> answer == yes).isPresent();
    }

    void applyIcons() {
        again.setGraphic(FxIcons.view(FxIcons.small("run", 16), 16));
        open.setGraphic(FxIcons.view(FxIcons.small("terminal", 16), 16));
        clear.setGraphic(FxIcons.view(FxIcons.small("delete", 16), 16));
    }

    /** Reads the file again, in the background. */
    void load() {
        if (reading) {
            return;
        }
        reading = true;
        busy.run(OperationsReport.LOADING, false, progress -> history.runs(), runs -> {
            reading = false;
            table.getSourceItems().setAll(runs);
            table.getSelectionModel().selectFirst();
            update();
        }, error -> {
            reading = false;
            status.setText(HistoryReport.trouble(error instanceof Exception e ? e : new IOException(error)));
        });
    }

    void clear() {
        if (!confirm.getAsBoolean()) {
            return;
        }
        try {
            history.clear();
            load();
        } catch (IOException e) {
            status.setText(HistoryReport.trouble(e));
        }
    }

    /** Called when another run is picked. */
    private void update() {
        String whyNot = selected().map(this::whyNot).orElse("");
        again.setDisable(selected().isEmpty() || !whyNot.isEmpty());
        open.setDisable(selected().filter(run -> run.family() == os.family() && operations.menu().find(run.operation()).isPresent())
                .isEmpty());
        clear.setDisable(table.getSourceItems().isEmpty());
        status.setText(HistoryReport.status(table.getSourceItems().size(), whyNot));
        onSelect.run();
    }

    /** Called when the operations have been read: what can be run again may have changed. */
    void menuChanged() {
        table.refresh();
        update();
    }

    private String whyNot(PastRun run) {
        return operations.menu() == OperationMenu.NONE ? OperationsReport.LOADING : run.whyNot(operations.menu(), os);
    }

    Optional<PastRun> selected() {
        return Optional.ofNullable(table.getSelectionModel().getSelectedItem());
    }

    /** Called when another run is selected. */
    void setOnSelect(Runnable onSelect) {
        this.onSelect = onSelect;
    }

    // ---- for tests ------------------------------------------------------------------------------

    boolean isBusy() {
        return reading;
    }

    List<PastRun> runs() {
        return List.copyOf(table.getSourceItems());
    }

    void pick(int row) {
        table.getSelectionModel().clearAndSelect(row);
    }

    boolean canRunAgain() {
        return !again.isDisabled();
    }

    void runAgain() {
        again.fire();
    }

    String statusText() {
        return status.getText();
    }
}
