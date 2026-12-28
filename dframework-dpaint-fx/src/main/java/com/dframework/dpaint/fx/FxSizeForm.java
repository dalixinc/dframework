package com.dframework.dpaint.fx;

import com.dframework.dpaint.Document;
import com.dframework.dpaint.NewSize;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.Spinner;
import javafx.scene.control.SpinnerValueFactory;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.GridPane;
import javafx.util.StringConverter;

/** A width and a height, for a new picture or to scale this one. */
final class FxSizeForm extends GridPane {

    private final NewSize size;
    final Spinner<Double> width = spinner("Width");
    final Spinner<Double> height = spinner("Height");
    final RadioButton pixels = new RadioButton("Pixels");
    final RadioButton percent = new RadioButton("Percentage");
    final CheckBox kept = new CheckBox("Keep the proportions");
    final CheckBox animation = new CheckBox("An animation, with frames");
    final Label result = new Label();
    private boolean setting;

    FxSizeForm(NewSize size, boolean scaling) {
        this.size = size;
        setHgap(10);
        setVgap(8);
        ToggleGroup units = new ToggleGroup();
        pixels.setToggleGroup(units);
        percent.setToggleGroup(units);
        pixels.setSelected(true);
        kept.setSelected(size.isKept());
        width.valueProperty().addListener((o, was, now) -> set(() -> size.setWidth(now)));
        height.valueProperty().addListener((o, was, now) -> set(() -> size.setHeight(now)));
        percent.selectedProperty().addListener((o, was, now) -> set(() -> size.setPercent(now)));
        kept.selectedProperty().addListener((o, was, now) -> set(() -> size.setKept(now)));

        int row = 0;
        if (scaling) {
            addRow(row++, pixels, percent);
        }
        addRow(row++, new Label("Width"), width);
        addRow(row++, new Label("Height"), height);
        if (scaling) {
            add(kept, 0, row++, 2, 1);
        } else {
            animation.setSelected(size.isAnimation());
            animation.selectedProperty().addListener((o, was, now) -> size.setAnimation(now));
            add(animation, 0, row++, 2, 1);
        }
        add(result, 0, row, 2, 1);
        set(() -> { });
    }

    private static Spinner<Double> spinner(String name) {
        SpinnerValueFactory<Double> values = new SpinnerValueFactory.DoubleSpinnerValueFactory(0, 1_000_000, 1, 1);
        values.setConverter(new StringConverter<>() {
            private final DecimalFormat format = new DecimalFormat("0.##", DecimalFormatSymbols.getInstance(Locale.ROOT));

            @Override
            public String toString(Double number) {
                return number == null ? "" : format.format(number);
            }

            @Override
            public Double fromString(String text) {
                try {
                    return Double.valueOf(text.strip().replace(',', '.'));
                } catch (NumberFormatException e) {
                    return values.getValue();   // the last number stays
                }
            }
        });
        Spinner<Double> spinner = new Spinner<>(values);
        spinner.setEditable(true);
        spinner.setPrefWidth(130);
        spinner.setAccessibleText(name);
        return spinner;
    }

    private void set(Runnable change) {
        if (setting) {
            return;
        }
        setting = true;
        change.run();
        width.getValueFactory().setValue(size.width());
        height.getValueFactory().setValue(size.height());
        result.setText(Document.size(size.pixelsWide(), size.pixelsHigh()));
        setting = false;
    }

    /** Takes in anything still being typed. */
    void finish() {
        width.commitValue();
        height.commitValue();
    }
}
