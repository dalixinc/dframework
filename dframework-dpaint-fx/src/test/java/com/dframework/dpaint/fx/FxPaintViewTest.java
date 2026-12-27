package com.dframework.dpaint.fx;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.dframework.core.audit.AuditLog;
import com.dframework.dpaint.Area;
import com.dframework.dpaint.DPaintInfo;
import com.dframework.dpaint.Document;
import com.dframework.dpaint.NewSize;
import com.dframework.dpaint.PictureFile;
import com.dframework.dpaint.Tool;
import com.dframework.fx.plugin.FxPluginHost;
import com.dframework.fx.plugin.FxPluginPane;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.prefs.Preferences;
import javafx.application.Platform;
import javafx.event.EventType;
import javafx.geometry.Point2D;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.image.WritableImage;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** DPaint's JavaFX screen, used as a person would, with no window. */
class FxPaintViewTest {

    private static final int RED = 0xFFFF0000;

    @TempDir
    Path folder;

    private final Answers answers = new Answers();
    private final Document document = new Document();
    private FxPaintView view;
    private Scene scene;

    /** What a person would answer. */
    private static final class Answers implements Dialogs {
        Path file;
        Unsaved unsaved = Unsaved.CANCEL;
        Consumer<NewSize> size = null;
        final List<String> said = new ArrayList<>();

        @Override
        public Path open() {
            return file;
        }

        @Override
        public Path saveAs(Document document) {
            return file;
        }

        @Override
        public Unsaved unsaved(String name) {
            said.add("unsaved " + name);
            return unsaved;
        }

        @Override
        public boolean size(String title, NewSize typed, boolean scaling) {
            if (size == null) {
                return false;
            }
            size.accept(typed);
            return true;
        }

        @Override
        public void say(String title, String words) {
            said.add(words);
        }

