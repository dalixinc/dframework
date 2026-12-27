package com.dframework.dscribbler;

import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/** A page: a title, which is its {@link #name}, and a body of plain text, with markers for its {@link Pictures}. */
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

    /** The files of the pictures in its body, each once. */
    public List<String> pictures() {
        return Pictures.pieces(Pictures.stem(this), body).stream().map(Pictures.Piece::picture)
                .filter(Objects::nonNull).distinct().toList();
    }

    /** Its body without its pictures' markers. */
    String words() {
        return Pictures.pieces(Pictures.stem(this), body).stream().map(p -> p.text() == null ? " " : p.text())
                .collect(Collectors.joining());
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
