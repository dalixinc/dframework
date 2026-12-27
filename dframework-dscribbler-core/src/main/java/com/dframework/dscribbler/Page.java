package com.dframework.dscribbler;

import java.nio.file.Path;

/** A page: a title, which is its {@link #name}, and a body of plain text. */
public final class Page extends Entry {

    /** What a page with no title is called in lists. */
    public static final String UNTITLED = "Untitled page";

    private final Section section;
    private String body;

    Page(Section section, Path path, String title, String body) {
        super(path, title);
        this.section = section;
        this.body = body;
    }

    public Section section() {
        return section;
    }

    public String body() {
        return body;
    }

    void setBody(String body) {
        this.body = body;
    }

    @Override
    public String label() {
        return name().isBlank() ? UNTITLED : name();
    }

    @Override
    public String kind() {
        return "page";
    }
}
