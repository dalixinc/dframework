package com.dframework.office.verba;

import com.dframework.office.verba.Pen.Word;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/** One line of text, measured, with a font for every letter that has one. */
public final class Letters {

    private static final int UNKNOWN = '?';

    /** Letters side by side that have the same font. */
    private record Piece(Typeface face, String text, double width) {
    }

    private final Look look;
    private final List<Piece> pieces;
    private final double width;
    private final Set<String> missing;

    private Letters(Look look, List<Piece> pieces, Set<String> missing) {
        this.look = look;
        this.pieces = pieces;
        this.width = pieces.stream().mapToDouble(Piece::width).sum();
        this.missing = missing;
    }

    public static Letters of(String text, Look look) {
        return part(text, look, 0, Double.MAX_VALUE);
    }

    /** Only the letters that are whole between these two, in points from the start. */
    public static Letters part(String text, Look look, double from, double to) {
        Typefaces fonts = Typefaces.here();
        Typeface own = fonts.of(look);
        List<Piece> pieces = new ArrayList<>();
        Set<String> missing = new TreeSet<>();
        StringBuilder piece = new StringBuilder();
        Typeface face = own;
        double wide = 0;
        double x = 0;
        for (int i = 0; i < text.length() && x <= to; i += Character.charCount(text.codePointAt(i))) {
            int c = text.codePointAt(i);
            c = c == '\n' || c == '\t' ? ' ' : c;
            Typeface with = own.has(c) ? own : face.has(c) ? face : fonts.other(look, c);
            if (with == null) {
                missing.add(Character.toString(c));
                c = UNKNOWN;
                with = own;
            }
            double each = with.width(c) * look.size();
            boolean in = x >= from - 0.001 && x + each <= to + 0.001;
            x += each;
            if (!in) {
                continue;
            }
            if (with != face && !piece.isEmpty()) {
                pieces.add(new Piece(face, piece.toString(), wide));
                piece.setLength(0);
                wide = 0;
            }
            face = with;
            piece.appendCodePoint(c);
            wide += each;
        }
        if (!piece.isEmpty()) {
            pieces.add(new Piece(face, piece.toString(), wide));
        }
        return new Letters(look, pieces, missing);
    }

    public double width() {
        return width;
    }

    public Set<String> missing() {
        return missing;
    }

    /** @param base where the letters stand */
    public void draw(Pen pen, double x, double base) {
        double at = x;
        for (Piece each : pieces) {
            pen.words(List.of(new Word(each.text, at, each.width)), each.face, look, base);
            at += each.width;
        }
    }
}
