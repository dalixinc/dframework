package com.dframework.office.verba;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Finds words in a document. What's looked for is only ever words, never a pattern. */
public record Finder(String words, boolean matchCase, boolean wholeWords) {

    /** Where something was found. */
    public record Found(int from, int to) {
    }

    private Matcher matcher(String text) {
        return Pattern.compile(words, Pattern.LITERAL | (matchCase ? 0 : Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE)).matcher(text);
    }

    private static boolean word(int character) {
        return Character.isLetterOrDigit(character) || character == '_' || Character.getType(character) == Character.NON_SPACING_MARK;
    }

    private boolean fits(String text, int from, int to) {
        // Only an end that's a word itself can be part of a longer one.
        return !wholeWords || (from == 0 || !word(text.codePointBefore(from)) || !word(text.codePointAt(from)))
                && (to == text.length() || !word(text.codePointAt(to)) || !word(text.codePointBefore(to)));
    }

    /** Everywhere the words are. */
    public List<Found> all(Doc doc) {
        List<Found> found = new ArrayList<>();
        if (!words.isEmpty()) {
            String text = doc.text();
            Matcher matcher = matcher(text);
            int from = 0;
            while (matcher.find(from)) {
                boolean fits = fits(text, matcher.start(), matcher.end());
                if (fits) {
                    found.add(new Found(matcher.start(), matcher.end()));
                }
                from = fits ? matcher.end() : matcher.start() + 1;
            }
        }
        return found;
    }

    /** The next one from here on, or the first of all if there are none after. */
    public Optional<Found> next(Doc doc, int from) {
        List<Found> all = all(doc);
        return all.stream().filter(each -> each.from() >= from).findFirst().or(() -> all.stream().findFirst());
    }

    /** The last one that ends by here, or the last of all if there are none before. */
    public Optional<Found> previous(Doc doc, int before) {
        List<Found> all = all(doc);
        return all.reversed().stream().filter(each -> each.to() <= before).findFirst().or(() -> all.reversed().stream().findFirst());
    }

    /** With every one of them replaced. The new words are formatted as the old ones started. */
    public Doc replaceAll(Doc doc, String with) {
        List<Found> all = all(doc);
        if (words.indexOf('\n') >= 0 || with.indexOf('\n') >= 0) {
            Doc now = doc;
            for (Found each : all.reversed()) {
                now = now.replace(each.from(), each.to(), with, started(doc, each));
            }
            return now;
        }
        // Each paragraph is made once, however many there are in it.
        List<Paragraph> paragraphs = new ArrayList<>(doc.paragraphs());
        int next = 0;
        while (next < all.size()) {
            int index = doc.paragraphAt(all.get(next).from());
            Paragraph paragraph = paragraphs.get(index);
            int start = doc.start(index);
            int done = 0;
            List<Run> runs = new ArrayList<>();
            while (next < all.size() && all.get(next).from() <= start + paragraph.length()) {
                Found each = all.get(next++);
                runs.addAll(paragraph.between(done, each.from() - start));
                runs.add(new Run.Text(with, started(doc, each)));
                done = each.to() - start;
            }
            runs.addAll(paragraph.between(done, paragraph.length()));
            paragraphs.set(index, paragraph.withRuns(runs));
        }
        return new Doc(doc.page(), doc.styles(), paragraphs);
    }

    /** How the first character of what was found is formatted. */
    public static CharFormat started(Doc doc, Found found) {
        int index = doc.paragraphAt(found.from());
        int at = found.from() - doc.start(index);
        List<Run> first = doc.paragraphs().get(index).between(at, at + 1);
        return first.isEmpty() ? doc.formatAt(found.from()) : first.getFirst().format();
    }
}
