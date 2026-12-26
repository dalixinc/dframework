package com.dframework.tracker.data;

/** Something to choose from a list: its id, and what to show. An id of 0 means none. */
public record Choice(int id, String text) {

    public static final Choice NONE = new Choice(0, "");

    @Override
    public String toString() {
        return text;
    }
}
