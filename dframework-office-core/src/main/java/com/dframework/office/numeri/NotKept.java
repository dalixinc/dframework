package com.dframework.office.numeri;

import java.util.Collection;
import java.util.stream.Collectors;

/** Something in a file that DNumeri can't keep. Each is in words that go after "This file has". */
public enum NotKept {
    FORMULAS("formulas of a kind that DNumeri can't read, which are now only what they last came to"),
    NAMES("names for cells. Formulas now refer to the cells themselves"),
    CHARTS("charts"),
    DRAWINGS("pictures or shapes"),
    NOTES("comments"),
    MERGED("merged cells, which are now separate"),
    CONDITIONAL("formatting that depends on what's in a cell"),
    VALIDITY("rules for what can be typed in a cell"),
    FILTERS("filters. Every row is shown"),
    PIVOTS("pivot tables, whose last results are kept as plain cells"),
    HIDDEN("hidden sheets, rows or columns, which are now shown"),
    LINKS("links in cells, whose words are kept"),
    WORDS("words formatted on their own within a cell"),
    FONTS("fonts, sizes, underlining or other effects"),
    LAYOUT("text that's wrapped, turned, or set at the top or middle of a cell"),
    FORMATS("ways of showing numbers that DNumeri doesn't have, so they're shown in the nearest it has"),
    PRINTING("areas chosen for printing"),
    LOCKS("protection against changes"),
    CHANGES("tracked changes"),
    MACROS("macros, which DNumeri never runs"),
    OUTSIDE("links to other files, which DNumeri never follows"),
    FAR("formatting of empty cells a long way from the rest"),
    MARKS("characters that can't be in a spreadsheet file, shown as \uFFFD");

    private final String words;

    NotKept(String words) {
        this.words = words;
    }

    public String words() {
        return words;
    }

    /** What to say when it's opened, or nothing if everything is kept. */
    public static String message(Collection<NotKept> lost) {
        return lost.isEmpty() ? "" : "This file has some things that DNumeri can't keep:\n"
                + lost.stream().distinct().sorted().map(each -> "\u2022 " + each.words()).collect(Collectors.joining("\n"))
                + "\nThe file is as it was. Saving over it would lose them, so save it under another name.";
    }
}
