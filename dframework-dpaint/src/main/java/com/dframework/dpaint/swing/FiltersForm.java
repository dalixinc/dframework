package com.dframework.dpaint.swing;

import com.dframework.dpaint.Amount;
import com.dframework.dpaint.Filters;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Consumer;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.SwingConstants;
import javax.swing.Timer;

/** A slider for each filter. The picture shows how it looks as they're moved. */
final class FiltersForm extends JPanel {

    private static final long serialVersionUID = 1L;

    final transient Map<Filters.Kind, JSlider> sliders = new EnumMap<>(Filters.Kind.class);
    final JCheckBox every = new JCheckBox("Every frame, not only this one", true);
    private final transient Consumer<Filters> show;
    private final Timer soon;

    FiltersForm(boolean animated, Consumer<Filters> show) {
        super(new GridBagLayout());
        this.show = show;
        // A large picture takes a moment, so it's done when the slider rests.
        soon = new Timer(40, e -> show.accept(filters()));
        soon.setRepeats(false);
        int row = 0;
        for (Filters.Kind kind : Filters.Kind.values()) {
            sliders.put(kind, slider(this, row++, kind, 0, soon::restart));
        }
        if (animated) {
            add(every, place(0, row++, 2));
        }
        JButton back = new JButton("Set them all to 0");
        back.addActionListener(e -> sliders.values().forEach(slider -> slider.setValue(0)));
        add(back, place(0, row, 2));
    }

    static GridBagConstraints place(int column, int row, int across) {
        return new GridBagConstraints(column, row, across, 1, 0, 0, GridBagConstraints.LINE_START, GridBagConstraints.NONE,
                new Insets(3, 3, 3, 3), 0, 0);
    }

    /** Adds a row with its name, a slider and its value. */
    static JSlider slider(JPanel form, int row, Amount kind, int start, Runnable changed) {
        JSlider slider = new JSlider(kind.least(), kind.most(), start);
        JLabel value = new JLabel(String.valueOf(start), SwingConstants.TRAILING);
        value.setPreferredSize(new JLabel("-100").getPreferredSize());
        slider.getAccessibleContext().setAccessibleName(kind.label());
        slider.addChangeListener(e -> {
            value.setText(String.valueOf(slider.getValue()));
            changed.run();
        });
        form.add(new JLabel(kind.label()), place(0, row, 1));
        form.add(slider, place(1, row, 1));
        form.add(value, place(2, row, 1));
        return slider;
    }

    Filters filters() {
        Filters filters = Filters.NONE;
        for (Map.Entry<Filters.Kind, JSlider> each : sliders.entrySet()) {
            filters = filters.with(each.getKey(), each.getValue().getValue());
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
