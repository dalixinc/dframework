package com.dframework.escape;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.dframework.relativity.RelativityBackground;
import com.dframework.relativity.RelativityBackground.Kind;
import com.dframework.relativity.RelativityBackground.Part;
import com.dframework.relativity.RelativityBackground.Section;

/**
 * The background behind Escape Velocity's How it works button: that escape depends on the speed when the engines
 * stop, what escape velocity is, why a slower rocket falls back, and why it's lower from the Moon, ending with the
 * formula worked through for the planet and speed chosen.
 *
 * <p>The words are in {@code background.txt} beside this class, which DFramework Web reads too, in the same format
 * as Special Relativity's ({@link RelativityBackground#parse}).
 */
public final class EscapeBackground {

    /** The window's title. */
    public static final String TITLE = "How escape velocity works";

    /** The button that opens it. */
    public static final String BUTTON = RelativityBackground.BUTTON;

    /** The last section's heading. */
    public static final String FOR_YOUR_LAUNCH = "For the planet and speed you chose";

    private static final String FILE = "background.txt";

    private EscapeBackground() {
    }

    /** The sections from the file, then the formula worked for {@code launch}. */
    public static List<Section> sections(Launch launch) {
        List<Section> sections = new ArrayList<>(RelativityBackground.parse(read()));
        sections.add(forYourLaunch(launch));
        return List.copyOf(sections);
    }

    /** The background's file, as it is. */
    public static String read() {
        try (InputStream in = EscapeBackground.class.getResourceAsStream(FILE)) {
            if (in == null) {
                throw new IllegalStateException(FILE + " is missing from Escape Velocity's jar");
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** The formula with the planet's numbers in it, and what happens at the speed chosen. */
    public static Section forYourLaunch(Launch launch) {
        Planet planet = launch.planet();
        double inside = 2 * planet.gm() / planet.radius();
        List<Part> parts = List.of(
                new Part(Kind.PARAGRAPH, "Here is the formula for " + planet.inSentence() + ", with "
                        + planet.possessive() + " mass, " + EscapeText.scientific(planet.mass()) + " kilograms, and "
                        + "its radius, " + String.format(Locale.UK, "%,.0f", planet.radius()) + " metres. Change "
                        + "the planet or the speed, and this changes too."),
                new Part(Kind.EQUATION, "escape velocity = √(2 × " + EscapeText.scientific(Planet.GRAVITATIONAL_CONSTANT)
                        + " × " + EscapeText.scientific(planet.mass()) + " ÷ "
                        + String.format(Locale.UK, "%,.0f", planet.radius()) + ")"),
                new Part(Kind.EQUATION, "= √" + String.format(Locale.UK, "%,.0f", inside) + " = "
                        + String.format(Locale.UK, "%,.0f", planet.escapeVelocity()) + " metres a second"),
                new Part(Kind.PARAGRAPH, "That's " + EscapeText.speed(planet.escapeVelocity()) + ". "
                        + EscapeText.verdict(launch) + " " + EscapeText.path(launch)));
        return new Section(FOR_YOUR_LAUNCH, parts);
    }
}
