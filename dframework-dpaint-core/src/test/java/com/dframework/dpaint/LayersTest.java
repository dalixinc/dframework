package com.dframework.dpaint;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Layers, moving a part, words, filters and recolouring. */
class LayersTest {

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

    private void drag(Tool tool, int colour, double... places) {
        studio.press(new Brush(tool, colour, 5, true, true), places[0], places[1]);
        studio.drag(Arrays.copyOfRange(places, 2, places.length));
        studio.release();
    }

    private void square(int colour, int left, int top, int right, int bottom) {
        drag(Tool.RECTANGLE, colour, left, top, right, bottom);
    }

    // ---- layers -----------------------------------------------------------------------------

    @Test
    void aLayerIsDrawnOnWithoutTouchingTheOneBelow() throws PaintException {
        square(0xFF0000, 10, 10, 50, 50);
        studio.addLayer();
        assertThat(studio.layer()).isEqualTo(1);
        assertThat(studio.picture().layers()).extracting(Layer::name).containsExactly("Background", "Layer 2");
        assertThat(at(20, 20)).as("an empty layer hides nothing").isEqualTo(RED);
        square(0x0000FF, 30, 30, 70, 70);
        assertThat(at(40, 40)).isEqualTo(BLUE);
        drag(Tool.ERASER, 0, 40, 35, 40, 45);
        assertThat(at(40, 40)).as("rubbed out, back to the layer below").isEqualTo(RED);
        studio.showLayer(1, false);
        assertThat(at(60, 60)).isEqualTo(WHITE);
        assertThat(studio.hint()).contains("Layer 2 is hidden");
        square(0, 0, 0, 90, 70);
        assertThat(at(60, 60)).as("a hidden layer can't be drawn on").isEqualTo(WHITE);
        assertThatThrownBy(() -> studio.filter(Filters.NONE)).hasMessageContaining("Show it first");
        studio.undo();
        assertThat(at(60, 60)).isEqualTo(BLUE);
        studio.choose(0);
        drag(Tool.ERASER, 0, 15, 15, 15, 20);
        assertThat(at(15, 17)).as("the paper is white").isEqualTo(WHITE);
    }

    @Test
    void aFadedLayerShowsWhatIsBelowAndFadingItIsOneChange() throws PaintException {
        studio.addLayer();
        square(0xFF0000, 0, 0, 99, 79);
        studio.fadeLayer(1, 80);
        studio.fadeLayer(1, 60);
        studio.fadeLayer(1, 50);
        assertThat(at(5, 5)).isIn(0xFFFF7F7F, 0xFFFF8080);
        studio.undo();
        assertThat(at(5, 5)).as("back to how it was before all three").isEqualTo(RED);
        studio.redo();
        assertThat(studio.picture().layers().get(1).opacity()).isEqualTo(50);
        studio.saved();
        studio.fadeLayer(1, 40);
        assertThat(studio.isChanged()).isTrue();
        studio.undo();
        assertThat(studio.isChanged()).isFalse();
    }

    @Test
    void layersCanBeMovedCopiedMergedAndTakenAway() throws PaintException {
        square(0xFF0000, 0, 0, 40, 40);
        studio.addLayer();
        square(0x0000FF, 20, 20, 60, 60);
        studio.moveLayer(-1);
        assertThat(studio.layer()).isZero();
        assertThat(at(30, 30)).as("the paper is on top now").isEqualTo(RED);
        studio.undo();
        assertThat(studio.layer()).isEqualTo(1);
        assertThat(at(30, 30)).isEqualTo(BLUE);
        studio.fadeLayer(1, 50);
        studio.copyLayer();
        assertThat(studio.picture().layers()).extracting(Layer::name).containsExactly("Background", "Layer 2", "Layer 2 copy");
        studio.removeLayer();
        int[] before = studio.pixels(studio.all());
        studio.mergeDown();
        assertThat(studio.pixels(studio.all())).as("merging changes nothing that's seen").isEqualTo(before);
        assertThat(studio.picture().layers()).hasSize(1);
        assertThatThrownBy(studio::removeLayer).hasMessageContaining("only layer");
        assertThatThrownBy(studio::mergeDown).hasMessageContaining("no layer below");
        while (studio.canUndo()) {
            studio.undo();
        }
        assertThat(studio.pixels(studio.all())).containsOnly(WHITE);
        while (studio.canRedo()) {
            studio.redo();
        }
        assertThat(studio.pixels(studio.all())).isEqualTo(before);
    }

