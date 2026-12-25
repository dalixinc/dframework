package com.dframework.relativity;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.math.MathContext;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * The background behind Special Relativity's How it works button: how special relativity works, its equations,
 * and what the Lorentz factor is, ending with the equations worked through at the speed chosen.
 *
 * <p>The words are in {@code background.txt} beside this class, which DFramework Web reads too, so every version
 * says the same. Its lines are: {@code # } a heading, {@code = } an equation, {@code - } an item in a list, and
 * anything else a paragraph. A blank line starts nothing new.
 */
public final class RelativityBackground {

    /** The window's title. */
    public static final String TITLE = "How special relativity works";

    /** The button that opens it. */
    public static final String BUTTON = "How it works";

    /** The last section's heading. */
    public static final String AT_YOUR_SPEED = "At the speed you chose";

    private static final String FILE = "background.txt";

    /** What a line of the background is. */
    public enum Kind { PARAGRAPH, EQUATION, ITEM }

    /** One line: a paragraph, an equation or an item in a list. */
    public record Part(Kind kind, String text) {
    }

    /** A heading and what's under it. */
    public record Section(String heading, List<Part> parts) {

        public Section {
            parts = List.copyOf(parts);
        }
    }

    private RelativityBackground() {
    }

    /** The sections from the file, then the equations worked at {@code at}. */
    public static List<Section> sections(Relativity at) {
        List<Section> sections = new ArrayList<>(parse(read()));
        sections.add(atYourSpeed(at));
        return List.copyOf(sections);
    }

    /** The background's file, as it is. */
    public static String read() {
        try (InputStream in = RelativityBackground.class.getResourceAsStream(FILE)) {
            if (in == null) {
                throw new IllegalStateException(FILE + " is missing from Special Relativity's jar");
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** The sections in a background file. */
    public static List<Section> parse(String text) {
        List<Section> sections = new ArrayList<>();
        String heading = null;
        List<Part> parts = new ArrayList<>();
        for (String raw : text.split("\\R")) {
            String line = raw.strip();
            if (line.isEmpty()) {
                continue;
            }
            if (line.startsWith("# ")) {
                if (heading != null) {
                    sections.add(new Section(heading, parts));
                }
                heading = line.substring(2).strip();
                parts = new ArrayList<>();
            } else if (heading == null) {
                throw new IllegalArgumentException("The background must start with a heading, not: " + line);
            } else if (line.startsWith("= ")) {
                parts.add(new Part(Kind.EQUATION, line.substring(2).strip()));
            } else if (line.startsWith("- ")) {
                parts.add(new Part(Kind.ITEM, line.substring(2).strip()));
            } else {
                parts.add(new Part(Kind.PARAGRAPH, line));
            }
        }
        if (heading != null) {
            sections.add(new Section(heading, parts));
        }
        return sections;
    }

    /** The equations worked through at {@code at}: 0.8 gives 1 − 0.8² = 0.36, √0.36 = 0.6, γ = 1 ÷ 0.6 = 1.6667. */
    public static Section atYourSpeed(Relativity at) {
        String speed = RelativityText.fraction(at.speed());
        double square = (1 - at.speed()) * (1 + at.speed());
        double ratio = at.lengthRatio();
        List<Part> parts = List.of(
                new Part(Kind.PARAGRAPH, "Here are the equations at " + speed + " of the speed of light, "
                        + "the speed you chose. Change it, and these change too."),
                new Part(Kind.EQUATION, "v ÷ c = " + speed),
                new Part(Kind.EQUATION, "1 − v² ÷ c² = 1 − " + speed + "² = " + number(square)),
                new Part(Kind.EQUATION, "√" + number(square) + " = " + number(ratio)),
                new Part(Kind.EQUATION, "γ = 1 ÷ " + number(ratio) + " = " + RelativityText.factor(at.lorentzFactor())),
                new Part(Kind.PARAGRAPH, RelativityText.length(at)),
                new Part(Kind.PARAGRAPH, RelativityText.time(at)));
        return new Section(AT_YOUR_SPEED, parts);
    }

    /** A number to 4 significant figures, written out in full: 0.36, 0.6, 0.001414. */
    static String number(double value) {
        if (value == 0) {
            return "0";
        }
        return new BigDecimal(value).round(new MathContext(4)).stripTrailingZeros().toPlainString();
    }
}
