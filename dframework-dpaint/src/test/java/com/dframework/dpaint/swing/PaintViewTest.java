package com.dframework.dpaint.swing;

import static org.assertj.core.api.Assertions.assertThat;

import com.dframework.core.audit.AuditLog;
import com.dframework.dpaint.Area;
import com.dframework.dpaint.DPaintInfo;
import com.dframework.dpaint.Document;
import com.dframework.dpaint.NewSize;
import com.dframework.dpaint.PictureFile;
import com.dframework.dpaint.Tool;
import com.dframework.swing.plugin.DPluginHost;
import com.dframework.swing.plugin.DPluginPane;
import java.awt.Component;
import java.awt.Container;
import java.awt.Point;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.prefs.Preferences;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** DPaint's Swing screen, used as a person would, with no window. */
class PaintViewTest {

    private static final int RED = 0xFFFF0000;

    @TempDir
    Path folder;

    private final Answers answers = new Answers();
    private final Document document = new Document();
    private PaintView view;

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
        public Integer colour(int now) {
            return 0x123456;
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

    @BeforeEach
    void open() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            view = new PaintView(document, answers);
            view.setSize(1000, 640);
            layOut(view);
        });
    }

    private static void layOut(Container container) {
        container.doLayout();
        for (Component child : container.getComponents()) {
            if (child instanceof Container inside) {
                layOut(inside);
            }
        }
    }

    private void mouse(int what, double x, double y) {
        Point at = view.canvas.onScreen(x, y);
        view.canvas.dispatchEvent(new MouseEvent(view.canvas, what, 0, InputEvent.BUTTON1_DOWN_MASK, at.x, at.y, 1, false,
                MouseEvent.BUTTON1));
    }

    private void drag(double x1, double y1, double x2, double y2) {
        mouse(MouseEvent.MOUSE_PRESSED, x1, y1);
        mouse(MouseEvent.MOUSE_DRAGGED, x2, y2);
        mouse(MouseEvent.MOUSE_RELEASED, x2, y2);
    }

    private int at(int x, int y) {
        return document.studio().pixels(new Area(x, y, 1, 1))[0];
    }

    @Test
    void theCartridgeIsInstalledAndStarts() throws Exception {
        assertThat(DPluginHost.discover()).extracting(p -> p.id()).contains(DPaintInfo.PAINT_ID);
        Preferences settings = Preferences.userRoot().node("com/dframework/test/dpaint-swing-" + UUID.randomUUID());
        SwingUtilities.invokeAndWait(() -> {
            DPluginPane pane = new DPluginHost(AuditLog.inMemory(), settings).mount(new PaintCartridge());
            pane.start();
            assertThat(pane.isFailed()).isFalse();
        });
        settings.removeNode();
    }

    @Test
    void drawsWithTheChosenToolColourAndThickness() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            view.colour(0xFF0000);
            view.slider.setValue(9);
            assertThat(view.thickness.getValue()).isEqualTo(9);
            drag(50, 50, 150, 50);
            assertThat(at(100, 54)).isEqualTo(RED);
            assertThat(at(100, 56)).isEqualTo(0xFFFFFFFF);
            assertThat(view.undo.isEnabled()).isTrue();
            view.tools.get(Tool.RECTANGLE).doClick();
            view.filled.doClick();
            drag(200, 200, 260, 240);
            assertThat(at(230, 220)).isEqualTo(RED);
            view.undo.doClick();
            assertThat(at(230, 220)).isEqualTo(0xFFFFFFFF);
            view.redo.doClick();
            assertThat(at(230, 220)).isEqualTo(RED);
            view.tools.get(Tool.FILL).doClick();
            assertThat(view.slider.isEnabled()).isFalse();
        });
    }

    @Test
    void drawsInTheRightPlaceAtAnyZoom() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            view.colour(0xFF0000);
            view.slider.setValue(9);
            for (int zoom : new int[] {25, 800}) {
                view.zoom(zoom);
                layOut(view);
                drag(100, 100, 140, 100);
                assertThat(at(120, 100)).as(zoom + "%").isEqualTo(RED);
                view.undo();
            }
            assertThat(view.percent.getText()).isEqualTo("800%");
            assertThat(document.studio().width()).as("the picture is the same size").isEqualTo(800);
            view.fit();
            assertThat(view.canvas.zoom()).isBetween(60, 100);
            BufferedImage painted = new BufferedImage(1000, 640, BufferedImage.TYPE_INT_RGB);
            view.paint(painted.getGraphics());
            Point middle = SwingUtilities.convertPoint(view.canvas, view.canvas.onScreen(400, 300), view);
            assertThat(painted.getRGB(middle.x, middle.y)).isEqualTo(0xFFFFFFFF);
        });
    }

    @Test
    void cropsToWhatIsMarkedAndScales() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            assertThat(view.crop.isEnabled()).isFalse();
            view.tools.get(Tool.CROP).doClick();
            drag(100.5, 100.5, 199.5, 149.5);
            assertThat(view.about.getText()).contains("Marked: 100 \u00d7 50 pixels");
            view.crop.doClick();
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
        SwingUtilities.invokeAndWait(() -> {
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
        SwingUtilities.invokeAndWait(() -> {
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
        SwingUtilities.invokeAndWait(() -> {
            NewSize size = new NewSize(800, 600);
            SizeForm form = new SizeForm(size, true);
            form.width.setValue(400.0);
            assertThat(form.height.getValue()).isEqualTo(300.0);
            form.percent.doClick();
            assertThat(form.width.getValue()).isEqualTo(50.0);
            form.kept.doClick();
            form.height.setValue(100.0);
            assertThat(form.result.getText()).isEqualTo("400 \u00d7 600 pixels");
        });
    }

    @Test
    void aboutSaysWhoBuiltIt() throws Exception {
        SwingUtilities.invokeAndWait(() -> assertThat(Branding.about().getComponents())
                .filteredOn(JTextArea.class::isInstance).singleElement()
                .satisfies(text -> assertThat(((JTextArea) text).getText()).contains("Built by Image 7 Synthetics")));
    }
}
