package com.dframework.processor.swing;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicReference;
import java.util.prefs.Preferences;

import javax.swing.AbstractButton;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.dframework.core.audit.AuditLog;
import com.dframework.processor.ProcessorBackground;
import com.dframework.processor.ProcessorInfo;
import com.dframework.relativity.swing.BackgroundWindow;
import com.dframework.relativity.swing.Drawing;
import com.dframework.relativity.swing.WrappedText;
import com.dframework.swing.plugin.DPlugin;
import com.dframework.swing.plugin.DPluginHost;
import com.dframework.swing.plugin.DPluginPane;

/** How a Processor Works' Swing screen. */
class ProcessorPluginTest {

    // A throwaway settings root, so the tests never touch the user's real plugin settings.
    private final Preferences settings = Preferences.userRoot().node("com/dframework/test/processor-" + UUID.randomUUID());
    private final AuditLog audit = AuditLog.inMemory();
    private final DPluginHost host = new DPluginHost(audit, settings);
    private final ProcessorPlugin plugin = new ProcessorPlugin();

    @AfterEach
    void forget() throws Exception {
        SwingUtilities.invokeAndWait(host::disposeAll);
        settings.removeNode();
    }

    /** The screen, at the size it has in a 1000 × 640 window: the bar, the header and the status bar take the rest. */
    private ProcessorView view() throws Exception {
        return onEdt(() -> {
            DPluginPane pane = host.mount(plugin);
            pane.start();
            assertThat(pane.isFailed()).as("view built").isFalse();
            ProcessorView view = (ProcessorView) pane.getView().orElseThrow();
            view.setSize(830, 500);
            layOut(view);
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

    /** Draws the picture as the screen would, so the view knows whether anything was cut short. */
    private static void paintPicture(ProcessorView view) {
        Drawing picture = view.picture();
        BufferedImage image = new BufferedImage(Math.max(1, picture.getWidth()), Math.max(1, picture.getHeight()),
                BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        try {
            picture.paint(g);
        } finally {
            g.dispose();
        }
    }

    @Test
    void isListedUnderTutorialsAfterGeneralRelativity() {
        assertThat(plugin.id()).isEqualTo("com.dframework.processor");
        assertThat(plugin.name()).isEqualTo("How a Processor Works");
        assertThat(plugin.category()).isEqualTo("Tutorials");
        assertThat(plugin.iconUrl()).isNotNull();
        // Special Relativity is 0, Escape Velocity 1, Spring 2, Orbits 3 and General Relativity 4.
        assertThat(plugin.order()).isEqualTo(5);
        assertThat(DPluginHost.discover()).extracting(DPlugin::id).contains(ProcessorInfo.ID);
    }

    @Test
    void everythingFitsOnTheScreenWithoutScrolling() throws Exception {
        ProcessorView view = view();
        for (int width : new int[] {830, 760, 900, 1100, 830}) {
            for (int choice = 0; choice < view.place().choices().size(); choice++) {
                int chosen = choice;
                onEdt(() -> {
                    view.choose(chosen);
                    view.setSize(width, 500);
                    layOut(view);
                    Rectangle picture = SwingUtilities.convertRectangle(view.picture().getParent(),
                            view.picture().getBounds(), view);
                    assertThat(picture.height).as("the picture is tall enough at " + width).isGreaterThanOrEqualTo(230);
                    assertThat(picture.y + picture.height).isLessThanOrEqualTo(view.getHeight());
                    for (Component text : all(view, WrappedText.class)) {
                        Rectangle at = SwingUtilities.convertRectangle(text.getParent(), text.getBounds(), view);
                        assertThat(at.y + at.height).as(((WrappedText) text).text()).isLessThanOrEqualTo(view.getHeight());
                        assertThat(text.getHeight()).as("never cut short at " + width + ": " + ((WrappedText) text).text())
                                .isGreaterThanOrEqualTo(((WrappedText) text).heightAt(text.getWidth()));
                    }
                    for (Component button : all(view, AbstractButton.class)) {
                        Rectangle at = SwingUtilities.convertRectangle(button.getParent(), button.getBounds(), view);
                        assertThat(at.x + at.width).as(((AbstractButton) button).getText() + " at " + width)
                                .isLessThanOrEqualTo(view.getWidth());
                    }
                    return null;
                });
            }
        }
    }

    @Test
    void everyStepOfEveryChoiceFitsInThePictureWithTheRealFont() throws Exception {
        ProcessorView view = view();
        for (int width : new int[] {830, 760}) {
            onEdt(() -> {
                view.setSize(width, 500);
                for (int choice = 0; choice < view.place().choices().size(); choice++) {
                    view.choose(choice);
                    view.startAgain();
                    while (true) {
                        layOut(view);
                        paintPicture(view);
                        assertThat(view.cutShort()).as(view.headingText() + " at " + width).isZero();
                        if (!view.place().hasNext()) {
                            break;
                        }
                        view.next();
                    }
                }
                return null;
            });
        }
    }

    @Test
    void stepsThroughTheProgramWithBackNextAndStartAgain() throws Exception {
        ProcessorView view = view();
        onEdt(() -> {
            assertThat(view.headingText()).isEqualTo("Step 1 of 28: Ready, the instruction at address 0");
            assertThat(view.backButton().isEnabled()).isFalse();
            view.nextButton().doClick();
            assertThat(view.headingText()).isEqualTo("Step 2 of 28: Fetch, the instruction at address 0");
            assertThat(view.saysText()).startsWith("Fetch: the program counter holds 0");
            view.nextButton().doClick();
            view.nextButton().doClick();
            assertThat(view.saysText()).isEqualTo("Execute: the processor reads 6 from address 8 and puts it in register A.");
            assertThat(view.pictureLabel()).contains("Register A: 6.");
            view.backButton().doClick();
            assertThat(view.headingText()).startsWith("Step 3 of 28: Decode");
            view.startAgainButton().doClick();
            assertThat(view.headingText()).startsWith("Step 1 of 28");
            assertThat(view.startAgainButton().isEnabled()).isFalse();
            return null;
        });
    }

    @Test
    void backNextAndThePictureStayPutFromStepToStep() throws Exception {
        ProcessorView view = view();
        onEdt(() -> {
            Rectangle nextAt = null;
            Rectangle pictureAt = null;
            for (int choice = 0; choice < view.place().choices().size(); choice++) {
                view.choose(choice);
                view.startAgain();
                while (true) {
                    layOut(view);
                    Rectangle buttonNow = SwingUtilities.convertRectangle(view.nextButton().getParent(),
                            view.nextButton().getBounds(), view);
                    Rectangle pictureNow = SwingUtilities.convertRectangle(view.picture().getParent(),
                            view.picture().getBounds(), view);
                    if (nextAt == null) {
                        nextAt = buttonNow;
                        pictureAt = pictureNow;
                    }
                    assertThat(buttonNow).as("Next at " + view.headingText()).isEqualTo(nextAt);
                    assertThat(pictureNow).as("the picture at " + view.headingText()).isEqualTo(pictureAt);
                    if (!view.place().hasNext()) {
                        break;
                    }
                    view.next();
                }
            }
            return null;
        });
    }

    @Test
    void oneInstructionStartsWhereTheProgramReachesItAndKeepsItsStep() throws Exception {
        ProcessorView view = view();
        onEdt(() -> {
            view.nextButton().doClick();
            view.nextButton().doClick();
            view.choiceButtons().get(2).doClick();
            assertThat(view.headingText()).isEqualTo("Step 1 of 5: Ready, the instruction at address 1");
            assertThat(view.pictureLabel()).contains("Program counter: 1.", "Register A: 6.");
            view.nextButton().doClick();
            view.nextButton().doClick();
            view.nextButton().doClick();
            assertThat(view.pictureLabel()).contains("Arithmetic unit: 6 + 4 = 10.");
            view.choiceButtons().get(0).doClick();
            assertThat(view.headingText()).isEqualTo("Step 3 of 28: Decode, the instruction at address 0");
            assertThat(view.choiceButtons().get(0).isSelected()).isTrue();
            view.choiceButtons().get(2).doClick();
            assertThat(view.headingText()).isEqualTo("Step 4 of 5: Execute, the instruction at address 1");
            view.choiceButtons().get(5).doClick();
            for (int i = 0; i < 3; i++) {
                view.nextButton().doClick();
            }
            assertThat(view.nextButton().isEnabled()).isFalse();
            assertThat(view.saysText()).startsWith("Execute: the processor stops");
            return null;
        });
    }

    @Test
    void howItWorksOpensFollowsAndCloses() throws Exception {
        ProcessorView view = view();
        onEdt(() -> {
            view.howItWorksButton().doClick();
            BackgroundWindow window = view.background();
            assertThat(window).isNotNull();
            assertThat(window.isVisible()).isTrue();
            assertThat(window.getTitle()).isEqualTo(ProcessorBackground.TITLE);
            assertThat(window.text()).contains("Fetch, decode, execute", "The program counter", "Registers",
                    "millions or billions of times a second", "You're stepping through the whole program, at step 1");
            view.choiceButtons().get(4).doClick();
            assertThat(window.text()).contains("You're stepping through one store instruction, at step 1 of 5");
            window.setVisible(false);
            return null;
        });
        SwingUtilities.invokeAndWait(host::disposeAll);
        assertThat(view.background()).isNull();
    }
}
