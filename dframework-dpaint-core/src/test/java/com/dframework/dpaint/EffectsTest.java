package com.dframework.dpaint;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Arrays;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Hiding a part, sepia, shadows and outlined words. */
class EffectsTest {

    private static final int WHITE = 0xFFFFFFFF;
    private static final int RED = 0xFFFF0000;
    private static final Shadow HARD = Shadow.USUAL.with(Shadow.Kind.SOFTNESS, 0).with(Shadow.Kind.STRENGTH, 100)
            .with(Shadow.Kind.ACROSS, 10).with(Shadow.Kind.DOWN, 5);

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

    private void draw(Tool tool, int colour, double... places) {
        studio.press(new Brush(tool, colour, 1, true, false), places[0], places[1]);
        studio.drag(Arrays.copyOfRange(places, 2, places.length));
        studio.release();
    }

    /** Whether it's one change, which undoes, and comes back the same. */
    private void undoes(int[] before) {
        int[] after = now();
        assertThat(after).isNotEqualTo(before);
        studio.undo();
        assertThat(now()).isEqualTo(before);
        studio.redo();
        assertThat(now()).isEqualTo(after);
    }

    private static Filters only(Filters.Kind kind, int amount) {
        return Filters.NONE.with(kind, amount);
    }

    @Test
    void pixelateMakesBlocksOfOneColourInTheSelectedPart() throws PaintException {
        for (int x = 0; x < 200; x += 2) {
            draw(Tool.LINE, 0x000000, x, 0, x, 149);
        }
        int[] before = now();
        draw(Tool.SELECT, 0, 20, 20, 59, 44);
        studio.filter(only(Filters.Kind.PIXELATE, 10));
        assertThat(at(25, 22) & 0xFF).as("half black, half white").isBetween(126, 129);
        assertThat(at(20, 20)).isEqualTo(at(29, 29));
        assertThat(at(59, 44)).as("a part of a block").isEqualTo(at(50, 40));
        assertThat(at(18, 20)).isEqualTo(before[20 * 200 + 18]);
        studio.keepFilters(false);
        undoes(before);
        assertThat(Filters.NONE.with(Filters.Kind.PIXELATE, 1).isNone()).isTrue();
    }

    @Test
    void pixelateAndBlurKeepToWhatTheLassoSelects() throws PaintException {
        draw(Tool.RECTANGLE, 0xFF0000, 0, 0, 50, 149);
        for (Filters.Kind kind : new Filters.Kind[] {Filters.Kind.PIXELATE, Filters.Kind.BLUR}) {
            int[] before = now();
            draw(Tool.LASSO, 0, 30, 30, 90, 30, 30, 90);
            studio.filter(only(kind, 30));
            assertThat(now()).isNotEqualTo(before);
            assertThat(at(80, 80)).as("in the box, but not in the line").isEqualTo(WHITE);
            assertThat(at(35, 88)).isEqualTo(RED);
            studio.cancel();
            assertThat(now()).isEqualTo(before);
        }
    }

    @Test
    void pixelateCountsSeeThroughPixelsForLess() throws PaintException {
        studio.addLayer();
        draw(Tool.RECTANGLE, 0xFF0000, 0, 0, 4, 9);
        studio.filter(only(Filters.Kind.PIXELATE, 10));
        int[] layer = Picture.pixels(studio.picture().layers().get(1).picture(0));
        assertThat(layer[0]).as("half as solid, and still red").isEqualTo(0x80FF0000);
        assertThat(layer[50]).isZero();
    }

    @Test
    void sepiaIsBrownAndCanBePartOfTheWay() throws PaintException {
        draw(Tool.RECTANGLE, 0x808080, 0, 0, 199, 149);
        studio.filter(only(Filters.Kind.SEPIA, 100));
        assertThat(at(5, 5)).isEqualTo(0xFFAD9A78);
        studio.filter(only(Filters.Kind.SEPIA, 50));
        assertThat(at(5, 5) >> 16 & 0xFF).isBetween(0x80, 0xAD);
        studio.filter(Filters.NONE);
        assertThat(at(5, 5)).isEqualTo(0xFF808080);
    }

