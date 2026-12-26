package com.dframework.orbits;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.dframework.escape.Planet;
import com.dframework.relativity.Pen;

/** The pictures, drawn with a pen that records what it draws, at sizes from small to large. */
class OrbitDrawingsTest {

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
            for (double height : new double[] {0, 400_000, 5_000_000, 35_786_000, Orbit.MAX_HEIGHT}) {
                Orbit at = new Orbit(planet, height, 0);
                for (double fraction : new double[] {0, 0.3, 0.8, 0.97, 1, 1.2, 1.4, Math.sqrt(2), 1.5, 3}) {
                    Orbit orbit = at.withSpeed(Math.min(Orbit.MAX_SPEED, at.circularSpeed() * fraction));
                    for (double[] size : SIZES) {
                        Recording path = new Recording(size[0], size[1]);
                        OrbitDrawings.path(path, size[0], size[1], orbit);
                        assertThat(path.outside).as("path, %s at %s km, %s, %s", planet, height / 1000, fraction,
                                size[0]).isEmpty();
                        Recording graph = new Recording(size[0], size[1]);
                        OrbitDrawings.heightGraph(graph, size[0], size[1], orbit);
                        assertThat(graph.outside).as("graph, %s at %s km, %s, %s", planet, height / 1000, fraction,
                                size[0]).isEmpty();
                    }
                }
            }
        }
    }

    @Test
    void thePathSaysWhatHappens() {
        Orbit at400 = new Orbit(Planet.EARTH, 400_000, 0);
        Recording falls = new Recording(480, 300);
        OrbitDrawings.path(falls, 480, 300, at400.withSpeed(7_000));
        assertThat(falls.words).contains(OrbitText.PATH_HEADING, "Earth", OrbitText.ENGINES_STOP, OrbitText.LANDS);

        Recording ellipse = new Recording(480, 300);
        OrbitDrawings.path(ellipse, 480, 300, at400.withSpeed(9_000));
        assertThat(ellipse.words).anyMatch(w -> w.startsWith("Highest: "));

        Recording leaves = new Recording(480, 300);
        OrbitDrawings.path(leaves, 480, 300, at400.withSpeed(12_000));
        assertThat(leaves.words).contains(OrbitText.LEAVES);
    }

    @Test
    void theGraphMarksBothSpeeds() {
        Recording graph = new Recording(480, 300);
        Orbit orbit = new Orbit(Planet.MARS, 400_000, 3_800);
        OrbitDrawings.heightGraph(graph, 480, 300, orbit);
        assertThat(graph.words).contains(OrbitText.GRAPH_HEADING, OrbitText.HEIGHT_AXIS, OrbitText.yourSpeed(orbit),
                OrbitText.atCircular(orbit), OrbitText.atEscape(orbit), OrbitText.farSide(orbit))
                .anyMatch(w -> w.startsWith("Time since the engines stopped, in "));
        assertThat(graph.lines).isGreaterThan(10);
    }
}
