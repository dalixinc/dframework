package com.dframework.builder.fx;

import java.util.List;
import java.util.function.Supplier;

import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;

import com.dframework.builder.DesignCheck;
import com.dframework.builder.Widget;
import com.dframework.builder.WidgetKind;
import com.dframework.fx.button.DToggleSwitch;
import com.dframework.fx.field.DTextField;
import com.dframework.fx.table.DTablePane;
import com.dframework.fx.table.DTableView;

/**
 * Makes the JavaFX nodes for one widget of a built Cartridge: the same ones in the builder's page as when it runs,
 * so what's built is what you get. The Swing builder's {@code Parts}, for JavaFX.
 */
final class Parts {

    /** What the table says before a connector has filled it. */
    static final String TABLE_EMPTY = "Rows from a connector appear here.";

    /**
     * One widget's nodes.
     *
     * @param row     everything for it, to put on the page
     * @param control what holds its value or shows what comes back: a field, list, switch, button, table or text
     */
    record Part(Node row, Node control) {
    }

    private Parts() {
    }

    /**
     * @param labelWidth how wide the labels beside fields and lists are, so they line up
     * @param hood       makes the Under the hood pane
     */
    static Part build(Widget w, double labelWidth, Supplier<Node> hood) {
        return switch (w.kind()) {
            case HEADING -> {
                Label heading = new Label(w.value("text"));
                heading.setWrapText(true);
                heading.setStyle("-fx-font-size: 1.45em; -fx-font-weight: bold;");
                heading.setPadding(new Insets(2, 0, 2, 0));
                yield new Part(heading, heading);
            }
            case TEXT -> {
                Label text = new Label(w.value("text"));
                text.setWrapText(true);
                text.setMinHeight(Region.USE_PREF_SIZE);
                text.setPadding(new Insets(2, 0, 2, 0));
                yield new Part(text, text);
            }
            case FIELD -> {
                DTextField field = new DTextField(w.value("value"));
                field.setPromptText(w.value("placeholder"));
                field.setPrefColumnCount(20);
                DesignCheck.validator(w.value("check"), w.value("label")).ifPresent(field::setValidator);
                field.setAccessibleText(w.value("label"));
                yield new Part(labelled(w.value("label"), field, labelWidth), field);
            }
            case CHOICE -> {
                ComboBox<String> choice = new ComboBox<>(FXCollections.observableArrayList(DesignCheck.options(w)));
                if (!choice.getItems().isEmpty()) {
                    choice.getSelectionModel().selectFirst();
                }
                choice.setAccessibleText(w.value("label"));
                yield new Part(labelled(w.value("label"), choice, labelWidth), choice);
            }
            case SWITCH -> {
                DToggleSwitch toggle = new DToggleSwitch(w.value("label"), w.isOn("on"));
                yield new Part(labelled("", toggle, labelWidth), toggle);
            }
            case BUTTON -> {
                Button button = new Button(w.value("label"));
                HBox row = new HBox(button);
                row.setAlignment(Pos.CENTER_LEFT);
                yield new Part(row, button);
            }
            case TABLE -> {
                DTableView<List<String>> table = new DTableView<>();
                table.setEmptyText(TABLE_EMPTY);
                Node body = w.isOn("search") ? new DTablePane<>(table, "Search the rows") : table;
                yield new Part(titled(w.value("label"), body), table);
            }
            case OUTPUT -> {
                TextArea text = new TextArea();
                text.setEditable(false);
                text.setPrefRowCount(6);
                text.setFont(Font.font("Monospaced", FontWeight.NORMAL, Font.getDefault().getSize()));
                text.setAccessibleText(w.value("label").isEmpty() ? "Output" : w.value("label"));
                yield new Part(titled(w.value("label"), text), text);
            }
            case UNDER_THE_HOOD -> {
                Node pane = hood.get();
                yield new Part(pane, pane);
            }
        };
    }

    private static Node labelled(String label, Node control, double labelWidth) {
        Label l = new Label(label);
        l.setLabelFor(control);
        l.setMinWidth(labelWidth);
        l.setPrefWidth(labelWidth);
        HBox row = new HBox(10, l, control);
        row.setAlignment(Pos.CENTER_LEFT);
        if (control instanceof Region r) {
            r.setMaxWidth(Double.MAX_VALUE);
            HBox.setHgrow(r, Priority.ALWAYS);
        }
        return row;
    }

    private static Node titled(String label, Node body) {
        if (body instanceof Region r) {
            r.setMaxHeight(Double.MAX_VALUE);
        }
        if (label.isBlank()) {
            return body;
        }
        VBox box = new VBox(4, new Label(label), body);
        VBox.setVgrow(body, Priority.ALWAYS);
        return box;
    }

    /** How wide the labels need to be, for the widest of them in {@code widgets}. */
    static double labelWidth(List<Widget> widgets) {
        double widest = 60;
        for (Widget w : widgets) {
            if (w.kind() == WidgetKind.FIELD || w.kind() == WidgetKind.CHOICE) {
                javafx.scene.text.Text measure = new javafx.scene.text.Text(w.value("label"));
                widest = Math.max(widest, Math.ceil(measure.getLayoutBounds().getWidth()) + 4);
            }
        }
        return Math.min(widest, 220);
    }
}