    @Test
    void aSelectedPartGetsAShadowAndMovesWithIt() throws PaintException {
        draw(Tool.RECTANGLE, 0xFF0000, 50, 50, 79, 79);
        int[] before = now();
        draw(Tool.SELECT, 0, 50, 50, 79, 79);
        studio.shadow(HARD);
        studio.shadow(HARD.withColour(0x0000FF));
        assertThat(at(60, 60)).isEqualTo(RED);
        assertThat(at(85, 82)).isEqualTo(0xFF0000FF);
        assertThat(at(55, 82)).isEqualTo(WHITE);
        studio.shadow(null);
        assertThat(now()).isEqualTo(before);
        assertThat(studio.canRedo()).isFalse();
        assertThat(studio.marked()).isEqualTo(new Area(50, 50, 30, 30));

        studio.shadow(HARD);
        studio.keepShadow(false);
        undoes(before);
        studio.undo();
        draw(Tool.SELECT, 0, 50, 50, 79, 79);
        studio.shadow(HARD);
        studio.keepShadow(false);
        draw(Tool.SELECT, 0, 60, 60, 60, 20);
        assertThat(at(60, 20)).isEqualTo(RED);
        assertThat(at(85, 42)).isEqualTo(0xFF000000);
        assertThat(at(85, 82)).isEqualTo(WHITE);
        studio.undo();
        assertThat(now()).isEqualTo(before);
    }

    @Test
    void aSoftShadowFades() throws PaintException {
        draw(Tool.RECTANGLE, 0xFF0000, 50, 50, 99, 99);
        draw(Tool.SELECT, 0, 50, 50, 99, 99);
        studio.shadow(HARD.with(Shadow.Kind.SOFTNESS, 4).with(Shadow.Kind.DOWN, 0));
        int near = at(102, 75) & 0xFF;
        int far = at(112, 75) & 0xFF;
        assertThat(near).isLessThan(60);
        assertThat(far).isBetween(near + 1, 254);
        assertThat(at(130, 75)).isEqualTo(WHITE);
    }

    @Test
    void aLassoedPartsShadowHasItsShape() throws PaintException {
        draw(Tool.RECTANGLE, 0xFF0000, 0, 0, 100, 100);
        int[] before = now();
        draw(Tool.LASSO, 0, 60, 60, 120, 60, 60, 120);
        studio.shadow(HARD.with(Shadow.Kind.ACROSS, -20).with(Shadow.Kind.DOWN, 0));
        assertThat(at(45, 62)).isEqualTo(0xFF000000);
        assertThat(at(45, 118)).as("above the picture's red, and in the shape").isEqualTo(WHITE);
        assertThat(studio.holds(45, 62)).isTrue();
        assertThat(studio.holds(110, 110)).isFalse();
        studio.cancel();
        assertThat(now()).isEqualTo(before);
    }

    @Test
    void wordsHaveAShadowOfTheirLettersEvenOnceMoved() throws PaintException {
        int[] blank = now();
        studio.write(new Words("I", "SansSerif", 60, true, false), 0xFF0000, 40, 30);
        int[] plain = now();
        draw(Tool.SELECT, 0, 45, 50, 50, 50);
        int[] moved = now();
        studio.filter(Filters.NONE);   // as opening Filters does, and closing it again
        studio.keepFilters(false);
        studio.shadow(HARD);
        long dark = Arrays.stream(now()).filter(pixel -> pixel == 0xFF000000).count();
        assertThat(dark).isBetween(100L, 900L);   // a letter's worth, not a box's
        studio.cancel();
        assertThat(now()).isEqualTo(moved);
        studio.undo();
        assertThat(now()).isEqualTo(blank).isNotEqualTo(plain);
    }

