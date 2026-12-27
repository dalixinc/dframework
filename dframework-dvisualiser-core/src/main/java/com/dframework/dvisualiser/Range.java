package com.dframework.dvisualiser;

/** A stretch of an axis, from its low end to its high end. */
public record Range(double from, double to) {

    public Range {
        if (!(from < to)) {
            throw new IllegalArgumentException(from + " isn't less than " + to);
        }
    }

    public double span() {
        return to - from;
    }

    public boolean holds(double value) {
        return value >= from && value <= to;
    }
}
