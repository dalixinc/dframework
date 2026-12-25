package com.dframework.relativity.fx;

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
import com.dframework.relativity.RelativityInfo;

/** Special Relativity's JavaFX screen. */
class RelativityPluginTest {

    // A throwaway settings root, so the tests never touch the user's real plugin settings.
    private final Preferences settings = Preferences.userRoot().node("com/dframework/test/relativity-fx-" + UUID.randomUUID());
    private final AuditLog audit = AuditLog.inMemory();
    private final FxPluginHost host = new FxPluginHost(audit, settings);
    private final RelativityPlugin plugin = new RelativityPlugin();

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
    private RelativityView view() throws Exception {
        return onFx(() -> {
            FxPluginPane pane = host.mount(plugin);
            pane.start();
            assertThat(pane.isFailed()).as("view built").isFalse();
            RelativityView view = (RelativityView) pane.getView().orElseThrow();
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
    void isListedUnderTutorialsAndFoundByTheHost() {
        assertThat(plugin.id()).isEqualTo("com.dframework.relativity");
        assertThat(plugin.name()).isEqualTo("Special Relativity");
        assertThat(plugin.category()).isEqualTo("Tutorials");
        assertThat(plugin.iconUrl()).isNotNull();
        assertThat(FxPluginHost.discover()).extracting(FxPlugin::id).contains(RelativityInfo.ID);
    }

    @Test
    void everythingFitsOnTheScreenWithoutScrolling() throws Exception {
        RelativityView view = view();
        onFx(() -> {
            assertThat(all(view, FxDrawing.class)).hasSize(4).allSatisfy(drawing -> {
                Bounds at = view.sceneToLocal(drawing.localToScene(drawing.getLayoutBounds()));
                assertThat(at.getHeight()).as("each picture is tall enough to read").isGreaterThanOrEqualTo(140);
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
            return null;
        });
    }

    @Test
    void typingASpeedShowsItsNumbersAndMovesTheSlider() throws Exception {
        RelativityView view = view();
        onFx(() -> {
            assertThat(view.factorText()).isEqualTo("Lorentz factor: 1.6667");
            view.speedField().setText("0.6");
            assertThat(view.at().speed()).isEqualTo(0.6);
            assertThat(view.factorText()).isEqualTo("Lorentz factor: 1.2500");
            assertThat(view.speedText()).isEqualTo("0.6 of the speed of light: 179,875,475 metres a second");
            assertThat(view.slider().getValue()).isEqualTo(600);
            view.speedField().setText("99.99%");
            assertThat(view.at().speed()).isEqualTo(0.9999);
            assertThat(view.slider().getValue()).isEqualTo(999);
            assertThat(view.speedField().getText()).isEqualTo("99.99%");
            return null;
        });
    }

    @Test
    void draggingTheSliderTypesTheSpeed() throws Exception {
        RelativityView view = view();
        onFx(() -> {
            view.slider().setValue(950);
            assertThat(view.speedField().getText()).isEqualTo("0.95");
            assertThat(view.factorText()).isEqualTo("Lorentz factor: 3.2026");
            return null;
        });
    }

    @Test
    void aSpeedThatIsntOneSaysWhyAndKeepsThePicturesAtTheLastSpeed() throws Exception {
        RelativityView view = view();
        onFx(() -> {
            view.speedField().setText("1");
            assertThat(view.problemText()).startsWith("Nothing with mass reaches the speed of light");
            assertThat(view.speedField().isValid()).isFalse();
            assertThat(view.at().speed()).isEqualTo(0.8);
            view.speedField().setText("0.5");
            assertThat(view.problemText()).isEmpty();
            assertThat(view.speedField().isValid()).isTrue();
            return null;
        });
    }

    @Test
    void theClocksRunOnlyWhileTheScreenIsShown() throws Exception {
        RelativityView view = view();
        onFx(() -> {
            plugin.onShow();
            assertThat(view.clocksRunning()).isTrue();
            plugin.onHide();
            assertThat(view.clocksRunning()).isFalse();
            view.restartClocks();
            assertThat(view.restSeconds()).isZero();
            plugin.onShow();
            plugin.dispose();
            assertThat(view.clocksRunning()).isFalse();
            return null;
        });
    }

    @Test
    void howItWorksOpensTheBackgroundAtTheSpeedChosenAndClosesAgain() throws Exception {
        RelativityView view = view();
        onFx(() -> {
            javafx.scene.control.Button button = view.howItWorksButton();
            assertThat(button.getText()).isEqualTo("How it works");
            Bounds at = view.sceneToLocal(button.localToScene(button.getLayoutBounds()));
            assertThat(at.getMaxX()).as("on the screen").isLessThanOrEqualTo(view.getWidth() + 0.5);

            button.fire();
            BackgroundWindow window = view.background();
            assertThat(window.isShowing()).isTrue();
            assertThat(window.stage().getTitle()).isEqualTo("How special relativity works");
            assertThat(window.stage().getModality()).as("the speed can change while it's open")
                    .isEqualTo(javafx.stage.Modality.NONE);
            assertThat(window.text()).contains("What special relativity says", "The Lorentz factor",
                    "γ = 1 ÷ √(1 − v² ÷ c²)", "c is the speed of light", "time on the moving clock = time at rest ÷ γ",
                    "length moving = length at rest ÷ γ", "At the speed you chose", "γ = 1 ÷ 0.6 = 1.6667");

            view.speedField().setText("0.6");
            assertThat(window.text()).contains("γ = 1 ÷ 0.8 = 1.2500").doesNotContain("γ = 1 ÷ 0.6 = 1.6667");

            window.closeButton().fire();
            assertThat(window.isShowing()).isFalse();
            button.fire();
            assertThat(view.background()).as("the same window, opened again").isSameAs(window);
            assertThat(window.isShowing()).isTrue();
            plugin.dispose();
            assertThat(window.isShowing()).as("gone with the screen").isFalse();
            return null;
        });
    }
}
