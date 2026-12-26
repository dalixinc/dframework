package com.dframework.orbits;

import java.util.ArrayList;
import java.util.List;
import java.util.function.DoubleUnaryOperator;

import com.dframework.escape.Planet;

/**
 * A rocket at the moment its engines stop, moving sideways, parallel to the ground: the planet, its height above the
 * surface, and its speed then. From there only gravity acts on it; there's no air.
 *
 * <p>Its path is worked out exactly, not step by step, as a conic: with {@code k} = (speed ÷ circular orbital
 * speed)², the path's eccentricity is |k − 1|. Below the circular orbital speed the rocket starts at the highest
 * point of an ellipse, and above it at the lowest point. An ellipse is followed with the eccentric anomaly E: distance
 * from the centre r = a(1 − e cos E) and time t = (E − e sin E) ÷ n, where a is half the ellipse's length and
 * n = √(GM ÷ a³). A parabola uses D = tan(half the angle travelled): r = q(1 + D²) and t = √(2q³ ÷ GM) × (D + D³ ÷ 3),
 * where q is the starting distance. A hyperbola uses H: r = a(e cosh H − 1) and t = (e sinh H − H) ÷ n. Each is
 * solved for the time by halving, the same way every time, so DFramework Web draws the same curve.
 *
 * @param planet the planet it goes round
 * @param height its height above the surface when the engines stop, in metres, from 0 to {@link #MAX_HEIGHT}
 * @param speed  its sideways speed when the engines stop, in metres a second, from 0 to {@link #MAX_SPEED}
 */
public record Orbit(Planet planet, double height, double speed) {

    /** The highest the tutorial takes: 100,000 kilometres. */
    public static final double MAX_HEIGHT = 100_000_000;

    /** The fastest the tutorial takes: 100 kilometres a second. */
    public static final double MAX_SPEED = 100_000;

    /**
     * How close to the circular orbital speed or escape velocity counts as at it: 5 metres a second, half the last
     * figure the screen shows, so typing either as shown gives a circle or a parabola.
     */
    public static final double SAME = 5;

    /** Which path the speed gives. */
    public enum Kind {
        /** Below the circular orbital speed, so low that the path meets the planet. */
        FALLS_BACK,
        /** Below the circular orbital speed, but high enough that the path misses the planet: a smaller ellipse. */
        LOW_ELLIPSE,
        /** At the circular orbital speed. */
        CIRCLE,
        /** Between the circular orbital speed and escape velocity. */
        ELLIPSE,
        /** At escape velocity. */
        PARABOLA,
        /** Above escape velocity. */
        HYPERBOLA;

        /** Whether the rocket comes back round to where its engines stopped. */
        public boolean goesRound() {
            return this == LOW_ELLIPSE || this == CIRCLE || this == ELLIPSE;
        }

        /** Whether it leaves and never comes back. */
        public boolean leaves() {
            return this == PARABOLA || this == HYPERBOLA;
        }
    }

    public Orbit {
        if (planet == null) {
            throw new IllegalArgumentException("An orbit needs a planet");
        }
        if (!(height >= 0 && height <= MAX_HEIGHT)) {
            throw new IllegalArgumentException("A height must be from 0 to " + MAX_HEIGHT + " metres, not " + height);
        }
        if (!(speed >= 0 && speed <= MAX_SPEED)) {
            throw new IllegalArgumentException("A speed must be from 0 to " + MAX_SPEED + " metres a second, not "
                    + speed);
        }
    }

    /** The same planet and height, at {@code newSpeed}. */
    public Orbit withSpeed(double newSpeed) {
        return new Orbit(planet, height, newSpeed);
    }

    /** From the planet's centre to the rocket when the engines stop: the radius plus the height, in metres. */
    public double distance() {
        return planet.radius() + height;
    }

    /** √(G × M ÷ r), in metres a second: the speed that keeps it at the same height all the way round. */
    public double circularSpeed() {
        return Math.sqrt(planet.gm() / distance());
    }

    /** √(2 × G × M ÷ r), in metres a second: √2 times the circular orbital speed. */
    public double escapeVelocity() {
        return Math.sqrt(2 * planet.gm() / distance());
    }

    public Kind kind() {
        if (Math.abs(speed - escapeVelocity()) < SAME) {
            return Kind.PARABOLA;
        }
        if (Math.abs(speed - circularSpeed()) < SAME) {
            return Kind.CIRCLE;
        }
        if (speed < circularSpeed()) {
            return speed == 0 || closest() < planet.radius() ? Kind.FALLS_BACK : Kind.LOW_ELLIPSE;
        }
        return speed < escapeVelocity() ? Kind.ELLIPSE : Kind.HYPERBOLA;
    }

    /** (speed ÷ circular orbital speed)², exactly 1 for a circle and 2 for a parabola. */
    double k() {
        return switch (kind()) {
            case CIRCLE -> 1;
            case PARABOLA -> 2;
            default -> speed * speed * distance() / planet.gm();
        };
    }