    @Test
    void croppingAndScalingChangeEveryLayer() throws PaintException {
        studio.addLayer();
        square(0xFF0000, 20, 20, 59, 59);
        drag(Tool.CROP, 0, 20.5, 20.5, 59.5, 59.5);
        assertThat(studio.isSelection()).isFalse();
        studio.crop();
        studio.scale(20, 20);
        assertThat(studio.picture().layers()).hasSize(2).allSatisfy(layer ->
                assertThat(layer.pictures().getFirst().getWidth()).isEqualTo(20));
        assertThat(at(10, 10)).isEqualTo(RED);
        studio.undo();
        studio.undo();
        assertThat(studio.width()).isEqualTo(100);
        assertThat(at(30, 30)).isEqualTo(RED);
    }

    @Test
    void undoGoesBackToTheLayerThatWasChanged() throws PaintException {
        square(0xFF0000, 10, 10, 20, 20);
        studio.addLayer();
        studio.choose(0);
        square(0x0000FF, 30, 10, 40, 20);
        studio.choose(1);
        studio.undo();
        assertThat(studio.layer()).isZero();
        assertThat(at(35, 15)).isEqualTo(WHITE);
    }

    @Test
    void thereIsAMostThatAPictureCanHold() throws PaintException {
        for (int i = 1; i < Picture.MOST_LAYERS; i++) {
            studio.addLayer();
        }
        assertThatThrownBy(studio::addLayer).hasMessageContaining("50 layers");
        assertThatThrownBy(studio::copyLayer).hasMessageContaining("50 layers");
        assertThatThrownBy(() -> studio.scale(2_000, 2_000)).hasMessageContaining("150 million");
        assertThat(studio.width()).isEqualTo(100);
    }

    @Test
    void fillingAnEmptyLayerReachesTheLine() throws PaintException {
        studio.addLayer();
        studio.press(new Brush(Tool.ELLIPSE, 0x000000, 3, false, false), 10, 10);
        studio.drag(70, 70);
        studio.release();
        drag(Tool.FILL, 0xFF0000, 40, 40);
        for (int x = 14; x < 66; x++) {
            assertThat(at(x, 40) & 0xFF).as("no white rim at " + x).isZero();
        }
        assertThat(at(5, 5)).isEqualTo(WHITE);
    }

    // ---- moving a part ----------------------------------------------------------------------

    @Test
    void aMarkedPartIsMovedAndWhatItPassesOverIsLeftAlone() {
        square(0xFF0000, 10, 10, 19, 19);
        square(0x0000FF, 40, 10, 49, 19);
        drag(Tool.SELECT, 0, 10.5, 10.5, 19.5, 19.5);
        assertThat(studio.isSelection()).isTrue();
        assertThat(studio.holds(15, 15)).isTrue();
        assertThat(studio.canUndo()).isTrue();
        drag(Tool.SELECT, 0, 15, 15, 45, 15);   // over the blue square
        assertThat(at(15, 15)).as("where it was").isEqualTo(WHITE);
        assertThat(at(45, 15)).isEqualTo(RED);
        assertThat(studio.marked()).isEqualTo(new Area(40, 10, 10, 10));
        drag(Tool.SELECT, 0, 45, 15, 45, 55);
        assertThat(at(45, 15)).as("the blue square is still there").isEqualTo(BLUE);
        assertThat(at(45, 55)).isEqualTo(RED);
        studio.undo();
        assertThat(at(15, 15)).as("both drags were one move").isEqualTo(RED);
        assertThat(studio.marked()).isEqualTo(Area.NONE);
        studio.redo();
        assertThat(at(45, 55)).isEqualTo(RED);
    }

    @Test
    void movingAgainAfterSavingIsAChange() {
        square(0xFF0000, 10, 10, 19, 19);
        drag(Tool.SELECT, 0, 10.5, 10.5, 19.5, 19.5);
        drag(Tool.SELECT, 0, 15, 15, 45, 15);
        studio.saved();
        assertThat(studio.isChanged()).isFalse();
        drag(Tool.SELECT, 0, 45, 15, 46, 15);
        assertThat(studio.isChanged()).isTrue();
    }

    @Test
    void aPartCanGoOffTheEdgeAndComeBack() {
        square(0xFF0000, 10, 10, 19, 19);
        drag(Tool.SELECT, 0, 10.5, 10.5, 19.5, 19.5);
        drag(Tool.SELECT, 0, 15, 15, 0, 15);
        assertThat(studio.marked()).isEqualTo(new Area(0, 10, 5, 10));
        drag(Tool.SELECT, 0, 1, 15, 51, 15);
        assertThat(at(45, 15)).isEqualTo(RED);
        assertThat(at(54, 15)).isEqualTo(RED);
    }

