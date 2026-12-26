package com.dframework.escape;

import java.util.ArrayList;
import java.util.List;

/**
 * A rocket going straight up from a planet's surface, at the moment its engines stop: the planet, and the speed it
 * has then. From there only gravity acts on it; there's no air.
 *
 * <p>Its path is worked out exactly, not step by step. Below escape velocity it's a radial ellipse: with the
 * eccentric anomaly η, distance from the centre r = a(1 − cos η) and time t = √(a³ ÷ GM) × (η − sin η), where a is
 * half the greatest distance. At escape velocity, r^(3/2) grows evenly with time. Above it, a radial hyperbola:
 * r = a(cosh H − 1) and t = √(a³ ÷ GM) × (sinh H − H), where a = GM ÷ (the speed far away)². Each is solved for the
 * time by halving, the same way every time, so DFramework Web draws the same curve.
 *
 * @param planet the planet it leaves
 * @param speed  its speed when the engines stop, in metres a second, from 0 up to {@link #MAX_SPEED}
 */
public record Launch(Planet planet, double speed) {

    /** The fastest speed the tutorial takes: 100 kilometres a second. */
    public static final double MAX_SPEED = 100_000;

    /**
     * How close to escape velocity counts as at it: 5 metres a second, half the last figure the screen shows, so
     * typing the escape velocity as shown gives "at escape velocity".
     */
    public static final double SAME = 5;

    /** How high the graph goes at or above escape velocity: 10 times the planet's radius. */
    public static final double GRAPH_RADII = 10;

    /** Below, at or above escape velocity. */
    public enum Verdict { BELOW, AT, ABOVE }

    public Launch {
        if (planet == null) {
            throw new IllegalArgumentException("A launch needs a planet");
        }
        if (!(speed >= 0 && speed <= MAX_SPEED)) {
            throw new IllegalArgumentException("A speed must be from 0 to " + MAX_SPEED + " metres a second, not "
                    + speed);
        }
    }

    public double escapeVelocity() {
        return planet.escapeVelocity();
    }

    public Verdict verdict() {
        double difference = speed - escapeVelocity();
        return Math.abs(difference) < SAME ? Verdict.AT : difference < 0 ? Verdict.BELOW : Verdict.ABOVE;
    }

    /** Whether it gets away and never falls back: at or above escape velocity. */
    public boolean escapes() {
        return verdict() != Verdict.BELOW;
    }

    /** Below escape velocity, how high above the surface it rises, in metres; at or above, infinity. */
    public double highestPoint() {
        if (escapes()) {
            return Double.POSITIVE_INFINITY;
        }
        double ratio = speed / escapeVelocity();
        return planet.radius() / ((1 - ratio) * (1 + ratio)) - planet.radius();
    }

    /** Below escape velocity, how long after the engines stop it's highest, in seconds; at or above, infinity. */
    public double timeToTop() {
        if (escapes()) {
            return Double.POSITIVE_INFINITY;
        }
        if (speed == 0) {
            return 0;
        }
        double a = (planet.radius() + highestPoint()) / 2;
        double start = startAnomaly(a);
        return Math.sqrt(a * a * a / planet.gm()) * (Math.PI - (start - Math.sin(start)));
    }

    /** Below escape velocity, how long after the engines stop it lands, in seconds; at or above, infinity. */
    public double timeToLand() {
        return 2 * timeToTop();
    }

    /** Above escape velocity, the speed it keeps far away, in metres a second: √(speed² − escape velocity²). */
    public double speedFarAway() {
        if (verdict() != Verdict.ABOVE) {
            return 0;
        }
        return Math.sqrt((speed - escapeVelocity()) * (speed + escapeVelocity()));
    }

