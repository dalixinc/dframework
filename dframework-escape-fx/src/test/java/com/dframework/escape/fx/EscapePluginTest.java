package com.dframework.escape.fx;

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
import com.dframework.fx.plugin.FxPlugin;
import com.dframework.fx.plugin.FxPluginHost;
import com.dframework.fx.plugin.FxPluginPane;
import com.dframework.escape.EscapeInfo;
import com.dframework.escape.Planet;
import com.dframework.relativity.fx.BackgroundWindow;
import com.dframework.relativity.fx.FxDrawing;

/** Escape Velocity's JavaFX screen. */
class EscapePluginTest {

    // A throwaway settings root, so the tests never touch the user's real plugin settings.
    private final Preferences settings = Preferences.userRoot().node("com/dframework/test/escape-fx-" + UUID.randomUUID());
    private final AuditLog audit = AuditLog.inMemory();
    private final FxPluginHost host = new FxPluginHost(audit, settings);
    private final EscapePlugin plugin = new EscapePlugin();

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
    private EscapeView view() throws Exception {
        return onFx(() -> {
            FxPluginPane pane = host.mount(plugin);
            pane.start();
            assertThat(pane.isFailed()).as("view built").isFalse();
            EscapeView view = (EscapeView) pane.getView().orElseThrow();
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
    void isListedUnderTutorialsAfterSpecialRelativity() {
        assertThat(plugin.id()).isEqualTo("com.dframework.escape");
        assertThat(plugin.name()).isEqualTo("Escape Velocity");
        assertThat(plugin.category()).isEqualTo("Tutorials");
        assertThat(plugin.order()).isEqualTo(1);
        assertThat(plugin.iconUrl()).isNotNull();
        assertThat(FxPluginHost.discover()).extracting(FxPlugin::id).contains(EscapeInfo.ID);
    }

    @Test
    void everythingFitsOnTheScreenWithoutScrolling() throws Exception {
        EscapeView view = view();
        onFx(() -> {
            assertThat(all(view, FxDrawing.class)).hasSize(2).allSatisfy(drawing -> {
                Bounds at = view.sceneToLocal(drawing.localToScene(drawing.getLayoutBounds()));
                assertThat(at.getHeight()).as("each picture is tall enough to read").isGreaterThanOrEqualTo(200);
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
    void typingASpeedSaysWhetherItEscapes() throws Exception {
        EscapeView view = view();
        onFx(() -> {
            assertThat(view.escapeVelocityText()).isEqualTo("Escape velocity from Earth: 11.19 kilometres a second");
            assertThat(view.verdictText()).contains("below escape velocity, so gravity brings the rocket back");
            view.speedField().setText("12");
            assertThat(view.at().speed()).isEqualTo(12_000);
            assertThat(view.verdictText()).contains("above escape velocity");
            assertThat(view.slider().getValue()).isEqualTo(1_200);
            view.slider().setValue(500);
            assertThat(view.speedField().getText()).isEqualTo("5.00");
            assertThat(view.at().speed()).isEqualTo(5_000);
            return null;
        });
    }

    @Test
    void theSameSpeedEscapesTheMoonButNotEarth() throws Exception {
        EscapeView view = view();
        onFx(() -> {
            view.speedField().setText("3");
            assertThat(view.at().escapes()).isFalse();
            view.planetBox().setValue(Planet.MOON);
            assertThat(view.at().speed()).as("the speed stays").isEqualTo(3_000);
            assertThat(view.at().escapes()).isTrue();
            assertThat(view.escapeVelocityText()).isEqualTo("Escape velocity from the Moon: 2.38 kilometres a second");
            view.planetBox().setValue(Planet.MARS);
            view.toEscapeButton().fire();
            assertThat(view.speedField().getText()).isEqualTo("5.03");
            assertThat(view.verdictText()).contains("is escape velocity");
            view.speedField().setText("fast");
            assertThat(view.problemText()).startsWith("\"fast\" isn't a speed.");
            assertThat(view.speedField().isValid()).isFalse();
            assertThat(view.at().speed()).isEqualTo(view.at().planet().escapeVelocity());
            return null;
        });
    }

    @Test
    void howItWorksOpensTheBackgroundAndClosesAgain() throws Exception {
        EscapeView view = view();
        onFx(() -> {
            assertThat(view.howItWorksButton().getText()).isEqualTo("How it works");
            view.howItWorksButton().fire();
            BackgroundWindow window = view.background();
            assertThat(window.isShowing()).isTrue();
            assertThat(window.stage().getTitle()).isEqualTo("How escape velocity works");
            assertThat(window.stage().getModality()).isEqualTo(javafx.stage.Modality.NONE);
            assertThat(window.text()).contains("Speed, not engines", "escape velocity = √(2 × G × M ÷ r)",
                    "Why a slower rocket falls back", "Why it's lower from the Moon", "= 11,186 metres a second");
            view.planetBox().setValue(Planet.MOON);
            assertThat(window.text()).contains("= 2,375 metres a second");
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
