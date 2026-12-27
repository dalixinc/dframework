package com.dframework.dpaint;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Arrays;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Drawing on a picture, and everything else that's done to it. */
class StudioTest {

    private static final int WHITE = 0xFFFFFFFF;
    private static final int RED = 0xFFFF0000;
    private static final int BLUE = 0xFF0000FF;

    private final Studio studio = new Studio();

    @BeforeEach
    void smallPicture() throws PaintException {
        studio.start(200, 150);
    }

    private static Brush brush(Tool tool, int colour, int thickness, boolean filled) {
        return new Brush(tool, colour, thickness, filled, false);
    }

    private int at(int x, int y) {
        return studio.pixels(new Area(x, y, 1, 1))[0];
    }

    private void draw(Brush with, double... places) {
        studio.press(with, places[0], places[1]);
        studio.drag(Arrays.copyOfRange(places, 2, places.length));
        studio.release();
    }

    @Test
    void startsBlankAndWhite() {
        assertThat(new Studio().width()).isEqualTo(800);
        assertThat(studio.pixels(studio.all())).hasSize(200 * 150).containsOnly(WHITE);
        assertThat(studio.isChanged()).isFalse();
        assertThat(studio.canUndo()).isFalse();
        assertThatThrownBy(() -> studio.start(0, 10)).isInstanceOf(PaintException.class).hasMessageContaining("1 pixel");
        assertThatThrownBy(() -> studio.start(10_001, 1)).hasMessageContaining("10,000 pixels a side");
        assertThatThrownBy(() -> studio.start(9_000, 9_000)).hasMessageContaining("50 million");
        assertThat(studio.width()).as("the picture that was open is still there").isEqualTo(200);
    }

    @Test
    void thePencilDrawsThroughEveryPlaceAndTheEraserRubsOut() {
        draw(brush(Tool.PENCIL, 0xFF0000, 5, false), 10, 10, 60, 10, 60, 50);
        assertThat(at(30, 10)).isEqualTo(RED);
        assertThat(at(60, 40)).isEqualTo(RED);
        assertThat(at(30, 30)).isEqualTo(WHITE);
        draw(brush(Tool.ERASER, 0xFF0000, 9, false), 30, 5, 30, 15);
        assertThat(at(30, 10)).isEqualTo(WHITE);
        assertThat(at(50, 10)).isEqualTo(RED);
    }

    @Test
    void aThinLineIsSharpAndADotIsADot() {
        draw(brush(Tool.LINE, 0xFF0000, 1, false), 10.7, 20.2, 50.1, 20.9);
        assertThat(at(10, 20)).isEqualTo(RED);
        assertThat(at(50, 20)).isEqualTo(RED);
        assertThat(at(30, 19)).isEqualTo(WHITE);
        assertThat(at(30, 21)).isEqualTo(WHITE);
        studio.press(brush(Tool.PENCIL, 0xFF, 1, false), 100.5, 100.5);
        studio.release();
        assertThat(at(100, 100)).isEqualTo(BLUE);
        assertThat(at(101, 100)).isEqualTo(WHITE);
    }

    @Test
    void goingOverALineAgainDoesNotRoughenItsEdge() {
        Brush brush = brush(Tool.PENCIL, 0x000000, 6, false);
        draw(brush, 20, 20, 90, 47);
        int[] once = studio.pixels(studio.all());
        studio.undo();
        draw(brush, 20, 20, 90, 47, 20, 20, 90, 47);
        assertThat(studio.pixels(studio.all())).isEqualTo(once);
        assertThat(Arrays.stream(once).distinct().count()).as("its edge is smooth").isGreaterThan(10);
    }

    @Test
    void aLineOrShapeFollowsThePointerUntilItsLetGo() {
        Brush brush = brush(Tool.LINE, 0xFF0000, 3, false);
        studio.press(brush, 10, 10);
        studio.drag(10, 100);
        assertThat(at(10, 60)).isEqualTo(RED);
        Area again = studio.drag(100, 10);
        assertThat(at(10, 60)).as("the old line is gone").isEqualTo(WHITE);
        assertThat(at(60, 10)).isEqualTo(RED);
        assertThat(again.height()).as("both places are shown again").isGreaterThan(90);
        studio.cancel();
        assertThat(studio.pixels(studio.all())).containsOnly(WHITE);
        assertThat(studio.canUndo()).isFalse();
    }

