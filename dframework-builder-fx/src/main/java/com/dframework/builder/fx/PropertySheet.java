package com.dframework.builder.fx;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;

import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Control;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.image.ImageView;
import javafx.scene.layout.VBox;
import javafx.scene.text.Font;

import com.dframework.builder.Property;
import com.dframework.fx.FxIcons;

/**
 * The builder's property sheet, for JavaFX: a label and a control for each property of what's selected, each change
 * passed on as it's made. Names are passed on when Enter is pressed or the box is left, since renaming changes what
 * refers to them.
 */
final class PropertySheet extends VBox {

    private final Label title = new Label(" ");

    PropertySheet() {
        super(2);
        setPadding(new Insets(8, 10, 8, 10));
        setFillWidth(true);
        title.setStyle("-fx-font-weight: bold;");
    }

    /** Shows only {@code message}, such as "Select a widget on the page". */
    void empty(String message) {
        Label l = new Label(message);
        l.setWrapText(true);
        l.setOpacity(0.65);
        getChildren().setAll(l);
    }

    /**
     * Shows {@code properties}.
     *
     * @param heading what's being changed, such as "Field title"
     * @param current each property's value now
     * @param change  called with a property's name and its new value
     * @param choices for a widget or connector property, what can be chosen
     */
    void show(String heading, List<Property> properties, Function<String, String> current,
            BiConsumer<String, String> change, Function<Property, List<String>> choices) {
        getChildren().clear();
        title.setText(heading);
        getChildren().add(title);
        for (Property p : properties) {
            Label label = new Label(p.label());
            Control control = control(p, current.apply(p.name()), value -> change.accept(p.name(), value), choices);
            label.setLabelFor(control);
            if (!p.tip().isEmpty()) {
                label.setTooltip(new Tooltip(p.tip()));
                control.setTooltip(new Tooltip(p.tip()));
            }
            control.setAccessibleText(p.label());
            control.setMaxWidth(Double.MAX_VALUE);
            VBox.setMargin(label, new Insets(8, 0, 0, 0));
            getChildren().addAll(label, control);
        }
    }

    /** The control for the property labelled {@code label}, for tests. */
    Control control(String label) {
        for (int i = 0; i + 1 < getChildren().size(); i++) {
            if (getChildren().get(i) instanceof Label l && l.getText().equals(label)
                    && getChildren().get(i + 1) instanceof Control c) {
                return c;
            }
        }
        throw new IllegalArgumentException("No property labelled " + label);
    }

    String heading() {
        return title.getText();
    }

    private static Control control(Property p, String value, Consumer<String> set,
            Function<Property, List<String>> choices) {
        return switch (p.type()) {
            case TEXT -> {
                TextField field = new TextField(value);
                field.setPrefColumnCount(8);
                if (p.name().equals("id")) {
                    field.setOnAction(e -> set.accept(field.getText().strip()));
                    field.focusedProperty().addListener((o, was, now) -> {
                        if (!now) {
                            set.accept(field.getText().strip());
                        }
                    });
                } else {
                    field.textProperty().addListener((o, was, now) -> set.accept(now));
                }
                yield field;
            }
            case LONG_TEXT -> {
                TextArea area = new TextArea(value);
                boolean words = p.name().equals("text");
                area.setPrefRowCount(words ? 3 : 6);
                area.setPrefColumnCount(8);
                area.setWrapText(words);
                if (!words) {
                    area.setFont(Font.font("Monospaced", Font.getDefault().getSize()));
                }
                area.textProperty().addListener((o, was, now) -> set.accept(now));
                yield area;
            }
            case YES_NO -> {
                CheckBox box = new CheckBox("Yes");
                box.setSelected(value.equals("true"));
                box.selectedProperty().addListener((o, was, now) -> set.accept(Boolean.toString(now)));
                yield box;
            }
            case CHOICE, WIDGET, CONNECTOR -> {
                List<String> options = p.type() == Property.Type.CHOICE ? p.choices() : choices.apply(p);
                ComboBox<String> box = new ComboBox<>(FXCollections.observableArrayList(options));
                if (!options.contains(value)) {
                    box.getItems().add(0, value);
                }
                box.setValue(value);
                if (p.name().equals("icon")) {
                    box.setCellFactory(list -> new IconCell());
                    box.setButtonCell(new IconCell());
                    box.setVisibleRowCount(12);
                }
                box.valueProperty().addListener((o, was, now) -> set.accept(now == null ? "" : now));
                yield box;
            }
        };
    }

    /** Each of DFramework's icons beside its name, so they can be told apart. */
    private static final class IconCell extends ListCell<String> {
        @Override
        protected void updateItem(String id, boolean empty) {
            super.updateItem(id, empty);
            setText(empty || id == null ? null : id);
            setGraphic(empty || id == null ? null : FxIcons.small(id, 16).map(ImageView::new).orElse(null));
            setGraphicTextGap(8);
        }
    }
}
