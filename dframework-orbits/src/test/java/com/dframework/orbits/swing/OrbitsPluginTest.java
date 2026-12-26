package com.dframework.orbits.swing;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Component;
import java.awt.Container;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicReference;
import java.util.prefs.Preferences;

import javax.swing.JButton;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.dframework.core.audit.AuditLog;
import com.dframework.escape.Planet;
import com.dframework.orbits.Orbit;
import com.dframework.orbits.OrbitInfo;
import com.dframework.relativity.swing.BackgroundWindow;
import com.dframework.relativity.swing.Drawing;
import com.dframework.relativity.swing.WrappedText;
import com.dframework.swing.plugin.DPlugin;
import com.dframework.swing.plugin.DPluginHost;
import com.dframework.swing.plugin.DPluginPane;

/** Orbits' Swing screen. */
class OrbitsPluginTest {

    // A throwaway settings root, so the tests never touch the user's real plugin settings.
    private final Preferences settings = Preferences.userRoot().node("com/dframework/test/orbits-" + UUID.randomUUID());
    private final AuditLog audit = AuditLog.inMemory();
    private final DPluginHost host = new DPluginHost(audit, settings);
    private final OrbitsPlugin plugin = new OrbitsPlugin();

    @AfterEach
    void forget() throws Exception {
        SwingUtilities.invokeAndWait(host::disposeAll);
        settings.removeNode();
    }

    /** The screen, at the size it has in a 1000 × 640 window: the bar, the header and the status bar take the rest. */
    private OrbitsView view() throws Exception {
        return onEdt(() -> {
            DPluginPane pane = host.mount(plugin);
            pane.start();
            assertThat(pane.isFailed()).as("view built").isFalse();
            OrbitsView view = (OrbitsView) pane.getView().orElseThrow();
            view.setSize(830, 500);
            layOut(view);   // once: the view's own layout gives each wrapped sentence the height its width needs
            return view;
        });
    }

    private static void layOut(Component c) {
        if (c instanceof Container container) {
            container.doLayout();
            for (Component child : container.getComponents()) {
                layOut(child);
            }
        }
    }