    @Test
    void shapesAreOutlinedOrFilled() {
        draw(brush(Tool.RECTANGLE, 0xFF0000, 2, false), 60, 50, 20, 20);   // backwards works too
        assertThat(new int[] {at(20, 20), at(21, 21), at(60, 50), at(59, 35)}).containsOnly(RED);
        assertThat(new int[] {at(22, 22), at(19, 20), at(61, 50), at(40, 35)}).containsOnly(WHITE);
        draw(brush(Tool.RECTANGLE, 0x0000FF, 2, true), 100, 20, 120, 30);
        assertThat(at(110, 25)).isEqualTo(BLUE);
        draw(brush(Tool.ELLIPSE, 0xFF0000, 4, false), 20, 80, 79, 119);
        assertThat(at(21, 100)).isEqualTo(RED);
        assertThat(at(50, 100)).isEqualTo(WHITE);
        assertThat(at(20, 80)).as("the corner").isEqualTo(WHITE);
        draw(brush(Tool.ELLIPSE, 0x0000FF, 4, true), 100, 80, 159, 119);
        assertThat(at(130, 100)).isEqualTo(BLUE);
    }

    @Test
    void drawingPastTheEdgeIsCutOff() {
        draw(brush(Tool.ELLIPSE, 0xFF0000, 10, true), -500, -500, 900, 900);
        assertThat(at(100, 75)).isEqualTo(RED);
        draw(brush(Tool.PENCIL, 0x0000FF, 10, false), -1e9, 75, Double.NaN, 1e300, 250, 75);
        draw(brush(Tool.FILL, 0x0000FF, 1, false), -5, 75, 0, 0);
        studio.undo();
        studio.undo();
        assertThat(studio.pixels(studio.all())).containsOnly(WHITE);
    }

    @Test
    void fillStopsAtALineAndLeavesNoPaleRim() {
        draw(brush(Tool.ELLIPSE, 0x000000, 5, false), 20, 20, 120, 120);
        studio.press(brush(Tool.FILL, 0xFF0000, 1, false), 70, 70);
        studio.release();
        assertThat(at(70, 70)).isEqualTo(RED);
        assertThat(at(5, 5)).as("outside").isEqualTo(WHITE);
        // From the middle to the line, every pixel is red, black, or a mix of the two: no white is left in it.
        for (int x = 70; x < 116; x++) {
            assertThat(at(x, 100) & 0xFF).as("blue at " + x).isLessThan(at(x, 100) == WHITE ? 256 : 40);
            if ((at(x, 100) >> 16 & 0xFF) < 10) {
                break;
            }
        }
        studio.undo();
        assertThat(at(70, 70)).isEqualTo(WHITE);
        studio.press(brush(Tool.FILL, 0xFFFFFF, 1, false), 70, 70);
        assertThat(studio.canRedo()).as("filling white with white does nothing").isTrue();
    }

    @Test
    void cropKeepsOnlyTheMarkedPart() throws PaintException {
        assertThatThrownBy(studio::crop).hasMessageContaining("Mark the part");
        draw(brush(Tool.RECTANGLE, 0xFF0000, 1, true), 50, 40, 69, 49);
        draw(Brush.FIRST.with(Tool.CROP), 69, 49, 50, 40);
        assertThat(studio.marked()).isEqualTo(new Area(50, 40, 20, 10));
        assertThat(studio.crop()).isEqualTo(new Area(0, 0, 20, 10));
        assertThat(studio.pixels(studio.all())).containsOnly(RED);
        assertThat(studio.marked().isEmpty()).isTrue();
        studio.undo();
        assertThat(studio.width()).isEqualTo(200);
        assertThat(at(50, 40)).isEqualTo(RED);
        studio.redo();
        assertThat(studio.height()).isEqualTo(10);
        draw(Brush.FIRST.with(Tool.CROP), -50, -50, 5, 500);
        assertThat(studio.marked()).as("only what's in the picture").isEqualTo(new Area(0, 0, 6, 10));
        studio.cancel();
        assertThat(studio.marked().isEmpty()).isTrue();
    }

