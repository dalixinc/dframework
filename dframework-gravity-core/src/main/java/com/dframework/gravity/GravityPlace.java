package com.dframework.gravity;

import java.util.Objects;

import com.dframework.orbits.Orbit;

/**
 * Where the user is in General Relativity: the part shown, and what was chosen in each part. Choosing another part
 * keeps every part's choice, so moving between them never loses the place.
 */
public final class GravityPlace {

    /** The four parts, in order. */
    public enum Part {
        EQUIVALENCE, CURVED_SPACETIME, LIGHT_BENDING, TIME_DILATION
    }

    /** Light can pass no closer to the Sun's centre than its edge, 1 Sun radius. */
    public static final double CLOSEST = 1;

    /** The tutorial goes out to 10 Sun radii. */
    public static final double FURTHEST = 10;

    /** As high as Orbits goes, 100,000 kilometres, in metres. */
    public static final double MAX_HEIGHT = Orbit.MAX_HEIGHT;

    /** Where satellite navigation's satellites orbit, about 20,200 kilometres up, in metres. */
    public static final double SATNAV_HEIGHT = 20_200_000;

    private Part part = Part.EQUIVALENCE;
    private Lift lift = Lift.ON_EARTH;
    private Body body = Body.EARTH;
    private double closest = CLOSEST;
    private double height = SATNAV_HEIGHT;

    /**
     * At the first part, with the lift standing on Earth, Earth's mass, the light grazing the Sun's edge, and the
     * higher clock at satellite navigation's height.
     */
    public GravityPlace() {
    }

    public Part part() {
        return part;
    }

    /** Shows {@code part}, with what was last chosen in it. */
    public void choose(Part part) {
        this.part = Objects.requireNonNull(part);
    }

    public Lift lift() {
        return lift;
    }

    public void lift(Lift lift) {
        this.lift = Objects.requireNonNull(lift);
    }

    public Body body() {
        return body;
    }

    public void body(Body body) {
        this.body = Objects.requireNonNull(body);
    }

    /** How close the starlight passes to the Sun's centre, in Sun radii. */
    public double closest() {
        return closest;
    }

    public void closest(double sunRadii) {
        if (!(sunRadii >= CLOSEST && sunRadii <= FURTHEST)) {
            throw new IllegalArgumentException("From " + CLOSEST + " to " + FURTHEST + " Sun radii");
        }
        this.closest = sunRadii;
    }

    /** The higher clock's height above Earth's surface, in metres. */
    public double height() {
        return height;
    }

    public void height(double metres) {
        if (!(metres >= 0 && metres <= MAX_HEIGHT)) {
            throw new IllegalArgumentException("From 0 to " + MAX_HEIGHT + " metres");
        }
        this.height = metres;
    }
}
