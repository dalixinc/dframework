package com.dframework.office.numeri;

/**
 * Pointing at cells while a formula is being typed: after = or + or an open bracket, a click puts the cell's name in, and a drag
 * puts in a range.
 */
public final class Pointing {

    private static final String BEFORE = "=+-*/^&<>(,;:";

    /** A formula, and where the cursor is in it. */
    public record Text(String words, int caret) {
    }

    private String before;
    private String after;
    private int row;
    private int column;
    /** The sheet's name with its mark, if it's another sheet than the formula's. */
    private String on = "";
    private String last = "";

    public Pointing() {
        // It starts when a cell is clicked.
    }

    /**
     * Starts at a cell if a name can go here. Null if not, so that the click means what it usually does.
     *
     * @param sheet the cell's, or null if it's the formula's own
     */
    public Text start(Text now, String sheet, int atRow, int atColumn) {
        String first = now.words.substring(0, now.caret);
        String plain = first.stripTrailing();
        boolean fits = now.words.startsWith("=") && !plain.isEmpty() && BEFORE.indexOf(plain.charAt(plain.length() - 1)) >= 0 && !quoted(plain);
        // Clicking again puts another in its place.
        boolean again = before != null && first.startsWith(before) && first.length() > before.length() && now.words.equals(first + after)
                && first.substring(before.length()).equals(last);
        if (!fits && !again) {
            before = null;
            return null;
        }
        if (!again) {
            before = first;
            after = now.words.substring(now.caret);
        }
        on = sheet == null ? "" : Ref.quoted(sheet) + "!";
        row = atRow;
        column = atColumn;
        return put(Area.of(row, column));
    }

    /** The range from where it started to here. */
    public Text drag(int toRow, int toColumn) {
        return put(Area.between(row, column, toRow, toColumn));
    }

    private Text put(Area area) {
        last = on + area.name();
        return new Text(before + last + after, before.length() + last.length());
    }

    public void stop() {
        before = null;
    }

    private static boolean quoted(String text) {
        return text.chars().filter(c -> c == '"').count() % 2 == 1;
    }
}
