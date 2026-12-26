package com.dframework.gravity;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.dframework.escape.EscapeText;
import com.dframework.gravity.GravityPlace.Part;
import com.dframework.orbits.OrbitText;

/**
 * Every word General Relativity's screens show, in both toolkits, in plain words: each number is named in full, never
 * only by a letter or an abbreviation. Numbers are written the British way, as in "20,200".
 */
public final class GravityText {

    private static final Locale NUMBERS = Locale.UK;

    public static final String TITLE = "General Relativity";

    /** One or two lines, above everything else. */
    public static final String INTRO = "Gravity is the curving of space and time by mass and energy. Anything falling "
            + "freely, a dropped ball or a planet in orbit, follows the straightest path it can through that curved "
            + "spacetime. Move between the four parts: each keeps its place.";

    public static final String PARTS_LABEL = "Part";

    public static final String PARTS_HELP = "Each part keeps what you chose in it, so you can come back to it";

    // ---------------------------------------------------------------- 1. the equivalence principle

    public static final String LIFT_LABEL = "The lift is";

    public static final String ON_EARTH = "Standing on Earth";

    public static final String IN_ROCKET = "In a rocket, far from any planet";

    public static final String INSIDE_HEADING = "Inside the lift";

    public static final String GRAVITY_PULLS = "Gravity pulls down";

    public static final String ROCKET_PUSHES = "The rocket speeds it up";

    public static final String EARTH = "Earth";

    public static final String LIFT = "Lift";

    public static final String LET_GO = "Let go";

    public static final String FLOOR = "Floor";

    public static final String INSIDE_CAPTION = "The same in both: the ball falls to the floor. It's drawn every "
            + "tenth of a second.";

    public static final String EQUIVALENCE_NOTE = "The equivalence principle: inside a closed lift, nobody can tell "
            + "whether it's standing on a planet or being sped up by a rocket. Einstein took this to mean that gravity "
            + "and acceleration are the same thing.";

    // ---------------------------------------------------------------- 2. curved spacetime

    public static final String MASS_LABEL = "Mass";

    public static final String FLAT_HEADING = "No mass: flat spacetime";

    public static final String FLAT_CAPTION = "The object goes in a straight line.";

    public static final String CURVED_NOTE = "The grids are a sketch. Real spacetime has four dimensions, and its "
            + "dips are far too small to draw to scale, so a larger mass is drawn deeper, not in proportion.";

    // ---------------------------------------------------------------- 3. light bending

    public static final String CLOSEST_LABEL = "Closest distance from the Sun's centre, in Sun radii";

    public static final String CLOSEST_PROMPT = "such as 1 or 2.5";

    public static final String CLOSEST_HELP = "Type how close the light passes, in Sun radii, from 1 at the Sun's "
            + "edge to 10, or drag the slider.";

    public static final String TO_EDGE = "Set to the Sun's edge";

    public static final String TO_EDGE_HELP = "Make the light graze the Sun's edge, 1 Sun radius from its centre";

    public static final String RAY_HEADING = "Starlight passing the Sun";

    public static final String TRUE_STAR = "Where the star really is";

    public static final String SEEN_STAR = "Where it appears";

    public static final String THE_SUN = "The Sun";

    public static final String RAY_CAPTION = "The bend is drawn far larger than it is.";

    public static final String BEND_HEADING = "Bend against closest distance";

    public static final String BEND_AXIS = "Bend, in seconds of arc";

    public static final String CLOSEST_AXIS = "Closest distance from the Sun's centre, in Sun radii";

    public static final String LIGHT_NOTE = "Bend = 4 × G × M ÷ (c × c × b), where G is the gravitational constant, "
            + "M is the Sun's mass, c is the speed of light, and b is how close the light passes to the Sun's centre. "
            + "It was first measured during the total eclipse of the Sun on 29 May 1919.";

    static final String NO_DISTANCE = "Type a distance, such as 1 or 2.5.";

    static final String NOT_A_DISTANCE = "\"%s\" isn't a distance. Type a number of Sun radii, such as 1 or 2.5.";

    static final String TOO_CLOSE = "Closer than 1 Sun radius, the light would hit the Sun. Type a number from 1 "
            + "to 10.";

    static final String TOO_FAR = "The tutorial goes out to 10 Sun radii. Type a number from 1 to 10.";

    // ---------------------------------------------------------------- 4. gravitational time dilation

    public static final String HEIGHT_LABEL = "Height of the higher clock, in kilometres";

    public static final String HEIGHT_PROMPT = "such as 20,200";

    public static final String HEIGHT_HELP = "Type a height in kilometres, such as 400 or 20,200, or drag the slider.";

    public static final String TO_SATNAV = "Set to satellite navigation's height";

    public static final String TO_SATNAV_HELP = "Put the higher clock where satellite navigation's satellites orbit, "
            + "about 20,200 kilometres up";

    public static final String CLOCKS_HEADING = "Two clocks, one above the other";

    public static final String GAIN_HEADING = "Time the higher clock gains in a day";

