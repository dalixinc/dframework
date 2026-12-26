package com.dframework.orbits;

import java.util.Locale;

import com.dframework.escape.EscapeText;

/**
 * Every word Orbits' screens show, in both toolkits, in plain words: each number is named in full, never only by a
 * letter or an abbreviation. Numbers are written the British way, as in "13,245", with Escape Velocity's
 * {@link EscapeText} helpers.
 */
public final class OrbitText {

    private static final Locale NUMBERS = Locale.UK;

    public static final String TITLE = "Orbits";

    /** One or two lines, above everything else. */
    public static final String INTRO = "An orbit is falling around a planet: the rocket is always falling, but it "
            + "moves sideways so fast that the ground curves away beneath it, and it keeps missing. Choose a planet, "
            + "a height, and the sideways speed the rocket has when its engines stop.";

    public static final String PLANET_LABEL = "Planet";

    public static final String HEIGHT_LABEL = "Height above the surface, in kilometres";

    public static final String HEIGHT_PROMPT = "such as 400";

    public static final String HEIGHT_HELP = "Type a height in kilometres, such as 400 or 35,786, or drag the slider.";

    public static final String SPEED_LABEL = "Sideways speed when the engines stop, in kilometres a second";

    public static final String SPEED_PROMPT = "such as 7.7";

    public static final String SPEED_HELP = "Type a speed in kilometres a second, such as 7 or 7.7, or drag the "
            + "slider.";

    public static final String TO_CIRCULAR = "Set to circular orbital speed";

    public static final String TO_CIRCULAR_HELP = "Make the speed exactly the circular orbital speed at this height";

    public static final String TO_ESCAPE = "Set to escape velocity";

    public static final String TO_ESCAPE_HELP = "Make the speed exactly the escape velocity at this height";

    public static final String PATH_HEADING = "The rocket's path after its engines stop";

    public static final String GRAPH_HEADING = "Height against time, after the engines stop";

    public static final String HEIGHT_AXIS = "Height above the surface, in kilometres";

    public static final String YOUR_SPEED = "Your speed";

    public static final String AT_CIRCULAR = "At circular orbital speed";

    public static final String AT_ESCAPE = "At escape velocity";

    public static final String ENGINES_STOP = "Engines stop here";

    public static final String CIRCULAR_ORBIT = "Circular orbit at this height";

    public static final String LANDS = "Lands";

    public static final String LEAVES = "Leaves, never comes back";

    /** The formulas, each letter in words, under the pictures. */
    public static final String FORMULA = "Circular orbital speed = √(G × M ÷ r), and escape velocity = "
            + "√(2 × G × M ÷ r), √2, about 1.414, times as fast. G is the gravitational constant, M is the planet's "
            + "mass, and r is the distance from the planet's centre: its radius plus the height. This ignores air "
            + "resistance.";

    static final String NO_HEIGHT = "Type a height, such as 400.";

    static final String NOT_A_HEIGHT = "\"%s\" isn't a height. Type a number of kilometres, such as 400 or 35,786.";

    static final String TOO_LOW = "A height can't be less than 0.";

    static final String TOO_HIGH = "The tutorial goes up to 100,000 kilometres. Type a height from 0 to 100,000.";

    private OrbitText() {
    }

    /** "400 kilometres above Earth", or "On the Moon's surface". */
    public static String where(Orbit orbit) {
        return orbit.height() == 0 ? "At " + orbit.planet().possessive() + " surface"
                : capitalise(EscapeText.distance(orbit.height())) + " above " + orbit.planet().inSentence();
    }

    /** "400 kilometres above Earth: circular orbital speed 7.67, escape velocity 10.85 kilometres a second". */
    public static String speeds(Orbit orbit) {
        return where(orbit) + ": circular orbital speed " + EscapeText.kilometresPerSecond(orbit.circularSpeed())
                + ", escape velocity " + EscapeText.speed(orbit.escapeVelocity());
    }

