package com.dframework.dpaint.fx;

import com.dframework.dpaint.Layer;
import com.dframework.dpaint.Studio;
import java.util.List;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ContentDisplay;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.Slider;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/** The picture's layers, the top one first, and what can be done with them. */
final class FxLayersPanel extends VBox {

    /** What the screen does when something here is used. */
    interface Actions {
        void choose(int layer);

        void name(int layer, String name);

        void show(int layer, boolean visible);

        void fade(int layer, int opacity);

        void add();

        void copy();

        void remove();

        void move(int by);

        void merge();
    }

    private final Studio studio;
    private final Actions actions;
    final ListView<Layer> list = new ListView<>();
    final Slider opacity = new Slider(0, 100, 100);
    private final Label faded = new Label();
    final Button add;
    final Button copy;
    final Button remove;
    final Button up;
    final Button down;
    final Button merge;
    private List<Layer> shown = List.of();
    private boolean setting;

    FxLayersPanel(Studio studio, Actions actions) {
        super(5);
        this.studio = studio;
        this.actions = actions;
        setPadding(new Insets(4, 6, 6, 6));
        setPrefWidth(186);
        setMinWidth(186);

        list.setEditable(true);
        list.setAccessibleText("Layers");
        list.setTooltip(new Tooltip("The top layer is first. Tick a layer to show it, and double-click its name to change it"));
        list.setCellFactory(view -> new Row());
        list.setMinHeight(60);
        list.getSelectionModel().selectedIndexProperty().addListener((o, was, now) -> {
            int row = now.intValue();
            if (!setting && row >= 0 && layer(row) != studio.layer()) {
                actions.choose(layer(row));
            }
        });
        VBox.setVgrow(list, Priority.ALWAYS);

        add = button("Add", "Add an empty layer above this one", actions::add);
        copy = button("Copy", "Add a copy of this layer above it", actions::copy);
        remove = button("Delete", "Take this layer away", actions::remove);
        merge = button("Merge", "Make this layer and the one below it into one", actions::merge);
        up = button("Up", "Move this layer up", () -> actions.move(1));
        down = button("Down", "Move this layer down", () -> actions.move(-1));
        GridPane buttons = new GridPane(4, 4);
        buttons.addColumn(0, add, up, merge);
        buttons.addColumn(1, copy, down, remove);
        for (Button each : List.of(add, copy, up, down, merge, remove)) {
            GridPane.setHgrow(each, Priority.ALWAYS);
        }
        opacity.setAccessibleText("Opacity");
        opacity.setTooltip(new Tooltip("How solid this layer is"));
        opacity.valueProperty().addListener((o, was, now) -> {
            if (!setting) {
                actions.fade(studio.layer(), (int) Math.round(now.doubleValue()));
            }
        });
        getChildren().addAll(new Label("Layers"), list, faded, opacity, buttons);
        refresh();
    }

    private static Button button(String words, String hint, Runnable run) {
        Button button = new Button(words);
        button.setTooltip(new Tooltip(hint));
        button.setPadding(new Insets(4, 6, 4, 6));
        button.setMaxWidth(Double.MAX_VALUE);
        button.setPrefWidth(84);
        button.setOnAction(e -> run.run());
        return button;
    }

    /** The top layer is on the first row. */
    private int layer(int row) {
        return shown.size() - 1 - row;
    }

    void refresh() {
        setting = true;
        List<Layer> now = studio.picture().layers();
        if (!now.equals(shown)) {
            shown = now;
            list.edit(-1);
            list.getItems().setAll(now.reversed());
        }
        int layer = studio.layer();
        int row = shown.size() - 1 - layer;
        if (list.getSelectionModel().getSelectedIndex() != row) {
            list.getSelectionModel().clearAndSelect(row);
            list.scrollTo(Math.max(0, row - 1));
        }
        if (Math.round(opacity.getValue()) != shown.get(layer).opacity()) {
            opacity.setValue(shown.get(layer).opacity());
        }
        faded.setText("Opacity: " + shown.get(layer).opacity() + "%");
        remove.setDisable(shown.size() == 1);
        up.setDisable(layer == shown.size() - 1);
        down.setDisable(layer == 0);
        merge.setDisable(layer == 0);
        setting = false;
    }

    private final class Row extends ListCell<Layer> {

        private final CheckBox visible = new CheckBox();
        private final Label name = new Label();
        private final TextField typed = new TextField();
        private final HBox row = new HBox(4, visible, name);

        Row() {
            setContentDisplay(ContentDisplay.GRAPHIC_ONLY);
            setPadding(new Insets(3, 6, 3, 6));
            row.setAlignment(Pos.CENTER_LEFT);
            name.setMinWidth(0);
            // The row is as wide as the list, so that a long name is cut short rather than scrolled.
            setPrefWidth(0);
            visible.setOnAction(e -> actions.show(layer(getIndex()), visible.isSelected()));
            typed.setPrefWidth(120);
            typed.setOnAction(e -> commit());
            typed.setOnKeyPressed(e -> {
                if (e.getCode() == KeyCode.ESCAPE) {
                    e.consume();
                    cancelEdit();
                }
            });
            typed.focusedProperty().addListener((o, was, now) -> {
                if (!now && isEditing()) {
                    commit();
                }
            });
        }

        private void commit() {
            int which = layer(getIndex());
            String now = typed.getText();
            cancelEdit();
            actions.name(which, now);
        }

        @Override
        public void startEdit() {
            super.startEdit();
            if (isEditing()) {
                typed.setText(getItem().name());
                row.getChildren().set(1, typed);
                typed.requestFocus();
                typed.selectAll();
            }
        }

        @Override
        public void cancelEdit() {
            super.cancelEdit();
            row.getChildren().set(1, name);
        }

        @Override
        protected void updateItem(Layer layer, boolean empty) {
            super.updateItem(layer, empty);
            setGraphic(empty ? null : row);
            if (!empty && layer != null) {
                visible.setSelected(layer.visible());
                visible.setAccessibleText("Show " + layer.name());
                name.setText(layer.name());
            }
        }
    }
}