    @Test
    void escapeStopsAMoveAndDeleteEmptiesThePart() throws PaintException {
        square(0xFF0000, 10, 10, 19, 19);
        drag(Tool.SELECT, 0, 10.5, 10.5, 19.5, 19.5);
        studio.press(new Brush(Tool.SELECT, 0, 5, true, true), 15, 15);
        studio.drag(60, 60);
        assertThat(at(60, 60)).isEqualTo(RED);
        studio.cancel();
        assertThat(at(60, 60)).isEqualTo(WHITE);
        assertThat(at(15, 15)).isEqualTo(RED);
        drag(Tool.SELECT, 0, 10.5, 10.5, 15.5, 19.5);
        studio.clear();
        assertThat(at(12, 15)).isEqualTo(WHITE);
        assertThat(at(18, 15)).isEqualTo(RED);
        studio.undo();
        assertThat(at(12, 15)).isEqualTo(RED);
    }

    // ---- words ------------------------------------------------------------------------------

    private long dark() {
        return Arrays.stream(studio.pixels(studio.all())).filter(pixel -> Ink.light(pixel) < 100).count();
    }

    @Test
    void wordsAreWrittenAndCanThenBeMoved() throws PaintException {
        Words words = new Words("Hi\nthere", "SansSerif", 20, true, false);
        studio.write(words, 0x000000, 10, 10);
        long inked = dark();
        assertThat(inked).isGreaterThan(50);
        Area where = studio.marked();
        assertThat(where.height()).as("two lines").isGreaterThan(40);
        assertThat(studio.isSelection()).isTrue();
        drag(Tool.TEXT, 0, where.x() + 5, where.y() + 5, where.x() + 15, where.y() + 15);
        assertThat(studio.marked().x()).isEqualTo(where.x() + 10);
        assertThat(dark()).as("all of it moved").isEqualTo(inked);
        studio.undo();
        assertThat(dark()).isZero();
        assertThatThrownBy(() -> studio.write(new Words(" \n", "SansSerif", 20, false, false), 0, 1, 1))
                .hasMessageContaining("Type some words");
        assertThatThrownBy(() -> studio.write(new Words("W".repeat(5_000), "SansSerif", 500, false, false), 0, 1, 1))
                .hasMessageContaining("too much room");
        assertThat(Words.fonts()).startsWith("SansSerif", "Serif", "Monospaced").doesNotHaveDuplicates();
    }

    // ---- filters ----------------------------------------------------------------------------

    @Test
    void filtersAreShownThenKeptOrForgotten() throws PaintException {
        square(0x804020, 0, 0, 99, 79);
        Filters brighter = Filters.NONE.with(Filters.Kind.BRIGHTNESS, 20);
        studio.filter(brighter.with(Filters.Kind.BRIGHTNESS, 90));
        studio.filter(brighter);
        assertThat(at(5, 5)).as("each try starts from the picture, not the last try").isEqualTo(0xFF9E5E3E);
        studio.cancel();
        assertThat(at(5, 5)).isEqualTo(0xFF804020);
        studio.filter(Filters.NONE.with(Filters.Kind.COLOUR, -100));
        studio.keepFilters(false);
        int grey = at(5, 5);
        assertThat(grey >> 16 & 0xFF).isEqualTo(grey & 0xFF).isEqualTo(grey >> 8 & 0xFF);
        studio.undo();
        assertThat(at(5, 5)).isEqualTo(0xFF804020);
        studio.undo();
        studio.filter(Filters.NONE);
        studio.keepFilters(false);
        assertThat(studio.canUndo()).as("nothing was changed").isFalse();
    }

    @Test
    void aFilterKeepsToTheMarkedPart() throws PaintException {
        square(0x804020, 0, 0, 99, 79);
        drag(Tool.SELECT, 0, 20.5, 20.5, 39.5, 39.5);
        studio.filter(Filters.NONE.with(Filters.Kind.CONTRAST, -100));
        studio.keepFilters(false);
        assertThat(at(30, 30)).isEqualTo(0xFF808080);
        assertThat(at(19, 30)).isEqualTo(0xFF804020);
        assertThat(at(40, 30)).isEqualTo(0xFF804020);
    }

