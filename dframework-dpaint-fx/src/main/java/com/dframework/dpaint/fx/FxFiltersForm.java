package com.dframework.dpaint.fx;

import com.dframework.dpaint.Filters;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Consumer;
import javafx.animation.PauseTransition;
import javafx.geometry.HPos;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.Slider;
import javafx.scene.layout.GridPane;
import javafx.util.Duration;

/** A slider for each filter. The picture shows how it looks as they're moved. */
final class FxFiltersForm extends GridPane {

    final Map<Filters.Kind, Slider> sliders = new EnumMap<>(Filters.Kind.class);
    final CheckBox every = new CheckBox("Every frame, not only this one");
    private final Consumer<Filters> show;
    /** A large picture takes a moment, so it's done when the slider rests. */
    private final PauseTransition soon = new PauseTransition(Duration.millis(40));

    FxFiltersForm(boolean animated, Consumer<Filters> show) {
        super(8, 8);
        this.show = show;
        soon.setOnFinished(e -> show.accept(filters()));
        int row = 0;
        for (Filters.Kind kind : Filters.Kind.values()) {
            Slider slider = new Slider(kind.least(), kind.most(), 0);
            slider.setAccessibleText(kind.label());
            slider.setBlockIncrement(1);
            slider.setPrefWidth(200);
            Label value = new Label("0");
            value.setMinWidth(36);
            GridPane.setHalignment(value, HPos.RIGHT);
            slider.valueProperty().addListener((o, was, now) -> {
                value.setText(String.valueOf(Math.round(now.doubleValue())));
                soon.playFromStart();
            });
            sliders.put(kind, slider);
            addRow(row++, new Label(kind.label()), slider, value);
        }
        every.setSelected(true);
        if (animated) {
            add(every, 0, row++, 3, 1);
        }
        Button back = new Button("Set them all to 0");
        back.setOnAction(e -> sliders.values().forEach(slider -> slider.setValue(0)));
        add(back, 0, row, 3, 1);
    }

    Filters filters() {
        Filters filters = Filters.NONE;
        for (Map.Entry<Filters.Kind, Slider> each : sliders.entrySet()) {
            filters = filters.with(each.getKey(), (int) Math.round(each.getValue().getValue()));
        }
        return filters;
    }

    /** Shows what's chosen now, if it isn't shown yet. */
    void finish() {
        soon.stop();
        show.accept(filters());
    }

    void stop() {
        soon.stop();
    }
}
