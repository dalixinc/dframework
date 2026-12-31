package com.dframework.sets.fx;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.prefs.Preferences;

import javafx.application.Platform;
import javafx.geometry.Bounds;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.Label;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.dframework.core.audit.AuditLog;
import com.dframework.learning.Exercise.Level;
import com.dframework.sets.SetsInfo;
import com.dframework.fx.plugin.FxPlugin;
import com.dframework.fx.plugin.FxPluginHost;
import com.dframework.fx.plugin.FxPluginPane;

/** Sets and Numbers' JavaFX screen. */
class SetsPluginTest {

    // A throwaway settings root, so the tests never touch the user's real plugin settings.
    private final Preferences settings = Preferences.userRoot().node("com/dframework/test/sets-fx-" + UUID.randomUUID());
    private final AuditLog audit = AuditLog.inMemory();
    private final FxPluginHost host = new FxPluginHost(audit, settings);
    private final SetsPlugin plugin = new SetsPlugin();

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

    @AfterEach
    void forget() throws Exception {
        onFx(() -> {
            host.disposeAll();
            return null;
        });
        settings.removeNode();
    }

    private String style = "";

    /** The screen in a scene the size it has in a 1000 × 640 window, laid out. */
    private SetsView view() throws Exception {
        return view(830);
    }

    private SetsView view(double width) throws Exception {
        return onFx(() -> {
            FxPluginPane pane = host.mount(plugin);
            pane.start();
            assertThat(pane.isFailed()).as("view built").isFalse();
            SetsView view = (SetsView) pane.getView().orElseThrow();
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

    private static java.util.List<Node> all(Node node, Class<?> type) {
        java.util.List<Node> found = new java.util.ArrayList<>();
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

    @Test
    void isTheFirstLessonUnderLearningSystem() {
        assertThat(plugin.id()).isEqualTo("com.dframework.sets");
        assertThat(plugin.name()).isEqualTo("Sets and Numbers");
        assertThat(plugin.category()).isEqualTo("Learning System");
        assertThat(plugin.order()).isEqualTo(1);
        assertThat(plugin.iconUrl()).isNotNull();
        assertThat(FxPluginHost.discover()).extracting(FxPlugin::id).contains(SetsInfo.ID);
    }

    private static void layOut(SetsView view) {
        view.getScene().getRoot().applyCss();
        view.getScene().getRoot().layout();
        view.getScene().getRoot().layout();
    }

    @Test
    void everythingFitsAndThePictureNeverChangesSize() throws Exception {
        everythingFits(830);
        everythingFits(680);
        // Fonts are wider on some computers.
        style = "-fx-font-size: 14px;";
        everythingFits(830);
        everythingFits(680);
    }

    private void everythingFits(double width) throws Exception {
        SetsView view = view(width);
        java.util.Set<Bounds> places = new java.util.HashSet<>();
        for (int part = 0; part < 4; part++) {
            int which = part;
            onFx(() -> {
                view.choose(which);
                for (int i = 0; i < 12; i++) {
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
        assertThat(places).hasSize(1);
        assertThat(places.iterator().next().getHeight()).isGreaterThanOrEqualTo(180);
        assertThat(places.iterator().next().getMaxY()).isLessThanOrEqualTo(500);
    }

    private static void mouse(SetsView view, javafx.event.EventType<MouseEvent> type, double x, double y) {
        javafx.geometry.Point2D at = view.picture().localToScene(x, y);
        view.picture().fireEvent(new MouseEvent(type, at.getX(), at.getY(), at.getX(), at.getY(), MouseButton.PRIMARY, 1, false, false, false, false, true, false, false, true, false, true, null));
    }

    @Test
    void draggingAFruitPutsItIn() throws Exception {
        SetsView view = view();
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
            for (int i = 0; i < 4; i++) {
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
}
