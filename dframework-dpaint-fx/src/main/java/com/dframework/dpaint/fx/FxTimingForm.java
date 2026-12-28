package com.dframework.dpaint.fx;

import com.dframework.dpaint.Timing;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.GridPane;

/** How long frames are shown, and how often an animation repeats. */
final class FxTimingForm extends GridPane {

    final Spinner<Double> seconds;
    final CheckBox every = new CheckBox("Show every frame for this long");
    final Spinner<Integer> percent;
    final RadioButton forever = new RadioButton("For ever");
    final RadioButton some = new RadioButton("This many times after the first");
    final Spinner<Integer> times;

    FxTimingForm(Timing now, boolean several) {
        setHgap(8);
        setVgap(8);
        seconds = spinner(new SpinnerValueFactory.DoubleSpinnerValueFactory(Timing.SHORTEST, Timing.LONGEST, now.seconds(), 0.05),
                "Show this frame for, in seconds");
        percent = spinner(new SpinnerValueFactory.IntegerSpinnerValueFactory(Timing.SLOWEST, Timing.FASTEST, now.percent(), 10),
                "Speed of the whole animation, as a percentage");
        times = spinner(new SpinnerValueFactory.IntegerSpinnerValueFactory(0, Timing.MOST_TIMES, now.times()), "Times it repeats");
        every.setSelected(now.every());
        every.setDisable(!several);
        ToggleGroup repeats = new ToggleGroup();
        repeats.getToggles().addAll(forever, some);
        (now.forever() ? forever : some).setSelected(true);
        times.disableProperty().bind(some.selectedProperty().not());

        addRow(0, new Label("Show this frame for"), seconds, new Label("seconds"));
        add(every, 0, 1, 3, 1);
        addRow(2, new Label("Speed of the whole animation"), percent, new Label("% (200 is twice as fast)"));
        add(new Label("Repeat it"), 0, 3);
        add(forever, 0, 4, 3, 1);
        addRow(5, some, times);
    }

    private static <T> Spinner<T> spinner(SpinnerValueFactory<T> values, String name) {
        Spinner<T> spinner = new Spinner<>(values);
        spinner.setEditable(true);
        spinner.setPrefWidth(110);
        spinner.setAccessibleText(name);
        spinner.getEditor().setAccessibleText(name);
        return spinner;
    }

    /** What's chosen, with anything still being typed. */
    Timing timing() {
        for (Spinner<?> spinner : new Spinner<?>[] {seconds, percent, times}) {
            try {
                spinner.commitValue();
            } catch (RuntimeException notANumber) {
                // the last number stays
            }
        }
        return new Timing(seconds.getValue(), every.isSelected(), percent.getValue(), forever.isSelected(), times.getValue());
    }
}
