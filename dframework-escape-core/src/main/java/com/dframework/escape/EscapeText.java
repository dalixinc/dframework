package com.dframework.escape;

import java.util.Locale;

/**
 * Every word Escape Velocity's screens show, in both toolkits, in plain words: each number is named in full, never
 * only by a letter or an abbreviation. Numbers are written the British way, as in "13,245".
 */
public final class EscapeText {

    private static final Locale NUMBERS = Locale.UK;

    public static final String TITLE = "Escape Velocity";

    /** One or two lines, above everything else. */
    public static final String INTRO = "Leaving a planet is about the speed a rocket reaches, not about keeping its "
            + "engines running. Choose a planet, and the speed the rocket has when its engines stop, going straight "
            + "up.";

    public static final String PLANET_LABEL = "Planet";

    public static final String SPEED_LABEL = "Speed when the engines stop, in kilometres a second";

    public static final String SPEED_PROMPT = "such as 8 or 11.2";

    public static final String SPEED_HELP = "Type a speed in kilometres a second, such as 8 or 11.2, or drag the "
            + "slider.";

    public static final String TO_ESCAPE_VELOCITY = "Set to escape velocity";

    public static final String TO_ESCAPE_VELOCITY_HELP = "Make the speed exactly the planet's escape velocity";

    public static final String PATH_HEADING = "The rocket's path after its engines stop";

    public static final String GRAPH_HEADING = "Height against time, after the engines stop";

    public static final String HEIGHT_AXIS = "Height above the surface, in kilometres";

    public static final String YOUR_SPEED = "Your speed";

    public static final String AT_ESCAPE_VELOCITY = "At escape velocity";

    public static final String KEEPS_GOING = "Keeps going away";

    public static final String HIGHER = "Goes higher, then back";

    /** The formula, each letter in words, under the pictures. */
    public static final String FORMULA = "Escape velocity = √(2 × G × M ÷ r), where G is the gravitational "
            + "constant, M is the planet's mass, and r is the distance from the planet's centre: from the surface, "
            + "its radius. This ignores air resistance.";

    static final String NO_SPEED = "Type a speed, such as 8.";

    static final String NOT_A_NUMBER = "\"%s\" isn't a speed. Type a number of kilometres a second, such as 8 or "
            + "11.2.";

    static final String TOO_SLOW = "A speed can't be less than 0.";

    static final String TOO_FAST = "The tutorial goes up to 100 kilometres a second. Type a speed from 0 to 100.";

    private EscapeText() {
    }

    /** "Escape velocity from Earth: 11.19 kilometres a second". */
    public static String escapeVelocity(Planet planet) {
        return "Escape velocity from " + planet.inSentence() + ": " + speed(planet.escapeVelocity());
    }

    /** Below, at or above, in a sentence: what happens to the rocket. */
    public static String verdict(Launch launch) {
        String speed = capitalise(speed(launch.speed()));
        return switch (launch.verdict()) {
            case BELOW -> speed + " is below escape velocity, so gravity brings the rocket back.";
            case AT -> speed + " is escape velocity: the rocket just escapes. It slows down for ever, but never "
                    + "stops, and never falls back.";
            case ABOVE -> speed + " is above escape velocity: the rocket escapes, and keeps going away for ever.";
        };
    }

    /** "Below escape velocity", "At escape velocity" or "Above escape velocity". */
    public static String verdictShort(Launch launch) {
        return switch (launch.verdict()) {
            case BELOW -> "Below escape velocity";
            case AT -> "At escape velocity";
            case ABOVE -> "Above escape velocity";
        };
    }

    /** What the path picture shows, under it. */
    public static String path(Launch launch) {
        return switch (launch.verdict()) {
            case BELOW -> launch.speed() == 0 ? "With no speed, the rocket doesn't leave the ground."
                    : "It rises " + distance(launch.highestPoint()) + ", stops, and falls back, landing "
                            + duration(launch.timeToLand()) + " after its engines stopped.";
            case AT -> "It keeps going away, slower and slower, and never falls back.";
            case ABOVE -> "It keeps going away, and never falls back. Far away, it's still moving at "
                    + speed(launch.speedFarAway()) + ".";
        };
    }

    /** The graph's mark for the speed chosen: "Your speed: 8.00 kilometres a second". */
    public static String yourSpeed(Launch launch) {
        return YOUR_SPEED + ": " + speed(launch.speed());
    }

    /** The graph's mark for escape velocity: "At escape velocity: 11.19 kilometres a second". */
    public static String atEscapeVelocity(Planet planet) {
        return AT_ESCAPE_VELOCITY + ": " + speed(planet.escapeVelocity());
    }

    /** The highest point, at the top of the path: "Highest: 13,245 kilometres". */
    public static String highest(Launch launch) {
        return "Highest: " + distance(launch.highestPoint());
    }

