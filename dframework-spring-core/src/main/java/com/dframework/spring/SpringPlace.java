package com.dframework.spring;

import java.util.List;

/**
 * Where the user is in Spring and Spring Boot's tour: the part shown, and the step reached in each part. Choosing
 * another part keeps every part's step, so moving between them never loses the place in the picture.
 */
public final class SpringPlace {

    private final List<SpringTour.Part> parts;
    private final int[] steps;
    private int part;

    /** At the first step of the first part. */
    public SpringPlace() {
        this(SpringTour.parts());
    }

    public SpringPlace(List<SpringTour.Part> parts) {
        if (parts.isEmpty()) {
            throw new IllegalArgumentException("A tour needs a part");
        }
        this.parts = List.copyOf(parts);
        this.steps = new int[parts.size()];
    }

    public List<SpringTour.Part> parts() {
        return parts;
    }

    /** The part shown, from 0. */
    public int partIndex() {
        return part;
    }

    public SpringTour.Part part() {
        return parts.get(part);
    }

    /** The step reached in the part shown, from 0. */
    public int stepIndex() {
        return steps[part];
    }

    public SpringTour.Step step() {
        return part().step(steps[part]);
    }

    /** Shows part {@code index}, at the step it was left at. */
    public void choose(int index) {
        if (index < 0 || index >= parts.size()) {
            throw new IllegalArgumentException("No part " + index);
        }
        part = index;
    }

    public boolean hasNext() {
        return steps[part] < part().steps().size() - 1;
    }

    public boolean hasBack() {
        return steps[part] > 0;
    }

    /** The next step, if there is one. */
    public void next() {
        if (hasNext()) {
            steps[part]++;
        }
    }

    /** The step before, if there is one. */
    public void back() {
        if (hasBack()) {
            steps[part]--;
        }
    }

    /** The part shown, back at its first step. */
    public void startAgain() {
        steps[part] = 0;
    }
}