    private static <T> T onEdt(Callable<T> work) throws Exception {
        AtomicReference<T> result = new AtomicReference<>();
        AtomicReference<Exception> failure = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            try {
                result.set(work.call());
            } catch (Exception e) {
                failure.set(e);
            }
        });
        if (failure.get() != null) {
            throw failure.get();
        }
        return result.get();
    }

    private static List<Component> all(Component c, Class<?> type) {
        List<Component> found = new ArrayList<>();
        if (type.isInstance(c)) {
            found.add(c);
        }
        if (c instanceof Container container) {
            for (Component child : container.getComponents()) {
                found.addAll(all(child, type));
            }
        }
        return found;
    }

    @Test
    void isListedUnderTutorialsAfterSpecialRelativity() {
        assertThat(plugin.id()).isEqualTo("com.dframework.orbits");
        assertThat(plugin.name()).isEqualTo("Orbits");
        assertThat(plugin.category()).isEqualTo("Tutorials");
        assertThat(plugin.order()).as("after Spring and Spring Boot, which is 2").isEqualTo(3);
        assertThat(plugin.iconUrl()).isNotNull();
        assertThat(plugin.description()).isNotBlank();
        List<String> tutorials = DPluginHost.discover().stream().filter(p -> p.category().equals("Tutorials"))
                .map(DPlugin::name).toList();
        assertThat(tutorials).containsSubsequence("Special Relativity", "Orbits");
        assertThat(DPluginHost.discover()).extracting(DPlugin::id).contains(OrbitInfo.ID);
    }

    @Test
    void everythingFitsOnTheScreenWithoutScrolling() throws Exception {
        OrbitsView view = view();
        for (int width : new int[] {830, 520, 640, 760, 900, 1100, 830}) {
            onEdt(() -> {
                view.setSize(width, 500);
                layOut(view);
                List<Component> drawings = all(view, Drawing.class);
                assertThat(drawings).hasSize(2);
                for (Component drawing : drawings) {
                    Rectangle at = SwingUtilities.convertRectangle(drawing.getParent(), drawing.getBounds(), view);
                    assertThat(at.height).as("each picture is tall enough to read at " + width)
                            .isGreaterThanOrEqualTo(width < 700 ? 130 : 180);
                    assertThat(at.y + at.height).as("and inside the screen").isLessThanOrEqualTo(view.getHeight());
                    assertThat(at.x + at.width).isLessThanOrEqualTo(view.getWidth());
                }
                for (Component text : all(view, WrappedText.class)) {
                    Rectangle at = SwingUtilities.convertRectangle(text.getParent(), text.getBounds(), view);
                    assertThat(at.y + at.height).as(((WrappedText) text).text()).isLessThanOrEqualTo(view.getHeight());
                    assertThat(text.getHeight()).as("never cut short at " + width + ": " + ((WrappedText) text).text())
                            .isGreaterThanOrEqualTo(((WrappedText) text).heightAt(text.getWidth()));
                }
                for (Component button : all(view, JButton.class)) {
                    Rectangle at = SwingUtilities.convertRectangle(button.getParent(), button.getBounds(), view);
                    assertThat(at.x + at.width).as(((JButton) button).getText() + " at " + width)
                            .isLessThanOrEqualTo(view.getWidth());
                }
                return null;
            });
        }
    }

    @Test
    void startsBelowOrbitalSpeedSoItFallsBack() throws Exception {
        OrbitsView view = view();
        onEdt(() -> {
            assertThat(view.speedsText()).isEqualTo("400 kilometres above Earth: circular orbital speed 7.67, "
                    + "escape velocity 10.85 kilometres a second");
            assertThat(view.at().kind()).isEqualTo(Orbit.Kind.FALLS_BACK);
            assertThat(view.verdictText()).contains("falls back");
            return null;
        });
    }

    @Test
    void typingTheSpeedAndHeightChangesThePath() throws Exception {
        OrbitsView view = view();
        onEdt(() -> {
            view.speedField().setText("9");
            assertThat(view.at().kind()).isEqualTo(Orbit.Kind.ELLIPSE);
            assertThat(view.speedSlider().getValue()).isEqualTo(900);
            view.speedField().setText("12");
            assertThat(view.at().kind()).isEqualTo(Orbit.Kind.HYPERBOLA);
            view.heightField().setText("35,786");
            assertThat(view.at().height()).isEqualTo(35_786_000);
            assertThat(view.speedsText()).startsWith("35,786 kilometres above Earth: circular orbital speed 3.07");
            assertThat(view.heightSlider().getValue()).as("as far as it goes")
                    .isEqualTo(view.heightSlider().getMaximum());
            assertThat(view.heightField().getText()).as("what was typed stays").isEqualTo("35,786");
            return null;
        });
    }

    @Test
    void draggingTheSlidersTypesTheHeightAndSpeed() throws Exception {
        OrbitsView view = view();
        onEdt(() -> {
            view.heightSlider().setValue(100);
            assertThat(view.heightField().getText()).isEqualTo("1,000");
            assertThat(view.at().height()).isEqualTo(1_000_000);
            view.speedSlider().setValue(500);
            assertThat(view.speedField().getText()).isEqualTo("5.00");
            assertThat(view.at().speed()).isEqualTo(5_000);
            return null;
        });
    }

    @Test
    void theSetButtonsGiveACircleAndAParabola() throws Exception {
        OrbitsView view = view();
        onEdt(() -> {
            view.toCircularButton().doClick();
            assertThat(view.speedField().getText()).isEqualTo("7.67");
            assertThat(view.at().kind()).isEqualTo(Orbit.Kind.CIRCLE);
            assertThat(view.verdictText()).contains("is the circular orbital speed");
            view.toEscapeButton().doClick();
            assertThat(view.speedField().getText()).isEqualTo("10.85");
            assertThat(view.at().kind()).isEqualTo(Orbit.Kind.PARABOLA);
            // Typed back as shown, it's still a parabola.
            view.speedField().setText("10.85");
            assertThat(view.at().kind()).isEqualTo(Orbit.Kind.PARABOLA);
            return null;
        });
    }

    @Test
    void theSameSpeedOrbitsTheMoonButNotEarth() throws Exception {
        OrbitsView view = view();
        onEdt(() -> {
            view.speedField().setText("1.6");
            assertThat(view.at().kind()).isEqualTo(Orbit.Kind.FALLS_BACK);
            view.planetBox().setSelectedItem(Planet.MOON);
            assertThat(view.at().planet()).isEqualTo(Planet.MOON);
            assertThat(view.at().speed()).as("the speed stays").isEqualTo(1_600);
            assertThat(view.at().kind()).isEqualTo(Orbit.Kind.ELLIPSE);
            assertThat(view.heightSlider().getMaximum()).isEqualTo((int) Math.round(2 * Planet.MOON.radius() / 10_000));
            return null;
        });
    }

    @Test
    void aHeightOrSpeedThatIsntOneSaysWhyAndKeepsThePictures() throws Exception {
        OrbitsView view = view();
        onEdt(() -> {
            view.heightField().setText("high");
            assertThat(view.problemText()).startsWith("\"high\" isn't a height.");
            assertThat(view.heightField().isInputValid()).isFalse();
            assertThat(view.at().height()).isEqualTo(400_000);
            view.planetBox().setSelectedItem(Planet.MARS);
            assertThat(view.problemText()).as("still says why").startsWith("\"high\"");
            view.heightField().setText("200");
            assertThat(view.problemText()).isEmpty();
            assertThat(view.at().planet()).isEqualTo(Planet.MARS);
            view.speedField().setText("fast");
            assertThat(view.problemText()).startsWith("\"fast\" isn't a speed.");
            return null;
        });
    }

    @Test
    void howItWorksOpensTheBackgroundAndClosesAgain() throws Exception {
        OrbitsView view = view();
        onEdt(() -> {
            JButton button = view.howItWorksButton();
            assertThat(button.getText()).isEqualTo("How it works");
            button.doClick();
            BackgroundWindow window = view.background();
            assertThat(window.isVisible()).isTrue();
            assertThat(window.getTitle()).isEqualTo("How orbits work");
            assertThat(window.isModal()).as("the speed can change while it's open").isFalse();
            assertThat(window.text()).contains("An orbit is falling", "What circular orbital speed is",
                    "circular orbital speed = √(G × M ÷ r)", "G is the gravitational constant",
                    "Why a slower rocket falls back", "Why a faster rocket's path is an ellipse",
                    "Why escape velocity is about 1.414 times circular orbital speed",
                    "For the planet, height and speed you chose", "= 7,673 metres a second");

            view.planetBox().setSelectedItem(Planet.MOON);
            assertThat(window.text()).doesNotContain("= 7,673 metres a second").contains("1,737,400 metres");

            JButton close = all(window.getContentPane(), JButton.class).stream().map(JButton.class::cast)
                    .filter(b -> b.getText().equals("Close")).findFirst().orElseThrow();
            close.doClick();
            assertThat(window.isVisible()).isFalse();
            button.doClick();
            assertThat(view.background()).as("the same window, opened again").isSameAs(window);
            plugin.dispose();
            assertThat(window.isDisplayable()).as("gone with the screen").isFalse();
            return null;
        });
    }
}
