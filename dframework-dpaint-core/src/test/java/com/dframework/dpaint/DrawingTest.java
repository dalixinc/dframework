package com.dframework.dpaint;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Arrows, rounded rectangles, soft brushes, the spray, gradients, the magic wand and the lasso. */
class DrawingTest {

    private static final int WHITE = 0xFFFFFFFF;
    private static final int RED = 0xFFFF0000;
    private static final int BLUE = 0xFF0000FF;

    private final Studio studio = new Studio();

    @BeforeEach
    void smallPicture() throws PaintException {
        studio.start(200, 150);
    }

    private int at(int x, int y) {
        return studio.pixels(new Area(x, y, 1, 1))[0];
    }

    private int[] now() {
        return studio.pixels(studio.all());
    }

    private void draw(Brush with, double... places) {
        studio.press(with, places[0], places[1]);
        studio.drag(Arrays.copyOfRange(places, 2, places.length));
        studio.release();
    }

    private static Brush brush(Tool tool, int colour, int thickness) {
        return new Brush(tool, colour, thickness, false, false);
    }

    private void box(int colour, int x1, int y1, int x2, int y2) {
        draw(new Brush(Tool.RECTANGLE, colour, 1, true, false), x1, y1, x2, y2);
    }

    /** Whether each undoes in one go, and comes back the same. */
    private void undoes(int[] before) {
        int[] after = now();
        assertThat(after).isNotEqualTo(before);
        studio.undo();
        assertThat(now()).isEqualTo(before);
        studio.redo();
        assertThat(now()).isEqualTo(after);
    }

    @Test
    void anArrowHasAThinTailAndAWideHeadWhereItEnds() {
        int[] before = now();
        studio.press(brush(Tool.ARROW, 0xFF0000, 4), 20, 75);
        studio.drag(60, 20);
        studio.drag(150, 75);   // only the last place counts
        studio.release();
        assertThat(at(80, 75)).isEqualTo(RED);
        assertThat(at(80, 80)).isEqualTo(WHITE);
        assertThat(at(134, 80)).as("the head is wider").isEqualTo(RED);
        assertThat(at(152, 75)).isEqualTo(WHITE);
        assertThat(at(40, 47)).isEqualTo(WHITE);
        undoes(before);
        draw(brush(Tool.ARROW, 0, 100), 50, 50, 50, 50);
        assertThat(at(50, 50)).as("an arrow needs a direction").isEqualTo(WHITE);
    }

    @Test
    void aRoundedRectangleHasNoCorners() {
        int[] before = now();
        draw(brush(Tool.ROUNDED, 0xFF0000, 5), 20, 20, 120, 100);
        assertThat(at(70, 21)).isEqualTo(RED);
        assertThat(at(20, 20)).isEqualTo(WHITE);
        assertThat(at(70, 60)).isEqualTo(WHITE);
        undoes(before);
        studio.undo();
        draw(new Brush(Tool.ROUNDED, 0xFF0000, 5, true, false), 20, 20, 120, 100);
        assertThat(at(70, 60)).isEqualTo(RED);
        assertThat(at(120, 100)).isEqualTo(WHITE);
    }

    @Test
    void theSoftBrushFadesAndCanBeSeeThrough() {
        int[] before = now();
        draw(brush(Tool.SOFT, 0, 40), 20, 75, 180, 75);
        int[] across = IntStream.range(50, 76).map(y -> at(100, y) & 0xFF).toArray();
        assertThat(across[0]).isEqualTo(255);
        assertThat(across[25]).isLessThan(5);
        assertThat(across[14]).as("half way in is half covered").isBetween(80, 180);
        for (int i = 1; i < across.length; i++) {
            assertThat(across[i]).isLessThanOrEqualTo(across[i - 1]);
        }
        undoes(before);
        studio.undo();
        Brush faint = brush(Tool.SOFT, 0, 40).withStrength(30);
        draw(faint, 20, 75, 180, 75, 20, 75);
        assertThat(at(100, 75) & 0xFF).as("one stroke is even, though it goes back over itself").isBetween(175, 185);
        draw(faint, 20, 75, 180, 75);
        assertThat(at(100, 75) & 0xFF).as("another adds to it").isBetween(120, 135);
    }

