package com.dframework.dpaint.fx;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.dframework.core.applet.AppletException;
import com.dframework.core.audit.AuditLog;
import com.dframework.dpaint.Area;
import com.dframework.dpaint.Clip;
import com.dframework.dpaint.DPaintInfo;
import com.dframework.dpaint.Document;
import com.dframework.dpaint.Filters;
import com.dframework.dpaint.Gradient;
import com.dframework.dpaint.Help;
import com.dframework.dpaint.NewSize;
import com.dframework.dpaint.PaintException;
import com.dframework.dpaint.PictureFile;
import com.dframework.dpaint.Shadow;
import com.dframework.dpaint.Timing;
import com.dframework.dpaint.Tool;
import com.dframework.dpaint.Turn;
import com.dframework.dpaint.Words;
import com.dframework.fx.applet.FxApplet;
import com.dframework.fx.nav.DOutlookBar;
import com.dframework.fx.plugin.FxPlugin;
import com.dframework.fx.plugin.FxPluginContext;
import com.dframework.fx.plugin.FxPluginHost;
import com.dframework.fx.plugin.FxPluginPane;
import com.dframework.kb.fx.FxHelpWindow;
import java.awt.image.BufferedImage;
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
import javafx.event.ActionEvent;
import javafx.event.Event;
import javafx.event.EventType;
import javafx.geometry.Point2D;
import javafx.scene.control.Menu;
import javafx.scene.input.ClipboardContent;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.MenuBar;
import javafx.scene.control.MenuItem;
import javafx.scene.control.TextField;
import javafx.scene.image.WritableImage;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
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
    private final OwnClip clip = new OwnClip();
    private FxPaintView view;
    private Scene scene;

    private static com.dframework.core.export.OwnExport export() {
        try {
            return DPaintFxApp.export(DPaintInfo.deck(null));
        } catch (AppletException e) {
            throw new AssertionError(e);
        }
    }

    /** What a person would answer. */
    private static final class Answers implements Dialogs {
        Path file;
        Unsaved unsaved = Unsaved.CANCEL;
        Consumer<NewSize> size = null;
        List<Filters> tried = List.of();
        Boolean keep = null;
        Boolean grow = null;
        Words words = null;
        Timing timing = null;
        Gradient gradient = null;
        List<Words> typed = List.of();
        List<Shadow> shadows = List.of();
        Runnable look = () -> { };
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
        public Boolean grow(String question) {
            said.add(question);
            return grow;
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
        public Boolean filters(boolean animated, Consumer<Filters> show) {
            tried.forEach(show);
            return keep;
        }

        @Override
        public Gradient gradient(Gradient last, boolean part) {
            said.add(last + " " + part);
            return gradient;
        }

        @Override
        public Timing timing(Timing now, boolean several) {
            said.add(now + " " + several);
            return timing;
        }

        @Override
        public Words words(Words last, Consumer<Words> show) {
            typed.forEach(show);
            look.run();
            return words;
        }

        @Override
        public Boolean shadow(Shadow last, boolean part, boolean animated, Consumer<Shadow> show) {
            said.add("shadow " + last.amount(Shadow.Kind.ACROSS) + " " + part + " " + animated);
            shadows.forEach(show);
            look.run();
            return keep;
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
            view = new FxPaintView(document, answers, clip);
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
    void copiesCutsAndPastesAsANewLayer() throws Exception {
        onFx(() -> {
            view.colour(0xFF0000);
            view.tools.get(Tool.RECTANGLE).fire();
            view.filled.fire();
            drag(100, 100, 139, 119);
            view.tools.get(Tool.SELECT).fire();
            drag(100, 100, 139, 119);
            view.cut();
            assertThat(at(120, 110)).isEqualTo(0xFFFFFFFF);
            view.paste();
            assertThat(document.studio().picture().layers()).hasSize(2);
            assertThat(view.brush.tool()).isEqualTo(Tool.SELECT);
            Area pasted = document.studio().marked();
            assertThat(at(pasted.x() + 5, pasted.y() + 5)).isEqualTo(RED);
            drag(pasted.x() + 5, pasted.y() + 5, pasted.x() + 5, pasted.y() + 105);
            assertThat(at(pasted.x() + 5, pasted.y() + 105)).isEqualTo(RED);
            view.undo.fire();
            assertThat(document.studio().picture().layers()).hasSize(1);
            view.undo.fire();
            assertThat(at(120, 110)).isEqualTo(RED);
        });
    }

    @Test
    void aLargePasteAsksWhetherToMakeThePictureLarger() throws Exception {
        onFx(() -> {
            clip.content = image(new BufferedImage(1000, 700, BufferedImage.TYPE_INT_RGB));
            view.paste();
            assertThat(answers.said).singleElement().asString().contains("1000 \u00d7 700 pixels");
            assertThat(document.studio().picture().layers()).as("cancelled").hasSize(1);
            answers.grow = true;
            view.paste();
            assertThat(document.studio().width()).isEqualTo(1000);
            assertThat(at(999, 699)).isEqualTo(0xFF000000);
        });
    }

    @Test
    void picksAColourFromThePicture() throws Exception {
        onFx(() -> {
            view.colour(0xFF0000);
            view.tools.get(Tool.RECTANGLE).fire();
            view.filled.fire();
            drag(100, 100, 139, 119);
            view.colour(0);
            view.tools.get(Tool.PICK).fire();
            drag(110, 110, 120, 115);
            assertThat(view.brush.colour()).isEqualTo(0xFF0000);
            assertThat(view.about.getText()).endsWith("Picked #FF0000");
            view.tools.get(Tool.PENCIL).fire();
            assertThat(view.about.getText()).doesNotContain("Picked");
        });
    }

    @Test
    void turnsThePictureALayerOrTheSelectedPart() throws Exception {
        onFx(() -> {
            view.turn(Turn.LEFT, Turn.What.PICTURE);
            assertThat(document.studio().width()).isEqualTo(600);
            assertThat(view.turnItems().getLast().isDisable()).isTrue();
            view.tools.get(Tool.SELECT).fire();
            drag(100, 100, 139, 119);
            assertThat(view.turnItems().getLast().isDisable()).isFalse();
            view.turn(Turn.RIGHT, Turn.What.PART);
            assertThat(document.studio().marked()).isEqualTo(new Area(110, 90, 20, 40));
            view.undo.fire();
            view.undo.fire();
            assertThat(document.studio().width()).isEqualTo(800);
        });
    }

    @Test
    void aDroppedFileIsOpenedOnceTheOldPictureCanGo() throws Exception {
        Path small = folder.resolve("small.png");
        Path bad = Files.writeString(folder.resolve("bad.png"), "not a picture");
        javax.imageio.ImageIO.write(new BufferedImage(30, 20, BufferedImage.TYPE_INT_RGB), "png", small.toFile());
        onFx(() -> {
            drag(10, 10, 50, 50);
            view.openDropped(List.of(small));
            assertThat(document.studio().width()).as("cancelled").isEqualTo(800);
            answers.unsaved = Dialogs.Unsaved.DISCARD;
            view.openDropped(List.of(bad));
            assertThat(answers.said.getLast()).contains("isn't a PNG");
            assertThat(document.studio().width()).isEqualTo(800);
            view.openDropped(List.of(small, bad));
            assertThat(document.studio().width()).isEqualTo(30);
            assertThat(answers.said.getLast()).contains("only small.png was opened");
        });
    }

    private static ClipboardContent image(BufferedImage image) {
        WritableImage shown = new WritableImage(image.getWidth(), image.getHeight());
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                shown.getPixelWriter().setArgb(x, y, image.getRGB(x, y));
            }
        }
        ClipboardContent content = new ClipboardContent();
        content.putImage(shown);
        return content;
    }

    /** DPaint's clipboard, without the computer's. */
    private static final class OwnClip implements Clip {
        private final FxClip real = new FxClip();
        ClipboardContent content = new ClipboardContent();

        @Override
        public void put(BufferedImage image) {
            content = real.content(image);
        }

        @Override
        public List<PictureFile.Opened> take() throws PaintException {
            return real.take(content);
        }
    }

    @Test
    void theClipboardTakesFilesAndSaysWhatItCannotUse() throws Exception {
        java.io.File file = folder.resolve("a.png").toFile();
        javax.imageio.ImageIO.write(new BufferedImage(3, 2, BufferedImage.TYPE_INT_RGB), "png", file);
        onFx(() -> {
            assertThatThrownBy(clip::take).hasMessageContaining("no picture on the clipboard");
            clip.content.putFiles(List.of(file));
            assertThat(taken().getWidth()).isEqualTo(3);
            clip.put(new BufferedImage(4, 4, BufferedImage.TYPE_INT_ARGB));
            assertThat(clip.content.hasImage()).as("for other programs").isTrue();
            assertThat(taken().getRGB(0, 0)).as("what's see-through is kept").isZero();
        });
    }

    private BufferedImage taken() {
        try {
            return clip.take().getFirst().image();
        } catch (PaintException e) {
            throw new AssertionError(e);
        }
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
            assertThat(answers.said).containsExactly("Can't Open words.jpg: It isn't a PNG, JPEG, GIF or ORA picture.");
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
    void layersAreChosenShownNamedAndFadedInThePanel() throws Exception {
        onFx(() -> {
            view.colour(0xFF0000);
            view.slider.setValue(9);
            assertThat(view.layers.remove.isDisabled()).isTrue();
            view.layers.add.fire();
            assertThat(view.layers.list.getItems().size()).isEqualTo(2);
            assertThat(view.layers.list.getItems().get(0).name()).as("the top one is first").isEqualTo("Layer 2");
            assertThat(view.layers.list.getSelectionModel().getSelectedIndex()).isZero();
            drag(50, 50, 150, 50);
            showTop().fire();
            assertThat(at(100, 50)).isEqualTo(0xFFFFFFFF);
            assertThat(view.about.getText()).contains("Layer 2 is hidden");
            showTop().fire();
            view.layers.list.edit(0);
            TextField name = (TextField) view.layers.list.lookup(".text-field");
            name.setText("Line");
            name.fireEvent(new ActionEvent());
            view.layers.opacity.setValue(50);
            assertThat(at(100, 50)).isIn(0xFFFF7F7F, 0xFFFF8080);
            view.layers.list.getSelectionModel().select(1);
            assertThat(document.studio().layer()).isZero();
            assertThat(view.layers.opacity.getValue()).isEqualTo(100);
            assertThat(document.studio().picture().layers().get(1).opacity()).as("only the slider moved").isEqualTo(50);
            view.layers.up.fire();
            assertThat(view.layers.list.getItems().get(1).name()).isEqualTo("Line");
            view.undo();
            view.layers.list.getSelectionModel().select(0);
            view.layers.merge.fire();
            assertThat(view.layers.list.getItems().size()).isEqualTo(1);
            assertThat(answers.said).isEmpty();
        });
    }

    @Test
    void movesAPartAndWritesWords() throws Exception {
        onFx(() -> {
            view.colour(0xFF0000);
            view.choose(Tool.RECTANGLE);
            view.filled.fire();
            drag(50, 50, 60, 60);
            view.choose(Tool.SELECT);
            drag(45, 45, 65, 65);
            assertThat(view.crop.isDisabled()).isFalse();
            drag(55, 55, 155, 55);
            assertThat(at(155, 55)).isEqualTo(RED);
            assertThat(at(55, 55)).isEqualTo(0xFFFFFFFF);
            view.canvas.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.DELETE, false, false, false, false));
            assertThat(at(155, 55)).isEqualTo(0xFFFFFFFF);
            view.choose(Tool.TEXT);
            drag(300, 300, 300, 300);
            assertThat(document.studio().isSelection()).as("nothing was typed").isFalse();
            answers.words = new Words("Hello", "SansSerif", 40, true, false);
            drag(300, 300, 300, 300);
            Area words = document.studio().marked();
            assertThat(words.x()).isBetween(295, 301);
            answers.words = null;   // so asking again would write nothing
            drag(320, 320, 370, 330);
            assertThat(document.studio().marked()).isEqualTo(new Area(words.x() + 50, words.y() + 10, words.width(), words.height()));
        });
    }

    @Test
    void filtersAreTriedAndThenKeptOrNot() throws Exception {
        onFx(() -> {
            answers.tried = List.of(Filters.NONE.with(Filters.Kind.BRIGHTNESS, -40), Filters.NONE.with(Filters.Kind.BRIGHTNESS, -20));
            view.filters();
            assertThat(at(5, 5)).isEqualTo(0xFFFFFFFF);
            assertThat(view.undo.isDisabled()).isTrue();
            answers.keep = false;
            view.filters();
            assertThat(at(5, 5)).isEqualTo(0xFFE1E1E1);
            view.undo.fire();
            assertThat(at(5, 5)).isEqualTo(0xFFFFFFFF);
            boolean[] shown = {false};
            FxFiltersForm form = new FxFiltersForm(true, filters -> shown[0] = filters.amount(Filters.Kind.BLUR) == 4);
            form.sliders.get(Filters.Kind.BLUR).setValue(4);
            form.finish();
            assertThat(shown[0]).isTrue();
            FxWordsForm words = new FxWordsForm(new Words("", "Serif", 50, false, true), tried -> { });
            words.text.setText("Hi");
            assertThat(words.words()).isEqualTo(new Words("Hi", "Serif", 50, false, true));
        });
    }

    @Test
    void anAnimationIsOpenedSteppedThroughAndSaved() throws Exception {
        byte[] gif = Files.readAllBytes(animation(folder));
        onFx(() -> {
            assertThat(view.frames.isVisible()).isFalse();
            answers.file = folder.resolve("moving.gif");
            view.open();
            assertThat(view.frames.isVisible()).isTrue();
            assertThat(view.frames.which.getText()).isEqualTo("Frame 1 of 3");
            view.frames.slider.setValue(2);
            assertThat(at(5, 5)).isEqualTo(0xFF00FF00);
            view.frames.play.fire();
            assertThat(view.frames.isPlaying()).isTrue();
            view.colour(0xFF0000);
            drag(10, 10, 12, 10);
            assertThat(view.frames.isPlaying()).as("drawing stops it").isFalse();
            assertThat(view.save()).isTrue();
            assertThat(answers.said).isEmpty();
            answers.file = folder.resolve("one.png");
            view.saveAs();
            assertThat(answers.said).singleElement().asString().contains("only frame 2 was saved");
        });
        assertThat(PictureFile.open(folder.resolve("moving.gif")).picture().frames()).isEqualTo(3);
        assertThat(Files.readAllBytes(folder.resolve("moving.gif"))).isNotEqualTo(gif);
    }

    @Test
    void theNewToolsDrawAndHaveTheirOwnChoices() throws Exception {
        onFx(() -> {
            view.colour(0xFF0000);
            view.tools.get(Tool.ARROW).fire();
            drag(20, 30, 120, 30);
            assertThat(at(60, 30)).isEqualTo(RED);
            view.tools.get(Tool.ROUNDED).fire();
            view.filled.fire();
            drag(20, 50, 120, 90);
            assertThat(at(20, 50)).isEqualTo(0xFFFFFFFF);
            assertThat(at(70, 70)).isEqualTo(RED);
            assertThat(view.strength.getParent().isVisible()).isFalse();
            view.tools.get(Tool.SOFT).fire();
            assertThat(view.strength.getParent().isVisible()).isTrue();
            assertThat(view.filled.isVisible()).isFalse();
            view.strength.setValue(50);
            assertThat(view.brush.strength()).isEqualTo(50);
            drag(20, 120, 120, 120);
            assertThat(at(60, 120)).isNotEqualTo(RED).isNotEqualTo(0xFFFFFFFF);
            assertThat(view.tools.get(Tool.SOFT).getLayoutY()).as("side by side").isEqualTo(view.tools.get(Tool.PENCIL).getLayoutY());
            view.tools.get(Tool.SPRAY).fire();
            drag(20, 140, 120, 140);
            view.tools.get(Tool.WAND).fire();
            assertThat(view.strength.getParent().isVisible()).isFalse();
            assertThat(view.tolerance.getParent().isVisible()).isTrue();
            view.tolerance.setValue(3);
            assertThat(view.brush.tolerance()).isEqualTo(3);
        });
    }

    @Test
    void theWandAndTheLassoSelectAndAGradientFills() throws Exception {
        onFx(() -> {
            view.colour(0xFF0000);
            view.tools.get(Tool.RECTANGLE).fire();
            view.filled.fire();
            drag(20, 20, 60, 60);
            view.tools.get(Tool.WAND).fire();
            drag(30, 30, 30, 30);
            assertThat(document.studio().marked()).isEqualTo(new Area(20, 20, 41, 41));
            answers.gradient = new Gradient(0x00FF00, 0x0000FF, false, Gradient.Where.PART);
            view.gradient.fire();
            assertThat(answers.said).containsExactly(new Gradient(0xFF0000, 0xFFFFFF, false, Gradient.Where.PART) + " true");
            assertThat(at(20, 40)).isEqualTo(0xFF00FF00);
            assertThat(at(60, 40)).isEqualTo(0xFF0000FF);
            assertThat(at(61, 40)).isEqualTo(0xFFFFFFFF);
            drag(30, 30, 130, 30);
            assertThat(at(120, 40)).isEqualTo(0xFF00FF00);
            assertThat(at(20, 40)).isEqualTo(0xFFFFFFFF);
            view.undo.fire();
            view.undo.fire();
            assertThat(at(40, 40)).isEqualTo(RED);

            view.tools.get(Tool.LASSO).fire();
            mouse(MouseEvent.MOUSE_PRESSED, 20, 20);
            mouse(MouseEvent.MOUSE_DRAGGED, 60, 20);
            mouse(MouseEvent.MOUSE_DRAGGED, 20, 60);
            mouse(MouseEvent.MOUSE_RELEASED, 20, 60);
            assertThat(document.studio().holds(25, 25)).isTrue();
            assertThat(document.studio().holds(55, 55)).isFalse();
            drag(25, 25, 25, 125);
            assertThat(at(25, 25)).isEqualTo(0xFFFFFFFF);
            assertThat(at(25, 125)).isEqualTo(RED);
            assertThat(at(55, 55)).isEqualTo(RED);
            view.cancel();
            answers.said.clear();
            answers.gradient = null;
            view.gradient.fire();
            assertThat(answers.said).singleElement().asString().contains("where=LAYER").endsWith("false");

            var form = new FxGradientForm(new Gradient(0xFF0000, 0x0000FF, true, Gradient.Where.LAYER), false);
            form.to.setValue(javafx.scene.paint.Color.web("#123456"));
            assertThat(form.wheres.get(Gradient.Where.PART).isDisabled()).isTrue();
            form.wheres.get(Gradient.Where.PICTURE).setSelected(true);
            assertThat(form.gradient()).isEqualTo(new Gradient(0xFF0000, 0x123456, true, Gradient.Where.PICTURE));
        });
    }

    @Test
    void aShadowIsTriedAndKeptOrNot() throws Exception {
        onFx(() -> {
            assertThat(view.effectItems()).hasSize(2);
            view.colour(0xFF0000);
            view.tools.get(Tool.RECTANGLE).fire();
            view.filled.fire();
            drag(20, 20, 60, 60);
            view.tools.get(Tool.SELECT).fire();
            drag(20, 20, 60, 60);
            Shadow hard = Shadow.USUAL.with(Shadow.Kind.SOFTNESS, 0).with(Shadow.Kind.STRENGTH, 100).with(Shadow.Kind.ACROSS, 15);
            answers.shadows = List.of(hard.with(Shadow.Kind.ACROSS, 40), hard);
            answers.look = () -> {
                assertThat(at(70, 60)).isEqualTo(0xFF000000);
                assertThat(at(90, 60)).isEqualTo(0xFFFFFFFF);
            };
            answers.keep = null;
            view.shadow();
            assertThat(at(70, 60)).isEqualTo(0xFFFFFFFF);
            assertThat(document.studio().isSelection()).isTrue();
            answers.keep = false;
            view.shadow();
            assertThat(at(70, 60)).isEqualTo(0xFF000000);
            assertThat(answers.said).containsExactly("shadow 8 true false", "shadow 8 true false");
            view.undo.fire();
            assertThat(at(70, 60)).isEqualTo(0xFFFFFFFF);
            answers.said.clear();
            view.shadow();
            assertThat(answers.said).singleElement().asString().contains("fills the picture");

            Shadow[] shown = {null};
            var form = new FxShadowForm(Shadow.USUAL, true, tried -> shown[0] = tried);
            form.sliders.get(Shadow.Kind.DOWN).setValue(-7);
            form.colour.setValue(javafx.scene.paint.Color.web("#123456"));
            form.finish();
            assertThat(shown[0]).isEqualTo(Shadow.USUAL.with(Shadow.Kind.DOWN, -7).withColour(0x123456));
        });
    }

    @Test
    void wordsAreSeenAsTheyAreTypedAndCanHaveAnOutline() throws Exception {
        onFx(() -> {
            int[] before = document.studio().pixels(document.studio().all());
            answers.typed = List.of(new Words("H", "SansSerif", 60, true, false), new Words("He", "SansSerif", 60, true, false));
            answers.look = () -> assertThat(document.studio().pixels(document.studio().all())).isNotEqualTo(before);
            view.tools.get(Tool.TEXT).fire();
            drag(30, 30, 30, 30);
            assertThat(document.studio().pixels(document.studio().all())).isEqualTo(before);
            assertThat(document.studio().canUndo()).isFalse();

            var words = new FxWordsForm(Words.FIRST, tried -> { });
            words.outline.getValueFactory().setValue(3);
            words.outlineColour.setValue(javafx.scene.paint.Color.web("#123456"));
            words.text.setText("Hi");
            assertThat(words.words()).isEqualTo(new Words("Hi", "SansSerif", 36, false, false, 3, 0x123456));
        });
    }

    @Test
    void anAnimationIsMadeAndSaved() throws Exception {
        onFx(() -> {
            view.framesShown.fire();
            assertThat(view.frames.isVisible()).as("a still picture can have frames added").isTrue();
            assertThat(!view.frames.time.isDisabled()).isFalse();
            assertThat(!view.frames.play.isDisabled()).isFalse();
            view.removeFrame();
            assertThat(answers.said).singleElement().asString().contains("only frame");
            view.framesShown.fire();
            assertThat(view.frames.isVisible()).isFalse();

            answers.size = size -> {
                size.setWidth(60);
                size.setHeight(40);
                size.setAnimation(true);
            };
            view.startNew();
            assertThat(view.frames.isVisible()).isTrue();
            assertThat(view.frames.which.getText()).isEqualTo("Frame 1 of 1");
            view.colour(0xFF0000);
            drag(5, 5, 6, 5);
            view.addFrame();
            assertThat(at(5, 5)).isEqualTo(0xFFFFFFFF);
            view.undo.fire();
            assertThat(at(5, 5)).isEqualTo(RED);
            view.redo.fire();
            view.copyFrame();
            assertThat(view.frames.which.getText()).isEqualTo("Frame 3 of 3");
            assertThat(!view.frames.later.isDisabled()).isFalse();
            view.frames.earlier.fire();
            view.frames.earlier.fire();
            assertThat(!view.frames.earlier.isDisabled()).isFalse();
            answers.said.clear();
            answers.timing = new Timing(0.5, true, 100, false, 2);
            view.frames.time.fire();
            assertThat(answers.said).containsExactly(new Timing(0.1, false, 100, true, 0) + " true");
            answers.file = folder.resolve("made.gif");
            assertThat(view.saveAs()).isTrue();

            FxTimingForm form = new FxTimingForm(new Timing(0.1, false, 100, true, 0), true);
            form.seconds.getValueFactory().setValue(1.25);
            form.percent.getValueFactory().setValue(50);
            form.some.setSelected(true);
            form.times.getValueFactory().setValue(7);
            assertThat(form.timing()).isEqualTo(new Timing(1.25, false, 50, false, 7));
        });
        com.dframework.dpaint.Picture made = PictureFile.open(folder.resolve("made.gif")).picture();
        assertThat(made.delays()).containsExactly(50, 50, 50);
        assertThat(made.loops()).isEqualTo(2);
    }

    /** Three frames: red, green, blue. */
    static Path animation(Path folder) throws Exception {
        javax.imageio.ImageWriter writer = javax.imageio.ImageIO.getImageWritersByFormatName("gif").next();
        Path file = folder.resolve("moving.gif");
        try (var out = javax.imageio.ImageIO.createImageOutputStream(file.toFile())) {
            writer.setOutput(out);
            writer.prepareWriteSequence(null);
            for (int colour : new int[] {0xFF0000, 0x00FF00, 0x0000FF}) {
                BufferedImage frame = new BufferedImage(60, 40, BufferedImage.TYPE_INT_RGB);
                for (int i = 0; i < 60 * 40; i++) {
                    frame.setRGB(i % 60, i / 60, colour);
                }
                writer.writeToSequence(new javax.imageio.IIOImage(frame, null, null), null);
            }
            writer.endWriteSequence();
        }
        writer.dispose();
        return file;
    }

    /** The box that shows or hides the top layer. */
    private CheckBox showTop() {
        scene.snapshot(null);
        return view.layers.list.lookupAll(".check-box").stream().map(CheckBox.class::cast)
                .filter(box -> box.getAccessibleText().endsWith(view.layers.list.getItems().getFirst().name())).findFirst().orElseThrow();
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

    /** The Cartridge, showing the test's own screen. */
    private final class Painting implements FxPlugin {
        @Override
        public String id() {
            return DPaintInfo.PAINT_ID;
        }

        @Override
        public String name() {
            return DPaintInfo.PAINT_NAME;
        }

        @Override
        public Node createView(FxPluginContext context) {
            return view;
        }
    }

    @Test
    void theHelpMenuOpensTheHelpAndGoesOnToTheUserGuide() throws Exception {
        Preferences settings = Preferences.userRoot().node("com/dframework/test/dpaint-fx-help-" + UUID.randomUUID());
        FxHelpWindow[] help = {null};
        onFx(() -> {
            scene.setRoot(new javafx.scene.layout.Pane());   // so that the App Deck can have the screen
            FxApplet applet = paintingDeck(settings);
            DPaintFxApp.fillHelpMenu(applet);
            DPaintFxApp.fillAdmin(applet, export());
            applet.stage().show();
            List<MenuItem> menu = ((MenuBar) applet.stage().getScene().getRoot().lookup(".menu-bar")).getMenus().get(2).getItems();
            assertThat(menu).extracting(MenuItem::getText).containsExactly("DPaint Help", "About DPaint");
            assertThat(menu.get(0).getAccelerator()).isEqualTo(javafx.scene.input.KeyCombination.valueOf("F1"));
            menu.get(0).fire();
            help[0] = FxHelpWindow.of(applet.stage(), Help.DECK);
            assertThat(help[0].isShowing()).isTrue();
            assertThat(help[0].topics().isVisible()).isTrue();
            assertThat(applet.bar().getGroups()).extracting(DOutlookBar.Group::getTitle).containsExactly("DPaint", "Admin");
            List<DOutlookBar.Item> admin = applet.bar().getGroups().get(1).getItems();
            assertThat(admin).extracting(DOutlookBar.Item::getText).containsExactly("DPaint Help", "Export DPaint", "About DPaint");
            assertThat(admin).allSatisfy(item -> assertThat(item.getIcon()).isNotNull());
            help[0].hide();
            applet.bar().setSelectedItem(admin.get(0));
            assertThat(help[0].isShowing()).as("the same window as the menu's").isTrue();
            assertThat(applet.bar().getSelectedItem().getText()).as("the picture stays").isEqualTo("Paint");
            help[0].follow("guide#layers");
            assertThat(help[0].guide().isVisible()).isTrue();
            assertThat(help[0].topics().isVisible()).isFalse();
        });
        onFx(() -> {   // it goes to the heading once it's laid out
            assertThat(help[0].guide().scrollPosition()).isPositive();
            Event.fireEvent(help[0].getScene().getFocusOwner(), new javafx.scene.input.KeyEvent(
                    javafx.scene.input.KeyEvent.KEY_PRESSED, "", "", javafx.scene.input.KeyCode.ESCAPE, false, false, false, false));
            assertThat(help[0].isShowing()).isFalse();
            FxHelpWindow.open(help[0].getOwner(), Help.DECK);
            assertThat(help[0].isShowing()).isTrue();
            help[0].showTopics();
            help[0].showTopics();
            assertThat(((javafx.scene.control.ToggleButton) help[0].getScene().getRoot().lookup(".toggle-button")).isSelected()).isTrue();
            assertThat(help[0].topics().isVisible()).isTrue();
            assertThat(FxHelpWindow.of(help[0].getOwner(), Help.DECK)).isSameAs(help[0]);
            help[0].getOwner().hide();
        });
        settings.removeNode();
    }

    @Test
    void theFileMenuOpensAndSaves() throws Exception {
        Preferences settings = Preferences.userRoot().node("com/dframework/test/dpaint-fx-menu-" + UUID.randomUUID());
        onFx(() -> {
            scene.setRoot(new javafx.scene.layout.Pane());   // so that the App Deck can have the screen
            FxApplet applet = paintingDeck(settings);
            DPaintFxApp.fillFileMenu(applet, export());
            applet.stage().getScene().getRoot().lookupAll("*").stream().filter(FxPluginPane.class::isInstance)
                    .map(FxPluginPane.class::cast).toList().forEach(FxPluginPane::start);
            List<MenuItem> file = ((MenuBar) applet.stage().getScene().getRoot().lookup(".menu-bar")).getMenus().get(0).getItems();
            assertThat(file.subList(0, 5)).extracting(MenuItem::getText)
                    .containsExactly("New...", "Open...", "Open Recent", "Save", "Save As...");
            answers.file = folder.resolve("first.png");
            file.get(3).fire();
            assertThat(answers.file).exists();
            answers.file = folder.resolve("second.png");
            file.get(4).fire();
            assertThat(answers.file).exists();
            answers.file = folder.resolve("first.png");
            file.get(1).fire();
            assertThat(view.about.getText()).contains("first.png");
            Menu whole = ((MenuBar) applet.stage().getScene().getRoot().lookup(".menu-bar")).getMenus().get(0);
            Menu recent = (Menu) file.get(2);
            Event.fireEvent(whole, new Event(Menu.ON_SHOWING));
            assertThat(recent.getItems().get(0).getText()).startsWith("first.png");
            recent.getItems().get(1).fire();
            assertThat(view.about.getText()).contains("second.png");
            Event.fireEvent(whole, new Event(Menu.ON_SHOWING));
            assertThat(recent.getItems().get(0).getText()).startsWith("second.png");
            recent.getItems().getLast().fire();
            Event.fireEvent(whole, new Event(Menu.ON_SHOWING));
            assertThat(recent.getItems()).extracting(MenuItem::getText).containsExactly("No files yet");
            applet.dispose();
        });
        settings.removeNode();
    }

    private FxApplet paintingDeck(Preferences settings) {
        try {
            return new FxApplet(DPaintInfo.deck(null), () -> List.of(new Painting()), AuditLog.inMemory(), settings);
        } catch (AppletException e) {
            throw new AssertionError(e);
        }
    }
}
