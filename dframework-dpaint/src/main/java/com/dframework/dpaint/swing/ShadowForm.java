package com.dframework.dpaint.swing;

import com.dframework.dpaint.Shadow;
import java.awt.GridBagLayout;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.IntFunction;
import javax.swing.JCheckBox;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.Timer;

/** Where a shadow falls, and how it looks. The picture shows it as it's changed. */
final class ShadowForm extends JPanel {

    private static final long serialVersionUID = 1L;

    final transient Map<Shadow.Kind, JSlider> sliders = new EnumMap<>(Shadow.Kind.class);
    final ColourButton colour;
    final JCheckBox every = new JCheckBox("Every frame, not only this one", true);
    private final transient Consumer<Shadow> show;
    private final Timer soon;

    ShadowForm(Shadow last, boolean animated, Consumer<Shadow> show, IntFunction<Integer> chooser) {
        super(new GridBagLayout());
        this.show = show;
        soon = new Timer(40, e -> show.accept(shadow()));
        soon.setRepeats(false);
        int row = 0;
        for (Shadow.Kind kind : Shadow.Kind.values()) {
            sliders.put(kind, FiltersForm.slider(this, row++, kind, last.amount(kind), soon::restart));
        }
        colour = new ColourButton("The shadow's colour", last.colour(), chooser, soon::restart);
        add(colour, FiltersForm.place(0, row++, 2));
        if (animated) {
            add(every, FiltersForm.place(0, row, 2));
        }
    }

    Shadow shadow() {
        Shadow shadow = Shadow.USUAL.withColour(colour.colour());
        for (Map.Entry<Shadow.Kind, JSlider> each : sliders.entrySet()) {
            shadow = shadow.with(each.getKey(), each.getValue().getValue());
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
