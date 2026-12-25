package com.dframework.relativity.swing;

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
import com.dframework.relativity.RelativityInfo;
import com.dframework.swing.plugin.DPlugin;
import com.dframework.swing.plugin.DPluginHost;
import com.dframework.swing.plugin.DPluginPane;

/** Special Relativity's Swing screen. */
class RelativityPluginTest {

    // A throwaway settings root, so the tests never touch the user's real plugin settings.
    private final Preferences settings = Preferences.userRoot().node("com/dframework/test/relativity-" + UUID.randomUUID());
    private final AuditLog audit = AuditLog.inMemory();
    private final DPluginHost host = new DPluginHost(audit, settings);
    private final RelativityPlugin plugin = new RelativityPlugin();

    @AfterEach
    void forget() throws Exception {
        SwingUtilities.invokeAndWait(host::disposeAll);
        settings.removeNode();
    }

    /** The screen, at the size it has in a 1000 × 640 window: the bar, the header and the status bar take the rest. */
    private RelativityView view() throws Exception {
        return onEdt(() -> {
            DPluginPane pane = host.mount(plugin);
            pane.start();
            assertThat(pane.isFailed()).as("view built").isFalse();
            RelativityView view = (RelativityView) pane.getView().orElseThrow();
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
    void isListedUnderTutorialsAndFoundByTheHost() {
        assertThat(plugin.id()).isEqualTo("com.dframework.relativity");
        assertThat(plugin.name()).isEqualTo("Special Relativity");
        assertThat(plugin.category()).isEqualTo(RelativityInfo.CATEGORY).isEqualTo("Tutorials");
        assertThat(plugin.iconUrl()).isNotNull();
        assertThat(plugin.description()).isNotBlank();
        assertThat(DPluginHost.discover()).extracting(DPlugin::id).contains(RelativityInfo.ID);
    }

    @Test
    void everythingFitsOnTheScreenWithoutScrolling() throws Exception {
        RelativityView view = view();
        // At the size it has in a 1000 × 640 window, then narrower and wider, as fonts differ between systems: a
        // sentence that wraps onto another line at a new width must get the height for it in the same layout.
        for (int width : new int[] {830, 520, 640, 760, 900, 1100, 830}) {
            onEdt(() -> {
                view.setSize(width, 500);
                layOut(view);
                List<Component> drawings = all(view, Drawing.class);
                assertThat(drawings).hasSize(4);
                for (Component drawing : drawings) {
                    Rectangle at = SwingUtilities.convertRectangle(drawing.getParent(), drawing.getBounds(), view);
                    assertThat(at.height).as("each picture is tall enough to read at " + width)
                            .isGreaterThanOrEqualTo(width < 700 ? 100 : 140);
                    assertThat(at.y + at.height).as("and inside the screen").isLessThanOrEqualTo(view.getHeight());
                    assertThat(at.x + at.width).isLessThanOrEqualTo(view.getWidth());
                }
                for (Component text : all(view, WrappedText.class)) {
                    Rectangle at = SwingUtilities.convertRectangle(text.getParent(), text.getBounds(), view);
                    assertThat(at.y + at.height).as(((WrappedText) text).text()).isLessThanOrEqualTo(view.getHeight());
                    assertThat(text.getHeight()).as("never cut short at " + width + ": " + ((WrappedText) text).text())
                            .isGreaterThanOrEqualTo(((WrappedText) text).heightAt(text.getWidth()));
                }
                return null;
            });
        }
    }

    @Test
    void typingASpeedShowsItsNumbersAndMovesTheSlider() throws Exception {
        RelativityView view = view();
        onEdt(() -> {
            assertThat(view.factorText()).isEqualTo("Lorentz factor: 1.6667");
            view.speedField().setText("0.6");
            assertThat(view.at().speed()).isEqualTo(0.6);
            assertThat(view.factorText()).isEqualTo("Lorentz factor: 1.2500");
            assertThat(view.speedText()).isEqualTo("0.6 of the speed of light: 179,875,475 metres a second");
            assertThat(view.slider().getValue()).isEqualTo(600);
            view.speedField().setText("99.99%");
            assertThat(view.at().speed()).isEqualTo(0.9999);
            assertThat(view.slider().getValue()).as("as far as it goes").isEqualTo(999);
            assertThat(view.speedField().getText()).as("what was typed stays").isEqualTo("99.99%");
            return null;
        });
    }

    @Test
    void draggingTheSliderTypesTheSpeed() throws Exception {
        RelativityView view = view();
        onEdt(() -> {
            view.slider().setValue(950);
            assertThat(view.speedField().getText()).isEqualTo("0.95");
            assertThat(view.at().speed()).isEqualTo(0.95);
            assertThat(view.factorText()).isEqualTo("Lorentz factor: 3.2026");
            return null;
        });
    }

    @Test
    void aSpeedThatIsntOneSaysWhyAndKeepsThePicturesAtTheLastSpeed() throws Exception {
        RelativityView view = view();
        onEdt(() -> {
            view.speedField().setText("1");
            assertThat(view.problemText()).startsWith("Nothing with mass reaches the speed of light");
            assertThat(view.speedField().isInputValid()).isFalse();
            assertThat(view.at().speed()).isEqualTo(0.8);
            assertThat(view.factorText()).isEqualTo("Lorentz factor: 1.6667");
            view.speedField().setText("0.5");
            assertThat(view.problemText()).isEmpty();
            assertThat(view.speedField().isInputValid()).isTrue();
            assertThat(view.speedText()).startsWith("0.5 of the speed of light");
            return null;
        });
    }

    @Test
    void theClocksRunOnlyWhileTheScreenIsShown() throws Exception {
        RelativityView view = view();
        onEdt(() -> {
            plugin.onShow();
            assertThat(view.clocksRunning()).isTrue();
            plugin.onHide();
            assertThat(view.clocksRunning()).isFalse();
            double stoppedAt = view.restSeconds();
            assertThat(view.restSeconds()).as("stopped").isEqualTo(stoppedAt);
            view.restartClocks();
            assertThat(view.restSeconds()).isZero();
            plugin.onShow();
            assertThat(view.clocksRunning()).isTrue();
            plugin.dispose();
            assertThat(view.clocksRunning()).isFalse();
            return null;
        });
    }

    @Test
    void howItWorksOpensTheBackgroundAtTheSpeedChosenAndClosesAgain() throws Exception {
        RelativityView view = view();
        onEdt(() -> {
            JButton button = view.howItWorksButton();
            assertThat(button.getText()).isEqualTo("How it works");
            Rectangle at = SwingUtilities.convertRectangle(button.getParent(), button.getBounds(), view);
            assertThat(at.x + at.width).as("on the screen").isLessThanOrEqualTo(view.getWidth());
            assertThat(at.width).isGreaterThanOrEqualTo(button.getPreferredSize().width);

            button.doClick();
            BackgroundWindow window = view.background();
            assertThat(window.isVisible()).isTrue();
            assertThat(window.getTitle()).isEqualTo("How special relativity works");
            assertThat(window.isModal()).as("the speed can change while it's open").isFalse();
            assertThat(window.text()).contains("What special relativity says", "The Lorentz factor",
                    "γ = 1 ÷ √(1 − v² ÷ c²)", "c is the speed of light", "time on the moving clock = time at rest ÷ γ",
                    "length moving = length at rest ÷ γ", "At the speed you chose", "γ = 1 ÷ 0.6 = 1.6667");

            view.speedField().setText("0.6");
            assertThat(window.text()).contains("γ = 1 ÷ 0.8 = 1.2500").doesNotContain("γ = 1 ÷ 0.6 = 1.6667");

            JButton close = all(window.getContentPane(), JButton.class).stream().map(JButton.class::cast)
                    .filter(b -> b.getText().equals("Close")).findFirst().orElseThrow();
            close.doClick();
            assertThat(window.isVisible()).isFalse();
            button.doClick();
            assertThat(view.background()).as("the same window, opened again").isSameAs(window);
            assertThat(window.isVisible()).isTrue();
            plugin.dispose();
            assertThat(window.isDisplayable()).as("gone with the screen").isFalse();
            return null;
        });
    }
}
