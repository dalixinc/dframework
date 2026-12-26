package com.dframework.gravity.swing;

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

import javax.swing.AbstractButton;
import javax.swing.JButton;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.dframework.core.audit.AuditLog;
import com.dframework.gravity.Body;
import com.dframework.gravity.GravityInfo;
import com.dframework.gravity.GravityPlace;
import com.dframework.gravity.GravityPlace.Part;
import com.dframework.gravity.Lift;
import com.dframework.relativity.swing.BackgroundWindow;
import com.dframework.relativity.swing.Drawing;
import com.dframework.relativity.swing.WrappedText;
import com.dframework.swing.plugin.DPlugin;
import com.dframework.swing.plugin.DPluginHost;
import com.dframework.swing.plugin.DPluginPane;

/** General Relativity's Swing screen. */
class GravityPluginTest {

    // A throwaway settings root, so the tests never touch the user's real plugin settings.
    private final Preferences settings = Preferences.userRoot().node("com/dframework/test/gravity-" + UUID.randomUUID());
    private final AuditLog audit = AuditLog.inMemory();
    private final DPluginHost host = new DPluginHost(audit, settings);
    private final GravityPlugin plugin = new GravityPlugin();

    @AfterEach
    void forget() throws Exception {
        SwingUtilities.invokeAndWait(host::disposeAll);
        settings.removeNode();
    }

