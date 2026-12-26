package com.dframework.processor;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import com.dframework.relativity.RelativityBackground;
import com.dframework.relativity.RelativityBackground.Kind;
import com.dframework.relativity.RelativityBackground.Part;
import com.dframework.relativity.RelativityBackground.Section;

/**
 * The background behind How a Processor Works' How it works button: fetch, decode and execute, what the program
 * counter is for, what a register is, and that a real processor repeats the cycle millions or billions of times a
 * second, ending with where the user is.
 *
 * <p>The words are in {@code background.txt} beside this class, which DFramework Web reads too, in the same format
 * as Special Relativity's ({@link RelativityBackground#parse}).
 */
public final class ProcessorBackground {

    /** The window's title. */
    public static final String TITLE = "How a processor works";

    /** The button that opens it. */
    public static final String BUTTON = RelativityBackground.BUTTON;

    /** The last section's heading. */
    public static final String WHERE_YOU_ARE = "Where you are";

    private static final String FILE = "background.txt";

    private ProcessorBackground() {
    }

    /** The sections from the file, then where {@code place} is. */
    public static List<Section> sections(ProcessorPlace place) {
        List<Section> sections = new ArrayList<>(RelativityBackground.parse(read()));
        sections.add(whereYouAre(place));
        return List.copyOf(sections);
    }

    /** The background's file, as it is. */
    public static String read() {
        try (InputStream in = ProcessorBackground.class.getResourceAsStream(FILE)) {
            if (in == null) {
                throw new IllegalStateException(FILE + " is missing from How a Processor Works' jar");
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** The choice shown, the step reached, and what the processor holds there. */
    public static Section whereYouAre(ProcessorPlace place) {
        Processor.Step step = place.step();
        String choice = place.choiceIndex() == 0 ? "the whole program"
                : "one " + place.choice().name().toLowerCase(java.util.Locale.ROOT) + " instruction";
        List<Part> parts = new ArrayList<>();
        parts.add(new Part(Kind.PARAGRAPH, "You're stepping through " + choice + ", at step " + (place.stepIndex() + 1)
                + " of " + place.choice().steps().size() + ": " + step.stage().title() + ", the instruction at address "
                + step.at() + ". " + step.says()));
        parts.add(new Part(Kind.ITEM, "Program counter: " + step.programCounter()));
        parts.add(new Part(Kind.ITEM, "Instruction register: "
                + ProcessorText.value(step, Processor.Unit.INSTRUCTION_REGISTER)));
        parts.add(new Part(Kind.ITEM, "Register A: " + step.registerA() + ", register B: " + step.registerB()));
        return new Section(WHERE_YOU_ARE, parts);
    }
}
