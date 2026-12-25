package com.dframework.relativity;

import java.util.Locale;

/**
 * Every word Special Relativity's screens show, in both toolkits, in plain words: each number is named in full,
 * never only by a letter. Numbers are written the British way, as in "239,833,966".
 */
public final class RelativityText {

    private static final Locale NUMBERS = Locale.UK;

    public static final String TITLE = "Special Relativity";

    /** One line, so it fits above everything else. */
    public static final String INTRO = "Choose a speed below the speed of light. Seen from rest, a moving object is "
            + "shorter along its direction of motion, and a moving clock runs slower.";

    public static final String SPEED_LABEL = "Speed, as a fraction of the speed of light";

    public static final String SPEED_PROMPT = "such as 0.8 or 80%";

    public static final String SPEED_HELP = "Type a fraction such as 0.8, or a percentage such as 80%, or drag "
            + "the slider.";

    public static final String LENGTH_HEADING = "Length";

    public static final String TIME_HEADING = "Time";

    public static final String AT_REST = "At rest";

    public static final String MOVING = "Moving";

    public static final String CLOCK_AT_REST = "Clock at rest";

    public static final String MOVING_CLOCK = "Moving clock";

    public static final String DIRECTION = "Direction of motion";

    public static final String RESTART_CLOCKS = "Restart the clocks";

    public static final String LENGTH_GRAPH = "Length compared with the length at rest";

    public static final String TIME_GRAPH = "Moving clock's time compared with the time at rest";

    public static final String GRAPH_SPEED_AXIS = "Speed, as a fraction of the speed of light";

    public static final String GRAPHS_NOTE = "Both graphs fall the same way: each is 1 divided by the Lorentz "
            + "factor. They fall slowly at first, and steeply near the speed of light.";

    /** How long the rocket in the picture is, at rest, in metres. */
    public static final int ROCKET_METRES = 10;

    static final String NO_SPEED = "Type a speed, such as 0.8.";

    static final String NOT_A_NUMBER = "\"%s\" isn't a speed. Type a fraction such as 0.8, or a percentage such "
            + "as 80%%.";

    static final String TOO_SLOW = "A speed can't be less than 0.";

    static final String TOO_FAST = "Nothing with mass reaches the speed of light, so the speed must be less "
            + "than 1, or 100%.";

    static final String MEANT_PERCENT = "For %1$s%% of the speed of light, type %1$s%%.";

    private RelativityText() {
    }

    /** "0.8 of the speed of light: 239,833,966 metres a second". */
    public static String speed(Relativity at) {
        return fraction(at.speed()) + " of the speed of light: " + String.format(NUMBERS, "%,.0f", at.metresPerSecond())
                + " metres a second";
    }

    /** "Lorentz factor: 1.6667". */
    public static String lorentzFactor(Relativity at) {
        return "Lorentz factor: " + factor(at.lorentzFactor());
    }

    /** "Moving, it measures 6.00 metres: 60.0% of its length at rest." */
    public static String length(Relativity at) {
        return "At rest, the rocket is " + ROCKET_METRES + " metres long. Moving, it measures "
                + String.format(NUMBERS, "%.2f", ROCKET_METRES * at.lengthRatio()) + " metres: "
                + percent(at.lengthRatio()) + " of its length at rest.";
    }

    /** "While 10 seconds pass at rest, the moving clock shows 6.00 seconds: 60.0% of the time at rest." */
    public static String time(Relativity at) {
        return "While 10 seconds pass on the clock at rest, the moving clock shows "
                + String.format(NUMBERS, "%.2f", 10 * at.timeRatio()) + " seconds: " + percent(at.timeRatio())
                + " of the time at rest.";
    }

    /** What a clock shows, under its name: "12.3 seconds". */
    public static String seconds(double seconds) {
        return String.format(NUMBERS, "%.1f", seconds) + " seconds";
    }

    /** A clock's caption on one line: "Clock at rest: 12.3 seconds". */
    public static String clock(String which, double seconds) {
        return which + ": " + String.format(NUMBERS, "%.1f", seconds) + " seconds";
    }

    /** The graphs' mark at the chosen speed: "0.8: 60.0%". */
    public static String mark(Relativity at) {
        return fraction(at.speed()) + ": " + percent(at.lengthRatio());
    }

    /** The speed as typed would show it: 0.8, 0.95, 0.9999, never more than 6 decimal places. */
    public static String fraction(double speed) {
        String text = String.format(Locale.ROOT, "%.6f", speed).replaceAll("0+$", "");
        return text.endsWith(".") ? text + "0" : text;
    }

    /** A Lorentz factor: 4 decimal places under 10, then 2; never less than 1. */
    public static String factor(double factor) {
        return String.format(NUMBERS, factor < 10 ? "%.4f" : "%,.2f", factor);
    }

    /** A ratio as a percentage: 1 decimal place, or 2 under 1%. */
    public static String percent(double ratio) {
        double percent = ratio * 100;
        return String.format(NUMBERS, percent < 1 ? "%.2f%%" : "%.1f%%", percent);
    }
}
