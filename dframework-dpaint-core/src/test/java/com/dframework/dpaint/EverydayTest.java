package com.dframework.dpaint;

import com.dframework.core.applet.Recent;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Copying and pasting, turning, picking a colour, and the latest files. */
class EverydayTest {

    private static final int WHITE = 0xFFFFFFFF;
    private static final int RED = 0xFFFF0000;
    private static final int BLUE = 0xFF0000FF;

    private final Studio studio = new Studio();

    @BeforeEach
    void smallPicture() throws PaintException {
        studio.start(100, 80);
    }

    private int at(int x, int y) {
        return studio.pixels(new Area(x, y, 1, 1))[0];
    }

    private int[] seen() {
        return studio.pixels(studio.all());
    }

    private void drag(Tool tool, int colour, double... places) {
        studio.press(new Brush(tool, colour, 5, true, true), places[0], places[1]);
        studio.drag(Arrays.copyOfRange(places, 2, places.length));
        studio.release();
    }

    /** A red square at the top left and a blue one to its right, so that each way up is different. */
    private void twoSquares() {
        drag(Tool.RECTANGLE, 0xFF0000, 10, 10, 19, 19);
        drag(Tool.RECTANGLE, 0x0000FF, 20, 10, 29, 19);
    }

    private void select(int left, int top, int right, int bottom) {
        drag(Tool.SELECT, 0, left + 0.5, top + 0.5, right + 0.5, bottom + 0.5);
    }

    private static BufferedImage plain(int width, int height, int argb) {
        BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Arrays.fill(Picture.pixels(image), argb);
        return image;
    }

    // ---- copying and pasting ----------------------------------------------------------------

    @Test
    void theSelectedPartIsCopiedOrElseTheWholeLayer() throws PaintException {
        twoSquares();
        select(10, 10, 29, 19);
        BufferedImage part = studio.copied();
        assertThat(part.getWidth()).isEqualTo(20);
        assertThat(part.getHeight()).isEqualTo(10);
        assertThat(part.getRGB(0, 0)).isEqualTo(RED);
        assertThat(part.getRGB(19, 9)).isEqualTo(BLUE);
        studio.cancel();
        assertThat(studio.copied().getWidth()).isEqualTo(100);
        drag(Tool.CROP, 0, 10, 10, 20, 20);
        assertThat(studio.copied().getWidth()).as("what's marked for a crop isn't selected").isEqualTo(100);
        studio.addLayer();
        assertThat(studio.copied().getRGB(12, 12)).as("only this layer").isZero();
        studio.showLayer(1, false);
        assertThatThrownBy(studio::copied).hasMessageContaining("hidden");
    }

    @Test
    void cuttingTakesAwayThePartOrEverythingOnTheLayer() throws PaintException {
        twoSquares();
        int[] before = seen();
        select(10, 10, 19, 19);
        studio.cut();
        assertThat(at(15, 15)).isEqualTo(WHITE);
        assertThat(at(25, 15)).isEqualTo(BLUE);
        studio.undo();
        assertThat(seen()).isEqualTo(before);
        studio.cut();
        assertThat(at(25, 15)).isEqualTo(WHITE);
        assertThat(studio.picture().layers()).hasSize(1);
        studio.undo();
        assertThat(seen()).isEqualTo(before);
        studio.redo();
        assertThat(at(15, 15)).isEqualTo(WHITE);
    }

    @Test
    void aPastedPictureIsANewLayerThatCanBeMovedAndUndone() throws PaintException {
        twoSquares();
        int[] before = seen();
        studio.saved();
        studio.paste(plain(20, 10, BLUE), 50, 40, false);
        assertThat(studio.picture().layers()).extracting(Layer::name).containsExactly("Background", "Pasted");
        assertThat(studio.layer()).isEqualTo(1);
        assertThat(studio.marked()).as("in the middle of that place").isEqualTo(new Area(40, 35, 20, 10));
        assertThat(at(45, 40)).isEqualTo(BLUE);
        drag(Tool.SELECT, 0, 45, 40, 55, 60);
        assertThat(at(45, 40)).isEqualTo(WHITE);
        assertThat(at(55, 60)).isEqualTo(BLUE);
        int[] moved = seen();
        studio.undo();
        assertThat(seen()).as("moving it straight away is part of pasting it").isEqualTo(before);
        assertThat(studio.picture().layers()).hasSize(1);
        assertThat(studio.isChanged()).isFalse();
        studio.redo();
        assertThat(seen()).isEqualTo(moved);
        assertThat(studio.picture().layers()).hasSize(2);
        studio.paste(plain(4, 4, RED), 0, 0, false);
        assertThat(studio.picture().layers().get(2).name()).isEqualTo("Pasted 2");
        assertThat(studio.marked()).as("all of it is in the picture").isEqualTo(new Area(0, 0, 4, 4));
    }