    @Test
    void blurSoftensEdgesAndSharpenDoesTheOpposite() throws PaintException {
        square(0x000000, 0, 0, 49, 79);
        studio.filter(Filters.NONE.with(Filters.Kind.BLUR, 4));
        int[] row = studio.pixels(new Area(0, 40, 100, 1));
        assertThat(row[0]).as("far from the edge").isEqualTo(0xFF000000);
        assertThat(row[99]).isEqualTo(WHITE);
        assertThat(row[49] & 0xFF).isBetween(100, 127);
        for (int x = 1; x < 100; x++) {
            assertThat(row[x] & 0xFF).isGreaterThanOrEqualTo(row[x - 1] & 0xFF);
        }
        studio.keepFilters(false);
        int slope = (row[52] & 0xFF) - (row[47] & 0xFF);
        studio.filter(Filters.NONE.with(Filters.Kind.SHARPEN, 100));
        assertThat((at(52, 40) & 0xFF) - (at(47, 40) & 0xFF)).isGreaterThan(slope);
    }

    @Test
    void blurringALayerDoesNotDarkenItsEdges() throws PaintException {
        studio.addLayer();
        square(0xFF0000, 30, 20, 60, 60);
        studio.filter(Filters.NONE.with(Filters.Kind.BLUR, 3));
        for (int x = 20; x < 70; x++) {
            assertThat(at(x, 40) >> 16 & 0xFF).as("still full of red at " + x).isGreaterThanOrEqualTo(253);
        }
    }

    // ---- recolouring ------------------------------------------------------------------------

    @Test
    void recolouringKeepsTheLightAndShade() {
        square(0xC03030, 0, 0, 30, 79);
        square(0x601818, 31, 0, 60, 79);   // the same red, in the shade
        square(0x30A040, 61, 0, 99, 79);
        drag(Tool.RECOLOUR, 0x3050D0, 5, 40, 95, 40);
        int lit = at(15, 40);
        int shaded = at(45, 40);
        assertThat(lit & 0xFF).as("blue now").isGreaterThan((lit >> 16 & 0xFF) + 40);
        assertThat(Ink.light(lit)).isCloseTo(Ink.light(0xC03030), org.assertj.core.data.Offset.offset(2.0));
        assertThat(Ink.light(shaded)).isCloseTo(Ink.light(0x601818), org.assertj.core.data.Offset.offset(2.0));
        assertThat(at(80, 40)).as("green isn't like red").isEqualTo(0xFF30A040);
        assertThat(at(15, 60)).as("where the brush didn't go").isEqualTo(0xFFC03030);
        studio.press(new Brush(Tool.RECOLOUR, 0x3050D0, 5, true, false), 80, 10);
        studio.release();
        assertThat(at(80, 10)).isNotEqualTo(0xFF30A040);
    }

    // ---- frames -----------------------------------------------------------------------------

    private static BufferedImage plain(int colour) {
        BufferedImage image = new BufferedImage(20, 10, BufferedImage.TYPE_INT_ARGB);
        Arrays.fill(Picture.pixels(image), colour);
        return image;
    }

    @Test
    void drawingChangesOneFrameAndALayerIsOnEveryFrame() throws PaintException {
        studio.open(new PictureFile.Opened(new Picture(20, 10, List.of(new Layer("Animation", true, 100, true,
                List.of(plain(RED), plain(BLUE), plain(WHITE)))), List.of(10, 20, 0), 0), ""));
        assertThat(studio.picture().milliseconds(1)).isEqualTo(200);
        assertThat(studio.picture().milliseconds(2)).as("as browsers do").isEqualTo(100);
        studio.showFrame(1);
        assertThat(at(5, 5)).isEqualTo(BLUE);
        square(0x00FF00, 0, 0, 3, 3);
        studio.showFrame(3);
        assertThat(studio.frame()).as("round to the first").isZero();
        assertThat(at(1, 1)).isEqualTo(RED);
        studio.undo();
        assertThat(studio.frame()).as("undo shows what it changes").isEqualTo(1);
        assertThat(at(1, 1)).isEqualTo(BLUE);
        studio.addLayer();
        assertThat(studio.hint()).isEqualTo("Layer 2 is there in every frame.");
        square(0x000000, 10, 0, 12, 9);
        studio.showFrame(2);
        assertThat(at(11, 5)).isEqualTo(0xFF000000);
        assertThat(at(5, 5)).isEqualTo(WHITE);
        studio.mergeDown();
        studio.showFrame(0);
        assertThat(at(11, 5)).isEqualTo(0xFF000000);
        studio.filter(Filters.NONE.with(Filters.Kind.COLOUR, -100));
        studio.keepFilters(true);
        studio.showFrame(1);
        assertThat(at(5, 5) & 0xFF).as("every frame is grey").isEqualTo(at(5, 5) >> 16 & 0xFF);
        studio.undo();
        studio.showFrame(1);
        assertThat(at(5, 5)).isEqualTo(BLUE);
    }
}
