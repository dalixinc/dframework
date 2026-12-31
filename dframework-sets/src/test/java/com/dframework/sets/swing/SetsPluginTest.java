package com.dframework.sets.swing;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicReference;
import java.util.prefs.Preferences;

import javax.swing.AbstractButton;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import com.dframework.core.audit.AuditLog;
import com.dframework.learning.Exercise.Level;
import com.dframework.sets.SetsInfo;
import com.dframework.relativity.swing.WrappedText;
import com.dframework.swing.plugin.DPlugin;
import com.dframework.swing.plugin.DPluginHost;
import com.dframework.swing.plugin.DPluginPane;

/** Sets and Numbers' Swing screen. */
class SetsPluginTest {

    // A throwaway settings root, so the tests never touch the user's real plugin settings.
    private final Preferences settings = Preferences.userRoot().node("com/dframework/test/sets-" + UUID.randomUUID());
    private final AuditLog audit = AuditLog.inMemory();
    private final DPluginHost host = new DPluginHost(audit, settings);
    private final SetsPlugin plugin = new SetsPlugin();

    @AfterEach
    void forget() throws Exception {
        SwingUtilities.invokeAndWait(host::disposeAll);
        settings.removeNode();
    }

    /** The screen, at the size it has in a 1000 × 640 window: the bar, the header and the status bar take the rest. */
    private SetsView view() throws Exception {
        return onEdt(() -> {
            DPluginPane pane = host.mount(plugin);
            pane.start();
            assertThat(pane.isFailed()).as("view built").isFalse();
            SetsView view = (SetsView) pane.getView().orElseThrow();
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
    void isTheFirstLessonUnderLearningSystem() {
        assertThat(plugin.id()).isEqualTo("com.dframework.sets");
        assertThat(plugin.name()).isEqualTo("Sets and Numbers");
        assertThat(plugin.category()).isEqualTo("Learning System");
        assertThat(plugin.order()).isEqualTo(1);
        assertThat(plugin.iconUrl()).isNotNull();
        assertThat(DPluginHost.discover()).extracting(DPlugin::id).contains(SetsInfo.ID);
    }

    /** Some looks have roomier buttons than others, whatever margin they're given. The Mac's own is one. */
    @Test
    void everythingFitsWithRoomyButtons() throws Exception {
        javax.swing.LookAndFeel before = UIManager.getLookAndFeel();
        onEdt(() -> {
            UIManager.setLookAndFeel("javax.swing.plaf.nimbus.NimbusLookAndFeel");
            return null;
        });
        try {
            everythingFitsAndThePictureNeverChangesSize();
            everythingFitsWithWideFonts();
        } finally {
            onEdt(() -> {
                UIManager.setLookAndFeel(before);
                return null;
            });
        }
    }

    /** Fonts aren't the same width on every computer, so it's tried with wide ones too. */
    @Test
    void everythingFitsWithWideFonts() throws Exception {
        List<Object> fonts = new ArrayList<>();
        onEdt(() -> {
            for (Object key : java.util.Collections.list(UIManager.getDefaults().keys())) {
                if (key.toString().endsWith(".font") && UIManager.getFont(key) != null) {
                    java.awt.Font font = UIManager.getFont(key);
                    fonts.add(key);
                    UIManager.put(key, new javax.swing.plaf.FontUIResource("DejaVu Sans", java.awt.Font.BOLD, Math.round(font.getSize2D() * 1.08f)));
                }
            }
            return null;
        });
        try {
            everythingFitsAndThePictureNeverChangesSize();
        } finally {
            onEdt(() -> {
                fonts.forEach(key -> UIManager.put(key, null));
                return null;
            });
        }
    }

    @Test
    void everythingFitsAndThePictureNeverChangesSize() throws Exception {
        SetsView view = view();
        for (int width : new int[] {830, 680, 760, 900, 1200}) {
            List<java.awt.Rectangle> places = new ArrayList<>();
            for (int part = 0; part < 8; part++) {
                int which = part;
                onEdt(() -> {
                    view.setSize(width, 500);
                    view.choose(which);
                    return null;
                });
                for (int i = 0; i < 14; i++) {
                    int turn = i;
                    onEdt(() -> {
                        if (turn < 10) {
                            view.nextIdea();
                        } else {
                            view.pick(Level.values()[turn % 3]);
                            view.check();
                            view.check();
                        }
                        layOut(view);
                        places.add(SwingUtilities.convertRectangle(view.picture().getParent(), view.picture().getBounds(), view));
                        for (Component text : all(view, WrappedText.class)) {
                            assertThat(((WrappedText) text).cutShort()).as(((WrappedText) text).text()).isFalse();
                        }
                        for (Component button : all(view, AbstractButton.class)) {
                            if (button.isVisible()) {
                                assertThat(button.getX() + button.getWidth()).isLessThanOrEqualTo(button.getParent().getWidth());
                                assertThat(button.getY() + button.getHeight()).as(((AbstractButton) button).getText() + " at " + width).isLessThanOrEqualTo(button.getParent().getHeight());
                                assertThat(button.getWidth()).isGreaterThanOrEqualTo(button.getPreferredSize().width);
                            }
                        }
                        if (view.answer().isVisible()) {
                            assertThat(view.answer().getWidth()).as("room to type 5/12 at " + width).isGreaterThanOrEqualTo(view.getFontMetrics(view.answer().getFont()).stringWidth("5/12") + 8);
                        }
                        return null;
                    });
                }
            }
            assertThat(places.stream().distinct()).as("at " + width).hasSize(1);
            assertThat(places.get(0).height).as("at " + width).isGreaterThanOrEqualTo(width < 830 ? 110 : 170);
        }
    }

    private void mouse(SetsView view, int id, int x, int y) {
        view.picture().dispatchEvent(new MouseEvent(view.picture(), id, 0, MouseEvent.BUTTON1_DOWN_MASK, x, y, 1, false, MouseEvent.BUTTON1));
    }

    @Test
    void draggingAFruitPutsItIn() throws Exception {
        SetsView view = view();
        onEdt(() -> {
            draw(view);
            int w = view.picture().getWidth();
            int h = view.picture().getHeight();
            assertThat(view.board().describe()).contains("A = {apple, pear}");
            // The fig is third in the first column of the tray.
            for (int y = 60; y < h && !view.board().describe().contains("fig"); y += 5) {
                mouse(view, MouseEvent.MOUSE_PRESSED, 30, y);
            }
            mouse(view, MouseEvent.MOUSE_DRAGGED, w / 2, h / 2);
            mouse(view, MouseEvent.MOUSE_DRAGGED, w * 7 / 10, h / 2);
            draw(view);
            mouse(view, MouseEvent.MOUSE_RELEASED, w * 7 / 10, h / 2);
            assertThat(view.board().describe()).contains("A = {apple, pear, fig}");
            for (int i = 0; i < 8; i++) {
                view.nextPart();
            }
            assertThat(view.board().describe()).as("each part keeps its place").contains("A = {apple, pear, fig}");
            view.reset();
            assertThat(view.board().describe()).contains("A = {apple, pear}");
            return null;
        });
    }

    @Test
    void answersANumberAndColoursWithTheButtons() throws Exception {
        SetsView view = view();
        onEdt(() -> {
            view.pick(Level.CHALLENGE);
            assertThat(view.answer().isVisible()).isTrue();
            view.answer().setText("7");
            view.checkButton().doClick();
            assertThat(view.wordsText()).contains("Not yet.");
            view.checkButton().doClick();
            assertThat(view.wordsText()).contains("7 leaves one out");
            view.answer().setText("8");
            view.checkButton().doClick();
            assertThat(view.wordsText()).contains("That's right");
            view.partButtons().get(1).doClick();
            assertThat(view.answer().isVisible()).isFalse();
            view.commandButtons().get(3).doClick();
            assertThat(view.board().describe()).contains("A ∪ B");
            assertThat(view.commandButtons().get(3).isSelected()).isTrue();
            view.commandButtons().get(1).doClick();
            assertThat(view.commandButtons().get(1).isSelected()).as("three rings").isTrue();
            view.showBackground();
            return null;
        });
    }

    private static BufferedImage draw(SetsView view) {
        layOut(view);
        BufferedImage image = new BufferedImage(view.getWidth(), view.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        view.printAll(g);
        g.dispose();
        return image;
    }
}
