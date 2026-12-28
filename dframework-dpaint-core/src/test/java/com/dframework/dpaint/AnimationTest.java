package com.dframework.dpaint;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Making an animation: its frames, their order, their times and how often it repeats. */
class AnimationTest {

    private static final int RED = 0xFFFF0000;
    private static final int GREEN = 0xFF00FF00;
    private static final int BLUE = 0xFF0000FF;
    private static final int WHITE = 0xFFFFFFFF;

    private final Studio studio = new Studio();

    @BeforeEach
    void anAnimation() throws PaintException {
        studio.start(20, 10, true);
    }

    private void fill(int colour) {
        studio.press(new Brush(Tool.RECTANGLE, colour & 0xFFFFFF, 1, true, false), 0, 0);
        studio.drag(20, 10);
        studio.release();
    }

    private int at(int x, int y) {
        return studio.image().getRGB(x, y);
    }

    /** What's seen in each frame, in its corner. */
    private List<Integer> seen() {
        List<Integer> seen = new ArrayList<>();
        for (int i = 0; i < studio.picture().frames(); i++) {
            seen.add(studio.picture().flat(i).getRGB(0, 0));
        }
        return seen;
    }

    /** Red, green and blue, with the last shown. */
    private void threeFrames() throws PaintException {
        fill(RED);
        studio.addFrame();
        fill(GREEN);
        studio.addFrame();
        fill(BLUE);
    }

    @Test
    void aNewAnimationHasOneBlankFrame() {
        assertThat(studio.picture().isAnimation()).isTrue();
        assertThat(studio.picture().frames()).isEqualTo(1);
        assertThat(studio.picture().loops()).isZero();
        assertThat(studio.isChanged()).isFalse();
        assertThat(PictureFile.Kind.best(studio.picture(), null)).isEqualTo(PictureFile.Kind.GIF);
    }

    @Test
    void framesAreAddedCopiedAndDeleted() throws PaintException {
        threeFrames();
        assertThat(seen()).containsExactly(RED, GREEN, BLUE);
        studio.showFrame(0);
        studio.addFrame();
        assertThat(studio.frame()).isEqualTo(1);
        assertThat(seen()).as("a blank one after the one that was seen").containsExactly(RED, WHITE, GREEN, BLUE);
        studio.removeFrame();
        assertThat(studio.frame()).as("the next one").isEqualTo(1);
        studio.copyFrame();
        assertThat(seen()).containsExactly(RED, GREEN, GREEN, BLUE);
        fill(WHITE);
        assertThat(seen()).as("a copy is separate").containsExactly(RED, GREEN, WHITE, BLUE);
        studio.showFrame(3);
        studio.removeFrame();
        assertThat(studio.frame()).as("the last is gone, so the one before").isEqualTo(2);
        assertThat(seen()).containsExactly(RED, GREEN, WHITE);
    }

    @Test
    void theOnlyFrameStays() throws PaintException {
        fill(RED);
        assertThatThrownBy(studio::removeFrame).isInstanceOf(PaintException.class).hasMessageContaining("only frame");
        assertThat(at(0, 0)).isEqualTo(RED);
        studio.addFrame();
        studio.removeFrame();
        assertThat(studio.picture().frames()).isEqualTo(1);
        assertThat(studio.picture().isAnimation()).isTrue();
        assertThatThrownBy(studio::removeFrame).hasMessageContaining("only frame");
        studio.start(5, 5);
        assertThatThrownBy(studio::removeFrame).as("nor has a still picture another").hasMessageContaining("only frame");
    }

    @Test
    void framesAreReorderedWithTheirTimes() throws PaintException {
        threeFrames();
        studio.time(new Timing(0.5, false, 100, true, 0));
        studio.moveFrame(-1);
        assertThat(studio.frame()).as("it stays in sight").isEqualTo(1);
        assertThat(seen()).containsExactly(RED, BLUE, GREEN);
        assertThat(studio.picture().delays()).containsExactly(10, 50, 10);
        studio.moveFrame(-10);
        assertThat(seen()).containsExactly(BLUE, RED, GREEN);
        assertThat(studio.moveFrame(-1)).isEqualTo(Area.NONE);
        studio.moveFrame(Integer.MAX_VALUE);
        assertThat(seen()).containsExactly(RED, GREEN, BLUE);
    }

    @Test
    void timesAreForOneFrameOrAll() throws PaintException {
        threeFrames();
        studio.time(new Timing(0.4, false, 100, true, 0));
        assertThat(studio.picture().delays()).containsExactly(10, 10, 40);
        studio.time(new Timing(0.4, false, 200, true, 0));
        assertThat(studio.picture().delays()).as("twice as fast, with the last still the longest").containsExactly(5, 5, 20);
        studio.time(new Timing(0.2, false, 1000, true, 0));
        assertThat(studio.picture().delays()).as("no faster than a GIF can be").containsExactly(2, 2, 2);
        studio.time(new Timing(1, true, 100, true, 0));
        assertThat(studio.picture().delays()).containsExactly(100, 100, 100);
        assertThat(studio.time(Timing.of(studio.picture(), 0))).as("nothing changed").isEqualTo(Area.NONE);
        assertThat(new Timing(Double.NaN, false, 0, false, -4)).isEqualTo(new Timing(0.02, false, 10, false, 0));
        studio.start(5, 5);
        assertThatThrownBy(() -> studio.time(new Timing(1, true, 100, true, 0))).hasMessageContaining("Add a frame first");
    }

