package com.dframework.escape;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.dframework.relativity.Pen;

/** The pictures, drawn with a pen that records what it draws, at sizes from small to large. */
class EscapeDrawingsTest {

    /** Records the words and checks every mark stays inside the box. */
    static final class Recording implements Pen {
        final double width;
        final double height;
        final List<String> words = new ArrayList<>();
        final List<String> outside = new ArrayList<>();
        int lines;

        Recording(double width, double height) {
            this.width = width;
            this.height = height;
        }

        private void inside(String what, double x, double y) {
            if (x < -0.5 || x > width + 0.5 || y < -0.5 || y > height + 0.5) {
                outside.add(what + " at " + Math.round(x) + ", " + Math.round(y));
            }
        }

        @Override
        public void ink(Ink ink) {
        }

        @Override
        public void line(double x1, double y1, double x2, double y2, double lineWidth, boolean dashed) {
            lines++;
            inside("line", x1, y1);
            inside("line", x2, y2);
        }

        @Override
        public void polyline(double[] xs, double[] ys, double lineWidth) {
            lines++;
            for (int i = 0; i < xs.length; i++) {
                inside("polyline", xs[i], ys[i]);
            }
        }

        @Override
        public void polygon(double[] xs, double[] ys, boolean fill) {
            for (int i = 0; i < xs.length; i++) {
                inside("polygon", xs[i], ys[i]);
            }
        }

        @Override
        public void oval(double x, double y, double w, double h, boolean fill) {
            inside("oval", x, y);
            inside("oval", x + w, y + h);
        }

        @Override
        public void text(String text, double x, double y, boolean isBold) {
            words.add(text);
            inside("\"" + text + "\"", x, y - ascent());
            inside("\"" + text + "\"", x + textWidth(text, isBold), y);
        }

        @Override
        public double textWidth(String text, boolean isBold) {
            return text.length() * 6.5;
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

    private static final double[][] SIZES = {{200, 150}, {360, 190}, {480, 300}, {900, 400}};

    @Test
    void everythingStaysInsideItsBox() {
        for (Planet planet : Planet.values()) {
            for (double fraction : new double[] {0, 0.1, 0.5, 0.8, 0.95, 1, 1.3, 3}) {
                Launch launch = new Launch(planet, Math.min(Launch.MAX_SPEED, planet.escapeVelocity() * fraction));
                for (double[] size : SIZES) {
                    Recording path = new Recording(size[0], size[1]);
                    EscapeDrawings.path(path, size[0], size[1], launch);
                    assertThat(path.outside).as("path, %s at %s, %s", planet, fraction, size[0]).isEmpty();
                    Recording graph = new Recording(size[0], size[1]);
                    EscapeDrawings.heightGraph(graph, size[0], size[1], launch);
                    assertThat(graph.outside).as("graph, %s at %s, %s", planet, fraction, size[0]).isEmpty();
                }
            }
        }
    }

    @Test
    void thePathSaysWhatHappens() {
        Recording below = new Recording(480, 300);
        EscapeDrawings.path(below, 480, 300, new Launch(Planet.EARTH, 8_000));
        assertThat(below.words).contains(EscapeText.PATH_HEADING, "Earth").anyMatch(w -> w.startsWith("Highest: "));

        Recording above = new Recording(480, 300);
        EscapeDrawings.path(above, 480, 300, new Launch(Planet.EARTH, 12_000));
        assertThat(above.words).contains(EscapeText.KEEPS_GOING);

        Recording beyond = new Recording(480, 300);
        // Below escape velocity, but higher than the picture's 3 radii.
        EscapeDrawings.path(beyond, 480, 300, new Launch(Planet.EARTH, 10_500));
        assertThat(beyond.words).contains(EscapeText.HIGHER);
    }

    @Test
    void theGraphMarksEscapeVelocity() {
        Recording graph = new Recording(480, 300);
        Launch launch = new Launch(Planet.MARS, 4_000);
        EscapeDrawings.heightGraph(graph, 480, 300, launch);
        assertThat(graph.words).contains(EscapeText.GRAPH_HEADING, EscapeText.HEIGHT_AXIS,
                EscapeText.yourSpeed(launch), EscapeText.atEscapeVelocity(Planet.MARS), EscapeText.highest(launch))
                .anyMatch(w -> w.startsWith("Time since the engines stopped, in "));
        assertThat(graph.lines).isGreaterThan(10);
    }
}
