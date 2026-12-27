package com.dframework.dvisualiser;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** The ranges chosen, the points to plot and the drawing. */
class GraphTest {

    private static Graph graph(Range x, String... equations) throws EquationException {
        List<Graph.Plot> plots = new ArrayList<>();
        for (String equation : equations) {
            plots.add(new Graph.Plot(Equation.read(equation), plots.size()));
        }
        return Graph.of(plots, Map.of(), x, null);
    }

    private static List<Curve.Piece> pieces(Range x, String equation) throws EquationException {
        return graph(x, equation).curves().get(0).pieces();
    }

    @Test
    void theRangeChosenShowsWhereTheCurvesAre() throws Exception {
        Range usual = new Range(-10, 10);
        for (String equation : List.of("x^2", "2x + 1", "sin(x)", "tan(x)", "1/x", "5", "0", "2^x", "sqrt(x)", "sqrt(-1)",
                "1/(x-0.003)", "1/x^2")) {
            assertThat(graph(null, equation).x()).as(equation).isEqualTo(usual);
        }
        assertThat(graph(null).x()).isEqualTo(usual);
        assertThat(graph(null, "(x-50)^2").x()).isEqualTo(new Range(40, 60));
        assertThat(graph(null, "sqrt(x-300)").x().holds(300)).isTrue();
        assertThat(graph(null, "1/(x-50.03)").x().span()).isGreaterThan(10);
        Range both = graph(null, "(x-50)^2", "x").x();
        assertThat(both.holds(0) && both.holds(50)).isTrue();
        assertThat(both.span()).isLessThan(150);
        Range roots = graph(null, "(x-5)(x-60)").x();
        assertThat(roots.holds(5) && roots.holds(60)).isTrue();
        Range small = graph(null, "sqrt(0.01-x^2)").x();
        assertThat(small.holds(-0.1) && small.holds(0.1)).isTrue();
        assertThat(small.span()).isLessThan(1);
    }

    @Test
    void theRangeOfYHoldsTheCurveButNotAShootingOffThatFlattensIt() throws Exception {
        Range square = graph(null, "x^2").y();
        assertThat(square.from()).isBetween(-10.0, 0.0);
        assertThat(square.to()).isBetween(100.0, 110.0);
        assertThat(graph(null, "1/x").y().span()).isLessThan(12);
        assertThat(graph(null, "tan(x)").y().span()).isLessThan(60);
        assertThat(graph(null, "5").y().holds(0)).isTrue();
        assertThat(graph(null, "x^2 + 100000").y().holds(0)).isFalse();
    }

    @Test
    void aCurveIsBrokenWhereItJumpsAndNotWhereItsOnlySteep() throws Exception {
        Range x = new Range(-10, 10);
        assertThat(pieces(x, "x^2")).hasSize(1);
        assertThat(pieces(x, "1/x")).hasSize(2);
        assertThat(pieces(x, "1/(x-0.0001)")).hasSize(2);
        assertThat(pieces(x, "tan(x)")).hasSize(7);
        assertThat(pieces(x, "abs(x)/x")).hasSize(2);
        Graph tan = graph(x, "tan(x)");
        for (Curve.Piece piece : tan.curves().get(0).pieces().subList(1, 6)) {
            assertThat(piece.ys()[0]).as("reaches the bottom").isLessThan(tan.y().from());
            assertThat(piece.ys()[piece.ys().length - 1]).as("reaches the top").isGreaterThan(tan.y().to());
            assertThat(piece.xs()).isSorted();
        }
        assertThat(pieces(new Range(-1000, 1000), "x^3")).hasSize(1);
        assertThat(pieces(x, "abs(1000x)")).hasSize(1);
        assertThat(pieces(x, "sqrt(-1)")).isEmpty();
    }

    @Test
    void aJumpIsStillOneWhateverTheRangeOfY() throws Exception {
        for (Range y : new Range[] {new Range(-1000, 1000), new Range(-0.5, 0.5), new Range(1, 1.5)}) {
            Graph step = Graph.of(List.of(new Graph.Plot(Equation.read("abs(x)/x"), 0)), Map.of(), new Range(-10, 10), y);
            assertThat(step.y()).isEqualTo(y);
            assertThat(step.curves().get(0).pieces()).as(y.toString()).hasSize(2);
            Graph steep = Graph.of(List.of(new Graph.Plot(Equation.read("x^3"), 0)), Map.of(), new Range(-100, 100), y);
            assertThat(steep.curves().get(0).pieces()).as(y.toString()).hasSize(1);
        }
    }

