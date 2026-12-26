package com.dframework.escape.swing;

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
import com.dframework.escape.EscapeInfo;
import com.dframework.escape.Planet;
import com.dframework.relativity.swing.BackgroundWindow;
import com.dframework.relativity.swing.Drawing;
import com.dframework.relativity.swing.WrappedText;
import com.dframework.swing.plugin.DPlugin;
import com.dframework.swing.plugin.DPluginHost;
import com.dframework.swing.plugin.DPluginPane;

/** Escape Velocity's Swing screen. */
class EscapePluginTest {

    // A throwaway settings root, so the tests never touch the user's real plugin settings.
    private final Preferences settings = Preferences.userRoot().node("com/dframework/test/escape-" + UUID.randomUUID());
    private final AuditLog audit = AuditLog.inMemory();
    private final DPluginHost host = new DPluginHost(audit, settings);
    private final EscapePlugin plugin = new EscapePlugin();

    @AfterEach
    void forget() throws Exception {
        SwingUtilities.invokeAndWait(host::disposeAll);
        settings.removeNode();
    }

    /** The screen, at the size it has in a 1000 × 640 window: the bar, the header and the status bar take the rest. */
    private EscapeView view() throws Exception {
        return onEdt(() -> {
            DPluginPane pane = host.mount(plugin);
            pane.start();
            assertThat(pane.isFailed()).as("view built").isFalse();
            EscapeView view = (EscapeView) pane.getView().orElseThrow();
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
        assertThat(plugin.id()).isEqualTo("com.dframework.escape");
        assertThat(plugin.name()).isEqualTo("Escape Velocity");
        assertThat(plugin.category()).isEqualTo("Tutorials");
        assertThat(plugin.iconUrl()).isNotNull();
        assertThat(plugin.description()).isNotBlank();
        List<String> tutorials = DPluginHost.discover().stream().filter(p -> p.category().equals("Tutorials"))
                .map(DPlugin::name).toList();
        assertThat(tutorials).containsSubsequence("Special Relativity", "Escape Velocity");
        assertThat(DPluginHost.discover()).extracting(DPlugin::id).contains(EscapeInfo.ID);
    }

    @Test
    void everythingFitsOnTheScreenWithoutScrolling() throws Exception {
        EscapeView view = view();
        for (int width : new int[] {830, 520, 640, 760, 900, 1100, 830}) {
            onEdt(() -> {
                view.setSize(width, 500);
                layOut(view);
                List<Component> drawings = all(view, Drawing.class);
                assertThat(drawings).hasSize(2);
                for (Component drawing : drawings) {
                    Rectangle at = SwingUtilities.convertRectangle(drawing.getParent(), drawing.getBounds(), view);
                    assertThat(at.height).as("each picture is tall enough to read at " + width)
                            .isGreaterThanOrEqualTo(width < 700 ? 150 : 200);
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
    void typingASpeedSaysWhetherItEscapes() throws Exception {
        EscapeView view = view();
        onEdt(() -> {
            assertThat(view.escapeVelocityText()).isEqualTo("Escape velocity from Earth: 11.19 kilometres a second");
            assertThat(view.verdictText()).contains("below escape velocity, so gravity brings the rocket back");
            view.speedField().setText("12");
            assertThat(view.at().speed()).isEqualTo(12_000);
            assertThat(view.verdictText()).contains("above escape velocity");
            assertThat(view.slider().getValue()).isEqualTo(1_200);
            view.speedField().setText("50");
            assertThat(view.slider().getValue()).as("as far as it goes").isEqualTo(view.slider().getMaximum());
            assertThat(view.speedField().getText()).as("what was typed stays").isEqualTo("50");
            return null;
        });
    }

    @Test
    void draggingTheSliderTypesTheSpeed() throws Exception {
        EscapeView view = view();
        onEdt(() -> {
            view.slider().setValue(500);
            assertThat(view.speedField().getText()).isEqualTo("5.00");
            assertThat(view.at().speed()).isEqualTo(5_000);
            return null;
        });
    }

    @Test
    void theSameSpeedEscapesTheMoonButNotEarth() throws Exception {
        EscapeView view = view();
        onEdt(() -> {
            view.speedField().setText("3");
            assertThat(view.at().escapes()).isFalse();
            view.planetBox().setSelectedItem(Planet.MOON);
            assertThat(view.at().planet()).isEqualTo(Planet.MOON);
            assertThat(view.at().speed()).as("the speed stays").isEqualTo(3_000);
            assertThat(view.at().escapes()).isTrue();
            assertThat(view.escapeVelocityText()).isEqualTo("Escape velocity from the Moon: 2.38 kilometres a second");
            assertThat(view.slider().getMaximum()).isEqualTo((int) Math.round(2 * Planet.MOON.escapeVelocity() / 10));
            return null;
        });
    }

    @Test
    void setToEscapeVelocityJustEscapes() throws Exception {
        EscapeView view = view();
        onEdt(() -> {
            view.planetBox().setSelectedItem(Planet.MARS);
            view.toEscapeButton().doClick();
            assertThat(view.speedField().getText()).isEqualTo("5.03");
            assertThat(view.verdictText()).contains("is escape velocity");
            return null;
        });
    }

    @Test
    void aSpeedThatIsntOneSaysWhyAndKeepsThePicturesAtTheLastSpeed() throws Exception {
        EscapeView view = view();
        onEdt(() -> {
            view.speedField().setText("fast");
            assertThat(view.problemText()).startsWith("\"fast\" isn't a speed.");
            assertThat(view.speedField().isInputValid()).isFalse();
            assertThat(view.at().speed()).isEqualTo(8_000);
            view.planetBox().setSelectedItem(Planet.MOON);
            assertThat(view.problemText()).as("still says why").startsWith("\"fast\"");
            view.speedField().setText("2");
            assertThat(view.problemText()).isEmpty();
            assertThat(view.at().planet()).isEqualTo(Planet.MOON);
            return null;
        });
    }

    @Test
    void howItWorksOpensTheBackgroundAndClosesAgain() throws Exception {
        EscapeView view = view();
        onEdt(() -> {
            JButton button = view.howItWorksButton();
            assertThat(button.getText()).isEqualTo("How it works");
            button.doClick();
            BackgroundWindow window = view.background();
            assertThat(window.isVisible()).isTrue();
            assertThat(window.getTitle()).isEqualTo("How escape velocity works");
            assertThat(window.isModal()).as("the speed can change while it's open").isFalse();
            assertThat(window.text()).contains("Speed, not engines", "What escape velocity is",
                    "escape velocity = √(2 × G × M ÷ r)", "G is the gravitational constant",
                    "Why a slower rocket falls back", "Why it's lower from the Moon", "For the planet and speed you chose",
                    "= 11,186 metres a second");

            view.planetBox().setSelectedItem(Planet.MOON);
            assertThat(window.text()).contains("= 2,375 metres a second").doesNotContain("= 11,186 metres a second");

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
