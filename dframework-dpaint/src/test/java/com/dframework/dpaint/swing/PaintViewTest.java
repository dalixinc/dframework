package com.dframework.dpaint.swing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.dframework.core.audit.AuditLog;
import com.dframework.dpaint.Area;
import com.dframework.dpaint.DPaintInfo;
import com.dframework.dpaint.Document;
import com.dframework.dpaint.Filters;
import com.dframework.dpaint.Gradient;
import com.dframework.dpaint.Help;
import com.dframework.dpaint.NewSize;
import com.dframework.dpaint.PictureFile;
import com.dframework.dpaint.Shadow;
import com.dframework.dpaint.Timing;
import com.dframework.dpaint.Tool;
import com.dframework.dpaint.Turn;
import com.dframework.dpaint.Words;
import com.dframework.kb.swing.HelpWindow;
import com.dframework.swing.applet.DApplet;
import com.dframework.swing.nav.DOutlookBar;
import com.dframework.swing.plugin.DPlugin;
import com.dframework.swing.plugin.DPluginHost;
import com.dframework.swing.plugin.DPluginPane;
import com.dframework.swing.plugin.PluginContext;
import java.awt.Component;
import java.awt.Container;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;
import java.awt.datatransfer.Transferable;
import java.awt.Point;
import java.awt.event.InputEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.prefs.Preferences;
import javax.swing.JComponent;
import javax.swing.JMenu;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.TransferHandler.TransferSupport;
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
    private final Clipboard clipboard = new Clipboard("test");
    private PaintView view;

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
            view = new PaintView(document, answers, new SwingClip(() -> clipboard));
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
    void copiesCutsAndPastesAsANewLayer() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            view.colour(0xFF0000);
            view.tools.get(Tool.RECTANGLE).doClick();
            view.filled.doClick();
            drag(100, 100, 139, 119);
            view.tools.get(Tool.SELECT).doClick();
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
            view.undo.doClick();
            assertThat(document.studio().picture().layers()).hasSize(1);
            view.undo.doClick();
            assertThat(at(120, 110)).isEqualTo(RED);
        });
    }

    @Test
    void aLargePasteAsksWhetherToMakeThePictureLarger() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            put(new BufferedImage(1000, 700, BufferedImage.TYPE_INT_RGB));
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
        SwingUtilities.invokeAndWait(() -> {
            view.colour(0xFF0000);
            view.tools.get(Tool.RECTANGLE).doClick();
            view.filled.doClick();
            drag(100, 100, 139, 119);
            view.colour(0);
            view.tools.get(Tool.PICK).doClick();
            drag(110, 110, 120, 115);
            assertThat(view.brush.colour()).isEqualTo(0xFF0000);
            assertThat(view.about.getText()).endsWith("Picked #FF0000");
            view.tools.get(Tool.PENCIL).doClick();
            assertThat(view.about.getText()).doesNotContain("Picked");
        });
    }

    @Test
    void turnsThePictureALayerOrTheSelectedPart() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            view.turn(Turn.LEFT, Turn.What.PICTURE);
            assertThat(document.studio().width()).isEqualTo(600);
            assertThat(view.turnItems().getLast().isEnabled()).isFalse();
            view.tools.get(Tool.SELECT).doClick();
            drag(100, 100, 139, 119);
            assertThat(view.turnItems().getLast().isEnabled()).isTrue();
            view.turn(Turn.RIGHT, Turn.What.PART);
            assertThat(document.studio().marked()).isEqualTo(new Area(110, 90, 20, 40));
            view.undo.doClick();
            view.undo.doClick();
            assertThat(document.studio().width()).isEqualTo(800);
        });
    }

    @Test
    void aDroppedFileIsOpenedOnceTheOldPictureCanGo() throws Exception {
        Path small = folder.resolve("small.png");
        Path bad = Files.writeString(folder.resolve("bad.png"), "not a picture");
        javax.imageio.ImageIO.write(new BufferedImage(30, 20, BufferedImage.TYPE_INT_RGB), "png", small.toFile());
        SwingUtilities.invokeAndWait(() -> {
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

    private void put(BufferedImage image) {
        clipboard.setContents(new Transferable() {
            @Override
            public DataFlavor[] getTransferDataFlavors() {
                return new DataFlavor[] {DataFlavor.imageFlavor};
            }

            @Override
            public boolean isDataFlavorSupported(DataFlavor flavor) {
                return flavor.equals(DataFlavor.imageFlavor);
            }

            @Override
            public Object getTransferData(DataFlavor flavor) {
                return image;
            }
        }, null);
    }

    /** Files copied or dragged from a file manager. */
    private record Carried(List<File> files) implements Transferable {
        @Override
        public DataFlavor[] getTransferDataFlavors() {
            return new DataFlavor[] {DataFlavor.javaFileListFlavor};
        }

        @Override
        public boolean isDataFlavorSupported(DataFlavor flavor) {
            return flavor.equals(DataFlavor.javaFileListFlavor);
        }

        @Override
        public Object getTransferData(DataFlavor flavor) {
            return files;
        }
    }

    @Test
    void theClipboardTakesFilesAndSaysWhatItCannotUse() throws Exception {
        SwingClip clip = new SwingClip(() -> clipboard);
        assertThatThrownBy(clip::take).hasMessageContaining("no picture on the clipboard");
        clipboard.setContents(new StringSelection("words"), null);
        assertThatThrownBy(clip::take).hasMessageContaining("no picture on the clipboard");
        File file = folder.resolve("a.png").toFile();
        javax.imageio.ImageIO.write(new BufferedImage(3, 2, BufferedImage.TYPE_INT_RGB), "png", file);
        clipboard.setContents(new Carried(List.of(file)), null);
        assertThat(clip.take()).singleElement().satisfies(each -> assertThat(each.image().getWidth()).isEqualTo(3));
        BufferedImage clear = new BufferedImage(4, 4, BufferedImage.TYPE_INT_ARGB);
        clip.put(clear);
        assertThat(clip.take().getFirst().image().getRGB(0, 0)).as("what's see-through is kept").isZero();
        assertThat(clipboard.isDataFlavorAvailable(DataFlavor.imageFlavor)).as("for other programs").isTrue();
    }

    @Test
    void theScreenTakesDroppedFilesButNotWords() throws Exception {
        File file = folder.resolve("a.png").toFile();
        javax.imageio.ImageIO.write(new BufferedImage(3, 2, BufferedImage.TYPE_INT_RGB), "png", file);
        SwingUtilities.invokeAndWait(() -> {
            assertThat(view.getTransferHandler().canImport(new TransferSupport(view, new StringSelection("words")))).isFalse();
            assertThat(view.getTransferHandler().importData(new TransferSupport(view, new Carried(List.of(file))))).isTrue();
        });
        SwingUtilities.invokeAndWait(() -> assertThat(view.about.getText()).startsWith("a.png"));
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
    void layersAreChosenShownNamedAndFadedInThePanel() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            view.colour(0xFF0000);
            view.slider.setValue(9);
            assertThat(view.layers.remove.isEnabled()).isFalse();
            view.layers.add.doClick();
            assertThat(view.layers.table.getRowCount()).isEqualTo(2);
            assertThat(view.layers.table.getValueAt(0, 1)).as("the top one is first").isEqualTo("Layer 2");
            assertThat(view.layers.table.getSelectedRow()).isZero();
            drag(50, 50, 150, 50);
            view.layers.table.setValueAt(false, 0, 0);
            assertThat(at(100, 50)).isEqualTo(0xFFFFFFFF);
            assertThat(view.about.getText()).contains("Layer 2 is hidden");
            view.layers.table.setValueAt(true, 0, 0);
            view.layers.table.setValueAt("Line", 0, 1);
            view.layers.opacity.setValue(50);
            assertThat(at(100, 50)).isIn(0xFFFF7F7F, 0xFFFF8080);
            view.layers.table.setRowSelectionInterval(1, 1);
            assertThat(document.studio().layer()).isZero();
            assertThat(view.layers.opacity.getValue()).isEqualTo(100);
            assertThat(document.studio().picture().layers().get(1).opacity()).as("only the slider moved").isEqualTo(50);
            view.layers.up.doClick();
            assertThat(view.layers.table.getValueAt(1, 1)).isEqualTo("Line");
            view.undo();
            view.layers.table.setRowSelectionInterval(0, 0);
            view.layers.merge.doClick();
            assertThat(view.layers.table.getRowCount()).isEqualTo(1);
            assertThat(answers.said).isEmpty();
        });
    }

    @Test
    void movesAPartAndWritesWords() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            view.colour(0xFF0000);
            view.choose(Tool.RECTANGLE);
            view.filled.doClick();
            drag(50, 50, 60, 60);
            view.choose(Tool.SELECT);
            drag(45, 45, 65, 65);
            assertThat(view.crop.isEnabled()).isTrue();
            drag(55, 55, 155, 55);
            assertThat(at(155, 55)).isEqualTo(RED);
            assertThat(at(55, 55)).isEqualTo(0xFFFFFFFF);
            view.canvas.getActionMap().get(java.awt.event.KeyEvent.VK_DELETE + "/0").actionPerformed(null);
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
        SwingUtilities.invokeAndWait(() -> {
            answers.tried = List.of(Filters.NONE.with(Filters.Kind.BRIGHTNESS, -40), Filters.NONE.with(Filters.Kind.BRIGHTNESS, -20));
            view.filters();
            assertThat(at(5, 5)).isEqualTo(0xFFFFFFFF);
            assertThat(view.undo.isEnabled()).isFalse();
            answers.keep = false;
            view.filters();
            assertThat(at(5, 5)).isEqualTo(0xFFE1E1E1);
            view.undo.doClick();
            assertThat(at(5, 5)).isEqualTo(0xFFFFFFFF);
            boolean[] shown = {false};
            FiltersForm form = new FiltersForm(true, filters -> shown[0] = filters.amount(Filters.Kind.BLUR) == 4);
            form.sliders.get(Filters.Kind.BLUR).setValue(4);
            form.finish();
            assertThat(shown[0]).isTrue();
            WordsForm words = new WordsForm(new Words("", "Serif", 50, false, true), tried -> { }, now -> now);
            words.text.setText("Hi");
            assertThat(words.words()).isEqualTo(new Words("Hi", "Serif", 50, false, true));
        });
    }

    @Test
    void anAnimationIsOpenedSteppedThroughAndSaved() throws Exception {
        byte[] gif = Files.readAllBytes(animation(folder));
        SwingUtilities.invokeAndWait(() -> {
            assertThat(view.frames.isVisible()).isFalse();
            answers.file = folder.resolve("moving.gif");
            view.open();
            assertThat(view.frames.isVisible()).isTrue();
            assertThat(view.frames.which.getText()).isEqualTo("Frame 1 of 3");
            view.frames.slider.setValue(2);
            assertThat(at(5, 5)).isEqualTo(0xFF00FF00);
            view.frames.play.doClick();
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
        SwingUtilities.invokeAndWait(() -> {
            view.colour(0xFF0000);
            view.tools.get(Tool.ARROW).doClick();
            drag(20, 30, 120, 30);
            assertThat(at(60, 30)).isEqualTo(RED);
            view.tools.get(Tool.ROUNDED).doClick();
            view.filled.doClick();
            drag(20, 50, 120, 90);
            assertThat(at(20, 50)).isEqualTo(0xFFFFFFFF);
            assertThat(at(70, 70)).isEqualTo(RED);
            assertThat(view.strength.getParent().isVisible()).isFalse();
            view.tools.get(Tool.SOFT).doClick();
            assertThat(view.strength.getParent().isVisible()).isTrue();
            assertThat(view.filled.isVisible()).isFalse();
            view.strength.setValue(50);
            assertThat(view.brush.strength()).isEqualTo(50);
            drag(20, 120, 120, 120);
            assertThat(at(60, 120)).isNotEqualTo(RED).isNotEqualTo(0xFFFFFFFF);
            view.tools.get(Tool.SPRAY).doClick();
            drag(20, 140, 120, 140);
            view.tools.get(Tool.WAND).doClick();
            assertThat(view.strength.getParent().isVisible()).isFalse();
            assertThat(view.tolerance.getParent().isVisible()).isTrue();
            view.tolerance.setValue(3);
            assertThat(view.brush.tolerance()).isEqualTo(3);
        });
    }

    @Test
    void theWandAndTheLassoSelectAndAGradientFills() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            view.colour(0xFF0000);
            view.tools.get(Tool.RECTANGLE).doClick();
            view.filled.doClick();
            drag(20, 20, 60, 60);
            view.tools.get(Tool.WAND).doClick();
            drag(30, 30, 30, 30);
            assertThat(document.studio().marked()).isEqualTo(new Area(20, 20, 41, 41));
            answers.gradient = new Gradient(0x00FF00, 0x0000FF, false, Gradient.Where.PART);
            view.gradient.doClick();
            assertThat(answers.said).containsExactly(new Gradient(0xFF0000, 0xFFFFFF, false, Gradient.Where.PART) + " true");
            assertThat(at(20, 40)).isEqualTo(0xFF00FF00);
            assertThat(at(60, 40)).isEqualTo(0xFF0000FF);
            assertThat(at(61, 40)).isEqualTo(0xFFFFFFFF);
            drag(30, 30, 130, 30);
            assertThat(at(120, 40)).isEqualTo(0xFF00FF00);
            assertThat(at(20, 40)).isEqualTo(0xFFFFFFFF);
            view.undo.doClick();
            view.undo.doClick();
            assertThat(at(40, 40)).isEqualTo(RED);

            view.tools.get(Tool.LASSO).doClick();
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
            view.gradient.doClick();
            assertThat(answers.said).singleElement().asString().contains("where=LAYER").endsWith("false");

            var form = new GradientForm(new Gradient(0xFF0000, 0x0000FF, true, Gradient.Where.LAYER), false, now -> 0x123456);
            form.to.doClick();
            assertThat(form.wheres.get(Gradient.Where.PART).isEnabled()).isFalse();
            form.wheres.get(Gradient.Where.PICTURE).setSelected(true);
            assertThat(form.gradient()).isEqualTo(new Gradient(0xFF0000, 0x123456, true, Gradient.Where.PICTURE));
        });
    }

    @Test
    void aShadowIsTriedAndKeptOrNot() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            assertThat(view.effectItems()).hasSize(2);
            view.colour(0xFF0000);
            view.tools.get(Tool.RECTANGLE).doClick();
            view.filled.doClick();
            drag(20, 20, 60, 60);
            view.tools.get(Tool.SELECT).doClick();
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
            view.undo.doClick();
            assertThat(at(70, 60)).isEqualTo(0xFFFFFFFF);
            answers.said.clear();
            view.shadow();
            assertThat(answers.said).singleElement().asString().contains("fills the picture");

            Shadow[] shown = {null};
            var form = new ShadowForm(Shadow.USUAL, true, tried -> shown[0] = tried, now -> 0x123456);
            form.sliders.get(Shadow.Kind.DOWN).setValue(-7);
            form.colour.doClick();
            form.finish();
            assertThat(shown[0]).isEqualTo(Shadow.USUAL.with(Shadow.Kind.DOWN, -7).withColour(0x123456));
        });
    }

    @Test
    void wordsAreSeenAsTheyAreTypedAndCanHaveAnOutline() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            int[] before = document.studio().pixels(document.studio().all());
            answers.typed = List.of(new Words("H", "SansSerif", 60, true, false), new Words("He", "SansSerif", 60, true, false));
            answers.look = () -> assertThat(document.studio().pixels(document.studio().all())).isNotEqualTo(before);
            view.tools.get(Tool.TEXT).doClick();
            drag(30, 30, 30, 30);
            assertThat(document.studio().pixels(document.studio().all())).isEqualTo(before);
            assertThat(document.studio().canUndo()).isFalse();

            var words = new WordsForm(Words.FIRST, tried -> { }, now -> 0x123456);
            words.outline.setValue(3);
            words.outlineColour.doClick();
            words.text.setText("Hi");
            assertThat(words.words()).isEqualTo(new Words("Hi", "SansSerif", 36, false, false, 3, 0x123456));
        });
    }

    @Test
    void anAnimationIsMadeAndSaved() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            view.framesShown.doClick();
            assertThat(view.frames.isVisible()).as("a still picture can have frames added").isTrue();
            assertThat(view.frames.time.isEnabled()).isFalse();
            assertThat(view.frames.play.isEnabled()).isFalse();
            view.removeFrame();
            assertThat(answers.said).singleElement().asString().contains("only frame");
            view.framesShown.doClick();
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
            view.undo.doClick();
            assertThat(at(5, 5)).isEqualTo(RED);
            view.redo.doClick();
            view.copyFrame();
            assertThat(view.frames.which.getText()).isEqualTo("Frame 3 of 3");
            assertThat(view.frames.later.isEnabled()).isFalse();
            view.frames.earlier.doClick();
            view.frames.earlier.doClick();
            assertThat(view.frames.earlier.isEnabled()).isFalse();
            answers.said.clear();
            answers.timing = new Timing(0.5, true, 100, false, 2);
            view.frames.time.doClick();
            assertThat(answers.said).containsExactly(new Timing(0.1, false, 100, true, 0) + " true");
            answers.file = folder.resolve("made.gif");
            assertThat(view.saveAs()).isTrue();

            TimingForm form = new TimingForm(new Timing(0.1, false, 100, true, 0), true);
            form.seconds.setValue(1.25);
            form.percent.setValue(50);
            form.some.setSelected(true);
            form.times.setValue(7);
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

    /** The Cartridge, showing the test's own screen. */
    private final class Painting implements DPlugin {
        @Override
        public String id() {
            return DPaintInfo.PAINT_ID;
        }

        @Override
        public String name() {
            return DPaintInfo.PAINT_NAME;
        }

        @Override
        public JComponent createView(PluginContext context) {
            return view;
        }
    }

    @Test
    void theHelpMenuOpensTheHelpAndGoesOnToTheUserGuide() throws Exception {
        Preferences settings = Preferences.userRoot().node("com/dframework/test/dpaint-help-" + UUID.randomUUID());
        HelpWindow[] help = {null};
        SwingUtilities.invokeAndWait(() -> {
            try {
                DApplet applet = new DApplet(DPaintInfo.deck(null), () -> List.of(new Painting()), AuditLog.inMemory(), settings);
                DPaintApp.fillHelpMenu(applet);
                DPaintApp.fillAdmin(applet, DPaintApp.export(DPaintInfo.deck(null)));
                JMenu menu = applet.frame().getJMenuBar().getMenu(2);
                assertThat(List.of(menu.getItem(0).getText(), menu.getItem(1).getText())).containsExactly("DPaint Help", "About DPaint");
                assertThat(menu.getItem(0).getAccelerator()).isEqualTo(javax.swing.KeyStroke.getKeyStroke("F1"));
                help[0] = HelpWindow.of(applet.frame(), Help.DECK);
                help[0].setFocusableWindowState(false);   // other modules' tests, at the same time, may need the keyboard
                menu.getItem(0).doClick(0);
                assertThat(help[0].isVisible()).isTrue();
                assertThat(help[0].topics().isShowing()).isTrue();
                help[0].follow("guide#layers");
                assertThat(help[0].guide().isShowing()).isTrue();

                assertThat(applet.bar().getGroups()).extracting(DOutlookBar.Group::getTitle).containsExactly("DPaint", "Admin");
                List<DOutlookBar.Item> admin = applet.bar().getGroups().get(1).getItems();
                assertThat(admin).extracting(DOutlookBar.Item::getText).containsExactly("DPaint Help", "Export DPaint", "About DPaint");
                assertThat(admin).allSatisfy(item -> assertThat(item.getIcon()).isNotNull());
                help[0].setVisible(false);
                applet.bar().setSelectedItem(admin.get(0));
                assertThat(help[0].isVisible()).as("the same window as the menu's").isTrue();
                assertThat(applet.bar().getSelectedItem().orElseThrow().getText()).as("the picture stays").isEqualTo("Paint");
            } catch (Exception e) {
                throw new AssertionError(e);
            }
        });
        SwingUtilities.invokeAndWait(() -> { });   // it goes to the heading once it's laid out
        SwingUtilities.invokeAndWait(() -> {
            assertThat(help[0].guide().scrollTop()).isPositive();
            help[0].showTopics();
            assertThat(help[0].topics().isShowing()).isTrue();
            assertThat(HelpWindow.of(help[0].getOwner(), Help.DECK)).isSameAs(help[0]);
            help[0].getOwner().dispose();
        });
        settings.removeNode();
    }

    @Test
    void theFileMenuOpensAndSaves() throws Exception {
        Preferences settings = Preferences.userRoot().node("com/dframework/test/dpaint-menu-" + UUID.randomUUID());
        SwingUtilities.invokeAndWait(() -> {
            try {
                DApplet applet = new DApplet(DPaintInfo.deck(null), () -> List.of(new Painting()), AuditLog.inMemory(), settings);
                DPaintApp.fillFileMenu(applet, DPaintApp.export(DPaintInfo.deck(null)));
                start(applet.frame().getContentPane());
                JMenu file = applet.frame().getJMenuBar().getMenu(0);
                assertThat(List.of(file.getItem(0).getText(), file.getItem(1).getText(), file.getItem(2).getText(),
                        file.getItem(3).getText(), file.getItem(4).getText()))
                        .containsExactly("New...", "Open...", "Open Recent", "Save", "Save As...");
                answers.file = folder.resolve("first.png");
                file.getItem(3).doClick(0);
                assertThat(answers.file).exists();
                answers.file = folder.resolve("second.png");
                file.getItem(4).doClick(0);
                assertThat(answers.file).exists();
                answers.file = folder.resolve("first.png");
                file.getItem(1).doClick(0);
                assertThat(view.about.getText()).contains("first.png");
                JMenu recent = (JMenu) file.getItem(2);
                recent.setSelected(true);
                assertThat(recent.getItem(0).getText()).startsWith("first.png");
                recent.getItem(1).doClick(0);
                assertThat(view.about.getText()).contains("second.png");
                recent.setSelected(false);
                recent.setSelected(true);
                assertThat(recent.getItem(0).getText()).startsWith("second.png");
                recent.getItem(recent.getItemCount() - 1).doClick(0);
                recent.setSelected(false);
                recent.setSelected(true);
                assertThat(recent.getItem(0).getText()).isEqualTo("No files yet");
                applet.dispose();
            } catch (Exception e) {
                throw new AssertionError(e);
            }
        });
        settings.removeNode();
    }

    private static void start(Container container) {
        for (Component each : container.getComponents()) {
            if (each instanceof DPluginPane pane) {
                pane.start();
            } else if (each instanceof Container inside) {
                start(inside);
            }
        }
    }
}