    @Test
    void aCurveStartsAndStopsExactlyWhereItsValuesDo() throws Exception {
        Curve.Piece half = pieces(new Range(-7.3, 7.1), "sqrt(25 - x^2)").get(0);
        assertThat(half.xs()[0]).isCloseTo(-5, within(1e-9));
        assertThat(half.xs()[half.xs().length - 1]).isCloseTo(5, within(1e-9));
        assertThat(half.ys()[0]).isCloseTo(0, within(1e-4));
        assertThat(half.xs()).isSorted();
    }

    @Test
    void theNumbersOnAnAxisAreRound() {
        assertThat(Ticks.step(20, 10)).isEqualTo(2);
        assertThat(Ticks.step(1, 4)).isEqualTo(0.5);
        assertThat(Ticks.in(new Range(-1, 1), 0.5)).containsExactly(-1.0, -0.5, 0.0, 0.5, 1.0);
        assertThat(Ticks.label(0.30000000000000004, 0.1)).isEqualTo("0.3");
        assertThat(Ticks.label(-20, 10)).isEqualTo("-20");
        assertThat(Ticks.label(-1e-17, 0.1)).isEqualTo("0");
        assertThat(Ticks.label(2_500_000, 500_000)).isEqualTo("2.5e6");
        assertThat(Ticks.label(0.0000005, 0.0000005)).isEqualTo("5e-7");
    }

    /** Records what's drawn, with every letter 7 wide. */
    private static final class Notebook implements GraphPen {
        final List<String> texts = new ArrayList<>();
        final List<Integer> colours = new ArrayList<>();
        int polylines;
        double least = 1e9;
        double most = -1e9;

        @Override
        public void ink(Ink ink) {
        }

        @Override
        public void colour(int rgb) {
            colours.add(rgb);
        }

        @Override
        public boolean dark() {
            return false;
        }

        @Override
        public void line(double x1, double y1, double x2, double y2, double width) {
            assertThat(new double[] {x1, y1, x2, y2}).doesNotContain(Double.NaN);
        }

        @Override
        public void polyline(double[] xs, double[] ys, double width) {
            polylines++;
            assertThat(Arrays.stream(ys).allMatch(Double::isFinite)).isTrue();
        }

        @Override
        public void clip(double x, double y, double width, double height) {
        }

        @Override
        public void unclip() {
        }

        @Override
        public void text(String text, double x, double y) {
            texts.add(text);
            least = Math.min(least, x);
            most = Math.max(most, x + textWidth(text));
        }

        @Override
        public double textWidth(String text) {
            return 7 * text.length();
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

    @Test
    void drawsALegendTheNumbersAndEachCurveInItsOwnColour() throws Exception {
        Notebook pen = new Notebook();
        graph(null, "y = x^2", "y = 1/x", "y = " + "x+".repeat(100) + "1").draw(pen, 600, 400);
        assertThat(pen.texts).contains("y = x^2", "y = 1/x", "x", "y", "0", "-10", "10");
        assertThat(pen.texts).anyMatch(text -> text.endsWith("\u2026"));
        assertThat(pen.polylines).isEqualTo(4);
        assertThat(pen.colours).contains(Palette.rgb(0, false), Palette.rgb(1, false), Palette.rgb(2, false));
        assertThat(pen.least).isNotNegative();
        assertThat(pen.most).isLessThanOrEqualTo(600);
    }

    @Test
    void drawsAtAnySizeWithAnyRangeAndManyEquations() throws Exception {
        String[] many = new String[40];
        Arrays.fill(many, "y = x^2 + 3");
        Notebook pen = new Notebook();
        graph(new Range(100, 101), many).draw(pen, 500, 300);
        assertThat(pen.texts).anyMatch(text -> text.matches("and \\d+ more"));
        for (double[] size : new double[][] {{0, 0}, {30, 30}, {200, 100}, {3000, 2000}}) {
            graph(null, "x^3", "0", "tan(x)", "x^200").draw(new Notebook(), size[0], size[1]);
        }
    }
}
