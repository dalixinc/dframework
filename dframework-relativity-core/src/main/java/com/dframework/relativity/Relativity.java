package com.dframework.relativity;

import java.util.ArrayList;
import java.util.List;

/**
 * Special relativity at one speed, given as a fraction of the speed of light, from 0 up to but not including 1.
 *
 * <p>The Lorentz factor is 1 / √(1 − speed²). A moving object is shorter along its direction of motion by that
 * factor, and a moving clock runs slower by it: so both its length and its clock's time, compared with at rest,
 * are 1 / factor, √(1 − speed²). That's computed as √((1 − speed)(1 + speed)), which stays accurate very close to 1.
 *
 * @param speed the speed as a fraction of the speed of light, 0 ≤ speed &lt; 1
 */
public record Relativity(double speed) {

    /** The speed of light, in metres a second. */
    public static final double SPEED_OF_LIGHT = 299_792_458.0;

    public Relativity {
        if (!(speed >= 0 && speed < 1)) {
            throw new IllegalArgumentException("A speed must be from 0 up to but not including 1, not " + speed);
        }
    }

    /** The Lorentz factor: how many times longer time at rest is than the moving clock's, at least 1. */
    public double lorentzFactor() {
        return 1 / ratio(speed);
    }

    /** The moving object's length compared with its length at rest, from 1 down towards 0. */
    public double lengthRatio() {
        return ratio(speed);
    }

    /** The moving clock's time compared with the time at rest, from 1 down towards 0. */
    public double timeRatio() {
        return ratio(speed);
    }

    /** The speed in metres a second. */
    public double metresPerSecond() {
        return speed * SPEED_OF_LIGHT;
    }

    /** √(1 − speed²), the same for length and time: 1 at rest, 0 at the speed of light. */
    public static double ratio(double speed) {
        return Math.sqrt((1 - speed) * (1 + speed));
    }

    /**
     * Points along the curve {@link #ratio} from speed 0 to 1, for a graph: {speed, ratio} each. They're closer
     * together near 1, where the curve falls steeply.
     */
    public static List<double[]> curve(int points) {
        if (points < 2) {
            throw new IllegalArgumentException("A curve needs at least 2 points");
        }
        List<double[]> curve = new ArrayList<>(points);
        for (int i = 0; i < points; i++) {
            double t = (double) i / (points - 1);
            double speed = 1 - (1 - t) * (1 - t);
            curve.add(new double[] {speed, ratio(speed)});
        }
        return curve;
    }
}