    public static final String GAIN_AXIS = "Microseconds a day";

    public static final String HEIGHT_AXIS = "Height above Earth's surface, in kilometres";

    public static final String SATNAV = "Satellite navigation";

    public static final String SURFACE_CLOCK = "At the surface: slower";

    public static final String AT_SURFACE = "At the surface";

    public static final String CLOCK_NOTE = "Rate = √(1 − 2 × G × M ÷ (r × c × c)), where the rate is how fast a "
            + "clock runs compared with a clock far away, G is the gravitational constant, M is Earth's mass, r is "
            + "the distance from Earth's centre, its radius plus the height, and c is the speed of light.";

    private GravityText() {
    }

    // ---------------------------------------------------------------- the parts

    /** The part's name: "The equivalence principle". */
    public static String partTitle(Part part) {
        return switch (part) {
            case EQUIVALENCE -> "The equivalence principle";
            case CURVED_SPACETIME -> "Curved spacetime";
            case LIGHT_BENDING -> "Light bending";
            case TIME_DILATION -> "Gravitational time dilation";
        };
    }

    /** The part's button: "1. Equivalence principle", short enough for four in a row. */
    public static String partButton(Part part) {
        return (part.ordinal() + 1) + ". " + switch (part) {
            case EQUIVALENCE -> "Equivalence principle";
            case CURVED_SPACETIME -> "Curved spacetime";
            case LIGHT_BENDING -> "Light bending";
            case TIME_DILATION -> "Time dilation";
        };
    }

    /** The numbers for what's chosen in the part shown, in bold under the controls. */
    public static String numbers(GravityPlace place) {
        return switch (place.part()) {
            case EQUIVALENCE -> "Let go " + String.format(NUMBERS, "%.1f", Spacetime.DROP_HEIGHT) + " metres above "
                    + "the floor, the ball reaches it after " + String.format(NUMBERS, "%.2f", Spacetime.dropTime())
                    + " seconds, in both.";
            case CURVED_SPACETIME -> mass(place.body());
            case LIGHT_BENDING -> "Passing " + sunRadii(place.closest()) + " from its centre"
                    + (place.closest() == GravityPlace.CLOSEST ? ", at the Sun's edge," : ",")
                    + " starlight bends by " + arcseconds(Spacetime.sunBendArcseconds(place.closest())) + ".";
            case TIME_DILATION -> clocks(place.height());
        };
    }

    /** What the part's pictures show, in a sentence or two. */
    public static String explain(GravityPlace place) {
        return switch (place.part()) {
            case EQUIVALENCE -> place.lift() == Lift.ON_EARTH
                    ? "Standing on Earth, gravity pulls the ball down, and it falls to the floor. Switch to the "
                            + "rocket: inside the lift, everything looks the same."
                    : "Far from any planet, the rocket speeds the lift up by 9.81 metres a second, every second. The "
                            + "ball, once let go, keeps the speed it had, and the floor rushes up to meet it, just as "
                            + "the ball fell on Earth.";
            case CURVED_SPACETIME -> "On the flat grid, with no mass, the object goes in a straight line. Around "
                    + place.body().inSentence() + " the grid dips, and the object's straightest path through it "
                    + "curves round " + place.body().inSentence() + ": that curving is gravity. More mass makes a "
                    + "deeper dip and a bigger curve.";
            case LIGHT_BENDING -> "Light follows curved spacetime too. Starlight passing close to the Sun bends "
                    + "towards it, so the star appears slightly further from the Sun than it really is. The closer the "
                    + "light passes, the more it bends.";
            case TIME_DILATION -> "A clock deeper in a gravitational field runs slower than one higher up. Satellite "
                    + "navigation has to allow for this: the clocks on its satellites run faster than clocks on the "
                    + "ground, and left alone they'd put you kilometres out within a day.";
        };
    }

    /** The line at the foot of the part: what it shows, or its formula with every letter in words. */
    public static String note(Part part) {
        return switch (part) {
            case EQUIVALENCE -> EQUIVALENCE_NOTE;
            case CURVED_SPACETIME -> CURVED_NOTE;
            case LIGHT_BENDING -> LIGHT_NOTE;
            case TIME_DILATION -> CLOCK_NOTE;
        };
    }

    /**
     * A place for every choice the screen can show, each part with each of its choices, so a screen can make room
     * for the longest words any of them has, and keep the pictures the same size from part to part.
     */
    public static List<GravityPlace> everyChoice() {
        List<GravityPlace> places = new ArrayList<>();
        for (Lift lift : Lift.values()) {
            GravityPlace place = new GravityPlace();
            place.lift(lift);
            places.add(place);
        }
        for (Body body : Body.values()) {
            GravityPlace place = new GravityPlace();
            place.choose(Part.CURVED_SPACETIME);
            place.body(body);
            places.add(place);
        }
        for (double closest : new double[] {GravityPlace.CLOSEST, 2.55, GravityPlace.FURTHEST}) {
            GravityPlace place = new GravityPlace();
            place.choose(Part.LIGHT_BENDING);
            place.closest(closest);
            places.add(place);
        }
        for (double height : new double[] {0, 100_000, GravityPlace.SATNAV_HEIGHT, GravityPlace.MAX_HEIGHT}) {
            GravityPlace place = new GravityPlace();
            place.choose(Part.TIME_DILATION);
            place.height(height);
            places.add(place);
        }
        return places;
    }