    /** "11.19 kilometres a second", from metres a second. */
    public static String speed(double metresPerSecond) {
        return kilometresPerSecond(metresPerSecond) + " kilometres a second";
    }

    /** "11.19", from metres a second: as the speed box shows it. */
    public static String kilometresPerSecond(double metresPerSecond) {
        return String.format(NUMBERS, "%.2f", metresPerSecond / 1000);
    }

    /** "13,245 kilometres", from metres; under 10 kilometres, "850 metres". */
    public static String distance(double metres) {
        if (metres < 10_000) {
            return String.format(NUMBERS, "%,.0f", metres) + (Math.round(metres) == 1 ? " metre" : " metres");
        }
        return String.format(NUMBERS, "%,.0f", metres / 1000) + " kilometres";
    }

    /** "45 seconds", "12 minutes", "2 hours 41 minutes", "3.4 days", "1.7 years". */
    public static String duration(double seconds) {
        if (seconds < 120) {
            return plural(Math.round(seconds), "second");
        }
        if (seconds < 7200) {
            return plural(Math.round(seconds / 60), "minute");
        }
        if (seconds < 48 * 3600) {
            long minutes = Math.round(seconds / 60);
            long hours = minutes / 60;
            long left = minutes % 60;
            return plural(hours, "hour") + (left == 0 ? "" : " " + plural(left, "minute"));
        }
        if (seconds < 365.25 * 86_400) {
            return String.format(NUMBERS, "%,.1f", seconds / 86_400) + " days";
        }
        return String.format(NUMBERS, "%,.1f", seconds / (365.25 * 86_400)) + " years";
    }

    /** The graph's time unit, for a span of {@code seconds}: each with its length in seconds. */
    public enum TimeUnit {
        SECONDS("seconds", 1), MINUTES("minutes", 60), HOURS("hours", 3600), DAYS("days", 86_400),
        YEARS("years", 365.25 * 86_400);

        private final String words;
        private final double seconds;

        TimeUnit(String words, double seconds) {
            this.words = words;
            this.seconds = seconds;
        }

        public String words() {
            return words;
        }

        public double seconds() {
            return seconds;
        }

        /** The unit a graph lasting {@code span} seconds is labelled in: no more than about 200 of them. */
        public static TimeUnit forSpan(double span) {
            if (span < 200) {
                return SECONDS;
            }
            if (span < 200 * 60) {
                return MINUTES;
            }
            if (span < 200 * 3600) {
                return HOURS;
            }
            if (span < 2 * 365.25 * 86_400) {
                return DAYS;
            }
            return YEARS;
        }
    }

    /** "Time since the engines stopped, in minutes". */
    public static String timeAxis(TimeUnit unit) {
        return "Time since the engines stopped, in " + unit.words();
    }

    /** A number on an axis: "12,000", "2.5". */
    public static String tick(double value) {
        if (value == Math.rint(value)) {
            return String.format(NUMBERS, "%,.0f", value);
        }
        String text = String.format(NUMBERS, "%,.2f", value).replaceAll("0+$", "");
        return text.endsWith(".") ? text.substring(0, text.length() - 1) : text;
    }

    /** A step between ticks for an axis from 0 to {@code max}: 1, 2 or 5 times a power of ten, about 4 steps. */
    public static double step(double max) {
        if (!(max > 0)) {
            return 1;
        }
        double rough = max / 4;
        double power = Math.pow(10, Math.floor(Math.log10(rough)));
        double scaled = rough / power;
        return (scaled < 1.5 ? 1 : scaled < 3.5 ? 2 : scaled < 7.5 ? 5 : 10) * power;
    }

    /** {@code value} to 4 significant figures in scientific notation: "5.972 × 10²⁴". */
    public static String scientific(double value) {
        int exponent = (int) Math.floor(Math.log10(Math.abs(value)));
        double mantissa = value / Math.pow(10, exponent);
        if (Math.abs(mantissa) >= 9.9995) {
            mantissa /= 10;
            exponent++;
        }
        return String.format(Locale.ROOT, "%.3f", mantissa) + " × 10" + superscript(exponent);
    }

    private static String superscript(int exponent) {
        String digits = "⁰¹²³⁴⁵⁶⁷⁸⁹";
        StringBuilder out = new StringBuilder(exponent < 0 ? "⁻" : "");
        for (char c : Integer.toString(Math.abs(exponent)).toCharArray()) {
            out.append(digits.charAt(c - '0'));
        }
        return out.toString();
    }

    private static String plural(long n, String unit) {
        return String.format(NUMBERS, "%,d", n) + " " + unit + (n == 1 ? "" : "s");
    }

    private static String capitalise(String text) {
        return text.isEmpty() ? text : Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }
}
