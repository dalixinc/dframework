package com.dframework.orbits;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.dframework.escape.EscapeText;
import com.dframework.escape.Planet;
import com.dframework.relativity.RelativityBackground;
import com.dframework.relativity.RelativityBackground.Kind;
import com.dframework.relativity.RelativityBackground.Part;
import com.dframework.relativity.RelativityBackground.Section;

/**
 * The background behind Orbits' How it works button: that an orbit is falling around the planet, what circular
 * orbital speed is, why a slower rocket falls back, why a faster one's path is an ellipse, and why escape velocity
 * is about 1.414 times the circular orbital speed, ending with both formulas worked through for the planet, height
 * and speed chosen.
 *
 * <p>The words are in {@code background.txt} beside this class, which DFramework Web reads too, in the same format
 * as Special Relativity's ({@link RelativityBackground#parse}).
 */
public final class OrbitBackground {

    /** The window's title. */
    public static final String TITLE = "How orbits work";

    /** The button that opens it. */
    public static final String BUTTON = RelativityBackground.BUTTON;

    /** The last section's heading. */
    public static final String FOR_YOUR_ORBIT = "For the planet, height and speed you chose";

    private static final String FILE = "background.txt";

    private OrbitBackground() {
    }

    /** The sections from the file, then the formulas worked for {@code orbit}. */
    public static List<Section> sections(Orbit orbit) {
        List<Section> sections = new ArrayList<>(RelativityBackground.parse(read()));
        sections.add(forYourOrbit(orbit));
        return List.copyOf(sections);
    }

    /** The background's file, as it is. */
    public static String read() {
        try (InputStream in = OrbitBackground.class.getResourceAsStream(FILE)) {
            if (in == null) {
                throw new IllegalStateException(FILE + " is missing from Orbits' jar");
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Both formulas with the planet's numbers and the height in them, and what happens at the speed chosen. */
    public static Section forYourOrbit(Orbit orbit) {
        Planet planet = orbit.planet();
        String r = String.format(Locale.UK, "%,.0f", orbit.distance());
        double inside = planet.gm() / orbit.distance();
        List<Part> parts = List.of(
                new Part(Kind.PARAGRAPH, "Here are the formulas for " + planet.inSentence() + ", with "
                        + planet.possessive() + " mass, " + EscapeText.scientific(planet.mass()) + " kilograms. The "
                        + "distance from its centre is its radius, " + String.format(Locale.UK, "%,.0f",
                                planet.radius()) + " metres, plus the height, " + String.format(Locale.UK, "%,.0f",
                                orbit.height()) + " metres: " + r + " metres. Change the planet, the height or the "
                        + "speed, and this changes too."),
                new Part(Kind.EQUATION, "circular orbital speed = √(" + EscapeText.scientific(Planet.GRAVITATIONAL_CONSTANT)
                        + " × " + EscapeText.scientific(planet.mass()) + " ÷ " + r + ")"),
                new Part(Kind.EQUATION, "= √" + String.format(Locale.UK, "%,.0f", inside) + " = "
                        + String.format(Locale.UK, "%,.0f", orbit.circularSpeed()) + " metres a second"),
                new Part(Kind.EQUATION, "escape velocity = √2 × " + String.format(Locale.UK, "%,.0f",
                        orbit.circularSpeed()) + " = " + String.format(Locale.UK, "%,.0f", orbit.escapeVelocity())
                        + " metres a second"),
                new Part(Kind.PARAGRAPH, OrbitText.verdict(orbit) + " " + OrbitText.path(orbit)));
        return new Section(FOR_YOUR_ORBIT, parts);
    }
}
