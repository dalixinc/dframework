package com.dframework.processor;

import java.util.ArrayList;
import java.util.List;

/** Every word How a Processor Works' screens show, so Swing, JavaFX and DFramework Web say the same. */
public final class ProcessorText {

    public static final String INTRO = "A processor carries out a program one instruction at a time, and every "
            + "instruction goes through the same cycle: fetch, decode, execute. Step through the whole program, or "
            + "choose one instruction, and watch the parts at work light up.";

    /** What the row of choices is called. */
    public static final String CHOICES_LABEL = "Step through";

    public static final String CHOICES_HELP = "Each choice keeps its step, so you can move between them and come back "
            + "to where you were.";

    public static final String BACK = "Back";

    public static final String NEXT = "Next";

    public static final String START_AGAIN = "Start again";

    public static final String START_AGAIN_HELP = "Back to this choice's first step";

    /** The picture's titles. */
    public static final String PROCESSOR = "Processor";

    public static final String PROGRAM_MEMORY = "Memory, 0 to 7";

    public static final String NUMBERS_MEMORY = "Memory, 8 to 15";

    /** The instruction register before the first fetch. */
    public static final String EMPTY = "Empty";

    /** The arithmetic unit when it isn't adding or subtracting. */
    public static final String NOT_IN_USE = "Not in use";

    /** After the stages along the top of the picture. */
    public static final String AGAIN = "then again";

    private ProcessorText() {
    }

    /** A choice's button, such as "Whole program" or "Add". */
    public static String choiceButton(Processor.Choice choice) {
        return choice.name();
    }

    /** Such as "Step 3 of 28: Decode, the instruction at address 0". */
    public static String stepHeading(ProcessorPlace place) {
        Processor.Step step = place.step();
        return "Step " + (place.stepIndex() + 1) + " of " + place.choice().steps().size() + ": " + step.stage().title()
                + ", the instruction at address " + step.at();
    }

    /** What a part shows: its value, in words. */
    public static String value(Processor.Step step, Processor.Unit unit) {
        return switch (unit) {
            case PROGRAM_COUNTER -> Integer.toString(step.programCounter());
            case INSTRUCTION_REGISTER -> step.instructionRegister() == null ? EMPTY : step.instructionRegister().words();
            case CONTROL_UNIT -> step.control();
            case REGISTER_A -> Integer.toString(step.registerA());
            case REGISTER_B -> Integer.toString(step.registerB());
            case ARITHMETIC_UNIT -> step.arithmetic().isEmpty() ? NOT_IN_USE : step.arithmetic();
            case MEMORY -> "";
        };
    }

    /** What the picture shows, for a screen reader. */
    public static String pictureLabel(ProcessorPlace place) {
        Processor.Step step = place.step();
        List<String> parts = new ArrayList<>();
        parts.add(stepHeading(place) + ".");
        for (Processor.Unit unit : Processor.Unit.values()) {
            if (unit != Processor.Unit.MEMORY) {
                parts.add(unit.title() + ": " + value(step, unit) + ".");
            }
        }
        List<String> lit = new ArrayList<>();
        for (Processor.Unit unit : Processor.Unit.values()) {
            if (step.lights(unit)) {
                lit.add(unit == Processor.Unit.MEMORY && step.address() >= 0
                        ? "memory at address " + step.address() : unit.title().toLowerCase(java.util.Locale.ROOT));
            }
        }
        if (!lit.isEmpty()) {
            parts.add("At work: " + String.join(", ", lit) + ".");
        }
        parts.add(step.moving());
        return String.join(" ", parts);
    }
}
