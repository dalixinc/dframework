package com.dframework.spring.swing;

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
import com.dframework.relativity.swing.BackgroundWindow;
import com.dframework.relativity.swing.Drawing;
import com.dframework.relativity.swing.WrappedText;
import com.dframework.spring.SpringBackground;
import com.dframework.spring.SpringInfo;
import com.dframework.swing.plugin.DPlugin;
import com.dframework.swing.plugin.DPluginHost;
import com.dframework.swing.plugin.DPluginPane;

/** Spring and Spring Boot's Swing screen. */
class SpringPluginTest {

    // A throwaway settings root, so the tests never touch the user's real plugin settings.
    private final Preferences settings = Preferences.userRoot().node("com/dframework/test/spring-" + UUID.randomUUID());
    private final AuditLog audit = AuditLog.inMemory();
    private final DPluginHost host = new DPluginHost(audit, settings);
    private final SpringPlugin plugin = new SpringPlugin();

    @AfterEach
    void forget() throws Exception {
        SwingUtilities.invokeAndWait(host::disposeAll);
        settings.removeNode();
    }

    /** The screen, at the size it has in a 1000 × 640 window: the bar, the header and the status bar take the rest. */
    private SpringView view() throws Exception {
        return onEdt(() -> {
            DPluginPane pane = host.mount(plugin);
            pane.start();
            assertThat(pane.isFailed()).as("view built").isFalse();
            SpringView view = (SpringView) pane.getView().orElseThrow();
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
    private static void paintPicture(SpringView view) {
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
    void isListedUnderTutorialsAfterEscapeVelocity() {
        assertThat(plugin.id()).isEqualTo("com.dframework.spring");
        assertThat(plugin.name()).isEqualTo("Spring and Spring Boot");
        assertThat(plugin.category()).isEqualTo("Tutorials");
        assertThat(plugin.iconUrl()).isNotNull();
        // Special Relativity is 0 and Escape Velocity 1 in the group's order.
        assertThat(plugin.order()).isEqualTo(2);
        List<String> tutorials = DPluginHost.discover().stream().filter(p -> p.category().equals("Tutorials"))
                .map(DPlugin::name).toList();
        assertThat(tutorials).containsSubsequence("Special Relativity", "Spring and Spring Boot");
        assertThat(DPluginHost.discover()).extracting(DPlugin::id).contains(SpringInfo.ID);
    }

    @Test
    void everythingFitsOnTheScreenWithoutScrolling() throws Exception {
        SpringView view = view();
        for (int width : new int[] {830, 760, 900, 1100, 830}) {
            for (int part = 0; part < 4; part++) {
                int chosen = part;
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
    void everyStepOfEveryPartFitsInThePictureWithTheRealFont() throws Exception {
        SpringView view = view();
        onEdt(() -> {
            for (int part = 0; part < 4; part++) {
                view.choose(part);
                view.startAgain();
                do {
                    layOut(view);
                    paintPicture(view);
                    assertThat(view.cutShort()).as(view.headingText()).isZero();
                    view.next();
                } while (view.place().hasNext());
                layOut(view);
                paintPicture(view);
                assertThat(view.cutShort()).as(view.headingText()).isZero();
            }
            return null;
        });
    }

    @Test
    void stepsThroughAPartWithBackNextAndStartAgain() throws Exception {
        SpringView view = view();
        onEdt(() -> {
            assertThat(view.headingText()).isEqualTo("Step 1 of 10: The application context starts");
            assertThat(view.backButton().isEnabled()).isFalse();
            assertThat(view.codeText()).startsWith("In code: @Configuration");
            view.nextButton().doClick();
            view.nextButton().doClick();
            view.nextButton().doClick();
            assertThat(view.headingText()).isEqualTo("Step 4 of 10: A request arrives");
            assertThat(view.saysText()).contains("DispatcherServlet");
            view.backButton().doClick();
            assertThat(view.headingText()).startsWith("Step 3 of 10: Dependency injection");
            view.startAgainButton().doClick();
            assertThat(view.headingText()).startsWith("Step 1 of 10");
            assertThat(view.startAgainButton().isEnabled()).isFalse();
            return null;
        });
    }

    @Test
    void backNextAndThePictureStayPutFromStepToStep() throws Exception {
        SpringView view = view();
        onEdt(() -> {
            Rectangle nextAt = null;
            Rectangle pictureAt = null;
            for (int part = 0; part < 4; part++) {
                view.choose(part);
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
    void movingBetweenPartsKeepsEachPartsStep() throws Exception {
        SpringView view = view();
        onEdt(() -> {
            view.nextButton().doClick();
            view.nextButton().doClick();
            view.partButtons().get(2).doClick();
            assertThat(view.headingText()).isEqualTo("Step 1 of 10: Register the apps");
            view.nextButton().doClick();
            view.partButtons().get(3).doClick();
            assertThat(view.headingText()).startsWith("Step 1 of 8: Register the task app");
            view.partButtons().get(0).doClick();
            assertThat(view.headingText()).isEqualTo("Step 3 of 10: Dependency injection");
            assertThat(view.partButtons().get(0).isSelected()).isTrue();
            view.partButtons().get(2).doClick();
            assertThat(view.headingText()).isEqualTo("Step 2 of 10: Define the stream");
            assertThat(view.pictureLabel())
                    .contains("Moving now: orders = http | transform | jdbc");
            return null;
        });
    }

    @Test
    void howItWorksOpensFollowsAndCloses() throws Exception {
        SpringView view = view();
        onEdt(() -> {
            view.howItWorksButton().doClick();
            BackgroundWindow window = view.background();
            assertThat(window).isNotNull();
            assertThat(window.isVisible()).isTrue();
            assertThat(window.getTitle()).isEqualTo(SpringBackground.TITLE);
            assertThat(window.text()).contains("What Spring Boot adds", "Streams", "Tasks",
                    "1. The application context starts (you're here)");
            view.partButtons().get(3).doClick();
            assertThat(window.text()).contains("You're on part 4, Data Flow: task",
                    "1. Register the task app (you're here)");
            window.setVisible(false);
            return null;
        });
        SwingUtilities.invokeAndWait(host::disposeAll);
        assertThat(view.background()).isNull();
    }
}
