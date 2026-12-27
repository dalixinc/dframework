package com.dframework.dvisualiser.fx;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.dframework.core.audit.AuditLog;
import com.dframework.dvisualiser.Curve;
import com.dframework.dvisualiser.DVisualiserInfo;
import com.dframework.dvisualiser.Palette;
import com.dframework.dvisualiser.Range;
import com.dframework.fx.plugin.FxPluginHost;
import com.dframework.fx.plugin.FxPluginPane;
import java.util.UUID;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.prefs.Preferences;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.image.WritableImage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** DVisualiser's JavaFX screen, used as a person would, with no window. */
class FxEquationsViewTest {

    private final Preferences settings = Preferences.userRoot().node("com/dframework/test/dvisualiser-fx-" + UUID.randomUUID());
    private final FxPluginHost host = new FxPluginHost(AuditLog.inMemory(), settings);
    private FxPluginPane pane;
    private FxEquationsView view;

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

    private static void onFx(Runnable work) throws Exception {
        FutureTask<Void> task = new FutureTask<>(work, null);
        Platform.runLater(task);
        task.get(60, TimeUnit.SECONDS);
    }

    @BeforeEach
    void open() throws Exception {
        onFx(() -> {
            pane = host.mount(new FxEquationsCartridge());
            pane.start();
            assertThat(pane.isFailed()).isFalse();
            view = (FxEquationsView) pane.getView().orElseThrow();
        });
    }

    @AfterEach
    void forget() throws Exception {
        onFx(host::disposeAll);
        settings.removeNode();
    }

    @Test
    void theCartridgeIsInstalled() {
        assertThat(FxPluginHost.discover()).extracting(p -> p.id()).contains(DVisualiserInfo.EQUATIONS_ID);
    }

    @Test
    void equationsAreAddedChangedHiddenAndRemoved() throws Exception {
        onFx(() -> {
            assertThat(view.graph.curves()).extracting(Curve::text).containsExactly("y = x^2");
            view.add.fire();
            view.rows.get(1).text.setText("y = 2x +");
            assertThat(view.rows.get(1).problem.isVisible()).isTrue();
            assertThat(view.graph.curves()).hasSize(1);
            view.rows.get(1).text.setText("y = 2x + 1");
            assertThat(view.rows.get(1).problem.isVisible()).isFalse();
            assertThat(view.graph.curves()).extracting(Curve::text).containsExactly("y = x^2", "y = 2x + 1");
            view.rows.get(0).show.fire();
            assertThat(view.graph.curves()).extracting(Curve::text).containsExactly("y = 2x + 1");
            view.rows.get(1).remove.fire();
            assertThat(view.rows).hasSize(1);
            assertThat(view.graph.curves()).isEmpty();
        });
    }

    @Test
    void eachLetterHasABoxThatChangesTheGraph() throws Exception {
        onFx(() -> {
            assertThat(view.letters).isEmpty();
            view.rows.get(0).text.setText("y = c");
            var box = view.letters.get("c").value;
            box.setText("7");
            assertThat(view.graph.curves().get(0).pieces().get(0).ys()[0]).isEqualTo(7);
            view.rows.get(0).text.setText("y = bx + c");
            assertThat(view.letters).containsOnlyKeys("b", "c");
            assertThat(view.letters.get("c").value).as("the same box, with its value").isSameAs(box);
            box.setText("seven");
            assertThat(view.letters.get("c").problem.isVisible()).isTrue();
        });
    }

    @Test
    void theRangeCanBeTypedOrLeftToBeChosen() throws Exception {
        onFx(() -> {
            view.from.setText("0");
            assertThat(view.rangeProblem.isVisible()).isTrue();
            view.to.setText("3");
            assertThat(view.rangeProblem.isVisible()).isFalse();
            assertThat(view.graph.x()).isEqualTo(new Range(0, 3));
            view.from.setText("");
            view.to.setText("");
            assertThat(view.graph.x()).isEqualTo(new Range(-10, 10));
        });
    }

    /** Whether a pixel is the first curve's colour, or nearly: the edges of a line are blended with what's behind it. */
    private static boolean isCurve(int rgb) {
        int curve = Palette.rgb(0, false);
        return Math.abs((rgb >> 16 & 0xFF) - (curve >> 16 & 0xFF)) < 40 && Math.abs((rgb >> 8 & 0xFF) - (curve >> 8 & 0xFF)) < 40
                && Math.abs((rgb & 0xFF) - (curve & 0xFF)) < 40;
    }

    @Test
    void theCurveIsOnTheScreenInItsColour() throws Exception {
        onFx(() -> {
            WritableImage image = new Scene(pane, 800, 500).snapshot(null);
            int found = 0;
            for (int x = 320; x < 800; x++) {
                for (int y = 60; y < 500; y++) {
                    if (isCurve(image.getPixelReader().getArgb(x, y))) {
                        found++;
                    }
                }
            }
            assertThat(found).isGreaterThan(200);
        });
    }

    @Test
    void aboutSaysWhoBuiltIt() throws Exception {
        onFx(() -> assertThat(((javafx.scene.control.Label) FxBranding.about().lookup("#about")).getText())
                .contains("Built by Image 7 Synthetics"));
    }
}
