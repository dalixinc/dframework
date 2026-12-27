package com.dframework.dvisualiser.fx;

import com.dframework.dvisualiser.Bounds;
import com.dframework.dvisualiser.Graph;
import com.dframework.dvisualiser.Palette;
import com.dframework.dvisualiser.Range;
import com.dframework.dvisualiser.Sheet;
import com.dframework.fx.FxIcons;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Supplier;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.control.SplitPane;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.util.converter.DefaultStringConverter;

/** The equations, their letters and the range on the left, and their graph on the right. It's drawn again as you type. */
final class FxEquationsView extends BorderPane {

    /** One equation's row. */
    final class Row extends VBox {
        final Sheet.Line line;
        final TextField text;
        final CheckBox show = new CheckBox();
        final Button remove;
        final Label problem = problem();
        private final Rectangle swatch = new Rectangle(12, 12);

        Row(Sheet.Line line) {
            super(2);
            this.line = line;
            text = field(line.text(), "Equation", typed -> {
                line.setText(typed);
                refresh();
            });
            text.setOnAction(e -> addEquation());
            HBox.setHgrow(text, Priority.ALWAYS);
            show.setSelected(true);
            show.setAccessibleText("Show it on the graph");
            show.setTooltip(new Tooltip("Show it on the graph"));
            show.setMinWidth(Region.USE_PREF_SIZE);
            show.selectedProperty().addListener((o, was, now) -> {
                line.setShown(now);
                refresh();
            });
            remove = button("delete", "\u00d7", "Remove this equation", () -> {
                sheet.remove(line);
                rows.remove(this);
                rowsBox.getChildren().setAll(rows);
                refresh();
            });
            HBox top = new HBox(6, show, swatch, text, remove);
            top.setAlignment(Pos.CENTER_LEFT);
            getChildren().addAll(top, problem);
        }

        void shade(boolean dark) {
            int rgb = Palette.rgb(line.colour(), dark);
            swatch.setFill(Color.rgb(rgb >> 16 & 0xFF, rgb >> 8 & 0xFF, rgb & 0xFF));
        }
    }

    /** One letter's box. */
    final class LetterRow extends VBox {
        final TextField value;
        final Label problem = problem();

        LetterRow(String letter) {
            super(2);
            Label label = new Label(letter + " =");
            label.setMinWidth(28);
            value = field(sheet.letterText(letter), "Value of " + letter, typed -> {
                sheet.setLetter(letter, typed);
                refresh();
            });
            label.setLabelFor(value);
            HBox.setHgrow(value, Priority.ALWAYS);
            HBox top = new HBox(6, label, value);
            top.setAlignment(Pos.CENTER_LEFT);
            getChildren().addAll(top, problem);
        }
    }

    /** An axis's range: a spinner for each end, and what's wrong with them. */
    final class RangeRow extends VBox {
        final Spinner<String> from;
        final Spinner<String> to;
        final Label problem = problem();
        private final Bounds bounds;
        private final Supplier<Range> shown;
        private boolean setting;

        /** @param shown this axis's range on the graph now */
        RangeRow(Bounds bounds, String axis, Supplier<Range> shown) {
            super(4);
            this.bounds = bounds;
            this.shown = shown;
            from = spinner("Lowest " + axis, true);
            to = spinner("Highest " + axis, false);
            Label fromLabel = new Label("From");
            Label toLabel = new Label("to");
            fromLabel.setMinWidth(Region.USE_PREF_SIZE);
            toLabel.setMinWidth(Region.USE_PREF_SIZE);
            HBox boxes = new HBox(6, fromLabel, from, toLabel, to);
            boxes.setAlignment(Pos.CENTER_LEFT);
            getChildren().addAll(boxes, problem);
        }