    @Test
    void aTimeThatIsntChangedStaysAsItsFileHadIt() throws PaintException {
        threeFrames();
        studio.open(new PictureFile.Opened(studio.picture().withTiming(List.of(0, 20, 1), 0), ""));
        studio.time(new Timing(0.1, false, 100, false, 2));
        assertThat(studio.picture().delays()).containsExactly(0, 20, 1);
        assertThat(studio.picture().loops()).isEqualTo(2);
    }

    @Test
    void everyChangeIsUndoneAndRedone() throws PaintException {
        fill(RED);
        studio.saved();
        List<Picture> before = new ArrayList<>();
        List<Runnable> steps = List.of(() -> tried(studio::addFrame), () -> fill(GREEN), () -> tried(studio::copyFrame),
                () -> fill(BLUE), () -> studio.moveFrame(-2), () -> tried(() -> studio.time(new Timing(1, true, 50, false, 3))),
                () -> tried(studio::removeFrame));
        List<List<Integer>> looks = new ArrayList<>();
        for (Runnable step : steps) {
            before.add(studio.picture());
            looks.add(seen());
            step.run();
        }
        List<Integer> last = seen();
        Picture made = studio.picture();
        for (int i = steps.size() - 1; i >= 0; i--) {
            studio.undo();
            assertThat(seen()).as("before step " + i).isEqualTo(looks.get(i));
            assertThat(studio.picture()).isEqualTo(before.get(i));
        }
        assertThat(studio.isChanged()).isFalse();
        for (int i = 0; i < steps.size(); i++) {
            studio.redo();
        }
        assertThat(seen()).isEqualTo(last);
        assertThat(studio.picture()).isEqualTo(made);
    }

    private interface Step {
        Object run() throws PaintException;
    }

    private static void tried(Step step) {
        try {
            step.run();
        } catch (PaintException e) {
            throw new AssertionError(e);
        }
    }

    @Test
    void aLayerInEveryFrameStaysThere() throws PaintException {
        fill(RED);
        studio.addLayer();
        studio.press(new Brush(Tool.RECTANGLE, 0x0000FF, 1, true, false), 10, 0);
        studio.drag(15, 10);
        studio.release();
        studio.addFrame();
        assertThat(studio.picture().layers().getFirst().isAnimated()).as("the background is in both").isFalse();
        assertThat(studio.picture().layers().getLast().isAnimated()).as("the layer that was drawn on moves").isTrue();
        assertThat(at(0, 0)).isEqualTo(RED);
        assertThat(at(12, 5)).as("nothing's on it in the new frame").isEqualTo(RED);
        studio.choose(0);
        studio.copyFrame();
        assertThat(studio.picture().layers()).extracting(each -> each.pictures().size())
                .as("the one that moves still does, whichever is drawn on").containsExactly(1, 3);
        studio.moveFrame(-2);
        studio.removeFrame();
        assertThat(studio.picture().layers()).extracting(each -> each.pictures().size()).containsExactly(1, 2);
        assertThat(studio.picture().flat(0).getRGB(12, 5)).isEqualTo(BLUE);
    }

    @Test
    void aStillPictureBecomesAnAnimation() throws PaintException {
        studio.start(20, 10);
        fill(RED);
        studio.copyFrame();
        fill(GREEN);
        assertThat(seen()).containsExactly(RED, GREEN);
        assertThat(studio.picture().delays()).containsExactly(10, 10);
        studio.undo();
        studio.undo();
        assertThat(studio.picture().isAnimation()).isFalse();
    }

    @Test
    void aGifKeepsItAll() throws Exception {
        threeFrames();
        studio.time(new Timing(0.5, false, 100, false, 4));
        studio.moveFrame(-2);
        for (int times : new int[] {4, 0, 300, -1}) {
            studio.time(new Timing(0.5, false, 100, times == -1, Math.max(0, times)));
            studio.open(PictureFile.open(PictureFile.bytes(studio.picture(), 0, PictureFile.Kind.GIF)));
            assertThat(seen()).containsExactly(BLUE, RED, GREEN);
            assertThat(studio.picture().delays()).containsExactly(50, 10, 10);
            assertThat(studio.picture().loops()).isEqualTo(times == -1 ? 0 : times == 0 ? Gif.ONCE : times);
        }
    }

    @Test
    void itPlaysAsOftenAsItSays() throws PaintException {
        threeFrames();
        studio.time(new Timing(0.1, true, 100, false, 1));
        assertThat(played(10)).as("twice in all, from the start").containsExactly(0, 1, 2, 0, 1, 2);
        studio.time(new Timing(0.1, true, 100, false, 0));
        assertThat(played(10)).containsExactly(0, 1, 2);
        studio.showFrame(1);
        assertThat(played(10)).as("from the one that's seen").containsExactly(1, 2);
        studio.time(new Timing(0.1, true, 100, true, 0));
        assertThat(played(6)).as("for ever").containsExactly(2, 0, 1, 2, 0, 1);
    }

    private List<Integer> played(int most) {
        Player player = new Player(studio);
        List<Integer> played = new ArrayList<>();
        for (int frame = player.start(); frame >= 0 && played.size() < most; frame = player.next()) {
            studio.showFrame(frame);
            played.add(frame);
        }
        return played;
    }

    @Test
    void thereIsALimitToHowMuchItHolds() throws PaintException {
        BufferedImage one = new BufferedImage(1_000, 1_000, BufferedImage.TYPE_INT_ARGB);
        studio.open(new PictureFile.Opened(new Picture(1_000, 1_000, List.of(new Layer("Animation", true, 100, false,
                Collections.nCopies(150, one))), Collections.nCopies(150, 10), 0), ""));
        assertThatThrownBy(studio::addFrame).isInstanceOf(PaintException.class).hasMessageContaining("150 million");
        assertThat(studio.picture().frames()).isEqualTo(150);
    }
}
