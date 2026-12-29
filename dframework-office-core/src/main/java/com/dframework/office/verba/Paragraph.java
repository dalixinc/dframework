package com.dframework.office.verba;

import java.util.ArrayList;
import java.util.List;
import java.util.function.UnaryOperator;

/**
 * A paragraph: runs of text and pictures. Runs that are formatted alike become one, so two paragraphs that look the same
 * are equal.
 *
 * @param mark how text typed in it would be formatted while it's empty
 */
public record Paragraph(Style style, ParaFormat format, List<Run> runs, CharFormat mark) {

    public static final Paragraph EMPTY = new Paragraph(Style.NORMAL, ParaFormat.USUAL, List.of(), CharFormat.PLAIN);

    public Paragraph {
        runs = joined(runs);
        if (!runs.isEmpty()) {
            mark = CharFormat.PLAIN;
        }
    }

    private static List<Run> joined(List<Run> runs) {
        List<Run> all = new ArrayList<>(runs.size());
        for (Run run : runs) {
            if (run.length() == 0) {
                continue;
            }
            if (run instanceof Run.Text now && !all.isEmpty() && all.getLast() instanceof Run.Text last && last.format().equals(now.format())) {
                all.set(all.size() - 1, new Run.Text(last.text() + now.text(), now.format()));
            } else {
                all.add(run);
            }
        }
        return List.copyOf(all);
    }

    /** One with this text in it, all formatted alike. */
    public static Paragraph of(String text) {
        return EMPTY.withRuns(List.of(new Run.Text(text, CharFormat.PLAIN)));
    }

    public int length() {
        int length = 0;
        for (Run run : runs) {
            length += run.length();
        }
        return length;
    }

    /** Its text, with {@link Run#PICTURE} for each picture. */
    public String text() {
        if (runs.size() == 1 && runs.getFirst() instanceof Run.Text only) {
            return only.text();
        }
        StringBuilder text = new StringBuilder();
        for (Run run : runs) {
            if (run instanceof Run.Text piece) {
                text.append(piece.text());
            } else {
                text.append(Run.PICTURE);
            }
        }
        return text.toString();
    }

    /** The runs between two places, with those at the ends cut. */
    List<Run> between(int from, int to) {
        List<Run> some = new ArrayList<>();
        int at = 0;
        for (Run run : runs) {
            int start = Math.max(from, at) - at;
            int end = Math.min(to, at + run.length()) - at;
            if (start < end) {
                some.add(run instanceof Run.Text text ? new Run.Text(text.text().substring(start, end), text.format()) : run);
            }
            at += run.length();
        }
        return some;
    }

    /** With what's between two places in it formatted differently. */
    Paragraph formatted(int from, int to, UnaryOperator<CharFormat> change) {
        List<Run> now = new ArrayList<>(between(0, from));
        between(from, to).forEach(run -> now.add(run.withFormat(change.apply(run.format()))));
        now.addAll(between(to, length()));
        return withRuns(now);
    }

    /** How text typed here would be formatted: as what's before it is, or after it at the start. A link isn't carried on past its end. */
    public CharFormat formatAt(int at) {
        if (runs.isEmpty()) {
            return mark;
        }
        int end = 0;
        for (int i = 0; i < runs.size(); i++) {
            end += runs.get(i).length();
            if (at <= end) {
                CharFormat format = runs.get(i).format();
                boolean goesOn = at > 0 && at < end || i + 1 < runs.size() && at == end && format.link() != null
                        && format.link().equals(runs.get(i + 1).format().link());
                return goesOn ? format : format.withLink(null);
            }
        }
        return runs.getLast().format().withLink(null);
    }

    public Paragraph withRuns(List<Run> now) {
        return new Paragraph(style, format, now, mark);
    }

    public Paragraph withFormat(ParaFormat now) {
        return new Paragraph(style, now, runs, mark);
    }

    /** Of this style, with the space above and below that it has. */
    public Paragraph withStyle(Style now, Styles styles) {
        Styles.StyleLook look = styles.look(now);
        return new Paragraph(now, now == style ? format : format.withAround(look.before(), look.after()), runs, mark);
    }

    Paragraph withMark(CharFormat now) {
        return new Paragraph(style, format, runs, now);
    }
}
