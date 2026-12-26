package com.dframework.orbits.fx;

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
import com.dframework.escape.Planet;
import com.dframework.fx.plugin.FxPlugin;
import com.dframework.fx.plugin.FxPluginHost;
import com.dframework.fx.plugin.FxPluginPane;
import com.dframework.orbits.Orbit;
import com.dframework.orbits.OrbitInfo;
import com.dframework.relativity.fx.BackgroundWindow;
import com.dframework.relativity.fx.FxDrawing;

/** Orbits' JavaFX screen. */
class OrbitsPluginTest {

    // A throwaway settings root, so the tests never touch the user's real plugin settings.
    private final Preferences settings = Preferences.userRoot().node("com/dframework/test/orbits-fx-" + UUID.randomUUID());
    private final AuditLog audit = AuditLog.inMemory();
    private final FxPluginHost host = new FxPluginHost(audit, settings);
    private final OrbitsPlugin plugin = new OrbitsPlugin();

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
    private OrbitsView view() throws Exception {
        return onFx(() -> {
            FxPluginPane pane = host.mount(plugin);
            pane.start();
            assertThat(pane.isFailed()).as("view built").isFalse();
            OrbitsView view = (OrbitsView) pane.getView().orElseThrow();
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
    void isListedUnderTutorialsAfterSpringAndSpringBoot() {
        assertThat(plugin.id()).isEqualTo("com.dframework.orbits");
        assertThat(plugin.name()).isEqualTo("Orbits");
        assertThat(plugin.category()).isEqualTo("Tutorials");
        assertThat(plugin.order()).isEqualTo(3);
        assertThat(plugin.iconUrl()).isNotNull();
        assertThat(FxPluginHost.discover()).extracting(FxPlugin::id).contains(OrbitInfo.ID);
    }

    @Test
    void everythingFitsOnTheScreenWithoutScrolling() throws Exception {
        OrbitsView view = view();
        onFx(() -> {
            assertThat(all(view, FxDrawing.class)).hasSize(2).allSatisfy(drawing -> {
                Bounds at = view.sceneToLocal(drawing.localToScene(drawing.getLayoutBounds()));
                assertThat(at.getHeight()).as("each picture is tall enough to read").isGreaterThanOrEqualTo(180);
                assertThat(at.getMaxY()).as("and inside the screen").isLessThanOrEqualTo(view.getHeight() + 0.5);
                assertThat(at.getMaxX()).isLessThanOrEqualTo(view.getWidth() + 0.5);
            });
            for (Node node : all(view, Label.class)) {
                Label label = (Label) node;
                if (label.isVisible() && label.isManaged() && !label.getText().isEmpty()) {
                    Bounds at = view.sceneToLocal(label.localToScene(label.getLayoutBounds()));
                    assertThat(at.getMaxY()).as(label.getText()).isLessThanOrEqualTo(view.getHeight() + 0.5);
                    assertThat(label.getHeight()).as("never cut short: " + label.getText())
                            .isGreaterThanOrEqualTo(label.prefHeight(label.getWidth()) - 0.5);
                }
            }
            for (Node node : all(view, javafx.scene.control.Button.class)) {
                Bounds at = view.sceneToLocal(node.localToScene(node.getLayoutBounds()));
                assertThat(at.getMaxX()).as(((javafx.scene.control.Button) node).getText())
                        .isLessThanOrEqualTo(view.getWidth() + 0.5);
            }
            return null;
        });
    }

    @Test
    void typingAndDraggingChangeThePath() throws Exception {
        OrbitsView view = view();
        onFx(() -> {
            assertThat(view.speedsText()).isEqualTo("400 kilometres above Earth: circular orbital speed 7.67, "
                    + "escape velocity 10.85 kilometres a second");
            assertThat(view.at().kind()).isEqualTo(Orbit.Kind.FALLS_BACK);
            view.speedField().setText("9");
            assertThat(view.at().kind()).isEqualTo(Orbit.Kind.ELLIPSE);
            assertThat(view.speedSlider().getValue()).isEqualTo(900);
            view.speedSlider().setValue(500);
            assertThat(view.speedField().getText()).isEqualTo("5.00");
            view.heightSlider().setValue(100);
            assertThat(view.heightField().getText()).isEqualTo("1,000");
            assertThat(view.at().height()).isEqualTo(1_000_000);
            return null;
        });
    }

    @Test
    void theSetButtonsAndThePlanet() throws Exception {
        OrbitsView view = view();
        onFx(() -> {
            view.toCircularButton().fire();
            assertThat(view.speedField().getText()).isEqualTo("7.67");
            assertThat(view.at().kind()).isEqualTo(Orbit.Kind.CIRCLE);
            view.toEscapeButton().fire();
            assertThat(view.at().kind()).isEqualTo(Orbit.Kind.PARABOLA);
            view.speedField().setText("1.6");
            view.planetBox().setValue(Planet.MOON);
            assertThat(view.at().speed()).as("the speed stays").isEqualTo(1_600);
            assertThat(view.at().kind()).isEqualTo(Orbit.Kind.ELLIPSE);
            view.heightField().setText("high");
            assertThat(view.problemText()).startsWith("\"high\" isn't a height.");
            assertThat(view.heightField().isValid()).isFalse();
            assertThat(view.at().height()).isEqualTo(400_000);
            return null;
        });
    }

    @Test
    void howItWorksOpensTheBackgroundAndClosesAgain() throws Exception {
        OrbitsView view = view();
        onFx(() -> {
            assertThat(view.howItWorksButton().getText()).isEqualTo("How it works");
            view.howItWorksButton().fire();
            BackgroundWindow window = view.background();
            assertThat(window.isShowing()).isTrue();
            assertThat(window.stage().getTitle()).isEqualTo("How orbits work");
            assertThat(window.stage().getModality()).isEqualTo(javafx.stage.Modality.NONE);
            assertThat(window.text()).contains("An orbit is falling", "circular orbital speed = √(G × M ÷ r)",
                    "Why a slower rocket falls back", "Why a faster rocket's path is an ellipse",
                    "Why escape velocity is about 1.414 times circular orbital speed", "= 7,673 metres a second");
            view.planetBox().setValue(Planet.MOON);
            assertThat(window.text()).contains("1,737,400 metres");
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