    /** Its height above the surface {@code seconds} after the engines stop, in metres; 0 once it has landed. */
    public double heightAt(double seconds) {
        double radius = planet.radius();
        double gm = planet.gm();
        if (seconds <= 0) {
            return 0;
        }
        return switch (verdict()) {
            case AT -> escapeHeightAt(planet, seconds);
            case BELOW -> {
                if (speed == 0 || seconds >= timeToLand()) {
                    yield 0;
                }
                double a = (radius + highestPoint()) / 2;
                double start = startAnomaly(a);
                double mean = start - Math.sin(start) + seconds * Math.sqrt(gm / (a * a * a));
                // η − sin η grows from 0 at η = 0 to 2π at η = 2π.
                double low = 0;
                double high = 2 * Math.PI;
                for (int i = 0; i < 100; i++) {
                    double mid = (low + high) / 2;
                    if (mid - Math.sin(mid) < mean) {
                        low = mid;
                    } else {
                        high = mid;
                    }
                }
                double eta = (low + high) / 2;
                yield Math.max(0, a * (1 - Math.cos(eta)) - radius);
            }
            case ABOVE -> {
                double far = speedFarAway();
                double a = gm / (far * far);
                double start = acosh(1 + radius / a);
                double mean = Math.sinh(start) - start + seconds * Math.sqrt(gm / (a * a * a));
                // sinh H − H grows from 0 without limit.
                double low = start;
                double high = Math.max(1, 2 * start);
                while (Math.sinh(high) - high < mean) {
                    high *= 2;
                }
                for (int i = 0; i < 100; i++) {
                    double mid = (low + high) / 2;
                    if (Math.sinh(mid) - mid < mean) {
                        low = mid;
                    } else {
                        high = mid;
                    }
                }
                yield a * (Math.cosh((low + high) / 2) - 1) - radius;
            }
        };
    }

    /** At exactly escape velocity from {@code planet}, the height {@code seconds} after the engines stop, in metres. */
    public static double escapeHeightAt(Planet planet, double seconds) {
        double radius = planet.radius();
        double start = Math.pow(radius, 1.5);
        return Math.pow(start + 1.5 * Math.sqrt(2 * planet.gm()) * Math.max(0, seconds), 2.0 / 3) - radius;
    }

    /** At exactly escape velocity, how long it takes to rise {@code height} metres, in seconds. */
    public static double escapeTimeToRise(Planet planet, double height) {
        double radius = planet.radius();
        return (Math.pow(radius + height, 1.5) - Math.pow(radius, 1.5)) / (1.5 * Math.sqrt(2 * planet.gm()));
    }

    /**
     * How long the graph shows, in seconds: below escape velocity, until it lands, and at or above it, until a
     * rocket at escape velocity is {@link #GRAPH_RADII} times the planet's radius up. At least a minute.
     */
    public double graphSeconds() {
        double span = escapes() ? escapeTimeToRise(planet, GRAPH_RADII * planet.radius()) : timeToLand();
        return Math.max(60, span);
    }

    /** {@code points} of {time in seconds, height in metres}, evenly in time over {@link #graphSeconds()}. */
    public List<double[]> curve(int points) {
        return curve(points, this::heightAt);
    }

    /** The same times, at exactly escape velocity: the graph's mark for escape velocity. */
    public List<double[]> escapeCurve(int points) {
        return curve(points, t -> escapeHeightAt(planet, t));
    }

    private List<double[]> curve(int points, java.util.function.DoubleUnaryOperator height) {
        if (points < 2) {
            throw new IllegalArgumentException("A curve needs at least 2 points");
        }
        double span = graphSeconds();
        List<double[]> curve = new ArrayList<>(points);
        for (int i = 0; i < points; i++) {
            double t = span * i / (points - 1);
            curve.add(new double[] {t, height.applyAsDouble(t)});
        }
        return curve;
    }

    /** The eccentric anomaly at the surface, for a radial ellipse with half-length {@code a}. */
    private double startAnomaly(double a) {
        return Math.acos(Math.max(-1, Math.min(1, 1 - planet.radius() / a)));
    }

    private static double acosh(double x) {
        return Math.log(x + Math.sqrt((x - 1) * (x + 1)));
    }
}
