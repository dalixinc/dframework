package com.dframework.office.numeri;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * What to find in cells. It's only ever words, never a pattern.
 *
 * @param whole whether it has to be all that's in the cell
 */
public record Seek(String words, boolean matchCase, boolean whole) {

    /** Where something was found. */
    public record Found(int sheet, int row, int column) {
    }

    private Pattern pattern() {
        return Pattern.compile(words, Pattern.LITERAL | (matchCase ? 0 : Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE));
    }

    boolean in(String text) {
        Matcher matcher = pattern().matcher(text);
        return !words.isEmpty() && (whole ? matcher.matches() : matcher.find());
    }

    String replace(String text, String with) {
        return pattern().matcher(text).replaceAll(Matcher.quoteReplacement(with));
    }
}
