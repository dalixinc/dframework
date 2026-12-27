package com.dframework.dvisualiser;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import org.junit.jupiter.api.Test;

/** Sine waves added together. */
class WavesTest {

    private final Waves waves = new Waves();

    private double sumAt(double x) {
        waves.setEachShown(false);
        waves.setTargetShown(false);
        Curve sum = waves.graph().curves().getLast();
        Curve.Piece piece = sum.pieces().getFirst();
        int nearest = 0;
        for (int i = 0; i < piece.xs().length; i++) {
            if (Math.abs(piece.xs()[i] - x) < Math.abs(piece.xs()[nearest] - x)) {
                nearest = i;
            }
        }
        return piece.ys()[nearest];
    }

    @Test
    void theSumComesCloseToEachShape() {
        waves.setCount(Waves.MOST);
        for (Waves.Shape shape : Waves.Shape.values()) {
            waves.setShape(shape);
            for (double x : new double[] {-5, -2, -1, 0.5, 1, 2, 4}) {
                assertThat(sumAt(x)).as(shape + " at " + x).isCloseTo(shape.at(x), within(0.05));
            }
        }
        waves.setShape(Waves.Shape.TRIANGLE);
        waves.setCount(4);
        assertThat(sumAt(Math.PI / 2)).as("a few are enough").isCloseTo(1, within(0.06));
    }

    @Test
    void theShapesAreWhatTheyreCalled() {
        assertThat(Waves.Shape.SQUARE.at(1)).isEqualTo(1);
        assertThat(Waves.Shape.SQUARE.at(-1)).isEqualTo(-1);
        assertThat(Waves.Shape.SAWTOOTH.at(0)).isCloseTo(0, within(1e-9));
        assertThat(Waves.Shape.SAWTOOTH.at(3.1)).isGreaterThan(0.95);
        assertThat(Waves.Shape.SAWTOOTH.at(3.2)).isLessThan(-0.95);
        assertThat(Waves.Shape.TRIANGLE.at(Math.PI / 2)).isCloseTo(1, within(1e-9));
        assertThat(Waves.Shape.TRIANGLE.at(-Math.PI / 2)).isCloseTo(-1, within(1e-9));
        assertThat(Waves.Shape.TRIANGLE.at(Math.PI)).isCloseTo(0, within(1e-9));
    }

    @Test
    void theSpikeBesideAJumpStaysAsWavesAreAdded() {
        for (int count : new int[] {10, 25, 50}) {
            waves.setCount(count);
            waves.setEachShown(false);
            double top = java.util.Arrays.stream(waves.graph().curves().getLast().pieces().getFirst().ys()).max().orElseThrow();
            assertThat(top).as(count + " waves").isBetween(1.15, 1.2);
        }
    }

    @Test
    void drawsTheSineWavesTheShapeAndTheSum() {
        assertThat(waves.graph().curves()).extracting(Curve::text)
                .containsExactly("sin x", "sin 3x", "sin 5x", "Square wave", "Sum of 3 sine waves");
        Range y = waves.graph().y();
        waves.setCount(20);
        Graph many = waves.graph();
        assertThat(many.curves()).hasSize(22);
        assertThat(many.curves()).filteredOn(curve -> !curve.text().isEmpty()).as("named in the legend").hasSize(8);
        assertThat(many.y()).as("nothing jumps about").isEqualTo(y);
        assertThat(many.curves().get(20).pieces()).as("the square wave is broken at its jumps").hasSizeGreaterThan(3);
        assertThat(many.curves().get(21).pieces()).as("the sum isn't").hasSize(1);
        waves.setEachShown(false);
        waves.setTargetShown(false);
        waves.setCount(1);
        assertThat(waves.graph().curves()).extracting(Curve::text).containsExactly("1 sine wave");
    }

    @Test
    void writesTheSumOut() {
        assertThat(waves.formula()).isEqualTo("y = 4/\u03c0 (sin x + sin 3x / 3 + sin 5x / 5)");
        waves.setCount(9);
        assertThat(waves.formula()).isEqualTo("y = 4/\u03c0 (sin x + sin 3x / 3 + sin 5x / 5 + sin 7x / 7 + \u2026 + sin 17x / 17)");
        waves.setShape(Waves.Shape.SAWTOOTH);
        waves.setCount(3);
        assertThat(waves.formula()).isEqualTo("y = 2/\u03c0 (sin x \u2212 sin 2x / 2 + sin 3x / 3)");
        waves.setShape(Waves.Shape.TRIANGLE);
        waves.setCount(5);
        assertThat(waves.formula()).startsWith("y = 8/\u03c0\u00b2 (sin x \u2212 sin 3x / 3\u00b2 + ").endsWith(" + sin 9x / 9\u00b2)");
    }

    @Test
    void addsFromOneWaveToTheMost() {
        waves.setCount(0);
        assertThat(waves.count()).isEqualTo(1);
        waves.setCount(1000);
        assertThat(waves.count()).isEqualTo(Waves.MOST);
    }
}
