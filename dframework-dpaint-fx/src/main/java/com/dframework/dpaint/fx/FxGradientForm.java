package com.dframework.dpaint.fx;

import com.dframework.dpaint.Colours;
import com.dframework.dpaint.Gradient;
import com.dframework.dpaint.Gradient.Where;
import java.util.EnumMap;
import java.util.Map;
import javafx.scene.control.ColorPicker;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Rectangle;

/** A gradient's two colours, which way they blend, and what they fill. */
final class FxGradientForm extends VBox {

    final ColorPicker from;
    final ColorPicker to;
    final RadioButton across = new RadioButton("Across, from left to right");
    final RadioButton down = new RadioButton("Down, from top to bottom");
    final Map<Where, RadioButton> wheres = new EnumMap<>(Where.class);
    private final Rectangle sample = new Rectangle(280, 60);

    FxGradientForm(Gradient last, boolean part) {
        super(8);
        from = picker(last.from(), "The first colour");
        to = picker(last.to(), "The second colour");
        GridPane colours = new GridPane(8, 8);
        colours.addRow(0, new Label("From"), from);
        colours.addRow(1, new Label("To"), to);
        ToggleGroup ways = new ToggleGroup();
        ways.getToggles().addAll(across, down);
        (last.down() ? down : across).setSelected(true);
        down.selectedProperty().addListener((o, was, now) -> show());
        sample.setStroke(Color.GRAY);
        getChildren().addAll(colours, sample, across, down, new Label("Fill"));
        ToggleGroup group = new ToggleGroup();
        for (Where where : Where.values()) {
            RadioButton button = new RadioButton(where.label());
            button.setToggleGroup(group);
            button.setSelected(where == last.where());
            button.setDisable(where == Where.PART && !part);
            wheres.put(where, button);
            getChildren().add(button);
        }
        show();
    }

    private ColorPicker picker(int rgb, String name) {
        ColorPicker picker = new ColorPicker(Color.web(Colours.hex(rgb)));
        picker.setAccessibleText(name);
        picker.valueProperty().addListener((o, was, now) -> show());
        return picker;
    }

    private void show() {
        sample.setFill(new LinearGradient(0, 0, down.isSelected() ? 0 : 1, down.isSelected() ? 1 : 0, true,
                CycleMethod.NO_CYCLE, new Stop(0, from.getValue()), new Stop(1, to.getValue())));
    }

    Gradient gradient() {
        Where where = wheres.entrySet().stream().filter(each -> each.getValue().isSelected()).findFirst().orElseThrow().getKey();
        return new Gradient(FxPaintView.rgb(from.getValue()), FxPaintView.rgb(to.getValue()), down.isSelected(), where);
    }
}
