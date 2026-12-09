package com.dframework.fx.graph;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import java.util.function.Function;

import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.SelectionMode;
import javafx.scene.control.TableCell;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableRow;
import javafx.scene.control.TableView;
import javafx.scene.control.Tooltip;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCodeCombination;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.MouseButton;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.CubicCurveTo;
import javafx.scene.shape.LineTo;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.Path;
import javafx.scene.shape.StrokeLineCap;

import com.dframework.core.graph.CommitGraph;
import com.dframework.core.graph.GraphCommit;

/**
 * A commit history drawn as a graph beside a table, as gitk and IDEs show it:
 * the JavaFX twin of the Swing {@code DCommitGraph}. One row per commit,
 * with lanes and lines down to each parent, the subject after a badge for
 * each branch and tag, then author, date and short id.
 *
 * <pre>{@code
 * DCommitGraph graph = new DCommitGraph();
 * graph.setCommits(commits);   // children first, as git log --topo-order gives them
 * graph.addOpenListener(commit -> show(commit.id()));
 * }</pre>
 *
 * <p>The layout comes from core's {@link CommitGraph}, the same as in Swing.
 * Rows can't be sorted, since the lines join neighbouring rows. Double-click
 * a commit or press Enter to open it; Ctrl+C (Cmd+C) copies its full id.
 */
public class DCommitGraph extends TableView<GraphCommit> {

    /** Lane colours, chosen to read on both light and dark themes. */
    public static final List<Color> DEFAULT_LANE_COLOURS = List.of(
            Color.web("#3B82F6"), Color.web("#2DA44E"), Color.web("#E5A50A"), Color.web("#D9534F"),
            Color.web("#9B59B6"), Color.web("#17A2B8"), Color.web("#E67E22"), Color.web("#E84393"));

    static final double LANE_WIDTH = 14;
    private static final double GRAPH_PADDING = 6;
    private static final double MAX_GRAPH_WIDTH = 320;
    /** Room for the column's "Graph" heading, however few lanes there are. */
    private static final double MIN_GRAPH_WIDTH = 60;
    private static final double ROW_HEIGHT = 26;
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");
    private static final KeyCombination COPY = new KeyCodeCombination(KeyCode.C, KeyCombination.SHORTCUT_DOWN);
    private static final String STYLESHEET = Objects.requireNonNull(
            DCommitGraph.class.getResource("/com/dframework/fx/dframework-fx.css"), "dframework-fx.css").toExternalForm();

    private final List<Consumer<GraphCommit>> openListeners = new CopyOnWriteArrayList<>();
    private final TableColumn<GraphCommit, GraphCommit> graphColumn = new TableColumn<>("Graph");
    private List<CommitGraph.Row> rows = List.of();
    private List<Color> laneColours = DEFAULT_LANE_COLOURS;

