package com.dframework.spring;

import java.util.ArrayList;
import java.util.List;

import com.dframework.relativity.RelativityBackground;
import com.dframework.relativity.RelativityBackground.Kind;
import com.dframework.relativity.RelativityBackground.Part;
import com.dframework.relativity.RelativityBackground.Section;

/**
 * The background behind Spring and Spring Boot's How it works button: what Spring is, what Spring Boot adds, and
 * what Spring Cloud Data Flow adds with streams and tasks, ending with the part and step the user is on.
 *
 * <p>The words are in {@code background.txt} beside this class, which DFramework Web reads too, in the same format
 * as Special Relativity's ({@link RelativityBackground#parse}).
 */
public final class SpringBackground {

    /** The window's title. */
    public static final String TITLE = "How Spring, Spring Boot and Data Flow work";

    /** The button that opens it. */
    public static final String BUTTON = RelativityBackground.BUTTON;

    /** The last section's heading. */
    public static final String WHERE_YOU_ARE = "Where you are";

    private SpringBackground() {
    }

    /** The sections from the file, then where {@code place} is. */
    public static List<Section> sections(SpringPlace place) {
        List<Section> sections = new ArrayList<>(RelativityBackground.parse(read()));
        sections.add(whereYouAre(place));
        return List.copyOf(sections);
    }

    /** The background's file, as it is. */
    public static String read() {
        try (var in = SpringBackground.class.getResourceAsStream("background.txt")) {
            if (in == null) {
                throw new IllegalStateException("background.txt is missing from Spring and Spring Boot's jar");
            }
            return new String(in.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
        } catch (java.io.IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
    }

    /** The part shown, its steps, and the step reached. */
    public static Section whereYouAre(SpringPlace place) {
        SpringTour.Part part = place.part();
        List<Part> parts = new ArrayList<>();
        parts.add(new Part(Kind.PARAGRAPH, "You're on part " + (place.partIndex() + 1) + ", " + part.title() + ": "
                + part.summary() + " Its steps are:"));
        for (int i = 0; i < part.steps().size(); i++) {
            parts.add(new Part(Kind.ITEM, (i + 1) + ". " + part.step(i).title()
                    + (i == place.stepIndex() ? " (you're here)" : "")));
        }
        return new Section(WHERE_YOU_ARE, parts);
    }
}