    @Test
    void deletingWhatWasJustPastedCanBeUndone() throws PaintException {
        studio.paste(plain(20, 10, BLUE), 50, 40, false);
        studio.clear();
        assertThat(at(50, 40)).isEqualTo(WHITE);
        studio.undo();
        assertThat(at(50, 40)).isEqualTo(BLUE);
        studio.undo();
        assertThat(studio.picture().layers()).hasSize(1);
        assertThat(studio.canUndo()).isFalse();
    }

    @Test
    void aLargerPictureCanMakeThisOneLarger() throws PaintException {
        twoSquares();
        BufferedImage large = plain(150, 40, BLUE);
        assertThat(studio.tooLarge(plain(100, 80, RED))).isEmpty();
        assertThat(studio.tooLarge(large)).contains("150 \u00d7 40 pixels").contains("100 \u00d7 80 pixels");
        studio.paste(large, 50, 60, true);
        assertThat(studio.width()).isEqualTo(150);
        assertThat(studio.height()).isEqualTo(80);
        assertThat(at(149, 60)).isEqualTo(BLUE);
        assertThat(at(15, 15)).isEqualTo(RED);
        assertThat(at(140, 5)).as("more paper").isEqualTo(WHITE);
        studio.undo();
        assertThat(studio.width()).isEqualTo(100);
        assertThat(at(15, 15)).isEqualTo(RED);
        studio.paste(large, 50, 60, false);
        assertThat(studio.width()).isEqualTo(100);
        drag(Tool.SELECT, 0, 50, 60, 0, 60);
        assertThat(at(99, 60)).as("what was past the edge is still there").isEqualTo(BLUE);
        assertThatThrownBy(() -> studio.paste(plain(10_001, 1, RED), 0, 0, true)).hasMessageContaining("too large");
        assertThat(studio.width()).isEqualTo(100);
    }

    @Test
    void aPictureFromTheClipboardIsMadeReady() throws PaintException {
        assertThat(Clip.picture(plain(2, 2, 0x00FF0000)).image().getRGB(0, 0)).as("it didn't say how solid it is").isEqualTo(RED);
        assertThat(Clip.picture(plain(2, 2, 0)).image().getRGB(0, 0)).isZero();
        BufferedImage clear = plain(2, 2, 0);
        assertThat(Clip.forOthers(clear, false)).isSameAs(clear);
        assertThat(Clip.forOthers(clear, true).getRGB(0, 0)).isEqualTo(WHITE);
    }

    // ---- turning ----------------------------------------------------------------------------

    @Test
    void theWholePictureTurnsInEveryLayer() throws PaintException {
        twoSquares();
        studio.addLayer();
        drag(Tool.RECTANGLE, 0xFF0000, 90, 70, 99, 79);
        int[] before = seen();
        studio.turn(Turn.RIGHT, Turn.What.PICTURE);
        assertThat(studio.width()).isEqualTo(80);
        assertThat(studio.height()).isEqualTo(100);
        assertThat(at(79 - 15, 15)).isEqualTo(RED);
        assertThat(at(79 - 15, 25)).isEqualTo(BLUE);
        assertThat(at(2, 97)).as("the other layer").isEqualTo(RED);
        studio.turn(Turn.LEFT, Turn.What.PICTURE);
        assertThat(seen()).isEqualTo(before);
        studio.turn(Turn.HALF, Turn.What.PICTURE);
        assertThat(at(84, 64)).isEqualTo(RED);
        studio.turn(Turn.ACROSS, Turn.What.PICTURE);
        assertThat(at(15, 64)).isEqualTo(RED);
        studio.turn(Turn.OVER, Turn.What.PICTURE);
        assertThat(seen()).isEqualTo(before);
        for (int i = 0; i < 5; i++) {
            studio.undo();
        }
        assertThat(seen()).isEqualTo(before);
        assertThat(studio.width()).isEqualTo(100);
    }

    @Test
    void aLayerTurnsWhereItIsAndLeavesTheOthers() throws PaintException {
        drag(Tool.RECTANGLE, 0x0000FF, 50, 50, 59, 59);
        studio.addLayer();
        twoSquares();
        int[] before = seen();
        studio.turn(Turn.ACROSS, Turn.What.LAYER);
        assertThat(at(15, 15)).isEqualTo(BLUE);
        assertThat(at(25, 15)).isEqualTo(RED);
        assertThat(at(55, 55)).as("the layer below").isEqualTo(BLUE);
        studio.undo();
        assertThat(seen()).isEqualTo(before);
        studio.turn(Turn.RIGHT, Turn.What.LAYER);
        assertThat(studio.width()).isEqualTo(100);
        assertThat(at(20, 7)).isEqualTo(RED);
        assertThat(at(20, 22)).isEqualTo(BLUE);
        studio.turn(Turn.LEFT, Turn.What.LAYER);
        assertThat(seen()).isEqualTo(before);
        studio.choose(0);
        studio.turn(Turn.OVER, Turn.What.LAYER);
        assertThat(at(55, 25)).as("paper turns as a whole").isEqualTo(BLUE);
        studio.addLayer();
        assertThat(studio.turn(Turn.HALF, Turn.What.LAYER)).as("nothing is on it").isEqualTo(Area.NONE);
    }