        /** The box takes anything that comes to a number, or nothing. The sheet reads it, not the spinner. */
        private Spinner<String> spinner(String name, boolean low) {
            SpinnerValueFactory<String> arrows = new SpinnerValueFactory<>() {
                @Override
                public void decrement(int presses) {
                    press(low, false);
                }

                @Override
                public void increment(int presses) {
                    press(low, true);
                }
            };
            arrows.setConverter(new DefaultStringConverter());
            arrows.setValue("");
            Spinner<String> spinner = new Spinner<>(arrows);
            spinner.setEditable(true);
            spinner.setAccessibleText(name);
            spinner.getEditor().setAccessibleText(name);
            spinner.getEditor().setPromptText("auto");
            spinner.getEditor().setPrefColumnCount(3);
            spinner.getEditor().setStyle("-fx-padding: 6 2 6 6;");   // room for -1200000
            spinner.getEditor().textProperty().addListener((o, was, now) -> typed());
            spinner.setMinWidth(60);
            spinner.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(spinner, Priority.ALWAYS);
            return spinner;
        }

        private void press(boolean low, boolean up) {
            bounds.press(low, up, shown.get());
            setting = true;
            put(from, bounds.from());
            put(to, bounds.to());
            setting = false;
            refresh();
        }

        private static void put(Spinner<String> spinner, String text) {
            spinner.getValueFactory().setValue(text);
            spinner.getEditor().setText(text);
        }

        private void typed() {
            if (!setting) {
                bounds.set(from.getEditor().getText(), to.getEditor().getText());
                refresh();
            }
        }
    }

    /** The graph, on a canvas the size of the space it's given. */
    private final class Picture extends Region {
        private final Canvas canvas = new Canvas();
        // Never shown: CSS gives it the theme's text colour and font, which the drawing uses.
        private final Label style = new Label();

        Picture() {
            style.setManaged(false);
            style.setVisible(false);
            getChildren().addAll(canvas, style);
            setMinSize(200, 100);
            style.textFillProperty().addListener((o, was, now) -> draw());
            style.fontProperty().addListener((o, was, now) -> draw());
        }

        @Override
        protected void layoutChildren() {
            canvas.setWidth(snapSizeX(getWidth()));
            canvas.setHeight(snapSizeY(getHeight()));
            draw();
        }

        void draw() {
            Color ink = style.getTextFill() instanceof Color colour ? colour : Color.BLACK;
            rows.forEach(row -> row.shade(FxGraphPen.isDark(ink)));
            canvas.getGraphicsContext2D().clearRect(0, 0, canvas.getWidth(), canvas.getHeight());
            if (graph != null && canvas.getWidth() > 0 && canvas.getHeight() > 0) {
                graph.draw(new FxGraphPen(canvas.getGraphicsContext2D(), style.getFont(), ink), canvas.getWidth(),
                        canvas.getHeight());
            }
        }
    }

    private final Sheet sheet;
    final List<Row> rows = new ArrayList<>();
    final Map<String, LetterRow> letters = new LinkedHashMap<>();
    final RangeRow x;
    final RangeRow y;
    final Button add;
    private final VBox rowsBox = new VBox(6);
    private final VBox lettersBox = new VBox(6);
    private final Label lettersHeading = heading("Values");
    private final ScrollPane left;
    private final Picture picture = new Picture();
    Graph graph;

    FxEquationsView(Sheet sheet) {
        this.sheet = sheet;
        add = button("add", "+", "Add an equation (Enter, in an equation)", this::addEquation);
        Region space = new Region();
        HBox.setHgrow(space, Priority.ALWAYS);
        HBox head = new HBox(heading("Equations"), space, add);
        head.setAlignment(Pos.CENTER_LEFT);

        x = new RangeRow(sheet.x(), "x", () -> graph.x());
        y = new RangeRow(sheet.y(), "y", () -> graph.y());
        Label hint = new Label("Leave both ends empty for a range that shows the curves.");
        hint.setWrapText(true);
        hint.setMinHeight(Region.USE_PREF_SIZE);

        VBox column = new VBox(8, head, rowsBox, lettersHeading, lettersBox, heading("Range of x"), x,
                heading("Range of y"), y, hint);
        column.setPadding(new Insets(10));
        left = new ScrollPane(column);
        left.setFitToWidth(true);
        left.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        left.setMinWidth(200);
        left.setPrefWidth(310);
        left.setStyle("-fx-background-color: transparent;");
        picture.setAccessibleText("Graph");
        SplitPane split = new SplitPane(left, picture);
        SplitPane.setResizableWithParent(left, false);
        split.setDividerPositions(0.37);
        split.setStyle("-fx-background-color: transparent; -fx-padding: 0;");
        setCenter(split);

        sheet.lines().forEach(line -> rows.add(new Row(line)));
        rowsBox.getChildren().setAll(rows);
        refresh();
    }

