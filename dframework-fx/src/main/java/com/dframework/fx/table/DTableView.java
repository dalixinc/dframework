package com.dframework.fx.table;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

import javafx.beans.binding.Bindings;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ReadOnlyIntegerProperty;
import javafx.beans.property.ReadOnlyIntegerWrapper;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.beans.property.StringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.collections.transformation.SortedList;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.Labeled;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableColumnBase;
import javafx.scene.control.TableView;
import javafx.scene.layout.HBox;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import javafx.util.Callback;

import com.dframework.core.table.TableFilter;
import com.dframework.fx.theme.FxTheme;
import com.dframework.fx.theme.FxThemeManager;

/**
 * A {@link TableView} that is ready to use: sortable by clicking headers,
 * striped rows, a message when empty, and live filtering with matches
 * highlighted. It is the JavaFX twin of the Swing {@code DTable}, and filters
 * with the same {@link TableFilter} syntax:
 * <ul>
 * <li>{@code acme printer}: rows containing both words, in any columns
 * <li>{@code "printer fault"}: a phrase
 * <li>{@code -closed}: rows <em>not</em> containing the word
 * <li>{@code status:open}: the word in a column whose name starts with "status"
 * </ul>
 *
 * <p>Put rows in {@link #getSourceItems()}, not {@code setItems}: the table
 * shows them through a filtered, sorted view of its own. A cell is searched
 * by its value's {@code toString()}.
 *
 * <pre>{@code
 * DTableView<Call> calls = new DTableView<>(callList);
 * calls.getColumns().add(DTableView.column("Customer", Call::customer));
 * calls.setFilterText("status:open -printer");
 * }</pre>
 *
 * <p>Pair it with a search box using {@link DTablePane}.
 *
 * @param <T> the row type
 */
public class DTableView<T> extends TableView<T> {

    private static final String STYLESHEET = Objects.requireNonNull(
            DTableView.class.getResource("/com/dframework/fx/dframework-fx.css"), "dframework-fx.css").toExternalForm();
    private static final double CELL_PADDING = 18;
    private static final double HEADER_PADDING = 30;   // room for the sort arrow
    private static final int PACK_SAMPLE_ROWS = 500;

    private final StringProperty filterText = new SimpleStringProperty(this, "filterText", "");
    private final BooleanProperty striped = new SimpleBooleanProperty(this, "striped", true);
    private final BooleanProperty highlightMatches = new SimpleBooleanProperty(this, "highlightMatches", true);
    private final StringProperty emptyText = new SimpleStringProperty(this, "emptyText", "No rows");
    private final StringProperty noMatchesText = new SimpleStringProperty(this, "noMatchesText", "No matching rows");
    private final ReadOnlyIntegerWrapper matchingRowCount = new ReadOnlyIntegerWrapper(this, "matchingRowCount");
    private final ReadOnlyIntegerWrapper totalRowCount = new ReadOnlyIntegerWrapper(this, "totalRowCount");
    private final Label placeholder = new Label();

    private ObservableList<T> source;
    private FilteredList<T> filtered;
    private SortedList<T> sorted;
    private List<TableColumn<T, ?>> leaves = List.of();
    private List<TableFilter.Term> terms = List.of();
    private double pendingPack = -1;
    /** Redraws the marks in the new theme's colours; registered only while the table is in a scene. */
    private final Consumer<FxTheme> themeListener = theme -> refresh();

    public DTableView() {
        this(FXCollections.observableArrayList());
    }

    /** @param rows the rows to show; later changes to the list show up in the table */
    public DTableView(ObservableList<T> rows) {
        getStyleClass().add("d-table-view");
        getStylesheets().add(STYLESHEET);
        // Wide columns scroll inside the table rather than widening whatever holds it.
        setMinWidth(0);
        setSourceItems(rows);

        placeholder.textProperty().bind(Bindings.when(totalRowCount.isEqualTo(0))
                .then(emptyText).otherwise(noMatchesText));
        placeholder.setStyle("-fx-opacity: 0.65;");
        setPlaceholder(placeholder);

        getColumns().addListener((ListChangeListener<TableColumn<T, ?>>) c -> columnsChanged());
        filterText.addListener((o, was, now) -> applyFilter());
        highlightMatches.addListener((o, was, now) -> refresh());
        striped.addListener((o, was, now) -> updateStriping());
        updateStriping();
        sceneProperty().addListener((o, was, now) -> {
            FxThemeManager.removeThemeListener(themeListener);
            if (now != null) {
                FxThemeManager.addThemeListener(themeListener);
            }
        });
    }