    @Test
    void thePartTurnsAndEachTurnIsItsOwnUndo() throws PaintException {
        assertThatThrownBy(() -> studio.turn(Turn.LEFT, Turn.What.PART)).hasMessageContaining("Select a part first");
        twoSquares();
        int[] before = seen();
        select(10, 10, 29, 19);
        studio.turn(Turn.RIGHT, Turn.What.PART);
        assertThat(studio.marked()).isEqualTo(new Area(15, 5, 10, 20));
        assertThat(at(20, 7)).isEqualTo(RED);
        assertThat(at(20, 22)).isEqualTo(BLUE);
        assertThat(at(11, 15)).as("where it was").isEqualTo(WHITE);
        int[] once = seen();
        drag(Tool.SELECT, 0, 20, 10, 60, 40);
        assertThat(at(60, 37)).isEqualTo(RED);
        int[] moved = seen();
        studio.turn(Turn.OVER, Turn.What.PART);
        assertThat(at(60, 37)).isEqualTo(BLUE);
        drag(Tool.SELECT, 0, 60, 40, 85, 60);
        int[] last = seen();
        studio.undo();
        assertThat(seen()).as("the second turn, and the move after it").isEqualTo(moved);
        studio.undo();
        assertThat(seen()).as("the first turn, and the move after it").isEqualTo(before);
        studio.redo();
        studio.redo();
        assertThat(seen()).isEqualTo(last);
        studio.undo();
        studio.undo();
        select(10, 10, 29, 19);
        for (int i = 0; i < 4; i++) {
            studio.turn(Turn.RIGHT, Turn.What.PART);
            assertThat(i > 0 || Arrays.equals(seen(), once)).isTrue();
        }
        assertThat(seen()).as("all the way round").isEqualTo(before);
    }

    @Test
    void aPartOverTheEdgeCanBeFilteredAndThenTurned() throws PaintException {
        twoSquares();
        select(10, 10, 29, 19);
        drag(Tool.SELECT, 0, 15, 15, 0, 15);
        assertThat(studio.marked()).isEqualTo(new Area(0, 10, 15, 10));
        studio.filter(Filters.NONE.with(Filters.Kind.BLUR, 2));
        studio.keepFilters(false);
        studio.turn(Turn.LEFT, Turn.What.PART);
        assertThat(studio.marked().height()).isEqualTo(15);
    }

    // ---- picking a colour -------------------------------------------------------------------

    @Test
    void theColourThatIsSeenIsPicked() throws PaintException {
        twoSquares();
        assertThat(studio.colourAt(15.5, 15.5)).isEqualTo(0xFF0000);
        assertThat(studio.colourAt(-0.5, 3)).isEqualTo(-1);
        assertThat(studio.colourAt(100, 3)).isEqualTo(-1);
        studio.addLayer();
        assertThat(studio.colourAt(25, 15)).as("from any layer").isEqualTo(0x0000FF);
        studio.showLayer(0, false);
        assertThat(studio.colourAt(25, 15)).as("nothing's there").isEqualTo(-1);
        studio.saved();
        drag(Tool.PICK, 0, 15, 15, 40, 40);
        assertThat(studio.isChanged()).isFalse();
    }

    // ---- the latest files -------------------------------------------------------------------

    @Test
    void theLatestFilesAreKeptNewestFirst(@TempDir Path folder) throws Exception {
        Path list = folder.resolve("home").resolve("recent.txt");
        Document document = new Document(new Recent(list));
        Path one = folder.resolve("one.png");
        Path two = folder.resolve("tw\u00f6 pictures.png");
        document.saveAs(one);
        document.saveAs(two);
        document.open(one);
        assertThat(new Recent(list).files()).containsExactly(one, two);
        Files.delete(two);
        assertThatThrownBy(() -> document.open(two)).hasMessageContaining("no such file");
        assertThat(document.name()).as("it's still open").isEqualTo("one.png");
        assertThat(document.recent().files()).containsExactly(one);
        for (int i = 0; i < 12; i++) {
            document.recent().add(folder.resolve(i + ".png"));
        }
        assertThat(new Recent(list).files()).hasSize(Recent.MOST).startsWith(folder.resolve("11.png"));
        document.recent().clear();
        assertThat(new Recent(list).files()).isEmpty();
        assertThat(one).exists();
        assertThat(Recent.label(Path.of(System.getProperty("user.home"), "Pictures", "cat.png")))
                .isEqualTo("cat.png  (" + Path.of("~", "Pictures") + ")");
        Recent unkept = new Recent(null);
        unkept.add(one);
        assertThat(unkept.files()).isEqualTo(List.of(one));
    }
}