    // ---------------------------------------------------------------- the pictures' words

    /** "Outside the lift: standing on Earth". */
    public static String outsideHeading(Lift lift) {
        return "Outside the lift: " + (lift == Lift.ON_EARTH ? "standing on Earth" : "in a rocket, far from any "
                + "planet");
    }

    /** "The ball falls: gravity pulls it down." */
    public static String outsideCaption(Lift lift) {
        return lift == Lift.ON_EARTH ? "Gravity pulls the ball down to the floor."
                : "The rocket speeds the floor up to meet the ball.";
    }

    /** "Around Earth: spacetime dipped". */
    public static String curvedHeading(Body body) {
        return "Around " + body.inSentence() + ": spacetime dipped";
    }

    /** "The same start, curved round Earth." */
    public static String curvedCaption(Body body) {
        return "The same start, curved round " + body.inSentence() + ".";
    }

    /** "1.75 at the Sun's edge", beside the graph's first point. */
    public static String atTheEdge() {
        return String.format(NUMBERS, "%.2f", Spacetime.sunBendArcseconds(GravityPlace.CLOSEST)) + " at the Sun's edge";
    }

    /** "20,200 kilometres up: faster". */
    public static String highClock(double height) {
        return OrbitText.kilometres(height) + " kilometres up: faster";
    }

    /** "Faster by 45.7 microseconds a day.", under the clocks. */
    public static String clocksCaption(double height) {
        return height == 0 ? "At the same height, they run at the same rate."
                : "The higher clock is faster by " + microseconds(Spacetime.microsecondsADay(height)) + " a day.";
    }

    // ---------------------------------------------------------------- numbers in words

    /** "Earth: 5.97 × 10²⁴ kilograms. At its surface, clocks run slow by 0.70 parts in a billion." */
    public static String mass(Body body) {
        String times = body == Body.EARTH ? ""
                : ", " + (body.earthMasses() >= 1 ? String.format(NUMBERS, "%,.0f", round(body.earthMasses()))
                        + " times Earth's mass" : String.format(NUMBERS, "%.4f", body.earthMasses()) + " of Earth's mass");
        return body.label() + ": " + EscapeText.scientific(body.mass()) + " kilograms" + times + ". At its surface, "
                + "clocks run slow by " + parts(Spacetime.slowAtSurface(body)) + ".";
    }

    /** "At 20,200 kilometres, a clock runs faster than one at Earth's surface by 0.53 parts in a billion: 45.7 …". */
    public static String clocks(double height) {
        if (height == 0) {
            return "Both clocks are at Earth's surface, so they run at the same rate.";
        }
        return "At " + OrbitText.kilometres(height) + " kilometres up, a clock runs faster than one at Earth's surface "
                + "by " + parts(Spacetime.fasterBy(Body.EARTH, height)) + ": "
                + microseconds(Spacetime.microsecondsADay(height)) + " a day.";
    }

    /** "1 Sun radius", "2.50 Sun radii". */
    public static String sunRadii(double radii) {
        return radii == 1 ? "1 Sun radius" : String.format(NUMBERS, "%.2f", radii) + " Sun radii";
    }

    /** "1.75 seconds of arc". */
    public static String arcseconds(double arcseconds) {
        return String.format(NUMBERS, "%.2f", arcseconds) + " seconds of arc";
    }

    /** "45.7 microseconds". */
    public static String microseconds(double microseconds) {
        return microsecondsNumber(microseconds) + " microseconds";
    }

    /** "45.7", or to two decimals below 10: "3.21". */
    public static String microsecondsNumber(double microseconds) {
        return String.format(NUMBERS, microseconds < 10 ? "%.2f" : "%.1f", microseconds);
    }

    /** A tiny fraction in words: "0.70 parts in a billion", "2.1 parts in a million". */
    public static String parts(double fraction) {
        if (fraction >= 1e-6) {
            return twoFigures(fraction * 1e6) + " parts in a million";
        }
        return twoFigures(fraction * 1e9) + " parts in a billion";
    }

    /** The number to two significant figures: 0.70, 2.1, 45. */
    static String twoFigures(double value) {
        if (value == 0) {
            return "0";
        }
        int decimals = Math.max(0, 1 - (int) Math.floor(Math.log10(Math.abs(value))));
        return String.format(NUMBERS, "%,." + decimals + "f", value);
    }

    /** To three significant figures, for "333,000 times Earth's mass". */
    private static double round(double value) {
        double scale = Math.pow(10, Math.floor(Math.log10(value)) - 2);
        return Math.round(value / scale) * scale;
    }
}
