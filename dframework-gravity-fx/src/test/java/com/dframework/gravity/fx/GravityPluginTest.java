package com.dframework.gravity.fx;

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
import javafx.scene.control.Label;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.dframework.core.audit.AuditLog;
import com.dframework.gravity.Body;
import com.dframework.gravity.GravityInfo;
import com.dframework.gravity.GravityPlace;
import com.dframework.gravity.GravityPlace.Part;
import com.dframework.gravity.Lift;
import com.dframework.fx.plugin.FxPlugin;
import com.dframework.fx.plugin.FxPluginHost;
import com.dframework.fx.plugin.FxPluginPane;
import com.dframework.relativity.fx.BackgroundWindow;
import com.dframework.relativity.fx.FxDrawing;

/** General Relativity's JavaFX screen. */
class GravityPluginTest {

    // A throwaway settings root, so the tests never touch the user's real plugin settings.
    private final Preferences settings = Preferences.userRoot().node("com/dframework/test/gravity-fx-" + UUID.randomUUID());
    private final AuditLog audit = AuditLog.inMemory();
    private final FxPluginHost host = new FxPluginHost(audit, settings);
    private final GravityPlugin plugin = new GravityPlugin();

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
    private GravityView view() throws Exception {
        return onFx(() -> {
            FxPluginPane pane = host.mount(plugin);
            pane.start();
            assertThat(pane.isFailed()).as("view built").isFalse();
            GravityView view = (GravityView) pane.getView().orElseThrow();
            Scene scene = new Scene(new javafx.scene.layout.StackPane(view), 830, 500);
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
    void isListedUnderTutorialsAfterOrbits() {
        assertThat(plugin.id()).isEqualTo("com.dframework.gravity");
        assertThat(plugin.name()).isEqualTo("General Relativity");
        assertThat(plugin.category()).isEqualTo("Tutorials");
        assertThat(plugin.order()).isEqualTo(4);
        assertThat(plugin.iconUrl()).isNotNull();
        assertThat(FxPluginHost.discover()).extracting(FxPlugin::id).contains(GravityInfo.ID);
    }

    @Test
    void everyPartFitsOnTheScreenWithoutScrollingAndKeepsItsPicturesSize() throws Exception {
        GravityView view = view();
        java.util.List<Double> heights = new java.util.ArrayList<>();
        for (Part part : Part.values()) {
            onFx(() -> {
                view.partButtons().get(part).fire();
                view.getScene().getRoot().applyCss();
                view.getScene().getRoot().layout();
                view.getScene().getRoot().layout();
                assertThat(all(view, FxDrawing.class)).hasSize(2).allSatisfy(drawing -> {
                    Bounds at = view.sceneToLocal(drawing.localToScene(drawing.getLayoutBounds()));
                    assertThat(at.getHeight()).as("each picture is tall enough to read, " + part)
                            .isGreaterThanOrEqualTo(170);
                    assertThat(at.getMaxY()).as("and inside the screen").isLessThanOrEqualTo(view.getHeight() + 0.5);
                    assertThat(at.getMaxX()).isLessThanOrEqualTo(view.getWidth() + 0.5);
                });
                heights.add(view.drawings().get(0).getHeight());
                for (Node node : all(view, Label.class)) {
                    Label label = (Label) node;
                    if (label.isVisible() && label.isManaged() && !label.getText().isEmpty()
                            && label.getParent().isVisible() && label.getParent().getParent().isVisible()) {
                        Bounds at = view.sceneToLocal(label.localToScene(label.getLayoutBounds()));
                        assertThat(at.getMaxY()).as(label.getText()).isLessThanOrEqualTo(view.getHeight() + 0.5);
                        assertThat(label.getHeight()).as("never cut short: " + label.getText())
                                .isGreaterThanOrEqualTo(label.prefHeight(label.getWidth()) - 0.5);
                    }
                }
                for (Node node : all(view, javafx.scene.control.ButtonBase.class)) {
                    if (!node.isVisible() || !node.getParent().isVisible()) {
                        continue;
                    }
                    Bounds at = view.sceneToLocal(node.localToScene(node.getLayoutBounds()));
                    assertThat(at.getMaxX()).as(((javafx.scene.control.ButtonBase) node).getText())
                            .isLessThanOrEqualTo(view.getWidth() + 0.5);
                }
                return null;
            });
        }
        assertThat(heights).as("the pictures keep their size from part to part").containsOnly(heights.get(0));
    }

    @Test
    void eachPartKeepsItsPlace() throws Exception {
        GravityView view = view();
        onFx(() -> {
            assertThat(view.place().part()).isEqualTo(Part.EQUIVALENCE);
            view.inRocketButton().fire();
            assertThat(view.place().lift()).isEqualTo(Lift.IN_ROCKET);
            view.partButtons().get(Part.CURVED_SPACETIME).fire();
            view.bodyBox().setValue(Body.SUN);
            assertThat(view.numbersText()).startsWith("The Sun: ");
            view.partButtons().get(Part.LIGHT_BENDING).fire();
            view.closestField().setText("2");
            assertThat(view.numbersText()).contains("0.88 seconds of arc");
            assertThat(view.closestSlider().getValue()).isEqualTo(2);
            view.partButtons().get(Part.TIME_DILATION).fire();
            assertThat(view.numbersText()).contains("45.7 microseconds a day");
            view.heightSlider().setValue(4);
            assertThat(view.heightField().getText()).isEqualTo("400");
            view.partButtons().get(Part.EQUIVALENCE).fire();
            assertThat(view.place().lift()).isEqualTo(Lift.IN_ROCKET);
            assertThat(view.explainText()).contains("rocket speeds the lift up");
            view.partButtons().get(Part.LIGHT_BENDING).fire();
            assertThat(view.place().closest()).isEqualTo(2);
            view.toSatnavButton().fire();
            assertThat(view.place().part()).isEqualTo(Part.TIME_DILATION);
            assertThat(view.place().height()).isEqualTo(GravityPlace.SATNAV_HEIGHT);
            view.toEdgeButton().fire();
            assertThat(view.place().closest()).isEqualTo(1);
            view.closestField().setText("0.5");
            assertThat(view.problemText()).startsWith("Closer than 1 Sun radius");
            assertThat(view.closestField().isValid()).isFalse();
            assertThat(view.place().closest()).isEqualTo(1);
            return null;
        });
    }

    @Test
    void howItWorksOpensTheBackgroundFollowsThePartAndClosesAgain() throws Exception {
        GravityView view = view();
        onFx(() -> {
            assertThat(view.howItWorksButton().getText()).isEqualTo("How it works");
            view.howItWorksButton().fire();
            BackgroundWindow window = view.background();
            assertThat(window.isShowing()).isTrue();
            assertThat(window.stage().getTitle()).isEqualTo("How general relativity works");
            assertThat(window.stage().getModality()).isEqualTo(javafx.stage.Modality.NONE);
            assertThat(window.text()).contains("What general relativity adds to special relativity",
                    "The equivalence principle", "Why gravity is curved spacetime", "Why light bends",
                    "Why a clock lower down runs slower", "Where you are: the equivalence principle");
            view.partButtons().get(Part.TIME_DILATION).fire();
            assertThat(window.text()).contains("Where you are: gravitational time dilation", "45.7 microseconds a day");
            window.closeButton().fire();
            assertThat(window.isShowing()).isFalse();
            view.howItWorksButton().fire();
            assertThat(view.background()).isSameAs(window);
            assertThat(window.isShowing()).isTrue();
            plugin.dispose();
            assertThat(window.isShowing()).as("gone with the screen").isFalse();
            return null;
        });
    }
}
