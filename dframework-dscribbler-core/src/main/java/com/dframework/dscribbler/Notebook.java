package com.dframework.dscribbler;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** A notebook: a name, and its sections in the order they were made. */
public final class Notebook extends Entry {

    final List<Section> sections = new ArrayList<>();

    Notebook(Path path, String name) {
        super(path, name);
    }

    public List<Section> sections() {
        return Collections.unmodifiableList(sections);
    }

    @Override
    public String kind() {
        return "notebook";
    }
}