    /** How far from a circle the path is: 0 for a circle, 1 for a parabola, more for a hyperbola. */
    public double eccentricity() {
        return Math.abs(k() - 1);
    }

    /** For an ellipse, half its length, in metres; for a hyperbola, the same with the sign dropped. */
    double semiMajorAxis() {
        return distance() / Math.abs(2 - k());
    }

    /** The path's closest point to the planet's centre, in metres, whether or not it's under the ground. */
    private double closest() {
        double k = speed * speed * distance() / planet.gm();
        return k < 1 ? distance() * k / (2 - k) : distance();
    }

    /**
     * Going round, the lowest point of the path above the surface, in metres: on the far side below the circular
     * orbital speed, and where the engines stopped above it. Falling back, 0; leaving, the starting height.
     */
    public double lowestPoint() {
        return switch (kind()) {
            case FALLS_BACK -> 0;
            case LOW_ELLIPSE -> closest() - planet.radius();
            default -> height;
        };
    }

    /** Going round above the circular orbital speed, the far side's height, in metres; leaving, infinity. */
    public double highestPoint() {
        return switch (kind()) {
            case ELLIPSE -> semiMajorAxis() * (1 + eccentricity()) - planet.radius();
            case PARABOLA, HYPERBOLA -> Double.POSITIVE_INFINITY;
            default -> height;
        };
    }

    /** Going round, how long one orbit takes, in seconds; otherwise infinity. */
    public double period() {
        if (!kind().goesRound()) {
            return Double.POSITIVE_INFINITY;
        }
        double a = semiMajorAxis();
        return 2 * Math.PI * Math.sqrt(a * a * a / planet.gm());
    }

    /** The period of a circular orbit at this height, in seconds. */
    public double circularPeriod() {
        double r = distance();
        return 2 * Math.PI * Math.sqrt(r * r * r / planet.gm());
    }

    /** Falling back, how long after the engines stop it lands, in seconds; otherwise infinity. */
    public double timeToLand() {
        if (kind() != Kind.FALLS_BACK) {
            return Double.POSITIVE_INFINITY;
        }
        if (height == 0) {
            return 0;
        }
        double e = eccentricity();
        double landing = landingAnomaly();
        return (landing - e * Math.sin(landing) - Math.PI) / motion();
    }

    /** Falling back, how far round the planet it lands, as an angle from where its engines stopped, in degrees. */
    public double landingAngle() {
        if (kind() != Kind.FALLS_BACK) {
            return Double.NaN;
        }
        if (speed == 0 || height == 0) {
            return 0;
        }
        double[] at = position(landingAnomaly());
        return Math.toDegrees(Math.atan2(at[0], at[1]));
    }

    /** How far over the ground it travels before landing: the angle round, as a distance on the surface, in metres. */
    public double distanceOverGround() {
        return planet.radius() * Math.toRadians(landingAngle());
    }

    /** Leaving above escape velocity, the speed it keeps far away, in metres a second: √(speed² − escape velocity²). */
    public double speedFarAway() {
        if (kind() != Kind.HYPERBOLA) {
            return 0;
        }
        double escape = escapeVelocity();
        return Math.sqrt((speed - escape) * (speed + escape));
    }

    // ---------------------------------------------------------------- where it is, and when

    /** The mean motion, √(GM ÷ a³), in radians a second. */
    private double motion() {
        double a = semiMajorAxis();
        return Math.sqrt(planet.gm() / (a * a * a));
    }

    /** The eccentric anomaly where a falling rocket meets the ground, between π and 2π. */
    private double landingAnomaly() {
        double a = semiMajorAxis();
        double e = eccentricity();
        double cos = Math.max(-1, Math.min(1, (1 - planet.radius() / a) / e));
        return 2 * Math.PI - Math.acos(cos);
    }

    /**
     * Where the rocket is on its path, from the planet's centre, in metres, {x, y} with y up: it starts at (0, the
     * distance), straight above the centre, moving to the right. {@code along} is the eccentric anomaly for an
     * ellipse or circle (starting at π below the circular orbital speed and 0 above it), D for a parabola, and H
     * for a hyperbola, each starting at 0.
     */
    double[] position(double along) {
        double r0 = distance();
        double e = eccentricity();
        return switch (kind()) {
            case PARABOLA -> new double[] {2 * r0 * along, r0 * (1 - along * along)};
            case HYPERBOLA -> {
                double a = semiMajorAxis();
                double b = a * Math.sqrt((e - 1) * (e + 1));
                yield new double[] {b * Math.sinh(along), a * (e - Math.cosh(along))};
            }
            default -> {
                double a = semiMajorAxis();
                double b = a * Math.sqrt(Math.max(0, (1 - e) * (1 + e)));
                if (k() < 1) {
                    // The lowest point is straight below the centre: start at the top, the highest point.
                    yield new double[] {-b * Math.sin(along), -a * (Math.cos(along) - e)};
                }
                yield new double[] {b * Math.sin(along), a * (Math.cos(along) - e)};
            }
        };
    }

