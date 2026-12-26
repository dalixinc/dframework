package com.dframework.escape;

/**
 * A planet, or a moon, to leave: its mass and its radius, the distance from its centre to its surface.
 */
public enum Planet {

    EARTH("Earth", "Earth's", 5.9722e24, 6_371_000),
    MOON("The Moon", "the Moon's", 7.342e22, 1_737_400),
    MARS("Mars", "Mars's", 6.4171e23, 3_389_500);

    /** The gravitational constant, in metres cubed per kilogram per second squared. */
    public static final double GRAVITATIONAL_CONSTANT = 6.6743e-11;

    private final String label;
    private final String possessive;
    private final double mass;
    private final double radius;

    Planet(String label, String possessive, double mass, double radius) {
        this.label = label;
        this.possessive = possessive;
        this.mass = mass;
        this.radius = radius;
    }

    /** Its name as a list shows it: "Earth", "The Moon", "Mars". */
    public String label() {
        return label;
    }

    /** Its name in a sentence: "Earth", "the Moon", "Mars". */
    public String inSentence() {
        return this == MOON ? "the Moon" : label;
    }

    /** "Earth's", "the Moon's", "Mars's". */
    public String possessive() {
        return possessive;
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
        return GRAVITATIONAL_CONSTANT * mass;
    }

    /** From its surface: √(2 × G × M ÷ r), in metres a second. */
    public double escapeVelocity() {
        return Math.sqrt(2 * gm() / radius);
    }

    @Override
    public String toString() {
        return label;
    }
}
