package com.dframework.dscribbler;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** A section of a notebook: a name, and its pages in the order they were made. */
public final class Section extends Entry {

    final List<Page> pages = new ArrayList<>();
    private final Notebook notebook;

    Section(Notebook notebook, Path path, String name) {
        super(path, name);
        this.notebook = notebook;
    }

    public Notebook notebook() {
        return notebook;
    }

    public List<Page> pages() {
        return Collections.unmodifiableList(pages);
    }

    @Override
    public String kind() {
        return "section";
    }
}
