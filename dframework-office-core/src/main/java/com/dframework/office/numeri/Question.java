package com.dframework.office.numeri;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Something DNumeri has to ask, in the same words in every version.
 *
 * @param id      which it is, for a screen that isn't in this program
 * @param choices the answers, counting from 0. The last leaves things as they are
 */
public record Question(String id, String title, String words, List<String> choices) {

    private static final String CANCEL = "Cancel";
    private static final int MOST_NAMED = 20;

    public Question {
        choices = List.copyOf(choices);
    }

    private static Question of(String id, String title, String words, String... choices) {
        return new Question(id, title, words, List.of(choices));
    }

    /** What was meant by something that can be read in two ways. */
    public static Question meant(Entry.Ask ask, String typed) {
        boolean date = ask == Entry.Ask.DATE_ORDER;
        return of(ask.name(), date ? "Which Date Is It?" : "Which Number Is It?", ask.question(typed) + " DNumeri remembers the answer until it closes.",
                date ? "Day First" : "Decimal Mark", date ? "Month First" : "Sets Thousands Apart", "Leave It as Text");
    }

    /** What's known after an answer to {@link #meant}, or null if it's to be left as text. */
    public static Entry known(Entry now, Entry.Ask ask, int chosen) {
        if (chosen != 0 && chosen != 1) {
            return null;
        }
        return ask == Entry.Ask.DATE_ORDER ? new Entry(now.marks(), chosen == 0 ? Entry.Order.DAY_FIRST : Entry.Order.MONTH_FIRST)
                : new Entry(chosen == 0 ? Marks.COMMA : Marks.POINT, now.order());
    }

    /** Before saving over a file that had something DNumeri can't keep. */
    static Question over(String name, List<NotKept> lost) {
        return of("lost", "Save Over " + name + "?", NotKept.message(lost), "Save As\u2026", "Save Anyway", CANCEL);
    }

    public static Question changed(String name) {
        return of("changed", "Replace " + name + "?", "Another program has changed this file since it was opened here. Saving would lose those changes.",
                "Replace It", CANCEL);
    }

    /** @param loses what {@link BookFile#losesAsCsv} says */
    static Question onlyValues(String loses) {
        return of("values", "Save as CSV?", loses, "Save as a Spreadsheet\u2026", "Save as CSV", CANCEL);
    }

    /** About text that another spreadsheet could run. */
    static Question risky(List<Area> cells) {
        return of("risky", "Some Text Looks Like a Formula", (cells.size() == 1 ? "This cell has" : "These cells have")
                + " text that starts with = + - or @. Another spreadsheet could take it for a formula, and run it when it opens the file:\n"
                + cells.stream().limit(MOST_NAMED).map(Area::name).collect(Collectors.joining(", "))
                + (cells.size() > MOST_NAMED ? ", and " + (cells.size() - MOST_NAMED) + " more" : "")
                + "\nA ' before each stops that, but the file then has the ' in it. Your workbook stays as it is.",
                "Save It Unchanged", "Put a ' Before Each", CANCEL);
    }

    /** @param cannot what {@link Csv#cannotKeep} says */
    static Question unicode(String cannot) {
        return of("unicode", "Save in UTF-8?", cannot, "Save in UTF-8", CANCEL);
    }

    /** Which sheets to print. */
    public static Question whichSheets(String shown) {
        return of("sheets", "Which Sheets?", "This workbook has more than one sheet.", "Only " + shown, "All of Them", CANCEL);
    }

    public static Question deleteSheet(String name) {
        return of("delete", "Delete " + name + "?", "Everything on this sheet goes. Undo brings it back.", "Delete It", CANCEL);
    }

    // What needs no answer

    /** What to call the message about a file that's been opened. */
    static String aboutOpened(Opened opened, String name) {
        return opened.lost().isEmpty() ? "Some Formulas in " + name + " Can't Be Worked Out" : "Some of " + name + " Can't Be Kept";
    }

    /** What to say after pasting, or nothing. @param asked how many values had to be left as text */
    public static String pasted(String clipboard, int asked) {
        if (clipboard == null || clipboard.isEmpty()) {
            return "There's nothing on the clipboard that can be pasted here.";
        }
        return asked <= 0 ? "" : asked + (asked == 1 ? " value could be" : " values could each be") + " read in two ways, such as 3/4/2026, so "
                + (asked == 1 ? "it's" : "they're") + " kept as text. Type one again to say which is meant.";
    }

    static String missing(Set<String> characters) {
        return "No font on this computer has these, so there's a question mark for each:\n" + characters.stream().limit(MOST_NAMED).collect(Collectors.joining(" "));
    }
}
