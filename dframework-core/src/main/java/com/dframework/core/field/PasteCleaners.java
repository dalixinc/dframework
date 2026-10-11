package com.dframework.core.field;

/** Ways a text field can tidy pasted text before it goes in. */
public final class PasteCleaners {

    private PasteCleaners() {
    }

    /**
     * The default paste cleaner. Text containing line breaks or tabs is
     * reduced to its first non-blank line, and that to its first non-blank
     * tab-separated cell, then trimmed. Other text is left alone, so typing a
     * space, or setting {@code " x "}, is unchanged.
     *
     * <pre>{@code
     * "a1fa325\n"            -> "a1fa325"
     * "\n  main  \n"        -> "main"
     * "a1fa325\tMerge ..."   -> "a1fa325"
     * }</pre>
     */
    public static String firstValue(String text) {
        if (text == null || text.indexOf('\n') < 0 && text.indexOf('\r') < 0 && text.indexOf('\t') < 0) {
            return text;
        }
        String line = text.lines().filter(l -> !l.isBlank()).findFirst().orElse("");
        for (String cell : line.split("\t")) {
            if (!cell.isBlank()) {
                return cell.strip();
            }
        }
        return "";
    }
}
