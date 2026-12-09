package com.dframework.fx.button;

import java.util.Objects;

import javafx.beans.property.BooleanProperty;
import javafx.beans.property.ObjectProperty;
import javafx.beans.property.ReadOnlyDoubleProperty;
import javafx.beans.property.ReadOnlyDoubleWrapper;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.scene.control.Skin;
import javafx.scene.control.ToggleButton;
import javafx.scene.paint.Color;

/**
 * An on/off switch: a rounded track with a sliding knob, and an optional
 * label to its right. The JavaFX counterpart of the Swing
 * {@code DToggleSwitch}.
 *
 * <p>It is a {@link ToggleButton}, so {@link #selectedProperty()},
 * {@link #setOnAction on-action handlers}, toggle groups, the keyboard
 * (Space) and accessibility all work as usual. The knob slides when toggled,
 * and the track takes the theme's accent colour (see
 * {@link com.dframework.fx.theme.FxTheme#accent()}) unless set with
 * {@link #setOnColor(Color)}. It draws itself, so it looks the same in
 * AtlantaFX's themes and in JavaFX's own Modena and Caspian.
 *
 * <pre>{@code
 * DToggleSwitch wifi = new DToggleSwitch("Wi-Fi", true);
 * wifi.selectedProperty().addListener((o, was, on) -> network.setEnabled(on));
 * }</pre>
 *
 * <p>Style classes, for a stylesheet: {@code d-toggle-switch} on the switch,
 * and {@code d-switch-track}, {@code d-switch-knob} and {@code d-switch-label}
 * on its parts. It doesn't carry {@code toggle-button}, so a theme won't
 * paint a button behind it.
 */
public class DToggleSwitch extends ToggleButton {

    static final String STYLESHEET = Objects.requireNonNull(
            DToggleSwitch.class.getResource("/com/dframework/fx/dframework-fx.css"), "dframework-fx.css")
            .toExternalForm();

    private final ObjectProperty<Color> onColor = new SimpleObjectProperty<>(this, "onColor");
    private final BooleanProperty animated = new SimpleBooleanProperty(this, "animated", true);
    private final ReadOnlyDoubleWrapper knobPosition = new ReadOnlyDoubleWrapper(this, "knobPosition");

    public DToggleSwitch() {
        this(null, false);
    }

    public DToggleSwitch(String text) {
        this(text, false);
    }

    public DToggleSwitch(String text, boolean selected) {
        super(text);
        getStyleClass().setAll("d-toggle-switch");
        getStylesheets().add(STYLESHEET);
        setSelected(selected);
        knobPosition.set(selected ? 1 : 0);
    }

    @Override
    protected Skin<?> createDefaultSkin() {
        return new DToggleSwitchSkin(this);
    }

    /** The track's colour when on; {@code null}, the default, for the theme's accent colour. */
    public final ObjectProperty<Color> onColorProperty() {
        return onColor;
    }

    public final Color getOnColor() {
        return onColor.get();
    }

    public final void setOnColor(Color color) {
        onColor.set(color);
    }

    /** Whether the knob slides; turn off for reduced-motion preferences. Default on. */
    public final BooleanProperty animatedProperty() {
        return animated;
    }

    public final boolean isAnimated() {
        return animated.get();
    }

    public final void setAnimated(boolean on) {
        animated.set(on);
    }

    /** Where the knob is, from 0 (off) to 1 (on); between the two while it slides. */
    public final ReadOnlyDoubleProperty knobPositionProperty() {
        return knobPosition.getReadOnlyProperty();
    }

    public final double getKnobPosition() {
        return knobPosition.get();
    }

    /** For the skin, which moves the knob. */
    void setKnobPosition(double position) {
        knobPosition.set(position);
    }
}
