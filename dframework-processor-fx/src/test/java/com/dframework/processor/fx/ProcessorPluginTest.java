package com.dframework.processor.fx;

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

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.dframework.core.audit.AuditLog;
import com.dframework.fx.plugin.FxPlugin;
import com.dframework.fx.plugin.FxPluginHost;
import com.dframework.fx.plugin.FxPluginPane;
import com.dframework.processor.ProcessorBackground;
import com.dframework.processor.ProcessorInfo;
import com.dframework.relativity.fx.BackgroundWindow;

/** How a Processor Works' JavaFX screen. */
class ProcessorPluginTest {

    // A throwaway settings root, so the tests never touch the user's real plugin settings.
    private final Preferences settings = Preferences.userRoot().node("com/dframework/test/processor-fx-" + UUID.randomUUID());
    private final AuditLog audit = AuditLog.inMemory();
    private final FxPluginHost host = new FxPluginHost(audit, settings);
    private final ProcessorPlugin plugin = new ProcessorPlugin();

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

    /** The screen in a scene the size it has in a 1000 × 640 window, laid out. */
    private ProcessorView view() throws Exception {
        return onFx(() -> {
            FxPluginPane pane = host.mount(plugin);
            pane.start();
            assertThat(pane.isFailed()).as("view built").isFalse();
            ProcessorView view = (ProcessorView) pane.getView().orElseThrow();
            Scene scene = new Scene(new javafx.scene.layout.StackPane(view), 830, 500);
            layOut(scene);
            return view;
        });
    }

    private static void layOut(Scene scene) {
        scene.getRoot().applyCss();
        scene.getRoot().layout();
        scene.getRoot().layout();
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
    void isListedUnderTutorialsAfterGeneralRelativity() {
        assertThat(plugin.id()).isEqualTo("com.dframework.processor");
        assertThat(plugin.name()).isEqualTo("How a Processor Works");
        assertThat(plugin.category()).isEqualTo("Tutorials");
        assertThat(plugin.order()).isEqualTo(5);
        assertThat(plugin.iconUrl()).isNotNull();
        assertThat(FxPluginHost.discover()).extracting(FxPlugin::id).contains(ProcessorInfo.ID);
    }

    @Test
    void everyStepFitsOnTheScreenWithoutScrolling() throws Exception {
        ProcessorView view = view();
        onFx(() -> {
            for (int choice = 0; choice < view.place().choices().size(); choice++) {
                view.choose(choice);
                view.startAgain();
                while (true) {
                    layOut(view.getScene());
                    view.picture().draw();
                    String where = view.headingText();
                    assertThat(view.cutShort()).as("nothing in the picture cut short: " + where).isZero();
                    Bounds at = view.sceneToLocal(view.picture().localToScene(view.picture().getLayoutBounds()));
                    assertThat(at.getHeight()).as("the picture is tall enough: " + where).isGreaterThanOrEqualTo(230);
                    assertThat(at.getMaxY()).isLessThanOrEqualTo(view.getHeight() + 0.5);
                    for (Node node : all(view, Label.class)) {
                        Label label = (Label) node;
                        if (label.isVisible() && !label.getText().isEmpty()) {
                            Bounds b = view.sceneToLocal(label.localToScene(label.getLayoutBounds()));
                            assertThat(b.getMaxY()).as(label.getText()).isLessThanOrEqualTo(view.getHeight() + 0.5);
                            assertThat(label.getHeight()).as("never cut short: " + label.getText())
                                    .isGreaterThanOrEqualTo(label.prefHeight(label.getWidth()) - 0.5);
                        }
                    }
                    for (Node node : all(view, ButtonBase.class)) {
                        Bounds b = view.sceneToLocal(node.localToScene(node.getLayoutBounds()));
                        assertThat(b.getMaxX()).as(((ButtonBase) node).getText()).isLessThanOrEqualTo(view.getWidth() + 0.5);
                    }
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
    void backNextAndThePictureStayPutFromStepToStep() throws Exception {
        ProcessorView view = view();
        onFx(() -> {
            Bounds nextAt = null;
            Bounds pictureAt = null;
            for (int choice = 0; choice < view.place().choices().size(); choice++) {
                view.choose(choice);
                view.startAgain();
                while (true) {
                    layOut(view.getScene());
                    Bounds buttonNow = view.sceneToLocal(view.nextButton().localToScene(view.nextButton().getLayoutBounds()));
                    Bounds pictureNow = view.sceneToLocal(view.picture().localToScene(view.picture().getLayoutBounds()));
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
    void stepsAndKeepsEachChoicesPlace() throws Exception {
        ProcessorView view = view();
        onFx(() -> {
            assertThat(view.headingText()).isEqualTo("Step 1 of 28: Ready, the instruction at address 0");
            assertThat(view.backButton().isDisabled()).isTrue();
            view.nextButton().fire();
            view.nextButton().fire();
            assertThat(view.saysText()).startsWith("Decode: the control unit works out what the instruction asks");
            view.choiceButtons().get(3).fire();
            assertThat(view.headingText()).isEqualTo("Step 1 of 5: Ready, the instruction at address 4");
            view.choiceButtons().get(0).fire();
            assertThat(view.headingText()).isEqualTo("Step 3 of 28: Decode, the instruction at address 0");
            assertThat(view.choiceButtons().get(0).isSelected()).isTrue();
            view.startAgainButton().fire();
            assertThat(view.headingText()).startsWith("Step 1 of 28");
            return null;
        });
    }

    @Test
    void howItWorksOpensFollowsAndCloses() throws Exception {
        ProcessorView view = view();
        BackgroundWindow window = onFx(() -> {
            view.howItWorksButton().fire();
            BackgroundWindow opened = view.background();
            assertThat(opened.isShowing()).isTrue();
            assertThat(opened.stage().getTitle()).isEqualTo(ProcessorBackground.TITLE);
            assertThat(opened.text()).contains("Very fast, over and over", "You're stepping through the whole program");
            view.choiceButtons().get(5).fire();
            assertThat(opened.text()).contains("You're stepping through one stop instruction");
            opened.closeButton().fire();
            assertThat(opened.isShowing()).isFalse();
            return opened;
        });
        assertThat(window).isNotNull();
        onFx(() -> {
            host.disposeAll();
            return null;
        });
        assertThat(view.background()).isNull();
    }
}