    @Test
    void aLayersShadowIsBelowWhatIsOnIt() throws PaintException {
        assertThatThrownBy(() -> studio.shadow(HARD)).hasMessageContaining("fills the picture");
        studio.addLayer();
        assertThatThrownBy(() -> studio.shadow(HARD)).hasMessageContaining("nothing on this layer");
        draw(Tool.RECTANGLE, 0xFF0000, 50, 50, 79, 79);
        int[] before = now();
        studio.shadow(HARD.with(Shadow.Kind.ACROSS, 40));
        studio.shadow(HARD);
        assertThat(at(60, 60)).isEqualTo(RED);
        assertThat(at(85, 82)).isEqualTo(0xFF000000);
        assertThat(at(115, 82)).as("the first try").isEqualTo(WHITE);
        studio.shadow(null);
        assertThat(now()).isEqualTo(before);
        studio.shadow(HARD);
        studio.keepShadow(true);
        undoes(before);
        studio.showLayer(1, false);
        assertThatThrownBy(() -> studio.shadow(HARD)).hasMessageContaining("Show it first");
    }

    @Test
    void aLayersShadowCanBeOnEveryFrame() throws PaintException {
        studio.addLayer();
        draw(Tool.RECTANGLE, 0xFF0000, 50, 50, 79, 79);
        studio.copyFrame();
        studio.shadow(HARD);
        studio.keepShadow(true);
        studio.showFrame(0);
        assertThat(at(85, 82)).isEqualTo(0xFF000000);
        studio.undo();
        studio.showFrame(0);
        assertThat(at(85, 82)).isEqualTo(WHITE);
    }

    @Test
    void aShadowTriedThenLeftDoesntStay() throws PaintException {
        draw(Tool.RECTANGLE, 0xFF0000, 50, 50, 79, 79);
        int[] before = now();
        draw(Tool.SELECT, 0, 50, 50, 79, 79);
        studio.shadow(HARD);
        studio.filter(only(Filters.Kind.SEPIA, 100));
        studio.shadow(HARD);
        studio.cancel();
        assertThat(now()).isEqualTo(before);
        draw(Tool.SELECT, 0, 50, 50, 79, 79);
        studio.shadow(HARD);
        studio.undo();
        assertThat(at(60, 60)).isEqualTo(WHITE);
    }

    @Test
    void wordsAreTriedAndThenWrittenAsOneChange() throws PaintException {
        int[] before = now();
        studio.tryWords(new Words("Hey", "SansSerif", 40, true, false), 0xFF0000, 20, 20);
        assertThat(now()).isNotEqualTo(before);
        assertThat(studio.canUndo()).isFalse();
        studio.tryWords(new Words(" ", "SansSerif", 40, true, false), 0xFF0000, 20, 20);
        assertThat(now()).isEqualTo(before);
        studio.tryWords(new Words("Hey", "SansSerif", 40, true, false), 0xFF0000, 20, 20);
        studio.cancel();
        assertThat(now()).isEqualTo(before);
        studio.tryWords(new Words("Hey", "SansSerif", 50, true, false), 0xFF0000, 20, 20);
        studio.write(new Words("He", "SansSerif", 40, true, false), 0xFF0000, 20, 20);
        undoes(before);
        studio.undo();
        assertThat(studio.canUndo()).isFalse();
    }

    @Test
    void outlinedWordsHaveALineRoundEachLetter() throws PaintException {
        Words plain = new Words("I", "SansSerif", 80, true, false);
        Words outlined = new Words("I", "SansSerif", 80, true, false, 6, 0x0000FF);
        assertThat(outlined.draw(0).getWidth()).isEqualTo(plain.draw(0).getWidth() + 12);
        studio.write(outlined, 0xFF0000, 20, 20);
        int[] all = now();
        assertThat(Arrays.stream(all).filter(pixel -> pixel == RED).count()).isGreaterThan(300);
        assertThat(Arrays.stream(all).filter(pixel -> pixel == 0xFF0000FF).count()).isGreaterThan(300);
        assertThat(new Words("", "Serif", 20, false, false, 99, 0).outline()).isEqualTo(Words.THICKEST_OUTLINE);
    }
}