    /** The screen, at the size it has in a 1000 × 640 window: the bar, the header and the status bar take the rest. */
    private GravityView view() throws Exception {
        return onEdt(() -> {
            DPluginPane pane = host.mount(plugin);
            pane.start();
            assertThat(pane.isFailed()).as("view built").isFalse();
            GravityView view = (GravityView) pane.getView().orElseThrow();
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
    void isListedUnderTutorialsAfterOrbits() {
        assertThat(plugin.id()).isEqualTo("com.dframework.gravity");
        assertThat(plugin.name()).isEqualTo("General Relativity");
        assertThat(plugin.category()).isEqualTo("Tutorials");
        assertThat(plugin.order()).as("after Orbits, which is 3").isEqualTo(4);
        assertThat(plugin.iconUrl()).isNotNull();
        assertThat(plugin.description()).isNotBlank();
        List<String> tutorials = DPluginHost.discover().stream().filter(p -> p.category().equals("Tutorials"))
                .map(DPlugin::name).toList();
        assertThat(tutorials).containsSubsequence("Special Relativity", "General Relativity");
        assertThat(DPluginHost.discover()).extracting(DPlugin::id).contains(GravityInfo.ID);
    }

    @Test
    void everyPartFitsOnTheScreenWithoutScrollingAndKeepsItsPicturesSize() throws Exception {
        GravityView view = view();
        for (int width : new int[] {830, 520, 640, 760, 900, 1100, 830}) {
            List<Integer> heights = new ArrayList<>();
            for (Part part : Part.values()) {
                onEdt(() -> {
                    view.partButtons().get(part).doClick();
                    view.setSize(width, 500);
                    layOut(view);
                    List<Component> drawings = all(view, Drawing.class);
                    assertThat(drawings).hasSize(2);
                    for (Component drawing : drawings) {
                        Rectangle at = SwingUtilities.convertRectangle(drawing.getParent(), drawing.getBounds(), view);
                        assertThat(at.height).as("each picture is tall enough to read, %s at %s", part, width)
                                .isGreaterThanOrEqualTo(width < 700 ? 120 : 170);
                        assertThat(at.y + at.height).as("and inside the screen").isLessThanOrEqualTo(view.getHeight());
                        assertThat(at.x + at.width).isLessThanOrEqualTo(view.getWidth());
                    }
                    heights.add(drawings.get(0).getHeight());
                    for (Component text : all(view, WrappedText.class)) {
                        if (!text.isShowing() && !text.isVisible()) {
                            continue;
                        }
                        Rectangle at = SwingUtilities.convertRectangle(text.getParent(), text.getBounds(), view);
                        assertThat(at.y + at.height).as(((WrappedText) text).text())
                                .isLessThanOrEqualTo(view.getHeight());
                        assertThat(text.getHeight()).as("never cut short at " + width + ": "
                                + ((WrappedText) text).text())
                                .isGreaterThanOrEqualTo(((WrappedText) text).heightAt(text.getWidth()));
                    }
                    if (width >= 760) {
                        for (Component button : all(view, AbstractButton.class)) {
                            if (!button.isVisible() || !button.getParent().isVisible()) {
                                continue;
                            }
                            Rectangle at = SwingUtilities.convertRectangle(button.getParent(), button.getBounds(), view);
                            assertThat(at.x + at.width).as(((AbstractButton) button).getText() + " at " + width)
                                    .isLessThanOrEqualTo(view.getWidth());
                        }
                    }
                    return null;
                });
            }
            assertThat(heights).as("the pictures keep their size from part to part, at %s", width)
                    .containsOnly(heights.get(0));
        }
    }

    @Test
    void eachPartKeepsItsPlace() throws Exception {
        GravityView view = view();
        onEdt(() -> {
            assertThat(view.place().part()).isEqualTo(Part.EQUIVALENCE);
            assertThat(view.partButtons().get(Part.EQUIVALENCE).isSelected()).isTrue();
            view.inRocketButton().doClick();
            view.partButtons().get(Part.CURVED_SPACETIME).doClick();
            view.bodyBox().setSelectedItem(Body.SUN);
            view.partButtons().get(Part.LIGHT_BENDING).doClick();
            view.closestField().setText("2.5");
            view.partButtons().get(Part.TIME_DILATION).doClick();
            view.heightField().setText("400");
            view.partButtons().get(Part.EQUIVALENCE).doClick();
            assertThat(view.place().lift()).isEqualTo(Lift.IN_ROCKET);
            assertThat(view.inRocketButton().isSelected()).isTrue();
            assertThat(view.explainText()).contains("rocket speeds the lift up");
            view.partButtons().get(Part.CURVED_SPACETIME).doClick();
            assertThat(view.numbersText()).startsWith("The Sun: ");
            view.partButtons().get(Part.LIGHT_BENDING).doClick();
            assertThat(view.closestField().getText()).isEqualTo("2.5");
            assertThat(view.numbersText()).contains("0.70 seconds of arc");
            view.partButtons().get(Part.TIME_DILATION).doClick();
            assertThat(view.place().height()).isEqualTo(400_000);
            view.nextPart();
            assertThat(view.place().part()).as("after the last, the first").isEqualTo(Part.EQUIVALENCE);
            return null;
        });
    }

    @Test
    void theLiftLooksTheSameInsideEitherWay() throws Exception {
        GravityView view = view();
        onEdt(() -> {
            String standing = view.numbersText();
            assertThat(view.explainText()).startsWith("Standing on Earth, gravity pulls the ball down");
            view.inRocketButton().doClick();
            assertThat(view.place().lift()).isEqualTo(Lift.IN_ROCKET);
            assertThat(view.numbersText()).as("the same time to the floor").isEqualTo(standing);
            assertThat(view.noteText()).startsWith("The equivalence principle");
            return null;
        });
    }

    @Test
    void typingAndDraggingMoveTheLightAndTheClock() throws Exception {
        GravityView view = view();
        onEdt(() -> {
            view.partButtons().get(Part.LIGHT_BENDING).doClick();
            assertThat(view.numbersText()).isEqualTo("Passing 1 Sun radius from its centre, at the Sun's edge, "
                    + "starlight bends by 1.75 seconds of arc.");
            view.closestField().setText("2");
            assertThat(view.closestSlider().getValue()).isEqualTo(200);
            assertThat(view.numbersText()).contains("0.88 seconds of arc");
            view.closestSlider().setValue(500);
            assertThat(view.closestField().getText()).isEqualTo("5.00");
            assertThat(view.place().closest()).isEqualTo(5);
            view.toEdgeButton().doClick();
            assertThat(view.place().closest()).isEqualTo(1);
            assertThat(view.closestField().getText()).isEqualTo("1");

            view.partButtons().get(Part.TIME_DILATION).doClick();
            assertThat(view.numbersText()).contains("20,200 kilometres up", "45.7 microseconds a day");
            assertThat(view.noteText()).contains("√(1 − 2 × G × M ÷ (r × c × c))");
            view.heightSlider().setValue(4);
            assertThat(view.heightField().getText()).isEqualTo("400");
            assertThat(view.place().height()).isEqualTo(400_000);
            view.heightField().setText("100,000");
            assertThat(view.heightSlider().getValue()).as("as far as it goes").isEqualTo(view.heightSlider().getMaximum());
            view.toSatnavButton().doClick();
            assertThat(view.place().height()).isEqualTo(GravityPlace.SATNAV_HEIGHT);
            assertThat(view.heightField().getText()).isEqualTo("20,200");
            assertThat(view.explainText()).contains("Satellite navigation");
            return null;
        });
    }

    @Test
    void aDistanceOrHeightThatIsntOneSaysWhyAndKeepsThePictures() throws Exception {
        GravityView view = view();
        onEdt(() -> {
            view.partButtons().get(Part.LIGHT_BENDING).doClick();
            view.closestField().setText("0.5");
            assertThat(view.problemText()).startsWith("Closer than 1 Sun radius");
            assertThat(view.explainText()).isEqualTo(view.problemText());
            assertThat(view.place().closest()).isEqualTo(1);
            view.partButtons().get(Part.CURVED_SPACETIME).doClick();
            assertThat(view.problemText()).as("not this part's").isEmpty();
            view.partButtons().get(Part.LIGHT_BENDING).doClick();
            assertThat(view.problemText()).as("still says why").startsWith("Closer than");
            view.closestField().setText("3");
            assertThat(view.problemText()).isEmpty();
            view.partButtons().get(Part.TIME_DILATION).doClick();
            view.heightField().setText("high");
            assertThat(view.problemText()).startsWith("\"high\" isn't a height.");
            assertThat(view.place().height()).isEqualTo(GravityPlace.SATNAV_HEIGHT);
            return null;
        });
    }

    @Test
    void howItWorksOpensTheBackgroundFollowsThePartAndClosesAgain() throws Exception {
        GravityView view = view();
        onEdt(() -> {
            JButton button = view.howItWorksButton();
            assertThat(button.getText()).isEqualTo("How it works");
            button.doClick();
            BackgroundWindow window = view.background();
            assertThat(window.isVisible()).isTrue();
            assertThat(window.getTitle()).isEqualTo("How general relativity works");
            assertThat(window.isModal()).as("the part can change while it's open").isFalse();
            assertThat(window.text()).contains("What general relativity adds to special relativity",
                    "The equivalence principle", "Why gravity is curved spacetime", "Why light bends",
                    "Why a clock lower down runs slower", "c is the speed of light",
                    "Where you are: the equivalence principle");

            view.partButtons().get(Part.LIGHT_BENDING).doClick();
            assertThat(window.text()).contains("Where you are: light bending", "radians = 1.75 seconds of arc")
                    .doesNotContain("Where you are: the equivalence principle");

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
