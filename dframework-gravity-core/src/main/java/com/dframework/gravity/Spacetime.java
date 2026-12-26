package com.dframework.gravity;

/**
 * General Relativity's numbers: how fast a clock runs in a gravitational field, how much light bends passing a mass,
 * and how a dropped ball falls in the lift. All in metres, seconds and kilograms.
 */
public final class Spacetime {

    /** In metres a second. */
    public static final double SPEED_OF_LIGHT = 299_792_458;

    /** How fast a dropped ball speeds up at Earth's surface, and how fast the rocket speeds the lift up: metres a second, every second. */
    public static final double FALL_RATE = 9.80665;

    /** The height the ball is let go from in the lift, in metres. */
    public static final double DROP_HEIGHT = 1.5;

    /** Seconds in a day. */
    public static final double DAY = 86_400;

    /** Seconds of arc in a radian. */
    public static final double ARCSECONDS = 180 / Math.PI * 3600;

    private Spacetime() {
    }

    private static double half(Body body, double distance) {
        return 2 * body.gm() / (distance * SPEED_OF_LIGHT * SPEED_OF_LIGHT);
    }

    /**
     * How fast a clock {@code distance} metres from the body's centre runs, compared with a clock far away:
     * √(1 − 2 × G × M ÷ (r × c × c)).
     */
    public static double clockRate(Body body, double distance) {
        if (!(distance > 0)) {
            throw new IllegalArgumentException("A distance from the centre must be more than 0");
        }
        return Math.sqrt(1 - half(body, distance));
    }

    /** How much slower a clock at the body's surface runs than one far away, as a fraction: 1 − its rate. */
    public static double slowAtSurface(Body body) {
        return -Math.expm1(0.5 * Math.log1p(-half(body, body.radius())));
    }

    /**
     * How much faster a clock {@code height} metres above the body's surface runs than one at the surface, as a
     * fraction. Worked from logarithms, so the tiny difference keeps its digits.
     */
    public static double fasterBy(Body body, double height) {
        if (height < 0) {
            throw new IllegalArgumentException("A height can't be less than 0");
        }
        double high = 0.5 * Math.log1p(-half(body, body.radius() + height));
        double low = 0.5 * Math.log1p(-half(body, body.radius()));
        return Math.expm1(high - low);
    }

    /** How many microseconds a day a clock {@code height} metres above Earth gains on one at the surface. */
    public static double microsecondsADay(double height) {
        return fasterBy(Body.EARTH, height) * DAY * 1e6;
    }

    /**
     * How far light bends passing {@code closest} metres from the body's centre, in radians: 4 × G × M ÷ (c × c × b).
     */
    public static double bend(Body body, double closest) {
        if (!(closest > 0)) {
            throw new IllegalArgumentException("A closest distance must be more than 0");
        }
        return 2 * half(body, closest);
    }

    /** How far starlight bends passing {@code sunRadii} of the Sun's radius from its centre, in seconds of arc. */
    public static double sunBendArcseconds(double sunRadii) {
        return bend(Body.SUN, sunRadii * Body.SUN.radius()) * ARCSECONDS;
    }

    /** How long the ball takes to reach the lift's floor, in seconds: the same standing on Earth or in the rocket. */
    public static double dropTime() {
        return Math.sqrt(2 * DROP_HEIGHT / FALL_RATE);
    }

    /**
     * How high above the floor the ball is, {@code seconds} after it's let go, in metres. Standing on Earth, gravity
     * pulls it down; in the rocket, the floor speeds up to meet it. Inside the lift the two are the same, so there's
     * nothing to say which {@link Lift} it is.
     */
    public static double ballHeight(double seconds) {
        double fallen = 0.5 * FALL_RATE * seconds * seconds;
        return Math.max(0, DROP_HEIGHT - fallen);
    }
}
