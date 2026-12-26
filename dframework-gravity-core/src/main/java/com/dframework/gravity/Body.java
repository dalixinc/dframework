package com.dframework.gravity;

import com.dframework.escape.Planet;

/**
 * A mass that curves spacetime, for the curved spacetime part: its mass and its radius. Earth and the Moon are Escape
 * Velocity's, so every tutorial uses the same numbers.
 */
public enum Body {

    MOON("The Moon", "the Moon", Planet.MOON.mass(), Planet.MOON.radius()),
    EARTH("Earth", "Earth", Planet.EARTH.mass(), Planet.EARTH.radius()),
    JUPITER("Jupiter", "Jupiter", 1.89813e27, 69_911_000),
    SUN("The Sun", "the Sun", 1.98847e30, 695_700_000);

    private final String label;
    private final String inSentence;
    private final double mass;
    private final double radius;

    Body(String label, String inSentence, double mass, double radius) {
        this.label = label;
        this.inSentence = inSentence;
        this.mass = mass;
        this.radius = radius;
    }

    /** Its name as a list shows it: "Earth", "The Sun". */
    public String label() {
        return label;
    }

    /** Its name in a sentence: "Earth", "the Sun". */
    public String inSentence() {
        return inSentence;
    }

    /** In kilograms. */
    public double mass() {
        return mass;
    }

    /** From its centre to its surface, in metres. */
    public double radius() {
        return radius;
    }

    /** The gravitational constant times its mass, in metres cubed per second squared. */
    public double gm() {
        return Planet.GRAVITATIONAL_CONSTANT * mass;
    }

    /** How many times Earth's mass it is. */
    public double earthMasses() {
        return mass / EARTH.mass;
    }

    @Override
    public String toString() {
        return label;
    }
}
