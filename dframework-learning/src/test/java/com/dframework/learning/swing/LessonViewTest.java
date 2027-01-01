package com.dframework.learning.swing;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicReference;

import javax.swing.AbstractButton;
import javax.swing.JMenuItem;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import org.junit.jupiter.api.Test;

import com.dframework.learning.Exercise.Level;
import com.dframework.core.plugin.PluginServices;
import com.dframework.learning.LessonInfo;
import com.dframework.sets.SetsInfo;
import com.dframework.towers.MultiplyBoard;
import com.dframework.towers.TowersInfo;
import com.dframework.relativity.swing.WrappedText;

/** A lesson's Swing screen, with every lesson. */
@SuppressWarnings("unchecked")
class LessonViewTest {

    private static final List<LessonInfo> LESSONS = List.of(SetsInfo.LESSON, TowersInfo.LESSON);

    /** What the screen asked to open, and which Cartridges there are to open. */
    private final Map<String, Map<String, String>> opened = new LinkedHashMap<>();
    private final Set<String> there = new HashSet<>();
    private final PluginServices services = (PluginServices) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] {PluginServices.class},
            (proxy, method, given) -> switch (method.getName()) {
                case "canOpen" -> there.contains(given[0]);
                case "open" -> {
                    opened.put((String) given[0], given.length > 1 ? Map.copyOf((Map<String, String>) given[1]) : Map.of());
                    yield method.getReturnType() == boolean.class ? true : null;
                }
                default -> throw new UnsupportedOperationException(method.getName());
            });

    /** The screen, at the size it has in a 1000 × 640 window: the bar, the header and the status bar take the rest. */
    private LessonView view(LessonInfo lesson) throws Exception {
        return onEdt(() -> {
            LessonView view = new LessonView(lesson, services);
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
        // With the longest row of buttons: every lesson has ideas in another.
        LESSONS.forEach(each -> there.add(each.id()));
        for (LessonInfo lesson : LESSONS) {
            everythingFits(lesson);
        }
    }

    private void everythingFits(LessonInfo lesson) throws Exception {
        LessonView view = view(lesson);
        for (int width : new int[] {830, 680, 760, 900, 1200}) {
            List<java.awt.Rectangle> places = new ArrayList<>();
            for (int part = 0; part < view.partButtons().size(); part++) {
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
            assertThat(places.stream().distinct()).as(lesson.name() + " at " + width).hasSize(1);
            assertThat(places.get(0).height).as(lesson.name() + " at " + width).isGreaterThanOrEqualTo(width < 830 ? 110 : 170);
        }
    }

    private void mouse(LessonView view, int id, int x, int y) {
        view.picture().dispatchEvent(new MouseEvent(view.picture(), id, 0, MouseEvent.BUTTON1_DOWN_MASK, x, y, 1, false, MouseEvent.BUTTON1));
    }

    @Test
    void draggingAFruitPutsItIn() throws Exception {
        LessonView view = view(SetsInfo.LESSON);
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
        LessonView view = view(SetsInfo.LESSON);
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

    private static BufferedImage draw(LessonView view) {
        layOut(view);
        BufferedImage image = new BufferedImage(view.getWidth(), view.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        view.printAll(g);
        g.dispose();
        return image;
    }

    private static List<String> items(LessonView view, boolean enabled) {
        return all(view.sharedIdeas(), JMenuItem.class).stream().map(JMenuItem.class::cast).filter(each -> each.isEnabled() == enabled)
                .map(JMenuItem::getText).toList();
    }

    @Test
    void opensTheSameIdeaInAnotherLesson() throws Exception {
        there.add(SetsInfo.ID);
        LessonView view = view(TowersInfo.LESSON);
        onEdt(() -> {
            assertThat(view.elsewhereButton().isVisible()).isTrue();
            assertThat(items(view, true)).contains("Sets and Numbers: part 2, Venn diagrams", "Sets and Numbers: part 3, Counting to integers",
                    "Sets and Numbers: part 4, Rational numbers", "Adding to Towers: part 3, Beyond counting");
            assertThat(items(view, false)).as("where they are already").singleElement().asString().contains("Adding to Towers: part 1, Adding");
            all(view.sharedIdeas(), JMenuItem.class).stream().map(JMenuItem.class::cast).filter(each -> each.getText().contains("Venn"))
                    .findFirst().orElseThrow().doClick();
            assertThat(opened).isEqualTo(Map.of(SetsInfo.ID, Map.of("part", "2")));
            assertThat(view.goTo("3")).isTrue();
            assertThat(view.board().part()).isEqualTo(3);
            assertThat(view.goTo("9")).isFalse();
            assertThat(view.goTo("x")).isFalse();
            assertThat(view.board().part()).isEqualTo(3);
            return null;
        });
    }

    @Test
    void offersNothingElsewhereWithoutTheOtherLesson() throws Exception {
        LessonView view = view(TowersInfo.LESSON);
        onEdt(() -> {
            assertThat(view.elsewhereButton().isVisible()).isFalse();
            there.add(SetsInfo.ID);
            view.shown();
            assertThat(view.elsewhereButton().isVisible()).as("once it's turned on").isTrue();
            return null;
        });
    }

    @Test
    void draggingTheCornerChangesTheRectangle() throws Exception {
        LessonView view = view(TowersInfo.LESSON);
        onEdt(() -> {
            view.choose(1);
            draw(view);
            assertThat(view.board().describe()).contains("3 × 4 = 12");
            MultiplyBoard board = (MultiplyBoard) view.board();
            double[] from = board.corner(3, 4);
            double[] to = board.corner(5, 6);
            mouse(view, MouseEvent.MOUSE_PRESSED, (int) from[0], (int) from[1]);
            mouse(view, MouseEvent.MOUSE_DRAGGED, (int) to[0], (int) to[1]);
            mouse(view, MouseEvent.MOUSE_RELEASED, (int) to[0], (int) to[1]);
            assertThat(view.board().describe()).contains("5 × 6 = 30");
            view.reset();
            assertThat(view.board().describe()).contains("3 × 4 = 12");
            return null;
        });
    }
}
