package com.dframework.fx.button;

import static com.dframework.fx.FxToolkit.onFx;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import javafx.scene.Scene;
import javafx.scene.control.ToggleGroup;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.HBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.stage.Stage;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.dframework.fx.FxToolkit;
import com.dframework.fx.theme.FxTheme;
import com.dframework.fx.theme.FxThemeManager;

class DToggleSwitchTest {

    @BeforeAll
    static void startJavaFx() {
        FxToolkit.start();
    }

    /** Puts the switches in a scene that's never shown, so they have skins and sizes. */
    private static DToggleSwitchSkin laidOut(DToggleSwitch... switches) {
        HBox box = new HBox(switches);
        new Scene(box);
        box.applyCss();
        box.layout();
        return (DToggleSwitchSkin) switches[0].getSkin();
    }

    /** A mouse event at ({@code x}, {@code y}) in the switch's own coordinates. */
    private static void mouse(DToggleSwitch s, javafx.event.EventType<MouseEvent> type, double x, double y) {
        // A fired event's position is worked out again from its scene coordinates, so give those.
        javafx.geometry.Point2D scene = s.localToScene(x, y);
        s.fireEvent(new MouseEvent(type, scene.getX(), scene.getY(), x, y, MouseButton.PRIMARY, 1,
                false, false, false, false, true, false, false, true, false, false, null));
    }

    private static void click(DToggleSwitch s) {
        mouse(s, MouseEvent.MOUSE_PRESSED, 5, 5);
        mouse(s, MouseEvent.MOUSE_RELEASED, 5, 5);
    }

    private static void key(DToggleSwitch s, javafx.event.EventType<KeyEvent> type) {
        s.fireEvent(new KeyEvent(type, "", "", KeyCode.SPACE, false, false, false, false));
    }

    private static Color fill(javafx.scene.layout.Region region) {
        BackgroundFill f = region.getBackground().getFills().get(0);
        return (Color) f.getFill();
    }

    @Test
    void isAToggleButtonWithoutAButtonsLook() throws Exception {
        onFx(() -> {
            DToggleSwitch off = new DToggleSwitch("Wi-Fi");
            DToggleSwitch on = new DToggleSwitch("Bluetooth", true);
            laidOut(off, on);
            assertThat(off.isSelected()).isFalse();
            assertThat(off.getKnobPosition()).isZero();
            assertThat(on.getKnobPosition()).isEqualTo(1);
            assertThat(off.getStyleClass()).containsExactly("d-toggle-switch");
            assertThat(((DToggleSwitchSkin) off.getSkin()).label().getText()).isEqualTo("Wi-Fi");
        });
    }

    @Test
    void aClickOrSpaceTogglesItAndFiresItsAction() throws Exception {
        onFx(() -> {
            DToggleSwitch wifi = new DToggleSwitch("Wi-Fi");
            List<Boolean> actions = new ArrayList<>();
            wifi.setOnAction(e -> actions.add(wifi.isSelected()));
            laidOut(wifi);

            click(wifi);
            assertThat(wifi.isSelected()).isTrue();
            assertThat(wifi.getKnobPosition()).as("not showing, so no slide").isEqualTo(1);

            key(wifi, KeyEvent.KEY_PRESSED);
            assertThat(wifi.isSelected()).as("on release, like a button").isTrue();
            key(wifi, KeyEvent.KEY_RELEASED);
            assertThat(wifi.isSelected()).isFalse();
            assertThat(actions).containsExactly(true, false);
        });
    }

    @Test
    void releasingOutsideChangesNothing() throws Exception {
        onFx(() -> {
            DToggleSwitch wifi = new DToggleSwitch("Wi-Fi");
            laidOut(wifi);
            mouse(wifi, MouseEvent.MOUSE_PRESSED, 5, 5);
            mouse(wifi, MouseEvent.MOUSE_RELEASED, -50, 5);
            assertThat(wifi.isSelected()).isFalse();
            assertThat(wifi.isArmed()).isFalse();
        });
    }

    @Test
    void worksInAToggleGroup() throws Exception {
        onFx(() -> {
            ToggleGroup group = new ToggleGroup();
            DToggleSwitch a = new DToggleSwitch("A");
            DToggleSwitch b = new DToggleSwitch("B");
            a.setToggleGroup(group);
            b.setToggleGroup(group);
            laidOut(a, b);
            click(a);
            click(b);
            assertThat(a.isSelected()).isFalse();
            assertThat(b.isSelected()).isTrue();
            assertThat(a.getKnobPosition()).isZero();
        });
    }

    @Test
    void theTrackTakesTheThemesAccentOrTheColourSet() throws Exception {
        onFx(() -> {
            FxThemeManager.apply(FxTheme.CUPERTINO_LIGHT);   // the theme is shared by every test: set it
            DToggleSwitch s = new DToggleSwitch("Dark mode");
            DToggleSwitchSkin skin = laidOut(s);
            Color off = fill(skin.track());
            assertThat(off.getOpacity()).as("a grey overlay when off").isLessThan(0.5);

            s.setSelected(true);
            assertThat(fill(skin.track())).isEqualTo(FxTheme.CUPERTINO_LIGHT.accent());
            FxThemeManager.apply(FxTheme.DRACULA);
            assertThat(fill(skin.track())).as("repainted for the new theme").isEqualTo(FxTheme.DRACULA.accent());

            s.setOnColor(Color.SEAGREEN);
            assertThat(fill(skin.track())).isEqualTo(Color.SEAGREEN);
            assertThat(fill(skin.knob())).isEqualTo(Color.WHITE);
        });
    }

    @Test
    void sizeFollowsTheFontAndTheText() throws Exception {
        onFx(() -> {
            DToggleSwitch bare = new DToggleSwitch();
            DToggleSwitch labelled = new DToggleSwitch("Presenter mode");
            DToggleSwitch big = new DToggleSwitch();
            big.setFont(Font.font(26));
            DToggleSwitchSkin skin = laidOut(bare, labelled, big);
            double trackWidth = skin.trackWidth();

            assertThat(bare.getWidth()).isEqualTo(trackWidth + 4);   // the 2-pixel padding each side
            assertThat(labelled.getWidth()).isGreaterThan(trackWidth + 60);
            assertThat(((DToggleSwitchSkin) big.getSkin()).trackHeight()).isGreaterThan(skin.trackHeight() * 1.5);
            assertThat(skin.knob().getLayoutX()).isLessThan(trackWidth / 2);
        });
    }

    @Test
    void theKnobSlidesWhenShowingUnlessAnimationIsOff() throws Exception {
        DToggleSwitch s = onFx(() -> {
            DToggleSwitch toggle = new DToggleSwitch("Wi-Fi");
            Stage stage = new Stage();
            stage.setScene(new Scene(new HBox(toggle)));
            stage.show();
            toggle.setSelected(true);
            assertThat(toggle.getKnobPosition()).as("still at the start").isLessThan(1);
            return toggle;
        });
        long deadline = System.currentTimeMillis() + 10_000;
        while (onFx(s::getKnobPosition) < 1) {
            assertThat(System.currentTimeMillis()).as("the slide finished").isLessThan(deadline);
            Thread.sleep(20);
        }
        onFx(() -> {
            s.setAnimated(false);
            s.setSelected(false);
            assertThat(s.getKnobPosition()).isZero();
            s.getScene().getWindow().hide();
        });
    }
}
