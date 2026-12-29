package com.dframework.dvisualiser.fx;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.dframework.core.applet.AppletException;
import com.dframework.core.audit.AuditLog;
import com.dframework.dvisualiser.Curve;
import com.dframework.dvisualiser.DVisualiserInfo;
import com.dframework.dvisualiser.Help;
import com.dframework.dvisualiser.Palette;
import com.dframework.dvisualiser.Range;
import com.dframework.dvisualiser.Sheet;
import com.dframework.dvisualiser.SheetDesk;
import com.dframework.dvisualiser.Waves;
import com.dframework.fx.applet.FxApplet;
import com.dframework.fx.nav.DOutlookBar;
import com.dframework.fx.plugin.FxPluginHost;
import com.dframework.fx.plugin.FxPluginPane;
import com.dframework.kb.fx.FxHelpWindow;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.prefs.Preferences;
import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.MenuBar;
import javafx.scene.control.MenuItem;
import javafx.scene.image.WritableImage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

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
        assertThat(FxPluginHost.discover()).extracting(p -> p.id()).contains(DVisualiserInfo.EQUATIONS_ID, DVisualiserInfo.FOURIER_ID);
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
    void theRangesCanBeTypedOrLeftToBeChosen() throws Exception {
        onFx(() -> {
            Range chosen = view.graph.y();
            view.x.from.getEditor().setText("0");
            assertThat(view.x.problem.isVisible()).isTrue();
            view.x.to.getEditor().setText("pi");
            assertThat(view.x.problem.isVisible()).isFalse();
            assertThat(view.graph.x()).isEqualTo(new Range(0, Math.PI));
            view.y.from.getEditor().setText("3");
            view.y.to.getEditor().setText("2");
            assertThat(view.y.problem.getText()).contains("less than");
            view.y.to.getEditor().setText("5");
            assertThat(view.y.problem.isVisible()).isFalse();
            assertThat(view.graph.y()).isEqualTo(new Range(3, 5));
            for (var end : List.of(view.x.from, view.x.to, view.y.from, view.y.to)) {
                end.getEditor().setText("");
            }
            assertThat(view.graph.x()).isEqualTo(new Range(-10, 10));
            assertThat(view.graph.y()).isEqualTo(chosen);
        });
    }

    @Test
    void theArrowsMoveTheEndsAndDrawTheGraphAgain() throws Exception {
        onFx(() -> {
            view.x.to.increment();
            assertThat(view.graph.x()).isEqualTo(new Range(-10, 11));
            view.x.to.increment();
            view.x.from.decrement();
            assertThat(view.graph.x()).isEqualTo(new Range(-12, 12));
            assertThat(view.x.from.getEditor().getText()).isEqualTo("-12");
            view.x.to.getEditor().setText("");
            view.x.to.increment();
            assertThat(view.x.to.getEditor().getText()).as("empty again, then from the graph's").isEqualTo("11");
            view.y.to.decrement();
            assertThat(view.graph.y().to()).as("down to a round number").isEqualTo(150);
            assertThat(view.y.problem.isVisible()).isFalse();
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
    void sineWavesAreAddedTowardsAShape() throws Exception {
        onFx(() -> {
            FxFourierView waves = new FxFourierView(new Waves());
            assertThat(waves.graph.curves()).hasSize(5);
            waves.slider.setValue(7);
            assertThat(waves.count.getValue()).isEqualTo(7);
            assertThat(waves.graph.curves().getLast().text()).isEqualTo("Sum of 7 sine waves");
            waves.count.getValueFactory().setValue(4);
            assertThat((int) waves.slider.getValue()).isEqualTo(4);
            waves.each.fire();
            waves.target.fire();
            assertThat(waves.graph.curves()).hasSize(1);
            waves.shape.setValue(Waves.Shape.SAWTOOTH);
            assertThat(waves.formula.getText()).startsWith("y = 2/\u03c0 (sin x \u2212 sin 2x / 2");
            assertThat(waves.note.getText()).contains("Every sine wave");
        });
    }

    @Test
    void playAddsThemOneAtATimeAndStops() throws Exception {
        onFx(() -> {
            FxFourierView waves = new FxFourierView(new Waves());
            waves.slider.setValue(Waves.MOST);
            waves.play.fire();
            assertThat(waves.play.getText()).isEqualTo("Stop");
            assertThat(waves.count.getValue()).as("from the first again").isEqualTo(1);
            waves.play.fire();
            assertThat(waves.play.getText()).isEqualTo("Play");
            assertThat(waves.timer.getStatus()).isEqualTo(javafx.animation.Animation.Status.STOPPED);
        });
    }

    @Test
    void aboutSaysWhoBuiltIt() throws Exception {
        onFx(() -> assertThat(((javafx.scene.control.Label) FxBranding.about().lookup("#about")).getText())
                .contains("Built by Image 7 Synthetics"));
    }

    /** A person who always chooses this file. */
    private record Answers(Path file) implements SheetDesk.Asks {
        @Override
        public Path open() {
            return file;
        }

        @Override
        public Path saveAs(String name, Path from) {
            return file;
        }

        @Override
        public SheetDesk.Unsaved unsaved(String name) {
            return SheetDesk.Unsaved.DISCARD;
        }

        @Override
        public void problem(String title, String why) {
            throw new AssertionError(title + ": " + why);
        }
    }

    @Test
    void savedEquationsOpenAsTheyWere(@TempDir Path folder) throws Exception {
        onFx(() -> {
            Sheet sheet = new Sheet();
            sheet.add("y = m*x");
            FxEquationsView view = new FxEquationsView(new SheetDesk(sheet, new Answers(folder.resolve("mine.dvis"))));
            String[] title = {""};
            view.onTitle(now -> title[0] = now);
            view.letters.get("m").value.setText("3");
            view.rows.get(0).show.fire();
            view.x.from.getEditor().setText("0");
            view.x.to.getEditor().setText("4");
            assertThat(title[0]).isEqualTo("Untitled, not saved - DVisualiser");
            view.save();
            assertThat(title[0]).isEqualTo("mine.dvis - DVisualiser");
            view.startNew();
            assertThat(view.rows).singleElement().satisfies(row -> assertThat(row.text.getText()).isEmpty());
            assertThat(view.letters).isEmpty();
            assertThat(view.x.from.getEditor().getText()).isEmpty();
            view.open();
            assertThat(view.rows.get(0).text.getText()).isEqualTo("y = m*x");
            assertThat(view.rows.get(0).show.isSelected()).isFalse();
            assertThat(view.letters.get("m").value.getText()).isEqualTo("3");
            assertThat(view.graph.x()).isEqualTo(new Range(0, 4));
            assertThat(title[0]).isEqualTo("mine.dvis - DVisualiser");
        });
    }

    @Test
    void theFileMenuIsForTheEquations() throws Exception {
        onFx(() -> {
            FxApplet applet;
            try {
                applet = new FxApplet(DVisualiserInfo.deck(null), FxPluginHost::discover, AuditLog.inMemory(), settings);
            } catch (AppletException e) {
                throw new AssertionError(e);
            }
            DVisualiserFxApp.fillFileMenu(applet);
            applet.host().getPanes().forEach(FxPluginPane::start);
            applet.bar().setSelectedItem(applet.bar().getGroups().get(0).getItems().get(1));
            List<MenuItem> file = ((MenuBar) applet.stage().getScene().getRoot().lookup(".menu-bar")).getMenus().get(0).getItems();
            assertThat(file.subList(0, 4)).extracting(MenuItem::getText).containsExactly("New", "Open...", "Save", "Save As...");
            file.get(0).fire();
            assertThat(applet.bar().getSelectedItem().getText()).isEqualTo(DVisualiserInfo.EQUATIONS_NAME);
            assertThat(applet.goTo(FxEquationsView.class).orElseThrow().rows.get(0).text.getText()).isEmpty();
            applet.dispose();
        });
    }

    @Test
    void theHelpIsOnTheMenuAndTheBarAndTheScreenStays() throws Exception {
        onFx(() -> {
            FxApplet applet;
            try {
                applet = new FxApplet(DVisualiserInfo.deck(null), FxPluginHost::discover, AuditLog.inMemory(), settings);
            } catch (AppletException e) {
                throw new AssertionError(e);
            }
            DVisualiserFxApp.fillFileMenu(applet);
            try {
                DVisualiserFxApp.fillAdmin(applet, DVisualiserFxApp.export(DVisualiserInfo.deck(null)));
            } catch (AppletException e) {
                throw new AssertionError(e);
            }
            assertThat(((MenuBar) applet.stage().getScene().getRoot().lookup(".menu-bar")).getMenus().getFirst().getItems())
                    .extracting(MenuItem::getText).contains("Export DVisualiser…");
            applet.stage().show();
            List<MenuItem> menu = ((MenuBar) applet.stage().getScene().getRoot().lookup(".menu-bar")).getMenus().getLast().getItems();
            assertThat(menu).extracting(MenuItem::getText).containsExactly("DVisualiser Help", "About DVisualiser");
            assertThat(menu.get(0).getAccelerator()).isEqualTo(javafx.scene.input.KeyCombination.valueOf("F1"));
            assertThat(applet.bar().getGroups()).extracting(DOutlookBar.Group::getTitle).containsExactly("DVisualiser", "Admin");
            List<DOutlookBar.Item> admin = applet.bar().getGroups().get(1).getItems();
            assertThat(admin).extracting(DOutlookBar.Item::getText).containsExactly("DVisualiser Help", "Export DVisualiser", "About DVisualiser");
            assertThat(admin).allSatisfy(item -> assertThat(item.getIcon()).isNotNull());
            DOutlookBar.Item before = applet.bar().getSelectedItem();
            applet.bar().setSelectedItem(admin.get(0));
            FxHelpWindow help = FxHelpWindow.of(applet.stage(), Help.DECK);
            assertThat(help.isShowing()).isTrue();
            assertThat(help.getModality()).isEqualTo(javafx.stage.Modality.NONE);
            assertThat(applet.bar().getSelectedItem()).isSameAs(before);
            applet.stage().hide();
            applet.dispose();
        });
    }
}
