package com.dframework.gravity;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.dframework.escape.EscapeText;
import com.dframework.escape.Planet;
import com.dframework.orbits.OrbitText;
import com.dframework.relativity.RelativityBackground;
import com.dframework.relativity.RelativityBackground.Kind;
import com.dframework.relativity.RelativityBackground.Part;
import com.dframework.relativity.RelativityBackground.Section;

/**
 * The background behind General Relativity's How it works button: what general relativity adds to special
 * relativity, the equivalence principle, why gravity is curved spacetime, why light bends, and why a clock lower down
 * runs slower, ending with the numbers for the part shown, worked through.
 *
 * <p>The words are in {@code background.txt} beside this class, which DFramework Web reads too, in the same format
 * as Special Relativity's ({@link RelativityBackground#parse}).
 */
public final class GravityBackground {

    /** The window's title. */
    public static final String TITLE = "How general relativity works";

    /** The button that opens it. */
    public static final String BUTTON = RelativityBackground.BUTTON;

    /** The last section's heading, before the part's name. */
    public static final String WHERE_YOU_ARE = "Where you are";

    private static final String FILE = "background.txt";

    private static final Locale NUMBERS = Locale.UK;

    private GravityBackground() {
    }

    /** The sections from the file, then the numbers for the part shown, worked through. */
    public static List<Section> sections(GravityPlace place) {
        List<Section> sections = new ArrayList<>(RelativityBackground.parse(read()));
        sections.add(whereYouAre(place));
        return List.copyOf(sections);
    }

    /** The background's file, as it is. */
    public static String read() {
        try (InputStream in = GravityBackground.class.getResourceAsStream(FILE)) {
            if (in == null) {
                throw new IllegalStateException(FILE + " is missing from General Relativity's jar");
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** "Where you are: light bending", with that part's numbers worked through. */
    public static Section whereYouAre(GravityPlace place) {
        String heading = WHERE_YOU_ARE + ": " + GravityText.partTitle(place.part()).toLowerCase(Locale.ROOT);
        String g = EscapeText.scientific(Planet.GRAVITATIONAL_CONSTANT);
        String c = String.format(NUMBERS, "%,.0f", Spacetime.SPEED_OF_LIGHT);
        List<Part> parts = switch (place.part()) {
            case EQUIVALENCE -> List.of(
                    new Part(Kind.PARAGRAPH, "You chose the lift " + (place.lift() == Lift.ON_EARTH
                            ? "standing on Earth" : "in a rocket, far from any planet") + ". Either way, the ball "
                            + "let go " + String.format(NUMBERS, "%.1f", Spacetime.DROP_HEIGHT) + " metres above the "
                            + "floor meets it after the same time:"),
                    new Part(Kind.EQUATION, "time = √(2 × " + String.format(NUMBERS, "%.1f", Spacetime.DROP_HEIGHT)
                            + " ÷ " + String.format(NUMBERS, "%.2f", Spacetime.FALL_RATE) + ") = "
                            + String.format(NUMBERS, "%.2f", Spacetime.dropTime()) + " seconds"),
                    new Part(Kind.PARAGRAPH, "9.81 metres a second, every second, is how fast a dropped ball speeds "
                            + "up at Earth's surface, and how fast the rocket speeds the lift up."));
            case CURVED_SPACETIME -> {
                Body body = place.body();
                yield List.of(
                        new Part(Kind.PARAGRAPH, GravityText.mass(body)),
                        new Part(Kind.PARAGRAPH, "How much slower a clock at its surface runs than one far away:"),
                        new Part(Kind.EQUATION, "1 − √(1 − 2 × " + g + " × " + EscapeText.scientific(body.mass())
                                + " ÷ (" + String.format(NUMBERS, "%,.0f", body.radius()) + " × " + c + " × " + c
                                + ")) = " + EscapeText.scientific(Spacetime.slowAtSurface(body))),
                        new Part(Kind.PARAGRAPH, "The more mass, the deeper the dip in spacetime, and the more the "
                                + "path curves."));
            }
            case LIGHT_BENDING -> {
                double b = place.closest() * Body.SUN.radius();
                double radians = Spacetime.bend(Body.SUN, b);
                yield List.of(
                        new Part(Kind.PARAGRAPH, "The light passes " + GravityText.sunRadii(place.closest())
                                + " from the Sun's centre: " + String.format(NUMBERS, "%,.0f", b) + " metres."),
                        new Part(Kind.EQUATION, "bend = 4 × " + g + " × " + EscapeText.scientific(Body.SUN.mass())
                                + " ÷ (" + c + " × " + c + " × " + String.format(NUMBERS, "%,.0f", b) + ")"),
                        new Part(Kind.EQUATION, "= " + EscapeText.scientific(radians) + " radians = "
                                + GravityText.arcseconds(Spacetime.sunBendArcseconds(place.closest()))),
                        new Part(Kind.PARAGRAPH, "Twice as far from the Sun, the light bends half as much."));
            }
            case TIME_DILATION -> {
                double r = Body.EARTH.radius() + place.height();
                yield List.of(
                        new Part(Kind.PARAGRAPH, "The higher clock is " + OrbitText.kilometres(place.height())
                                + " kilometres up, so its distance from Earth's centre is " + String.format(NUMBERS,
                                        "%,.0f", Body.EARTH.radius()) + " + " + String.format(NUMBERS, "%,.0f",
                                                place.height()) + " = " + String.format(NUMBERS, "%,.0f", r)
                                + " metres."),
                        new Part(Kind.EQUATION, "rate up there = √(1 − 2 × " + g + " × "
                                + EscapeText.scientific(Body.EARTH.mass()) + " ÷ (" + String.format(NUMBERS, "%,.0f", r)
                                + " × " + c + " × " + c + "))"),
                        new Part(Kind.EQUATION, "= 1 − " + EscapeText.scientific(-Math.expm1(0.5 * Math.log1p(
                                -2 * Body.EARTH.gm() / (r * Spacetime.SPEED_OF_LIGHT * Spacetime.SPEED_OF_LIGHT))))),
                        new Part(Kind.EQUATION, "rate at the surface = 1 − "
                                + EscapeText.scientific(Spacetime.slowAtSurface(Body.EARTH))),
                        new Part(Kind.PARAGRAPH, GravityText.clocks(place.height())));
            }
        };
        return new Section(heading, parts);
    }
}