    /**
     * A column that shows {@code value} of each row: the usual way to build
     * one from a record accessor.
     */
    public static <T, V> TableColumn<T, V> column(String title, Function<T, V> value) {
        TableColumn<T, V> column = new TableColumn<>(title);
        column.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(value.apply(c.getValue())));
        return column;
    }

    /** The rows in the table, filtered or not. Add, remove and replace rows here. */
    public ObservableList<T> getSourceItems() {
        return source;
    }

    /** Shows {@code rows} instead, keeping the filter and sort order. */
    public final void setSourceItems(ObservableList<T> rows) {
        Objects.requireNonNull(rows, "rows");
        if (sorted != null) {
            sorted.comparatorProperty().unbind();
        }
        source = rows;
        filtered = new FilteredList<>(rows, predicate());
        sorted = new SortedList<>(filtered);
        sorted.comparatorProperty().bind(comparatorProperty());
        matchingRowCount.bind(Bindings.size(filtered));
        totalRowCount.bind(Bindings.size(rows));
        setItems(sorted);
    }

    public final StringProperty filterTextProperty() {
        return filterText;
    }

    /** The current filter; empty when unfiltered. */
    public final String getFilterText() {
        return filterText.get();
    }

    /** Shows only rows matching {@code text} (see the class description for the syntax). */
    public final void setFilterText(String text) {
        filterText.set(text == null ? "" : text.strip());
    }

    /** Rows passing the filter. */
    public final ReadOnlyIntegerProperty matchingRowCountProperty() {
        return matchingRowCount.getReadOnlyProperty();
    }

    public final int getMatchingRowCount() {
        return matchingRowCount.get();
    }

    /** All rows, filtered or not. */
    public final ReadOnlyIntegerProperty totalRowCountProperty() {
        return totalRowCount.getReadOnlyProperty();
    }

    public final int getTotalRowCount() {
        return totalRowCount.get();
    }

    /** Alternate row shading. Default on. */
    public final BooleanProperty stripedProperty() {
        return striped;
    }

    public final boolean isStriped() {
        return striped.get();
    }

    public final void setStriped(boolean value) {
        striped.set(value);
    }

    /**
     * Whether text matching the filter is highlighted. Default on. It applies
     * to columns that keep JavaFX's default cell factory; columns with their
     * own cells draw themselves.
     */
    public final BooleanProperty highlightMatchesProperty() {
        return highlightMatches;
    }

    public final boolean isHighlightMatches() {
        return highlightMatches.get();
    }

    public final void setHighlightMatches(boolean value) {
        highlightMatches.set(value);
    }

    /** The message shown when there are no rows at all. */
    public final StringProperty emptyTextProperty() {
        return emptyText;
    }

    public final void setEmptyText(String text) {
        emptyText.set(Objects.requireNonNull(text, "text"));
    }

    /** The message shown when rows exist but none match the filter. */
    public final StringProperty noMatchesTextProperty() {
        return noMatchesText;
    }

    public final void setNoMatchesText(String text) {
        noMatchesText.set(Objects.requireNonNull(text, "text"));
    }

    /** The text being shown in place of rows: empty or no matches. */
    public final String getPlaceholderText() {
        return placeholder.getText();
    }

    /**
     * Sizes each column to fit its header and contents (sampling the first few
     * hundred rows), capped at {@code maxWidth} pixels. Called before the table
     * is shown, it waits for the first layout, when the theme's font is known.
     */
    public void packColumns(double maxWidth) {
        if (cellFont() == null) {
            pendingPack = maxWidth;
            requestLayout();
            return;
        }
        pendingPack = -1;
        Font font = cellFont();
        Text measure = new Text();
        measure.setFont(font);
        for (TableColumn<T, ?> column : leaves) {
            measure.setText(column.getText() == null ? "" : column.getText());
            double width = measure.getLayoutBounds().getWidth() + HEADER_PADDING;
            int rows = Math.min(getItems().size(), PACK_SAMPLE_ROWS);
            for (int row = 0; row < rows; row++) {
                measure.setText(cellText(column, getItems().get(row)));
                width = Math.max(width, measure.getLayoutBounds().getWidth() + CELL_PADDING);
            }
            column.setPrefWidth(Math.min(maxWidth, Math.ceil(width)));
        }
    }

    @Override
    protected void layoutChildren() {
        super.layoutChildren();
        if (pendingPack > 0 && cellFont() != null) {
            packColumns(pendingPack);   // the widths apply on the next pulse
        }
    }

    /** The font a rendered cell uses, or {@code null} before the first layout with rows. */
    private Font cellFont() {
        return lookup(".table-row-cell .table-cell") instanceof Labeled cell ? cell.getFont() : null;
    }

    private void columnsChanged() {
        List<TableColumn<T, ?>> all = new ArrayList<>();
        collectLeaves(getColumns(), all);
        leaves = List.copyOf(all);
        for (TableColumn<T, ?> column : leaves) {
            useHighlightingCells(column);
        }
        applyFilter();
    }

    private static <T> void collectLeaves(List<TableColumn<T, ?>> columns, List<TableColumn<T, ?>> into) {
        for (TableColumn<T, ?> column : columns) {
            if (column.getColumns().isEmpty()) {
                into.add(column);
            } else {
                collectLeaves(column.getColumns(), into);
            }
        }
    }

    /** Swaps JavaFX's default cells, which only show text, for ones that also mark matches. */
    private <V> void useHighlightingCells(TableColumn<T, V> column) {
        if ((Object) column.getCellFactory() == TableColumn.DEFAULT_CELL_FACTORY) {
            Callback<TableColumn<T, V>, TableCell<T, V>> factory = c -> new HighlightCell<>();
            column.setCellFactory(factory);
        }
    }

    private void applyFilter() {
        List<String> names = leaves.stream().map(TableColumnBase::getText)
                .map(name -> name == null ? "" : name).toList();
        terms = TableFilter.parse(getFilterText(), names);
        filtered.setPredicate(predicate());
        refresh();
    }

    private Predicate<T> predicate() {
        List<TableFilter.Term> current = terms;
        List<TableColumn<T, ?>> columns = leaves;
        return current.isEmpty() ? null
                : row -> TableFilter.matches(current, c -> cellText(columns.get(c), row), columns.size());
    }

    private static <T> String cellText(TableColumn<T, ?> column, T row) {
        Object value = column.getCellData(row);
        return value == null ? "" : value.toString();
    }

    private void updateStriping() {
        // AtlantaFX stripes on request; Modena always does, so DFramework's stylesheet undoes it.
        getStyleClass().removeAll("striped", "unstriped");
        getStyleClass().add(isStriped() ? "striped" : "unstriped");
    }

    /** A plain text cell that marks the parts matching the filter. */
    private final class HighlightCell<V> extends TableCell<T, V> {

        @Override
        protected void updateItem(V item, boolean empty) {
            super.updateItem(item, empty);
            setGraphic(null);
            if (empty || item == null) {
                setText(null);
                return;
            }
            if (item instanceof Node node) {   // as JavaFX's default cell does
                setText(null);
                setGraphic(node);
                return;
            }
            String text = item.toString();
            setText(text);
            List<TableFilter.Span> spans = isHighlightMatches()
                    ? TableFilter.highlights(terms, leaves.indexOf(getTableColumn()), text)
                    : List.of();
            if (!spans.isEmpty()) {
                setGraphic(marked(text, spans));
                setText(null);
                setAccessibleText(text);
            }
        }

        private HBox marked(String text, List<TableFilter.Span> spans) {
            boolean dark = FxThemeManager.current().map(FxTheme::isDark).orElse(false);
            String mark = dark
                    ? "-fx-background-color: #806A00; -fx-text-fill: white;"
                    : "-fx-background-color: #FFE873; -fx-text-fill: black;";
            HBox runs = new HBox();
            runs.setAlignment(Pos.CENTER_LEFT);
            runs.getStyleClass().add("d-highlight");
            int at = 0;
            for (TableFilter.Span span : spans) {
                if (span.start() > at) {
                    runs.getChildren().add(plain(text.substring(at, span.start())));
                }
                Label match = new Label(text.substring(span.start(), span.end()));
                match.getStyleClass().add("d-match");
                match.setStyle(mark + " -fx-background-radius: 2;");
                match.fontProperty().bind(fontProperty());
                match.setMinWidth(Label.USE_PREF_SIZE);
                runs.getChildren().add(match);
                at = span.end();
            }
            if (at < text.length()) {
                runs.getChildren().add(plain(text.substring(at)));
            }
            return runs;
        }

        private Label plain(String part) {
            Label label = new Label(part);
            label.textFillProperty().bind(textFillProperty());
            label.fontProperty().bind(fontProperty());
            return label;
        }
    }
}