    @Test
    void theSprayScattersDotsNearThePointer() throws PaintException {
        int[] before = now();
        draw(brush(Tool.SPRAY, 0xFF0000, 5), 60, 75, 140, 75);
        long dots = Arrays.stream(now()).filter(each -> each == RED).count();
        assertThat(dots).isBetween(100L, 2000L);
        assertThat(studio.pixels(new Area(0, 0, 200, 60))).containsOnly(WHITE);
        assertThat(studio.pixels(new Area(0, 90, 200, 60))).containsOnly(WHITE);
        undoes(before);
        draw(brush(Tool.SPRAY, 0xFF0000, 5), 60, 75, 140, 75);
        assertThat(Arrays.stream(now()).filter(each -> each == RED).count()).isGreaterThan(dots);
        studio.addLayer();
        draw(brush(Tool.SPRAY, 0, 5).withStrength(50), 60, 30, 140, 30);
        assertThat(Picture.pixels(studio.picture().layers().get(1).picture(0))).containsOnly(0, 127 << 24);
    }

    @Test
    void thePencilTakesNoNoticeOfTheStrength() {
        draw(brush(Tool.PENCIL, 0xFF0000, 5).withStrength(10), 20, 20, 60, 20);
        assertThat(at(40, 20)).isEqualTo(RED);
    }

    @Test
    void aGradientGoesFromExactlyOneColourToTheOther() throws PaintException {
        int[] before = now();
        studio.blend(new Gradient(0xFF0000, 0x0000FF, false, Gradient.Where.LAYER));
        assertThat(at(0, 70)).isEqualTo(RED);
        assertThat(at(199, 10)).isEqualTo(BLUE);
        assertThat(at(100, 0)).isEqualTo(at(100, 149));
        assertThat(at(100, 0) >> 16 & 0xFF).isBetween(120, 135);
        assertThat(studio.picture().layers()).hasSize(1);
        undoes(before);
        studio.blend(new Gradient(0xFF0000, 0x0000FF, true, Gradient.Where.LAYER));
        assertThat(at(50, 0)).isEqualTo(RED);
        assertThat(at(50, 149)).isEqualTo(BLUE);
    }

    @Test
    void aGradientOnThePictureIsALayerOnTop() throws PaintException {
        box(0xFF0000, 10, 10, 30, 30);
        studio.addLayer();
        studio.choose(0);
        studio.blend(new Gradient(0, 0xFFFFFF, false, Gradient.Where.PICTURE));
        assertThat(studio.layer()).isEqualTo(2);
        assertThat(studio.picture().layers().get(2).name()).isEqualTo("Gradient");
        assertThat(at(0, 20)).isEqualTo(0xFF000000);
        studio.showLayer(2, false);
        assertThat(at(20, 20)).as("what's below is still there").isEqualTo(RED);
        studio.undo();
        studio.undo();
        assertThat(studio.picture().layers()).hasSize(2);
    }

    @Test
    void aGradientFillsOnlyTheSelectedPart() throws PaintException {
        Gradient part = new Gradient(0xFF0000, 0x0000FF, false, Gradient.Where.PART);
        assertThatThrownBy(() -> studio.blend(part)).hasMessageContaining("Select a part first");
        draw(brush(Tool.LASSO, 0, 1), 50, 20, 100, 120, 0, 120);
        int[] before = now();
        studio.blend(part);
        assertThat(at(50, 60)).isNotEqualTo(WHITE);
        assertThat(at(10, 30)).as("in the box, but outside the line").isEqualTo(WHITE);
        assertThat(studio.isSelection()).as("it can still be moved").isTrue();
        undoes(before);
    }

    @Test
    void theWandSelectsTheAreaOfAColour() throws PaintException {
        box(0xFF0000, 20, 20, 60, 60);
        box(0xF00000, 40, 40, 60, 60);
        box(0xFFFFFF, 25, 25, 30, 30);
        box(0xFF0000, 100, 20, 120, 40);
        Brush wand = brush(Tool.WAND, 0, 1).withTolerance(0);
        studio.press(wand, 22, 22);
        studio.release();
        assertThat(studio.isSelection()).isTrue();
        assertThat(studio.marked()).isEqualTo(new Area(20, 20, 41, 41));
        assertThat(studio.holds(35, 35)).isTrue();
        assertThat(studio.holds(50, 50)).as("a slightly different red").isFalse();
        assertThat(studio.holds(27, 27)).as("a hole").isFalse();
        assertThat(studio.holds(110, 30)).as("the same red, somewhere else").isFalse();
        assertThat(studio.outlines()).as("one line round it, and one round the hole").hasSize(2);
        studio.press(wand.withTolerance(20), 22, 22);
        studio.release();
        assertThat(studio.holds(50, 50)).as("a click inside chooses again").isTrue();
        assertThat(studio.canRedo()).isFalse();
        studio.clear();
        assertThat(at(50, 50)).isEqualTo(WHITE);
        assertThat(at(110, 30)).isEqualTo(RED);
        studio.undo();
        assertThat(at(22, 22)).isEqualTo(RED);
        studio.press(wand, -5, 10);
        studio.release();
        assertThat(studio.isSelection()).isFalse();
    }