        @Override
        public void problem(String title, String why) {
            said.add(title + ": " + why);
        }
    }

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
            view = new FxPaintView(document, answers);
            scene = new Scene(view, 1000, 640);
            scene.snapshot(null);
        });
    }

    private void mouse(EventType<MouseEvent> what, double x, double y) {
        double[] on = view.canvas.onScreen(x, y);
        Point2D at = view.canvas.localToScene(on[0], on[1]);
        view.canvas.fireEvent(new MouseEvent(what, at.getX(), at.getY(), at.getX(), at.getY(), MouseButton.PRIMARY, 1, false, false, false,
                false, true, false, false, true, false, false, null));
    }

    private void drag(double x1, double y1, double x2, double y2) {
        mouse(MouseEvent.MOUSE_PRESSED, x1, y1);
        mouse(MouseEvent.MOUSE_DRAGGED, x2, y2);
        mouse(MouseEvent.MOUSE_RELEASED, x2, y2);
    }

    private int at(int x, int y) {
        int pixel = document.studio().pixels(new Area(x, y, 1, 1))[0];
        assertThat(view.canvas.argb(x, y)).as("what's shown").isEqualTo(pixel);
        return pixel;
    }

    @Test
    void theCartridgeIsInstalledAndStarts() throws Exception {
        assertThat(FxPluginHost.discover()).extracting(p -> p.id()).contains(DPaintInfo.PAINT_ID);
        Preferences settings = Preferences.userRoot().node("com/dframework/test/dpaint-fx-" + UUID.randomUUID());
        onFx(() -> {
            FxPluginPane pane = new FxPluginHost(AuditLog.inMemory(), settings).mount(new FxPaintCartridge());
            pane.start();
            assertThat(pane.isFailed()).isFalse();
        });
        settings.removeNode();
    }

    @Test
    void drawsWithTheChosenToolColourAndThickness() throws Exception {
        onFx(() -> {
            view.colour(0xFF0000);
            view.slider.setValue(9);
            assertThat(view.thickness.getValue()).isEqualTo(9);
            drag(50, 50, 150, 50);
            assertThat(at(100, 54)).isEqualTo(RED);
            assertThat(at(100, 56)).isEqualTo(0xFFFFFFFF);
            assertThat(view.undo.isDisabled()).isFalse();
            view.tools.get(Tool.RECTANGLE).fire();
            view.filled.fire();
            drag(200, 200, 260, 240);
            assertThat(at(230, 220)).isEqualTo(RED);
            view.undo.fire();
            assertThat(at(230, 220)).isEqualTo(0xFFFFFFFF);
            view.redo.fire();
            assertThat(at(230, 220)).isEqualTo(RED);
            view.tools.get(Tool.FILL).fire();
            assertThat(view.slider.isDisabled()).isTrue();
        });
    }

    @Test
    void drawsInTheRightPlaceAtAnyZoom() throws Exception {
        onFx(() -> {
            view.colour(0xFF0000);
            view.slider.setValue(9);
            for (int zoom : new int[] {25, 800}) {
                view.zoom(zoom);
                drag(100, 100, 140, 100);
                assertThat(at(120, 100)).as(zoom + "%").isEqualTo(RED);
                view.undo();
            }
            assertThat(view.percent.getText()).isEqualTo("800%");
            assertThat(document.studio().width()).as("the picture is the same size").isEqualTo(800);
            view.fit();
            assertThat(view.canvas.zoom()).isBetween(60, 100);
            WritableImage painted = scene.snapshot(null);
            double[] at = view.canvas.onScreen(400, 300);
            Point2D middle = view.canvas.localToScene(at[0], at[1]);
            assertThat(painted.getPixelReader().getArgb((int) middle.getX(), (int) middle.getY())).isEqualTo(0xFFFFFFFF);
        });
    }

    @Test
    void cropsToWhatIsMarkedAndScales() throws Exception {
        onFx(() -> {
            assertThat(view.crop.isDisabled()).isTrue();
            view.tools.get(Tool.CROP).fire();
            drag(100.5, 100.5, 199.5, 149.5);
            assertThat(view.about.getText()).contains("Marked: 100 \u00d7 50 pixels");
            view.crop.fire();
            assertThat(view.about.getText()).isEqualTo("Untitled, not saved: 100 \u00d7 50 pixels");
            answers.size = size -> {
                size.setPercent(true);
                size.setWidth(200);
            };
            view.scale();
            assertThat(document.studio().height()).isEqualTo(100);
            answers.size = size -> size.setWidth(0);
            view.scale();
            assertThat(answers.said).singleElement().asString().startsWith("Can't Scale: ");
            assertThat(document.studio().height()).isEqualTo(100);
        });
    }

    @Test
    void opensAndSavesAndSaysWhatWentWrong() throws Exception {
        Path words = Files.writeString(folder.resolve("words.jpg"), "words");
        onFx(() -> {
            drag(10, 10, 20, 20);
            answers.file = folder.resolve("a.png");
            assertThat(view.save()).as("asks where, the first time").isTrue();
            assertThat(view.about.getText()).isEqualTo("a.png: 800 \u00d7 600 pixels");
            answers.file = words;
            view.open();
            assertThat(answers.said).containsExactly("Can't Open words.jpg: It isn't a PNG, JPEG or GIF picture.");
            assertThat(view.about.getText()).startsWith("a.png");
            drag(10, 10, 20, 90);
            answers.file = null;
            assertThat(view.save()).as("needn't ask again").isTrue();
        });
        assertThat(PictureFile.open(folder.resolve("a.png")).image().getRGB(15, 50)).isNotEqualTo(0xFFFFFFFF);
    }

    @Test
    void asksBeforeLosingAPictureThatIsNotSaved() throws Exception {
        onFx(() -> {
            assertThat(view.mayLeave()).isTrue();
            drag(10, 10, 20, 20);
            answers.size = size -> size.setWidth(50);
            view.startNew();
            assertThat(document.studio().width()).as("cancelled").isEqualTo(800);
            answers.unsaved = Dialogs.Unsaved.SAVE;
            assertThat(view.mayLeave()).as("no file was chosen").isFalse();
            answers.unsaved = Dialogs.Unsaved.DISCARD;
            view.startNew();
            assertThat(document.describe()).isEqualTo("Untitled: 50 \u00d7 600 pixels");
        });
    }

    @Test
    void theSizeFormKeepsProportions() throws Exception {
        onFx(() -> {
            NewSize size = new NewSize(800, 600);
            FxSizeForm form = new FxSizeForm(size, true);
            form.width.getValueFactory().setValue(400.0);
            assertThat(form.height.getValue()).isEqualTo(300.0);
            form.percent.fire();
            assertThat(form.width.getValue()).isEqualTo(50.0);
            form.kept.fire();
            form.height.getValueFactory().setValue(100.0);
            assertThat(form.result.getText()).isEqualTo("400 \u00d7 600 pixels");
        });
    }

    @Test
    void aLargePictureIsShownInSquares() throws Exception {
        onFx(() -> {
            answers.size = size -> {
                size.setWidth(2500);
                size.setHeight(1100);
            };
            view.startNew();
            view.colour(0xFF0000);
            view.slider.setValue(5);
            drag(1000, 1000, 2400, 1090);
            assertThat(at(1700, 1045)).isEqualTo(RED);
            assertThat(at(2399, 1090)).isEqualTo(RED);
            view.undo();
            assertThat(at(1700, 1045)).isEqualTo(0xFFFFFFFF);
        });
    }

    @Test
    void aboutSaysWhoBuiltIt() throws Exception {
        onFx(() -> assertThat(((Label) FxBranding.about().lookup("#about")).getText()).contains("Built by Image 7 Synthetics"));
    }
}
