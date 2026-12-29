package com.dframework.office.verba;

/** What a paragraph is. How each one looks is up to the document's {@link Styles}. */
public enum Style {
    NORMAL("Normal Text"), HEADING_1("Heading 1"), HEADING_2("Heading 2"), HEADING_3("Heading 3");

    private final String label;

    Style(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    public boolean heading() {
        return this != NORMAL;
    }
}
