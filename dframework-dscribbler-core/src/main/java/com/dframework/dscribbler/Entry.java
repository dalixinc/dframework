package com.dframework.dscribbler;

import java.nio.file.Path;

/** A notebook, a section or a page. Only {@link Notes} changes one. */
public abstract sealed class Entry permits Notebook, Section, Page {

    private final Path path;
    private String name;

    Entry(Path path, String name) {
        this.path = path;
        this.name = name;
    }

    /** Its folder, or a page's file. */
    public final Path path() {
        return path;
    }

    /** Its name; a page's is its title, which may be empty. */
    public final String name() {
        return name;
    }

    /** Its name for a list: never empty. */
    public String label() {
        return name;
    }

    /** "notebook", "section" or "page". */
    public abstract String kind();

    final void setName(String name) {
        this.name = name;
    }

    @Override
    public final String toString() {
        return label();
    }
}
