package com.dframework.learning.fx;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import javafx.application.Platform;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.dframework.learning.Exercise.Level;
import com.dframework.core.plugin.PluginServices;
import com.dframework.learning.LessonInfo;
import com.dframework.sets.SetsInfo;
import com.dframework.towers.MultiplyBoard;
import com.dframework.towers.TowersInfo;

/** A lesson's JavaFX screen, with every lesson. */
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

    @BeforeAll
    static void startJavaFx() {
        try {
            Platform.startup(() -> { });
            Platform.setImplicitExit(false);
        } catch (IllegalStateException alreadyRunning) {
            // fine
        } catch (RuntimeException | UnsatisfiedLinkError noDisplay) {
            assumeTrue(false, "JavaFX can't start here: " + noDisplay);
        }
    }

    private final List<LessonView> views = new ArrayList<>();

    @AfterEach
    void forget() throws Exception {
        onFx(() -> {
            views.forEach(LessonView::dispose);
            return null;
        });
    }

    private String style = "";

    /** The screen in a scene the size it has in a 1000 × 640 window, laid out. */
    private LessonView view(LessonInfo lesson) throws Exception {
        return view(lesson, 830);
    }

    private LessonView view(LessonInfo lesson, double width) throws Exception {
        return onFx(() -> {
            LessonView view = new LessonView(lesson, services);
            views.add(view);
            Scene scene = new Scene(new javafx.scene.layout.StackPane(view), width, 500);
            scene.getRoot().setStyle(style);
            scene.getRoot().applyCss();
            scene.getRoot().layout();
            scene.getRoot().layout();
            return view;
        });
    }

    private static <T> T onFx(Callable<T> work) throws Exception {
        FutureTask<T> task = new FutureTask<>(work);
        Platform.runLater(task);
        return task.get(60, TimeUnit.SECONDS);
    }

    private static List<Node> all(Node node, Class<?> type) {
        List<Node> found = new ArrayList<>();
        if (type.isInstance(node)) {
            found.add(node);
        }
        if (node instanceof Parent parent) {
            for (Node child : parent.getChildrenUnmodifiable()) {
                found.addAll(all(child, type));
            }
        }
        return found;
    }

    private static void layOut(LessonView view) {
        view.getScene().getRoot().applyCss();
        view.getScene().getRoot().layout();
        view.getScene().getRoot().layout();
    }

    @Test
    void everythingFitsAndThePictureNeverChangesSize() throws Exception {
        everythingFits(830);
        everythingFits(680);
        // As it is in JavaFX's Master Studio, before its window is made bigger.
        everythingFits(660);
        // Fonts are wider on some computers.
        style = "-fx-font-size: 14px;";
        everythingFits(830);
        everythingFits(680);
        // And wider still on GitHub's Linux, which has this one. A computer without it uses its own.
        style = "-fx-font-family: 'DejaVu Sans'; -fx-font-size: 14px;";
        everythingFits(830);
        everythingFits(680);
    }

    /** Whichever part is open, at every width: the buttons at the top get tighter for some parts sooner than for others. */
    @Test
    void openingAPartNeverMovesThePicture() throws Exception {
        LESSONS.forEach(each -> there.add(each.id()));
        for (LessonInfo lesson : LESSONS) {
            for (int width = 560; width <= 900; width += 12) {
                LessonView view = view(lesson, width);
                Set<Bounds> places = new HashSet<>();
                onFx(() -> {
                    for (int part = 0; part < view.partButtons().size(); part++) {
                        view.choose(part);
                        layOut(view);
                        places.add(view.picture().localToScene(view.picture().getBoundsInLocal()));
                    }
                    return null;
                });
                assertThat(places).as(lesson.name() + " at " + width).hasSize(1);
            }
        }
    }

    private void everythingFits(double width) throws Exception {
        // With the longest row of buttons: every lesson has ideas in another.
        LESSONS.forEach(each -> there.add(each.id()));
        for (LessonInfo lesson : LESSONS) {
            everythingFits(lesson, width);
        }
    }

    private void everythingFits(LessonInfo lesson, double width) throws Exception {
        LessonView view = view(lesson, width);
        Set<Bounds> places = new HashSet<>();
        for (int part = 0; part < view.partButtons().size(); part++) {
            int which = part;
            onFx(() -> {
                view.choose(which);
                for (int i = 0; i < 14; i++) {
                    if (i < 8) {
                        view.nextIdea();
                    } else {
                        view.pick(Level.values()[i % 3]);
                        view.check();
                        view.check();
                    }
                    layOut(view);
                    places.add(view.picture().localToScene(view.picture().getBoundsInLocal()));
                    for (Node each : all(view, Label.class)) {
                        Label label = (Label) each;
                        if (label.isVisible() && label.isWrapText()) {
                            assertThat(label.getHeight()).as(label.getText()).isGreaterThanOrEqualTo(label.prefHeight(label.getWidth()) - 1);
                        }
                    }
                    for (Node each : all(view, ButtonBase.class)) {
                        if (each.isVisible()) {
                            assertThat(each.localToScene(each.getBoundsInLocal()).getMaxX()).isLessThanOrEqualTo(width + 1);
                        }
                    }
                }
                return null;
            });
        }
        assertThat(places).as(lesson.name() + " at " + width).hasSize(1);
        assertThat(places.iterator().next().getHeight()).isGreaterThanOrEqualTo(180);
        assertThat(places.iterator().next().getMaxY()).isLessThanOrEqualTo(500);
    }

    private static void mouse(LessonView view, javafx.event.EventType<MouseEvent> type, double x, double y) {
        javafx.geometry.Point2D at = view.picture().localToScene(x, y);
        view.picture().fireEvent(new MouseEvent(type, at.getX(), at.getY(), at.getX(), at.getY(), MouseButton.PRIMARY, 1, false, false, false, false, true, false, false, true, false, true, null));
    }

    @Test
    void draggingAFruitPutsItIn() throws Exception {
        LessonView view = view(SetsInfo.LESSON);
        onFx(() -> {
            layOut(view);
            double w = view.picture().getWidth();
            double h = view.picture().getHeight();
            for (int y = 60; y < h && !view.board().describe().contains("fig"); y += 5) {
                mouse(view, MouseEvent.MOUSE_PRESSED, 30, y);
            }
            mouse(view, MouseEvent.MOUSE_DRAGGED, w / 2, h / 2);
            mouse(view, MouseEvent.MOUSE_DRAGGED, w * 0.7, h / 2);
            mouse(view, MouseEvent.MOUSE_RELEASED, w * 0.7, h / 2);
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
        onFx(() -> {
            view.pick(Level.CHALLENGE);
            assertThat(view.answer().isVisible()).isTrue();
            view.answer().setText("7");
            view.check();
            assertThat(view.wordsText()).contains("Not yet.");
            view.check();
            assertThat(view.wordsText()).contains("7 leaves one out");
            view.answer().setText("8");
            view.check();
            assertThat(view.wordsText()).contains("That's right");
            view.partButtons().get(1).fire();
            assertThat(view.answer().isVisible()).isFalse();
            view.commandButtons().get(3).fire();
            assertThat(view.board().describe()).contains("A ∪ B");
            assertThat(view.commandButtons().get(3).isSelected()).isTrue();
            view.showBackground();
            return null;
        });
    }

    private static List<String> items(LessonView view, boolean disabled) {
        return view.sharedIdeas().getItems().stream().filter(each -> each.getText() != null && each.isDisable() == disabled).map(MenuItem::getText).toList();
    }

    @Test
    void opensTheSameIdeaInAnotherLesson() throws Exception {
        there.add(SetsInfo.ID);
        LessonView view = view(TowersInfo.LESSON);
        onFx(() -> {
            assertThat(view.elsewhereButton().isVisible()).isTrue();
            assertThat(items(view, false)).contains("Sets and Numbers: part 2, Venn diagrams", "Sets and Numbers: part 3, Counting to integers",
                    "Sets and Numbers: part 4, Rational numbers", "Adding to Towers: part 3, Beyond counting");
            assertThat(items(view, true)).as("where they are already").singleElement().asString().contains("Adding to Towers: part 1, Adding");
            view.sharedIdeas().getItems().stream().filter(each -> each.getText() != null && each.getText().contains("Venn")).findFirst().orElseThrow().fire();
            assertThat(opened).isEqualTo(Map.of(SetsInfo.ID, Map.of("part", "2")));
            assertThat(view.goTo("3")).isTrue();
            assertThat(view.board().part()).isEqualTo(3);
            assertThat(view.goTo("9")).isFalse();
            return null;
        });
    }

    @Test
    void offersNothingElsewhereWithoutTheOtherLesson() throws Exception {
        LessonView view = view(TowersInfo.LESSON);
        onFx(() -> {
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
        onFx(() -> {
            view.choose(1);
            layOut(view);
            MultiplyBoard board = (MultiplyBoard) view.board();
            double[] from = board.corner(3, 4);
            double[] to = board.corner(5, 6);
            mouse(view, MouseEvent.MOUSE_PRESSED, from[0], from[1]);
            mouse(view, MouseEvent.MOUSE_DRAGGED, to[0], to[1]);
            mouse(view, MouseEvent.MOUSE_RELEASED, to[0], to[1]);
            assertThat(view.board().describe()).contains("5 × 6 = 30");
            view.reset();
            assertThat(view.board().describe()).contains("3 × 4 = 12");
            return null;
        });
    }
}
