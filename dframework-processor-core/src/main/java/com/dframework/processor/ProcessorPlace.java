package com.dframework.processor;

import java.util.List;

/**
 * Where the user is in How a Processor Works: the choice shown (the whole program, or one instruction), and the
 * step reached in each. Choosing another keeps every choice's step, so moving between them never loses the place.
 */
public final class ProcessorPlace {

    private final List<Processor.Choice> choices;
    private final int[] steps;
    private int choice;

    /** At the first step of the whole program. */
    public ProcessorPlace() {
        this(Processor.choices());
    }

    public ProcessorPlace(List<Processor.Choice> choices) {
        if (choices.isEmpty()) {
            throw new IllegalArgumentException("There must be something to step through");
        }
        this.choices = List.copyOf(choices);
        this.steps = new int[choices.size()];
    }

    public List<Processor.Choice> choices() {
        return choices;
    }

    /** The choice shown, from 0. */
    public int choiceIndex() {
        return choice;
    }

    public Processor.Choice choice() {
        return choices.get(choice);
    }

    /** The step reached in the choice shown, from 0. */
    public int stepIndex() {
        return steps[choice];
    }

    public Processor.Step step() {
        return choice().step(steps[choice]);
    }

    /** Shows choice {@code index}, at the step it was left at. */
    public void choose(int index) {
        if (index < 0 || index >= choices.size()) {
            throw new IllegalArgumentException("No choice " + index);
        }
        choice = index;
    }

    public boolean hasNext() {
        return steps[choice] < choice().steps().size() - 1;
    }

    public boolean hasBack() {
        return steps[choice] > 0;
    }

    /** The next step, if there is one. */
    public void next() {
        if (hasNext()) {
            steps[choice]++;
        }
    }

    /** The step before, if there is one. */
    public void back() {
        if (hasBack()) {
            steps[choice]--;
        }
    }

    /** The choice shown, back at its first step. */
    public void startAgain() {
        steps[choice] = 0;
    }
}
