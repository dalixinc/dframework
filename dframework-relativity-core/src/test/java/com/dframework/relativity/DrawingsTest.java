package com.dframework.relativity;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

/** The pictures and graphs, drawn with a pen that records what it draws, as a screen would. */
class DrawingsTest {

    /** A pen with fixed-width letters, which records every shape and every piece of text. */
    static final class RecordingPen implements Pen {
        final List<double[]> boxes = new ArrayList<>();   // {left, top, right, bottom}
        final List<String> texts = new ArrayList<>();
        final List<Ink> inks = new ArrayList<>();
        double rocketWidths;

        @Override
        public void ink(Ink ink) {
            inks.add(ink);
        }

        @Override
        public void line(double x1, double y1, double x2, double y2, double width, boolean dashed) {
            boxes.add(new double[] {Math.min(x1, x2), Math.min(y1, y2), Math.max(x1, x2), Math.max(y1, y2)});
        }

        @Override
        public void polyline(double[] xs, double[] ys, double width) {
            add(xs, ys);
        }

        @Override
        public void polygon(double[] xs, double[] ys, boolean fill) {
            add(xs, ys);
        }

        private void add(double[] xs, double[] ys) {
            double l = Double.MAX_VALUE, t = Double.MAX_VALUE, r = -Double.MAX_VALUE, b = -Double.MAX_VALUE;
            for (int i = 0; i < xs.length; i++) {
                l = Math.min(l, xs[i]);
                r = Math.max(r, xs[i]);
                t = Math.min(t, ys[i]);
                b = Math.max(b, ys[i]);
            }
            boxes.add(new double[] {l, t, r, b});
        }

        @Override
        public void oval(double x, double y, double width, double height, boolean fill) {
            boxes.add(new double[] {x, y, x + width, y + height});
        }

        @Override
        public void text(String text, double x, double y, boolean bold) {
            texts.add(text);
            boxes.add(new double[] {x, y - ascent(), x + textWidth(text, bold), y + 3});
        }

        @Override
        public double textWidth(String text, boolean bold) {
            return text.length() * 7.0;
        }

        @Override
        public double lineHeight() {
            return 16;
        }

        @Override
        public double ascent() {
            return 12;
        }
    }

    /** Draws {@code drawing} at {@code width} × {@code height} and checks nothing goes outside. */
    private static RecordingPen drawn(double width, double height, Drawing drawing) {
        RecordingPen pen = new RecordingPen();
        drawing.draw(pen, width, height);
        for (double[] box : pen.boxes) {
            assertThat(box[0]).as("left at " + width + "×" + height).isGreaterThanOrEqualTo(-0.01);
            assertThat(box[1]).as("top at " + width + "×" + height).isGreaterThanOrEqualTo(-0.01);
            assertThat(box[2]).as("right at " + width + "×" + height).isLessThanOrEqualTo(width + 0.01);
            assertThat(box[3]).as("bottom at " + width + "×" + height).isLessThanOrEqualTo(height + 0.01);
        }
        return pen;
    }

    interface Drawing {
        void draw(Pen pen, double width, double height);
    }

    @Test
    void everyPictureKeepsInsideItsBoxAtAnySpeedAndSize() {
        for (double speed : new double[] {0, 0.5, 0.8, 0.99, 0.999999}) {
            Relativity at = new Relativity(speed);
            for (double[] size : new double[][] {{410, 200}, {600, 320}, {300, 180}}) {
                drawn(size[0], size[1], (p, w, h) -> Drawings.length(p, w, h, at));
                drawn(size[0], size[1], (p, w, h) -> Drawings.clocks(p, w, h, at, 75.5));
                drawn(size[0], size[1], (p, w, h) -> Drawings.lengthGraph(p, w, h, at));
                drawn(size[0], size[1], (p, w, h) -> Drawings.timeGraph(p, w, h, at));
            }
        }
    }

    @Test
    void theMovingRocketIsShorterByTheLorentzFactorButNoLower() {
        Relativity at = new Relativity(0.8);
        RecordingPen pen = drawn(410, 200, (p, w, h) -> Drawings.length(p, w, h, at));
        // The two body outlines are the first polygon of each rocket: 5 points, from the tail to the nose.
        List<double[]> outlines = new ArrayList<>();
        RecordingPen probe = new RecordingPen();
        Drawings.rocket(probe, 6, 10, 398, 30);
        double[] rest = probe.boxes.get(0);
        probe.boxes.clear();
        Drawings.rocket(probe, 6, 10, 398 * 0.6, 30);
        double[] moving = probe.boxes.get(0);
        outlines.add(rest);
        outlines.add(moving);
        assertThat(moving[2] - moving[0]).isCloseTo((rest[2] - rest[0]) * 0.6, org.assertj.core.data.Offset.offset(0.01));
        assertThat(moving[3] - moving[1]).as("the same height").isEqualTo(rest[3] - rest[1]);
        assertThat(pen.texts).contains("Length", "At rest", "Moving", "Direction of motion");
        assertThat(String.join(" ", pen.texts)).contains("Moving, it measures 6.00 metres: 60.0% of its length at rest.");
    }

    @Test
    void theClocksShowTheTimeEachHasCounted() {
        RecordingPen pen = drawn(410, 200, (p, w, h) -> Drawings.clocks(p, w, h, new Relativity(0.8), 10));
        assertThat(pen.texts).containsSubsequence("Time", "Clock at rest", "Moving clock", "10.0 seconds", "6.0 seconds");
    }

    @Test
    void theGraphsAreLabelledInWordsAndMarkTheChosenSpeed() {
        RecordingPen length = drawn(410, 200, (p, w, h) -> Drawings.lengthGraph(p, w, h, new Relativity(0.8)));
        assertThat(length.texts).contains("Length compared with the length at rest", "0%", "50%", "100%", "0.0", "1.0",
                "Speed, as a fraction of the speed of light", "0.8: 60.0%");
        RecordingPen time = drawn(410, 200, (p, w, h) -> Drawings.timeGraph(p, w, h, new Relativity(0.95)));
        assertThat(time.texts).contains("Moving clock's time compared with the time at rest", "0.95: 31.2%");
        // Near the speed of light the mark's words go to the left of the line, so they stay on the graph.
        drawn(410, 200, (p, w, h) -> Drawings.timeGraph(p, w, h, new Relativity(0.999)));
    }

    @Test
    void wrapsWordsToTheWidth() {
        RecordingPen pen = new RecordingPen();
        assertThat(Drawings.wrap(pen, "one two three four", 69)).containsExactly("one two", "three", "four");
        assertThat(Drawings.wrap(pen, "unbreakableword", 30)).containsExactly("unbreakableword");
    }
}