    /** Which path the speed gives, in a sentence. */
    public static String verdict(Orbit orbit) {
        String speed = capitalise(EscapeText.speed(orbit.speed()));
        return switch (orbit.kind()) {
            case FALLS_BACK -> speed + " is below the circular orbital speed. The ground doesn't curve away fast "
                    + "enough, so the rocket falls back.";
            case LOW_ELLIPSE -> speed + " is below the circular orbital speed, but the rocket is high enough to miss "
                    + "the ground: its path is an ellipse, lower on the far side, and it comes back.";
            case CIRCLE -> speed + " is the circular orbital speed: the path is a circle, at the same height all the "
                    + "way round.";
            case ELLIPSE -> speed + " is between the circular orbital speed and escape velocity: the path is an "
                    + "ellipse, higher on the far side, and the rocket comes back to where it started.";
            case PARABOLA -> speed + " is escape velocity: the path is a parabola. The rocket leaves, and never comes "
                    + "back.";
            case HYPERBOLA -> speed + " is above escape velocity: the path is a hyperbola. The rocket leaves faster, "
                    + "and never comes back.";
        };
    }

    /** "Falls back", "Circle", "Ellipse" and so on: the path's name. */
    public static String kindShort(Orbit orbit) {
        return switch (orbit.kind()) {
            case FALLS_BACK -> "Falls back";
            case LOW_ELLIPSE, ELLIPSE -> "Ellipse";
            case CIRCLE -> "Circle";
            case PARABOLA -> "Parabola";
            case HYPERBOLA -> "Hyperbola";
        };
    }

    /** What the path picture shows, under it. */
    public static String path(Orbit orbit) {
        return switch (orbit.kind()) {
            case FALLS_BACK -> {
                if (orbit.speed() == 0) {
                    yield orbit.height() == 0 ? "With no speed, the rocket doesn't leave the ground."
                            : "With no sideways speed, it falls straight down, landing "
                                    + EscapeText.duration(orbit.timeToLand()) + " after its engines stopped.";
                }
                yield orbit.timeToLand() < 1 ? "It's at the surface already, so it touches down straight away."
                        : "It lands " + EscapeText.distance(orbit.distanceOverGround()) + " round the planet, "
                                + EscapeText.duration(orbit.timeToLand()) + " after its engines stopped.";
            }
            case LOW_ELLIPSE -> "Its lowest point, on the far side, is " + EscapeText.distance(orbit.lowestPoint())
                    + " up. One orbit takes " + EscapeText.duration(orbit.period()) + ".";
            case CIRCLE -> "It stays " + EscapeText.distance(orbit.height()) + " up. One orbit takes "
                    + EscapeText.duration(orbit.period()) + ".";
            case ELLIPSE -> "Its highest point, on the far side, is " + EscapeText.distance(orbit.highestPoint())
                    + " up. One orbit takes " + EscapeText.duration(orbit.period()) + ".";
            case PARABOLA -> "It goes away, slower and slower, and never comes back.";
            case HYPERBOLA -> "It goes away, and never comes back. Far away, it's still moving at "
                    + EscapeText.speed(orbit.speedFarAway()) + ".";
        };
    }

    /** The graph's mark for the speed chosen: "Your speed: 7.00 kilometres a second". */
    public static String yourSpeed(Orbit orbit) {
        return YOUR_SPEED + ": " + EscapeText.speed(orbit.speed());
    }

    /** "At circular orbital speed: 7.67 kilometres a second". */
    public static String atCircular(Orbit orbit) {
        return AT_CIRCULAR + ": " + EscapeText.speed(orbit.circularSpeed());
    }

    /** "At escape velocity: 10.85 kilometres a second". */
    public static String atEscape(Orbit orbit) {
        return AT_ESCAPE + ": " + EscapeText.speed(orbit.escapeVelocity());
    }

    /** "Highest: 13,245 kilometres" or "Lowest: 850 kilometres", for the far side of an ellipse. */
    public static String farSide(Orbit orbit) {
        return orbit.kind() == Orbit.Kind.LOW_ELLIPSE ? "Lowest: " + EscapeText.distance(orbit.lowestPoint())
                : "Highest: " + EscapeText.distance(orbit.highestPoint());
    }

    /** "400", from metres: as the height box shows it. */
    public static String kilometres(double metres) {
        return String.format(NUMBERS, "%,.0f", metres / 1000);
    }

    private static String capitalise(String text) {
        return text.isEmpty() ? text : Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }
}
