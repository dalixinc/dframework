package com.dframework.dpaint.swing;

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
        GridBagConstraints at = new GridBagConstraints();
        at.insets = new Insets(3, 3, 3, 3);
        for (Filters.Kind kind : Filters.Kind.values()) {
            JSlider slider = new JSlider(kind.least(), kind.most(), 0);
            JLabel value = new JLabel("0", SwingConstants.TRAILING);
            JLabel widest = new JLabel("-100");
            value.setPreferredSize(widest.getPreferredSize());
            slider.getAccessibleContext().setAccessibleName(kind.label());
            slider.addChangeListener(e -> {
                value.setText(String.valueOf(slider.getValue()));
                soon.restart();
            });
            sliders.put(kind, slider);
            at.gridx = 0;
            at.anchor = GridBagConstraints.LINE_START;
            add(new JLabel(kind.label()), at);
            at.gridx = 1;
            add(slider, at);
            at.gridx = 2;
            add(value, at);
        }
        at.gridx = 0;
        at.gridwidth = 2;
        if (animated) {
            add(every, at);
        }
        JButton back = new JButton("Set them all to 0");
        back.addActionListener(e -> sliders.values().forEach(slider -> slider.setValue(0)));
        add(back, at);
        if (animated) {
            GridBagLayout layout = (GridBagLayout) getLayout();
            GridBagConstraints below = layout.getConstraints(back);
            below.gridy = Filters.Kind.values().length + 1;
            layout.setConstraints(back, below);
        }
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
