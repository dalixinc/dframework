package com.dframework.office.verba;

import java.util.Collection;
import java.util.stream.Collectors;

/** Something in a file that DVerba can't keep. Each is in words that go after "This document has". */
public enum Lost {
    TABLES("tables, whose words are kept but not their rows and columns"),
    HEADERS("headers or footers"),
    NOTES("footnotes or endnotes"),
    COMMENTS("comments"),
    CHANGES("tracked changes, which are shown as if they'd been accepted"),
    OBJECTS("embedded objects, of which only the picture is kept"),
    DRAWINGS("shapes or text boxes, or pictures that text goes round"),
    PICTURES("pictures of a kind that DVerba can't show"),
    CROPPED("cropped pictures, which are shown whole"),
    FIELDS("fields, such as page numbers or dates, which are now ordinary text"),
    LINKS("links to places in the document, to files, or to something other than a web page or an email address"),
    EFFECTS("text effects, such as superscript, shadow or small capitals"),
    HIDDEN("hidden text"),
    NUMBERING("numbering of a kind DVerba doesn't have, such as 1.1.1"),
    TABS("tab stops of its own"),
    COLUMNS("columns, or pages of different sizes"),
    BORDERS("paragraph borders or shading"),
    RIGHT_TO_LEFT("paragraphs that go from right to left");

    private final String words;

    Lost(String words) {
        this.words = words;
    }

    public String words() {
        return words;
    }

    /** What to say when it's opened, or nothing if nothing is lost. */
    public static String message(Collection<Lost> lost) {
        return lost.isEmpty() ? "" : "This document has some things that DVerba can't keep:\n"
                + lost.stream().distinct().sorted().map(each -> "• " + each.words()).collect(Collectors.joining("\n"))
                + "\nThe file is as it was. Saving over it would lose them, so save it under another name.";
    }
}