    @Test
    void theLassoSelectsWhatItGoesRound() throws PaintException {
        studio.blend(new Gradient(0xFF0000, 0x0000FF, false, Gradient.Where.LAYER));
        int[] before = now();
        Brush lasso = brush(Tool.LASSO, 0, 1);
        studio.press(lasso, 50, 20);
        studio.drag(90, 100, 10, 100);
        assertThat(studio.outlines()).singleElement().satisfies(line -> assertThat(line).containsExactly(50, 20, 90, 100, 10, 100));
        assertThat(studio.marked().isEmpty()).as("nothing yet").isTrue();
        studio.release();
        assertThat(studio.holds(50, 60)).isTrue();
        assertThat(studio.holds(15, 30)).isFalse();
        int lifted = at(50, 60);
        int corner = at(12, 25);
        draw(lasso, 50, 60, 150, 60);
        assertThat(at(150, 60)).isEqualTo(lifted);
        assertThat(at(50, 60)).isEqualTo(WHITE);
        assertThat(at(12, 25)).as("outside the line stays").isEqualTo(corner);
        assertThat(at(112, 25)).isEqualTo(before[25 * 200 + 112]);
        assertThat(studio.holds(150, 60)).isTrue();
        assertThat(studio.outlines().getFirst()[0]).isGreaterThan(100);
        undoes(before);
        draw(lasso, 100, 100, 100, 100);
        assertThat(studio.isSelection()).as("a click goes round nothing").isFalse();
    }

    @Test
    void whatAnyLineGoesRoundCanBeCopiedTurnedFilteredAndCropped() throws PaintException {
        box(0xFF0000, 0, 0, 199, 149);
        Brush lasso = brush(Tool.LASSO, 0, 1);
        double[] triangle = {20, 20, 60, 20, 20, 60};
        draw(lasso, triangle);
        BufferedImage copied = studio.copied();
        assertThat(copied.getRGB(2, 2)).isEqualTo(RED);
        assertThat(copied.getRGB(copied.getWidth() - 1, copied.getHeight() - 1)).isZero();
        int[] before = now();
        studio.turn(Turn.HALF, Turn.What.PART);
        assertThat(studio.holds(55, 55)).isTrue();
        assertThat(studio.holds(22, 22)).isFalse();
        assertThat(at(22, 22)).isEqualTo(WHITE);
        assertThat(at(55, 55)).isEqualTo(RED);
        undoes(before);
        studio.undo();
        draw(lasso, triangle);
        studio.filter(Filters.NONE.with(Filters.Kind.COLOUR, -100));
        studio.keepFilters(false);
        assertThat(at(25, 25)).isNotEqualTo(RED);
        assertThat(at(55, 55)).isEqualTo(RED);
        undoes(before);
        studio.undo();
        draw(lasso, triangle);
        studio.cut();
        assertThat(at(25, 25)).isEqualTo(WHITE);
        assertThat(at(55, 55)).isEqualTo(RED);
        studio.undo();
        draw(lasso, triangle);
        Area marked = studio.marked();
        studio.crop();
        assertThat(studio.all()).isEqualTo(new Area(0, 0, marked.width(), marked.height()));
    }

    @Test
    void aSelectionPartlyOffThePictureStillFits() throws PaintException {
        box(0xFF0000, 0, 0, 199, 149);
        Brush lasso = brush(Tool.LASSO, 0, 1);
        draw(lasso, 20, 20, 60, 20, 20, 60);
        draw(lasso, 25, 25, 5, 25);   // 20 to the left, so half of it is off the edge
        draw(lasso, 5, 25, -15, 25);
        int[] before = now();
        studio.filter(Filters.NONE.with(Filters.Kind.BRIGHTNESS, -50));
        studio.keepFilters(false);
        assertThat(studio.marked().x()).isZero();
        assertThat(at(0, 22)).isNotEqualTo(RED);
        assertThat(at(19, 58)).isEqualTo(RED);
        undoes(before);
    }

    @Test
    void aRaggedOutlineIsKeptShort() throws PaintException {
        studio.start(1000, 1000);
        int[] pixels = Picture.pixels(studio.picture().layers().getFirst().picture(0));
        java.util.Random random = new java.util.Random(1);
        Arrays.setAll(pixels, i -> random.nextInt(3) == 0 ? 0xFF000000 : WHITE);
        int start = IntStream.range(500_000, 501_000).filter(i -> pixels[i] == WHITE).findFirst().orElseThrow();
        studio.press(brush(Tool.WAND, 0, 1), start % 1000 + 0.5, 500.5);
        studio.release();
        assertThat(studio.isSelection()).isTrue();
        assertThat(studio.outlines().stream().mapToInt(line -> line.length / 2).sum()).isBetween(100, Mask.MOST_CORNERS);
    }
}
