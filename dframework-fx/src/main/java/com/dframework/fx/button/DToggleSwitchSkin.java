package com.dframework.fx.button;

import java.util.function.Consumer;

import javafx.animation.Interpolator;
import javafx.animation.Transition;
import javafx.event.EventHandler;
import javafx.geometry.Insets;
import javafx.scene.control.Label;
import javafx.scene.control.SkinBase;
import javafx.scene.effect.DropShadow;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.Border;
import javafx.scene.layout.BorderStroke;
import javafx.scene.layout.BorderStrokeStyle;
import javafx.scene.layout.BorderWidths;
import javafx.scene.layout.CornerRadii;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.util.Duration;

import com.dframework.fx.theme.FxTheme;
import com.dframework.fx.theme.FxThemeManager;

/**
 * Draws a {@link DToggleSwitch}: a track, a knob, and a {@link Label} for the
 * text, so the text takes each theme's label colour. Being a skin, it also
 * does what a button's behaviour would: a click or Space fires the switch.
 */
final class DToggleSwitchSkin extends SkinBase<DToggleSwitch> {

    private static final Duration SLIDE = Duration.millis(140);
    private static final double TEXT_GAP = 8;
    /** Without a theme manager, the switch is in JavaFX's own Modena. */
    private static final FxTheme DEFAULT_THEME = FxTheme.MODENA;

    private final Region track = new Region();
    private final Region knob = new Region();
    private final Label label = new Label();
    private final DropShadow knobShadow = new DropShadow(2, 0, 0.5, Color.rgb(0, 0, 0, 0.35));
    private Transition slide;

    private final Consumer<FxTheme> themeListener = t -> paint();
    private final EventHandler<MouseEvent> pressed = this::mousePressed;
    private final EventHandler<MouseEvent> released = this::mouseReleased;
    private final EventHandler<KeyEvent> keyPressed = this::keyPressed;
    private final EventHandler<KeyEvent> keyReleased = this::keyReleased;

    DToggleSwitchSkin(DToggleSwitch control) {
        super(control);
        track.getStyleClass().add("d-switch-track");
        knob.getStyleClass().add("d-switch-knob");
        knob.setEffect(knobShadow);
        label.getStyleClass().add("d-switch-label");
        label.setMnemonicParsing(false);
        label.textProperty().bind(control.textProperty());
        label.fontProperty().bind(control.fontProperty());
        getChildren().addAll(track, knob, label);

        control.setKnobPosition(control.isSelected() ? 1 : 0);
        registerChangeListener(control.selectedProperty(), o -> slideTo(control.isSelected() ? 1 : 0));
        registerChangeListener(control.knobPositionProperty(), o -> {
            paint();
            control.requestLayout();
        });
        registerChangeListener(control.onColorProperty(), o -> paint());
        registerChangeListener(control.focusedProperty(), o -> paint());
        registerChangeListener(control.hoverProperty(), o -> paint());
        registerChangeListener(control.fontProperty(), o -> paint());
        registerChangeListener(control.textProperty(), o -> control.requestLayout());
        // Follow theme changes only while in a scene, so a switch that's dropped isn't kept alive.
        registerChangeListener(control.sceneProperty(), o -> listenToTheme(control.getScene() != null));
        listenToTheme(control.getScene() != null);

        control.addEventHandler(MouseEvent.MOUSE_PRESSED, pressed);
        control.addEventHandler(MouseEvent.MOUSE_RELEASED, released);
        control.addEventHandler(KeyEvent.KEY_PRESSED, keyPressed);
        control.addEventHandler(KeyEvent.KEY_RELEASED, keyReleased);
        paint();
    }

    @Override
    public void dispose() {
        DToggleSwitch control = getSkinnable();
        if (control == null) {
            return;
        }
        stopSlide();
        listenToTheme(false);
        control.removeEventHandler(MouseEvent.MOUSE_PRESSED, pressed);
        control.removeEventHandler(MouseEvent.MOUSE_RELEASED, released);
        control.removeEventHandler(KeyEvent.KEY_PRESSED, keyPressed);
        control.removeEventHandler(KeyEvent.KEY_RELEASED, keyReleased);
        label.textProperty().unbind();
        label.fontProperty().unbind();
        super.dispose();
    }

    private void listenToTheme(boolean on) {
        FxThemeManager.removeThemeListener(themeListener);
        if (on) {
            FxThemeManager.addThemeListener(themeListener);
            paint();
        }
    }

    // ---- behaviour ------------------------------------------------------------------------------

    private void mousePressed(MouseEvent e) {
        DToggleSwitch control = getSkinnable();
        if (e.getButton() != MouseButton.PRIMARY) {
            return;
        }
        if (control.isFocusTraversable()) {
            control.requestFocus();
        }
        control.arm();
    }

    private void mouseReleased(MouseEvent e) {
        DToggleSwitch control = getSkinnable();
        if (e.getButton() != MouseButton.PRIMARY || !control.isArmed()) {
            return;
        }
        control.disarm();
        // Released elsewhere means changed their mind, as with any button.
        if (control.contains(e.getX(), e.getY())) {
            control.fire();
        }
    }

    private void keyPressed(KeyEvent e) {
        if (e.getCode() == KeyCode.SPACE) {
            getSkinnable().arm();
            e.consume();
        }
    }

