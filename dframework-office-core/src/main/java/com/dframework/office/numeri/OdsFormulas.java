package com.dframework.office.numeri;

import com.dframework.office.numeri.Formula.Piece;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Formulas as OpenDocument files have them: =SUM([.A1:.B9];[$Sheet2.C1]). */
final class OdsFormulas {

    private static final String START = "of:=";
    /** Names that are different there. */
    private static final Map<String, String> THERE = Map.of("CONCAT", "COM.MICROSOFT.CONCAT");
    private static final Map<String, String> HERE = Map.of("COM.MICROSOFT.CONCAT", "CONCAT");
    private static final String SHEET = "(?:\\$?('(?:[^']|'')+'|[^.'\\[\\]:#$]+))?";
    private static final String CELL = "(\\$?[A-Za-z]{1,3}\\$?[0-9]{1,7}|\\$?[A-Za-z]{1,3}|\\$?[0-9]{1,7})";
    private static final Pattern CELLS = Pattern.compile(SHEET + "\\." + CELL + "(?::" + SHEET + "\\." + CELL + ")?");

    private OdsFormulas() {
    }

    static String write(Formula formula) {
        StringBuilder all = new StringBuilder(START);
        for (Piece piece : formula.pieces()) {
            switch (piece.kind()) {
                case REF -> all.append('[').append(piece.ref().sheet() == null ? "" : "$" + quoted(piece.ref().sheet())).append('.').append(cells(piece.ref())).append(']');
                case NEXT -> all.append(';');
                case TRUTH -> all.append(piece.text()).append("()");
                case NAME -> all.append(THERE.getOrDefault(piece.text(), piece.text()));
                default -> all.append(piece.text());
            }
        }
        return all.toString();
    }

    private static String quoted(String sheet) {
        return sheet.matches("[A-Za-z_][A-Za-z0-9_]*") ? sheet : "'" + sheet.replace("'", "''") + "'";
    }

    private static String cells(Ref ref) {
        Area area = ref.area();
        String first = Ref.cell(area.top(), area.left(), ref.fixed().top(), ref.fixed().left());
        return ref.one() ? first : first + ":." + Ref.cell(area.bottom(), area.right(), ref.fixed().bottom(), ref.fixed().right());
    }

    /**
     * A formula from a file, or null if it's of a kind that can't be read.
     *
     * @param names what the file's own names refer to, in small letters
     */
    static Formula read(String text, Map<String, Ref> names) {
        String rest = text.startsWith(START) ? text.substring(START.length()) : text.startsWith("oooc:=") ? text.substring("oooc:=".length()) : null;
        if (rest == null || rest.length() > Formula.LONGEST * 3) {
            return null;
        }
        try {
            List<Piece> pieces = new ArrayList<>();
            int at = 0;
            while (at < rest.length()) {
                int open = opening(rest, at);
                pieces.addAll(Formula.pieces(rest.substring(at, open)));
                if (open == rest.length()) {
                    break;
                }
                int close = rest.indexOf(']', open);
                Piece cells = close < 0 ? null : cells(rest.substring(open + 1, close));
                if (cells == null) {
                    return null;
                }
                pieces.add(cells);
                at = close + 1;
            }
            for (int i = 0; i < pieces.size(); i++) {
                Piece piece = pieces.get(i);
                boolean called = i + 1 < pieces.size() && pieces.get(i + 1).kind() == Piece.Kind.OPEN;
                if (piece.kind() == Piece.Kind.NAME) {
                    Ref ref = called ? null : names.get(piece.text().toLowerCase(Locale.ROOT));
                    pieces.set(i, ref != null ? new Piece(Piece.Kind.REF, ref.text(), ref) : new Piece(Piece.Kind.NAME, HERE.getOrDefault(piece.text(), piece.text()), null));
                }
            }
            return Formula.of(pieces);
        } catch (SheetException e) {
            return null;
        }
    }

    /** The next [ that isn't in a text, or the end. */
    private static int opening(String text, int from) {
        boolean quoted = false;
        for (int i = from; i < text.length(); i++) {
            char c = text.charAt(i);
            quoted ^= c == '"';
            if (c == '[' && !quoted) {
                return i;
            }
        }
        return text.length();
    }

    private static Piece cells(String inside) {
        if (inside.contains("#REF!")) {
            return new Piece(Piece.Kind.PROBLEM, "#REF!", null);
        }
        Ref ref = ref(inside);
        return ref == null ? null : new Piece(Piece.Kind.REF, ref.text(), ref);
    }

    /** Such as $Sheet1.A1:.B9. Null if it can't be read, as when it's in another file. */
    static Ref ref(String text) {
        Matcher m = CELLS.matcher(text);
        if (!m.matches()) {
            return null;
        }
        String sheet = m.group(1) == null ? null : Formula.unquoted(m.group(1));
        String other = m.group(3) == null ? sheet : Formula.unquoted(m.group(3));
        if (sheet == null ? other != null : !sheet.equalsIgnoreCase(other)) {
            return null;   // from one sheet to another
        }
        if (m.group(4) == null && !m.group(2).matches(".*[A-Za-z].*[0-9]")) {
            return null;
        }
        return Formula.ref(sheet, m.group(4) == null ? m.group(2) : m.group(2) + ":" + m.group(4));
    }
}
