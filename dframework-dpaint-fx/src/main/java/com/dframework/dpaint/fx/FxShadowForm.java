package com.dframework.dpaint.fx;

import com.dframework.dpaint.Colours;
import com.dframework.dpaint.Shadow;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Consumer;
import javafx.animation.PauseTransition;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ColorPicker;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.layout.GridPane;
import javafx.scene.paint.Color;
import javafx.util.Duration;

/** Where a shadow falls, and how it looks. The picture shows it as it's changed. */
final class FxShadowForm extends GridPane {

    final Map<Shadow.Kind, Slider> sliders = new EnumMap<>(Shadow.Kind.class);
    final ColorPicker colour;
    final CheckBox every = new CheckBox("Every frame, not only this one");
    private final Consumer<Shadow> show;
    private final PauseTransition soon = new PauseTransition(Duration.millis(40));

    FxShadowForm(Shadow last, boolean animated, Consumer<Shadow> show) {
        super(8, 8);
        this.show = show;
        soon.setOnFinished(e -> show.accept(shadow()));
        int row = 0;
        for (Shadow.Kind kind : Shadow.Kind.values()) {
            sliders.put(kind, FxFiltersForm.slider(this, row++, kind, last.amount(kind), soon::playFromStart));
        }
        colour = new ColorPicker(Color.web(Colours.hex(last.colour())));
        colour.setAccessibleText("The shadow's colour");
        colour.valueProperty().addListener((o, was, now) -> soon.playFromStart());
        addRow(row++, new Label("Colour"), colour);
        every.setSelected(true);
        if (animated) {
            add(every, 0, row, 3, 1);
        }
    }

    Shadow shadow() {
        Shadow shadow = Shadow.USUAL.withColour(FxPaintView.rgb(colour.getValue()));
        for (Map.Entry<Shadow.Kind, Slider> each : sliders.entrySet()) {
            shadow = shadow.with(each.getKey(), (int) Math.round(each.getValue().getValue()));
        }
        return shadow;
    }

    /** Shows what's chosen now, if it isn't shown yet. */
    void finish() {
        soon.stop();
        show.accept(shadow());
    }

    void stop() {
        soon.stop();
    }
}