    private void keyReleased(KeyEvent e) {
        DToggleSwitch control = getSkinnable();
        if (e.getCode() == KeyCode.SPACE && control.isArmed()) {
            control.disarm();
            control.fire();
            e.consume();
        }
    }

    // ---- motion ---------------------------------------------------------------------------------

    private void slideTo(double target) {
        DToggleSwitch control = getSkinnable();
        stopSlide();
        boolean showing = control.getScene() != null && control.getScene().getWindow() != null
                && control.getScene().getWindow().isShowing();
        if (!control.isAnimated() || !showing) {
            control.setKnobPosition(target);
            return;
        }
        double start = control.getKnobPosition();
        slide = new Transition() {
            {
                setCycleDuration(SLIDE);
                setInterpolator(Interpolator.EASE_OUT);
            }

            @Override
            protected void interpolate(double fraction) {
                control.setKnobPosition(start + (target - start) * fraction);
            }
        };
        slide.play();
    }

    private void stopSlide() {
        if (slide != null) {
            slide.stop();
            slide = null;
        }
    }

    // ---- painting -------------------------------------------------------------------------------

    /** The theme's accent, or the colour set with {@link DToggleSwitch#setOnColor}. */
    Color onColor() {
        Color set = getSkinnable().getOnColor();
        return set != null ? set : theme().accent();
    }

    private static FxTheme theme() {
        return FxThemeManager.current().orElse(DEFAULT_THEME);
    }

    /** The track's colour now: grey when off, the on colour when on, and between while sliding. */
    Color trackColor() {
        // A grey overlay reads on light and dark backgrounds alike, as the Swing switch's blend does.
        Color off = theme().isDark() ? Color.rgb(255, 255, 255, 0.30) : Color.rgb(0, 0, 0, 0.26);
        double position = Math.max(0, Math.min(1, getSkinnable().getKnobPosition()));
        return off.interpolate(onColor(), position);
    }

    private void paint() {
        DToggleSwitch control = getSkinnable();
        if (control == null) {
            return;
        }
        double height = trackHeight();
        track.setBackground(new Background(new BackgroundFill(trackColor(), new CornerRadii(height / 2), Insets.EMPTY)));
        track.setBorder(control.isFocused()
                ? new Border(new BorderStroke(onColor().deriveColor(0, 1, 1, 0.55), BorderStrokeStyle.SOLID,
                        new CornerRadii(height / 2 + 2), new BorderWidths(2), new Insets(-2)))
                : null);
        double knobSize = knobSize();
        knob.setBackground(new Background(new BackgroundFill(Color.WHITE, new CornerRadii(knobSize / 2), Insets.EMPTY)));
        knobShadow.setRadius(control.isHover() ? 4 : 2);
        knobShadow.setColor(Color.rgb(0, 0, 0, control.isHover() ? 0.45 : 0.35));
    }

    // ---- layout ---------------------------------------------------------------------------------

    /** The track's height, from the font as in Swing: never under 16 pixels. */
    double trackHeight() {
        return Math.max(16, Math.round(getSkinnable().getFont().getSize() * 1.35));
    }

    double trackWidth() {
        return Math.round(trackHeight() * 9 / 5);
    }

    private double pad() {
        return Math.max(2, Math.floor(trackHeight() / 8));
    }

    private double knobSize() {
        return trackHeight() - 2 * pad();
    }

    private boolean hasText() {
        String text = getSkinnable().getText();
        return text != null && !text.isEmpty();
    }

    @Override
    protected double computePrefWidth(double height, double top, double right, double bottom, double left) {
        double width = trackWidth();
        if (hasText()) {
            width += TEXT_GAP + label.prefWidth(-1);
        }
        return left + width + right;
    }

    @Override
    protected double computePrefHeight(double width, double top, double right, double bottom, double left) {
        double height = trackHeight();
        if (hasText()) {
            height = Math.max(height, label.prefHeight(-1));
        }
        return top + height + bottom;
    }

    @Override
    protected double computeMinWidth(double height, double top, double right, double bottom, double left) {
        return computePrefWidth(height, top, right, bottom, left);
    }

    @Override
    protected double computeMinHeight(double width, double top, double right, double bottom, double left) {
        return computePrefHeight(width, top, right, bottom, left);
    }

    @Override
    protected double computeMaxWidth(double height, double top, double right, double bottom, double left) {
        return computePrefWidth(height, top, right, bottom, left);
    }

    @Override
    protected double computeMaxHeight(double width, double top, double right, double bottom, double left) {
        return computePrefHeight(width, top, right, bottom, left);
    }

    @Override
    protected void layoutChildren(double x, double y, double w, double h) {
        double trackHeight = trackHeight();
        double trackWidth = trackWidth();
        double trackY = snapPositionY(y + (h - trackHeight) / 2);
        track.resizeRelocate(x, trackY, trackWidth, trackHeight);

        double pad = pad();
        double size = knobSize();
        double position = Math.max(0, Math.min(1, getSkinnable().getKnobPosition()));
        knob.resizeRelocate(x + pad + (trackWidth - size - 2 * pad) * position, trackY + pad, size, size);

        label.setVisible(hasText());
        if (hasText()) {
            double labelX = x + trackWidth + TEXT_GAP;
            label.resizeRelocate(labelX, y, Math.max(0, x + w - labelX), h);
        }
    }

    /** Where the knob is drawn, for tests. */
    Region knob() {
        return knob;
    }

    Region track() {
        return track;
    }

    Label label() {
        return label;
    }
}
