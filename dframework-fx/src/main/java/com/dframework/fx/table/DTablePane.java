package com.dframework.fx.table;

import java.text.NumberFormat;

import javafx.beans.InvalidationListener;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;

import com.dframework.fx.field.DSearchField;

/**
 * A {@link DTableView} with a search box and a row count above it: the
 * JavaFX twin of the Swing {@code DTablePanel}.
 *
 * <pre>{@code
 * DTablePane<Call> calls = new DTablePane<>(new DTableView<>(callList));
 * calls.getTable().setFilterText("status:open");
 * }</pre>
 *
 * <p><kbd>Ctrl+F</kbd> anywhere in the pane jumps to the search box.
 *
 * @param <T> the row type
 */
public class DTablePane<T> extends BorderPane {

    private static final KeyCombination FIND = new KeyCodeCombination(KeyCode.F, KeyCombination.SHORTCUT_DOWN);

    private final DTableView<T> table;
    private final DSearchField searchField;
    private final Label countLabel = new Label();

    public DTablePane(DTableView<T> table) {
        this(table, "Search  (try  word  \"a phrase\"  -exclude  column:word)");
    }

    /** @param prompt hint shown in the empty search box */
    public DTablePane(DTableView<T> table, String prompt) {
        this.table = table;
        this.searchField = new DSearchField(prompt);
        getStyleClass().add("d-table-pane");

        searchField.setText(table.getFilterText());
        searchField.onSearch(table::setFilterText);
        // Keep the box in step when the filter is set from code.
        table.filterTextProperty().addListener((o, was, now) -> {
            if (!searchField.getText().strip().equals(now)) {
                searchField.setText(now);
            }
        });

        countLabel.setStyle("-fx-opacity: 0.65;");
        countLabel.setMinWidth(Label.USE_PREF_SIZE);
        InvalidationListener recount = o -> updateCount();
        table.matchingRowCountProperty().addListener(recount);
        table.totalRowCountProperty().addListener(recount);
        table.filterTextProperty().addListener(recount);

        HBox top = new HBox(10, searchField, countLabel);
        top.setAlignment(Pos.CENTER_LEFT);
        HBox.setHgrow(searchField, Priority.ALWAYS);
        searchField.setMaxWidth(Double.MAX_VALUE);
        BorderPane.setMargin(top, new Insets(0, 0, 6, 0));
        setTop(top);
        setCenter(table);
        setPadding(new Insets(8));

        addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (FIND.match(e)) {
                searchField.requestFocus();
                searchField.selectAll();
                e.consume();
            }
        });
        updateCount();
    }

    public DTableView<T> getTable() {
        return table;
    }

    public DSearchField getSearchField() {
        return searchField;
    }

    /** The "12 of 300 rows" text currently shown. */
    public String getCountText() {
        return countLabel.getText();
    }

    private void updateCount() {
        NumberFormat format = NumberFormat.getIntegerInstance();
        int total = table.getTotalRowCount();
        int shown = table.getMatchingRowCount();
        String rows = total == 1 ? " row" : " rows";
        countLabel.setText(table.getFilterText().isEmpty() || shown == total
                ? format.format(total) + rows
                : format.format(shown) + " of " + format.format(total) + rows);
    }
}
