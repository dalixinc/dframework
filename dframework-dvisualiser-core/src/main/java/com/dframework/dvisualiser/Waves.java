package com.dframework.dvisualiser;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleUnaryOperator;

/**
 * Fourier's idea, one step at a time: sine waves added together until they come close to a square wave, a sawtooth or a
 * triangle. It's what's on the Fourier screen of every version of DVisualiser. Use it from one thread.
 */
public final class Waves {

    /** The most sine waves to add. With more, the ripples are finer than the graph can show. */
    public static final int MOST = 50;
    /** How many of the separate sine waves the legend names. */
    private static final int NAMED = 6;
    /** How many of them the formula writes out. */
    private static final int WRITTEN = 4;
    private static final int TARGET_COLOUR = 0;
    private static final int SUM_COLOUR = 1;
    /** Two whole waves. */
    private static final Range X = new Range(-2 * Math.PI, 2 * Math.PI);
    /** The same for every shape and number of waves, so that nothing jumps about as waves are added. */
    private static final Range Y = new Range(-1.5, 1.5);

    /** A wave to come close to, from -1 to 1, that repeats every 2π. */
    public enum Shape {
        /** Up for half the time and down for the other half. */
        SQUARE("Square wave", "4/\u03c0",
                "Only the odd sine waves, and each one's height is 1 over its number. Beside each jump the sum goes past the "
                        + "square wave by about 9% of the jump. More waves make that spike thinner but no shorter: it's "
                        + "called the Gibbs phenomenon.") {
            @Override
            double at(double x) {
                return part(x) < 0.5 ? 1 : -1;
            }

            @Override
            int number(int wave) {
                return 2 * wave - 1;
            }

            @Override
            double height(int number) {
                return 4 / (Math.PI * number);
            }
        },
        /** A steady climb and a sudden drop. */
        SAWTOOTH("Sawtooth wave", "2/\u03c0",
                "Every sine wave, added and taken away in turn, and each one's height is 1 over its number. As with the square "
                        + "wave, a spike stays beside each drop however many waves are added.") {
            @Override
            double at(double x) {
                return 2 * part(x + Math.PI) - 1;
            }

            @Override
            int number(int wave) {
                return wave;
            }

            @Override
            double height(int number) {
                return (number % 2 == 0 ? -2 : 2) / (Math.PI * number);
            }
        },
        /** A steady climb and a steady fall. */
        TRIANGLE("Triangle wave", "8/\u03c0\u00b2",
                "The odd sine waves again, added and taken away in turn, but each one's height is 1 over its number squared. "
                        + "They shrink so fast, and there's no jump to make, that a few waves are nearly enough.") {
            @Override
            double at(double x) {
                return 1 - 4 * Math.abs(part(x + Math.PI / 2) - 0.5);
            }

            @Override
            int number(int wave) {
                return 2 * wave - 1;
            }

            @Override
            double height(int number) {
                return (number % 4 == 3 ? -8 : 8) / (Math.PI * Math.PI * number * number);
            }
        };

        private final String label;
        private final String scale;
        private final String note;

        Shape(String label, String scale, String note) {
            this.label = label;
            this.scale = scale;
            this.note = note;
        }

        /** Its name on the screen. */
        public String label() {
            return label;
        }

        /** What to notice about it. */
        public String note() {
            return note;
        }

        /** The shape itself at x. */
        abstract double at(double x);

        /** How many times the sine wave added at this step, from 1, repeats in 2π. */
        abstract int number(int wave);

        /** How tall the sine wave with this number is, negative if it's taken away. */
        abstract double height(int number);

        /** How far x is through its wave, from 0 up to 1. */
        private static double part(double x) {
            double waves = x / (2 * Math.PI);
            return waves - Math.floor(waves);
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private Shape shape = Shape.SQUARE;
    private int count = 3;
    private boolean targetShown = true;
    private boolean eachShown = true;

    /** Three sine waves on their way to a square wave. */
    public Waves() {
        // The fields say the rest.
    }

    public Shape shape() {
        return shape;
    }

    public void setShape(Shape chosen) {
        shape = chosen;
    }

    /** How many sine waves are added together. */
    public int count() {
        return count;
    }

    /** Sets how many sine waves are added, from 1 to {@link #MOST}. */
    public void setCount(int waves) {
        count = Math.clamp(waves, 1, MOST);
    }

    /** Whether the shape they're coming close to is drawn too. */
    public boolean isTargetShown() {
        return targetShown;
    }

    public void setTargetShown(boolean show) {
        targetShown = show;
    }

    /** Whether each sine wave is drawn on its own too. */
    public boolean isEachShown() {
        return eachShown;
    }

    public void setEachShown(boolean show) {
        eachShown = show;
    }

    private double sum(double x) {
        double sum = 0;
        for (int wave = 1; wave <= count; wave++) {
            sum += sine(wave, x);
        }
        return sum;
    }

    private double sine(int wave, double x) {
        int number = shape.number(wave);
        return shape.height(number) * Math.sin(number * x);
    }

    /** The curves: the separate sine waves behind, then the shape, then the sum in front. */
    public Graph graph() {
        List<Graph.Trace> traces = new ArrayList<>();
        if (eachShown) {
            for (int wave = 1; wave <= count; wave++) {
                int which = wave;
                DoubleUnaryOperator value = x -> sine(which, x);
                // The first two colours are the shape's and the sum's.
                int colour = 2 + (wave - 1) % (Palette.size() - 2);
                traces.add(new Graph.Trace(wave <= NAMED ? sine(shape.number(wave)) : "", colour, 1, value));
            }
        }
        if (targetShown) {
            traces.add(new Graph.Trace(shape.label(), TARGET_COLOUR, 2, shape::at));
        }
        traces.add(new Graph.Trace(count == 1 ? "1 sine wave" : "Sum of " + count + " sine waves", SUM_COLOUR, 3, this::sum));
        return Graph.of(traces, X, Y);
    }

    private static String sine(int number) {
        return number == 1 ? "sin x" : "sin " + number + "x";
    }

    /** The sum, written out: such as {@code y = 4/π (sin x + sin 3x / 3 + sin 5x / 5)}. */
    public String formula() {
        StringBuilder text = new StringBuilder("y = " + shape.scale + " (");
        for (int wave = 1; wave <= count; wave++) {
            boolean last = wave == count;
            if (wave > WRITTEN && !last) {
                if (wave == WRITTEN + 1) {
                    text.append(" + \u2026");
                }
                continue;
            }
            int number = shape.number(wave);
            if (wave > 1) {
                text.append(shape.height(number) < 0 ? " \u2212 " : " + ");
            }
            text.append(sine(number));
            if (number > 1) {
                text.append(" / ").append(number).append(shape == Shape.TRIANGLE ? "\u00b2" : "");
            }
        }
        return text.append(')').toString();
    }
}