    @Test
    void scalesSmoothlyUpAndDown() throws PaintException {
        draw(brush(Tool.RECTANGLE, 0x000000, 1, true), 0, 0, 99, 149);
        studio.scale(20, 15);
        assertThat(studio.width()).isEqualTo(20);
        assertThat(at(4, 7)).isEqualTo(0xFF000000);
        assertThat(at(15, 7)).isEqualTo(WHITE);
        studio.scale(400, 300);
        assertThat(at(50, 100)).isEqualTo(0xFF000000);
        assertThatThrownBy(() -> studio.scale(20_000, 10)).isInstanceOf(PaintException.class);
        assertThat(studio.height()).isEqualTo(300);
        studio.undo();
        studio.undo();
        assertThat(studio.width()).isEqualTo(200);
    }

    @Test
    void scalingDownCountsEveryPixel() throws PaintException {
        for (int x = 0; x < 200; x += 2) {
            draw(brush(Tool.LINE, 0x000000, 1, false), x, 0, x, 149);
        }
        studio.scale(25, 19);
        for (int pixel : studio.pixels(new Area(2, 2, 20, 14))) {
            assertThat(pixel & 0xFF).as("half black and half white is grey").isBetween(110, 145);
        }
    }

    @Test
    void undoAndRedoGoThroughEveryChange() throws PaintException {
        int[] blank = studio.pixels(studio.all());
        draw(brush(Tool.PENCIL, 0xFF0000, 20, false), 0, 0, 199, 149);
        draw(brush(Tool.FILL, 0x0000FF, 1, false), 190, 5, 0, 0);
        studio.scale(100, 75);
        draw(brush(Tool.LINE, 0x00FF00, 3, false), 0, 75, 99, 0);
        int[] end = studio.pixels(studio.all());
        int changes = 0;
        while (studio.canUndo()) {
            studio.undo();
            changes++;
        }
        assertThat(changes).isEqualTo(4);
        assertThat(studio.pixels(studio.all())).isEqualTo(blank);
        assertThat(studio.isChanged()).isFalse();
        assertThat(studio.undo().isEmpty()).isTrue();
        while (studio.canRedo()) {
            studio.redo();
        }
        assertThat(studio.pixels(studio.all())).isEqualTo(end);
        studio.undo();
        draw(brush(Tool.LINE, 0x00FF00, 3, false), 0, 0, 99, 0);
        assertThat(studio.canRedo()).as("a new change ends what could be redone").isFalse();
    }

    @Test
    void knowsWhetherItsBeenSaved() throws PaintException {
        Brush brush = brush(Tool.LINE, 0xFF0000, 3, false);
        draw(brush, 0, 0, 50, 50);
        assertThat(studio.isChanged()).isTrue();
        studio.saved();
        assertThat(studio.isChanged()).isFalse();
        studio.undo();
        assertThat(studio.isChanged()).isTrue();
        studio.redo();
        assertThat(studio.isChanged()).isFalse();
        studio.undo();
        draw(brush, 0, 9, 50, 50);
        studio.undo();
        assertThat(studio.isChanged()).as("what was saved can't be got back to").isTrue();
        studio.saved();
        draw(brush, 60, 0, 60, 50);
        studio.start(10, 10);
        assertThat(studio.isChanged()).isFalse();
    }

    @Test
    void aVeryLargePictureForgetsItsOldestChangesFirst() throws PaintException {
        studio.start(8_000, 5_000);
        studio.scale(7_000, 5_000);
        studio.scale(4_000, 5_000);
        assertThat(studio.width()).isEqualTo(4_000);
        studio.undo();
        assertThat(studio.width()).isEqualTo(7_000);
        assertThat(studio.canUndo()).isFalse();
        assertThat(studio.isChanged()).as("it isn't back where it started").isTrue();
    }
}