    public DCommitGraph() {
        getStyleClass().add("d-commit-graph");
        getStylesheets().add(STYLESHEET);
        setPlaceholder(new Label("No commits."));
        setFixedCellSize(ROW_HEIGHT);
        getSelectionModel().setSelectionMode(SelectionMode.SINGLE);
        setColumnResizePolicy(CONSTRAINED_RESIZE_POLICY_ALL_COLUMNS);

        graphColumn.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue()));
        graphColumn.setCellFactory(c -> new GraphCell());
        TableColumn<GraphCommit, GraphCommit> description = new TableColumn<>("Description");
        description.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(c.getValue()));
        description.setCellFactory(c -> new DescriptionCell());
        description.setPrefWidth(420);
        getColumns().add(graphColumn);
        getColumns().add(description);
        // Description takes whatever room the others leave: they stop growing at their caps.
        getColumns().add(textColumn("Author", GraphCommit::author, 130, 220));
        getColumns().add(textColumn("Date", c -> DATE.format(c.time().atZone(ZoneId.systemDefault())), 125, 160));
        getColumns().add(textColumn("Commit", c -> shortId(c.id()), 70, 100));
        for (TableColumn<GraphCommit, ?> column : getColumns()) {
            column.setSortable(false);
            column.setReorderable(false);
        }
        sizeGraphColumn();

        setRowFactory(t -> {
            TableRow<GraphCommit> row = new TableRow<>() {
                @Override
                protected void updateItem(GraphCommit commit, boolean empty) {
                    super.updateItem(commit, empty);
                    setTooltip(empty || commit == null ? null : new Tooltip(tooltip(commit)));
                }
            };
            row.setOnMouseClicked(e -> {
                if (e.getButton() == MouseButton.PRIMARY && e.getClickCount() == 2 && !row.isEmpty()) {
                    fireOpen(row.getItem());
                }
            });
            return row;
        });
        setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER) {
                getSelectedCommit().ifPresent(this::fireOpen);
                e.consume();
            } else if (COPY.match(e)) {
                getSelectedCommit().ifPresent(commit -> {
                    ClipboardContent content = new ClipboardContent();
                    content.putString(commit.id());
                    Clipboard.getSystemClipboard().setContent(content);
                });
                e.consume();
            }
        });
    }

    /** Shows {@code commits}, children first. Replaces what was shown. */
    public void setCommits(List<GraphCommit> commits) {
        List<GraphCommit> copy = List.copyOf(commits);
        rows = CommitGraph.layout(copy);
        setItems(FXCollections.observableArrayList(copy));
        sizeGraphColumn();
    }

    /** The commits shown, children first. */
    public List<GraphCommit> getCommits() {
        return List.copyOf(getItems());
    }

    /** The selected commit, if any. */
    public Optional<GraphCommit> getSelectedCommit() {
        return Optional.ofNullable(getSelectionModel().getSelectedItem());
    }

    /** Called with the commit the user double-clicks or presses Enter on. */
    public void addOpenListener(Consumer<GraphCommit> listener) {
        openListeners.add(Objects.requireNonNull(listener, "listener"));
    }

    public void removeOpenListener(Consumer<GraphCommit> listener) {
        openListeners.remove(listener);
    }

    public List<Color> getLaneColours() {
        return laneColours;
    }

    /** The colours lanes cycle through. */
    public void setLaneColours(List<Color> colours) {
        if (colours.isEmpty()) {
            throw new IllegalArgumentException("At least one lane colour is needed");
        }
        laneColours = List.copyOf(colours);
        refresh();
    }

    /** The layout of the commits shown, one row each, for tests. */
    List<CommitGraph.Row> rows() {
        return rows;
    }

    TableColumn<GraphCommit, GraphCommit> graphColumn() {
        return graphColumn;
    }

    private void fireOpen(GraphCommit commit) {
        openListeners.forEach(listener -> listener.accept(commit));
    }

    private void sizeGraphColumn() {
        int lanes = Math.max(1, CommitGraph.maxWidth(rows));
        double width = Math.max(MIN_GRAPH_WIDTH, Math.min(MAX_GRAPH_WIDTH, lanes * LANE_WIDTH + 2 * GRAPH_PADDING));
        graphColumn.setMinWidth(width);
        graphColumn.setPrefWidth(width);
        graphColumn.setMaxWidth(width);
    }

    Color laneColour(int index) {
        return laneColours.get(index % laneColours.size());
    }

    private static String shortId(String id) {
        return id.length() > 7 ? id.substring(0, 7) : id;
    }

    static String tooltip(GraphCommit c) {
        StringBuilder text = new StringBuilder(c.subject()).append('\n')
                .append(c.author()).append(", ").append(DATE.format(c.time().atZone(ZoneId.systemDefault())))
                .append('\n').append(c.id());
        if (!c.refs().isEmpty()) {
            text.append('\n').append(String.join(", ", c.refs().stream().map(GraphCommit.Ref::name).toList()));
        }
        return text.append("\nDouble-click to inspect; Ctrl+C copies the id").toString();
    }

    private static TableColumn<GraphCommit, String> textColumn(String title, Function<GraphCommit, String> value,
            double width, double maxWidth) {
        TableColumn<GraphCommit, String> column = new TableColumn<>(title);
        column.setCellValueFactory(c -> new ReadOnlyObjectWrapper<>(value.apply(c.getValue())));
        column.setPrefWidth(width);
        column.setMaxWidth(maxWidth);
        return column;
    }

    /** The style class of a badge for {@code kind}, which gives its colour. */
    static String badgeClass(GraphCommit.Kind kind) {
        return "d-ref-" + kind.name().toLowerCase(java.util.Locale.ROOT);
    }

    // ---- cells ------------------------------------------------------------------------------

    /** One row's lanes, lines and dot. */
    private final class GraphCell extends TableCell<GraphCommit, GraphCommit> {

        private final Lanes lanes = new Lanes();

        GraphCell() {
            setPadding(Insets.EMPTY);
            setText(null);
            setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
        }

        @Override
        protected void updateItem(GraphCommit commit, boolean empty) {
            super.updateItem(commit, empty);
            int index = getIndex();
            if (empty || commit == null || index < 0 || index >= rows.size()) {
                setGraphic(null);
            } else {
                lanes.setRow(rows.get(index));
                setGraphic(lanes);
            }
        }
    }

    /** Draws a {@link CommitGraph.Row} at whatever height it is given. */
    final class Lanes extends Region {

        private CommitGraph.Row row;

        Lanes() {
            getStyleClass().add("d-graph-lanes");
            setMinSize(0, 0);
            setPrefSize(0, 0);
        }

        void setRow(CommitGraph.Row row) {
            this.row = row;
            requestLayout();
        }

        @Override
        protected void layoutChildren() {
            getChildren().clear();
            if (row == null) {
                return;
            }
            double height = getHeight();
            double mid = height / 2;
            for (CommitGraph.Line line : row.lines()) {
                double x1 = x(line.from());
                double x2 = x(line.to());
                // Lines run a pixel past the edge so anti-aliasing leaves no seam between rows.
                double y1 = line.upper() ? -1 : mid;
                double y2 = line.upper() ? mid : height + 1;
                Path path = new Path(new MoveTo(x1, y1));
                if (x1 == x2) {
                    path.getElements().add(new LineTo(x2, y2));
                } else {   // a smooth bend between lanes
                    double half = (y2 - y1) / 2;
                    path.getElements().add(new CubicCurveTo(x1, y1 + half, x2, y2 - half, x2, y2));
                }
                path.setStroke(laneColour(line.colour()));
                path.setStrokeWidth(2);
                path.setStrokeLineCap(StrokeLineCap.BUTT);
                path.setManaged(false);
                getChildren().add(path);
            }
            Circle dot = new Circle(x(row.lane()), mid, 4.5, laneColour(row.colour()));
            dot.getStyleClass().add("d-graph-dot");
            dot.setManaged(false);
            getChildren().add(dot);
        }

        /** The lines and dot drawn, for tests. */
        List<Node> shapes() {
            return List.copyOf(getChildren());
        }

        private double x(int lane) {
            return GRAPH_PADDING + lane * LANE_WIDTH + LANE_WIDTH / 2;
        }
    }

    /** The subject, after a badge for each ref. */
    private static final class DescriptionCell extends TableCell<GraphCommit, GraphCommit> {

        DescriptionCell() {
            setGraphicTextGap(6);
            setContentDisplay(ContentDisplay.LEFT);
        }

        @Override
        protected void updateItem(GraphCommit commit, boolean empty) {
            super.updateItem(commit, empty);
            if (empty || commit == null) {
                setText(null);
                setGraphic(null);
                return;
            }
            setText(commit.subject());
            if (commit.refs().isEmpty()) {
                setGraphic(null);
                return;
            }
            HBox badges = new HBox(4);
            for (GraphCommit.Ref ref : commit.refs()) {
                Label badge = new Label(ref.name());
                badge.getStyleClass().addAll("d-ref-badge", badgeClass(ref.kind()));
                badge.setMinWidth(Region.USE_PREF_SIZE);
                badges.getChildren().add(badge);
            }
            setGraphic(badges);
        }
    }
}