    /** Adds an empty equation, ready to type in. */
    void addEquation() {
        Row row = new Row(sheet.add(""));
        row.text.setPromptText("such as y = 2x + 1");
        rows.add(row);
        rowsBox.getChildren().setAll(rows);
        refresh();
        row.text.requestFocus();
        Platform.runLater(() -> {
            double below = rowsBox.getBoundsInParent().getMaxY() - left.getViewportBounds().getHeight();
            double room = left.getContent().getBoundsInLocal().getHeight() - left.getViewportBounds().getHeight();
            if (below > 0 && room > 0) {
                left.setVvalue(Math.max(left.getVvalue(), Math.min(1, below / room)));
            }
        });
    }

    /** Puts the cursor in this range. */
    void choose(RangeRow range) {
        range.from.getEditor().requestFocus();
    }

    /** Works the graph out again, and shows what's wrong beside each thing that is. */
    private void refresh() {
        graph = sheet.graph();
        rows.forEach(row -> say(row.problem, row.line.problem()));
        if (!List.copyOf(letters.keySet()).equals(List.copyOf(sheet.letters()))) {
            Map<String, LetterRow> before = Map.copyOf(letters);
            letters.clear();
            sheet.letters().forEach(letter -> letters.put(letter,
                    before.containsKey(letter) ? before.get(letter) : new LetterRow(letter)));
            lettersBox.getChildren().setAll(letters.values());
        }
        show(lettersHeading, !letters.isEmpty());
        show(lettersBox, !letters.isEmpty());
        letters.forEach((letter, row) -> say(row.problem, sheet.letterProblem(letter)));
        say(x.problem, sheet.x().problem());
        say(y.problem, sheet.y().problem());
        picture.draw();
    }

    private static void say(Label where, String what) {
        where.setText(what);
        show(where, !what.isEmpty());
    }

    private static void show(Node part, boolean shown) {
        part.setVisible(shown);
        part.setManaged(shown);
    }

    private static Label heading(String text) {
        Label heading = new Label(text);
        heading.setStyle("-fx-font-weight: bold;");
        return heading;
    }

    /** Words that wrap to the width there is, in red. */
    private static Label problem() {
        Label words = new Label();
        words.setWrapText(true);
        words.setMinHeight(Region.USE_PREF_SIZE);
        words.setStyle("-fx-text-fill: #E0443E;");
        show(words, false);
        return words;
    }

    private static TextField field(String text, String name, Consumer<String> typed) {
        TextField field = new TextField(text);
        field.setAccessibleText(name);
        field.textProperty().addListener((o, was, now) -> typed.accept(now));
        return field;
    }

    /** @param text what it says when the icon set, Classic, has no such icon */
    private static Button button(String icon, String text, String tip, Runnable action) {
        Button button = new Button();
        button.setTooltip(new Tooltip(tip));
        button.setAccessibleText(tip);
        button.setMinWidth(Region.USE_PREF_SIZE);
        button.setStyle("-fx-padding: 4; -fx-background-color: transparent; -fx-border-color: transparent;");
        Runnable set = () -> {
            button.setGraphic(FxIcons.view(FxIcons.small(icon, 16), 16));
            button.setText(button.getGraphic() == null ? text : null);
        };
        set.run();
        FxIcons.onChange(set);
        button.setOnAction(e -> action.run());
        return button;
    }
}