    /** {@code along} for {@link #position}, {@code seconds} after the engines stop. */
    double alongAt(double seconds) {
        double t = Math.max(0, seconds);
        double e = eccentricity();
        return switch (kind()) {
            case PARABOLA -> {
                double r0 = distance();
                double scale = Math.sqrt(2 * r0 * r0 * r0 / planet.gm());
                yield grow(d -> scale * (d + d * d * d / 3), t);
            }
            case HYPERBOLA -> {
                double mean = motion() * t;
                yield grow(h -> e * Math.sinh(h) - h, mean);
            }
            default -> {
                double start = k() < 1 ? Math.PI : 0;
                double mean = start + motion() * t;
                // E − e sin E grows with E, and is within e of it.
                double low = mean - 1;
                double high = mean + 1;
                for (int i = 0; i < 100; i++) {
                    double mid = (low + high) / 2;
                    if (mid - e * Math.sin(mid) < mean) {
                        low = mid;
                    } else {
                        high = mid;
                    }
                }
                yield (low + high) / 2;
            }
        };
    }

    /** Where {@code f}, which grows from 0 at 0 without limit, reaches {@code target}, by halving. */
    private static double grow(DoubleUnaryOperator f, double target) {
        double high = 1;
        while (f.applyAsDouble(high) < target) {
            high *= 2;
        }
        double low = 0;
        for (int i = 0; i < 100; i++) {
            double mid = (low + high) / 2;
            if (f.applyAsDouble(mid) < target) {
                low = mid;
            } else {
                high = mid;
            }
        }
        return (low + high) / 2;
    }

    /** Its height above the surface {@code seconds} after the engines stop, in metres; 0 once it has landed. */
    public double heightAt(double seconds) {
        if (seconds <= 0) {
            return height;
        }
        Kind kind = kind();
        if (kind == Kind.CIRCLE) {
            return height;
        }
        if (kind == Kind.FALLS_BACK && seconds >= timeToLand()) {
            return 0;
        }
        double[] at = position(alongAt(seconds));
        return Math.max(0, Math.hypot(at[0], at[1]) - planet.radius());
    }

    /**
     * Its path from where the engines stop, as {@code points} of {x, y} from the planet's centre, in metres, with y
     * up: falling back, to where it lands; going round, once round; leaving, until it's {@code reach} metres from the
     * centre.
     */
    public List<double[]> path(int points, double reach) {
        if (points < 2) {
            throw new IllegalArgumentException("A path needs at least 2 points");
        }
        double from;
        double to;
        switch (kind()) {
            case FALLS_BACK -> {
                from = Math.PI;
                to = speed == 0 || height == 0 ? Math.PI : landingAnomaly();
            }
            case LOW_ELLIPSE -> {
                from = Math.PI;
                to = 3 * Math.PI;
            }
            case CIRCLE, ELLIPSE -> {
                from = 0;
                to = 2 * Math.PI;
            }
            case PARABOLA -> {
                from = 0;
                // r = r0 (1 + D²)
                to = Math.sqrt(Math.max(0, reach / distance() - 1));
            }
            default -> {
                from = 0;
                double a = semiMajorAxis();
                double e = eccentricity();
                to = acosh(Math.max(1, (reach / a + 1) / e));
            }
        }
        List<double[]> path = new ArrayList<>(points);
        for (int i = 0; i < points; i++) {
            path.add(position(from + (to - from) * i / (points - 1)));
        }
        return path;
    }

    /**
     * How long the graph shows, in seconds: falling back, until it lands; going round, one orbit; leaving, one
     * circular orbit's time at this height. At least a minute.
     */
    public double graphSeconds() {
        Kind kind = kind();
        double span = kind == Kind.FALLS_BACK ? timeToLand() : kind.goesRound() ? period() : circularPeriod();
        return Math.max(60, span);
    }

    /** {@code points} of {time in seconds, height in metres}, evenly in time over {@link #graphSeconds()}. */
    public List<double[]> curve(int points) {
        return curve(points, this::heightAt);
    }

    /** The same times at exactly escape velocity from this height: the graph's mark for escape velocity. */
    public List<double[]> escapeCurve(int points) {
        Orbit escape = withSpeed(Math.min(MAX_SPEED, escapeVelocity()));
        return curve(points, escape::heightAt);
    }

    private List<double[]> curve(int points, DoubleUnaryOperator heightAt) {
        if (points < 2) {
            throw new IllegalArgumentException("A curve needs at least 2 points");
        }
        double span = graphSeconds();
        List<double[]> curve = new ArrayList<>(points);
        for (int i = 0; i < points; i++) {
            double t = span * i / (points - 1);
            curve.add(new double[] {t, heightAt.applyAsDouble(t)});
        }
        return curve;
    }

    private static double acosh(double x) {
        return Math.log(x + Math.sqrt((x - 1) * (x + 1)));
    }
}
