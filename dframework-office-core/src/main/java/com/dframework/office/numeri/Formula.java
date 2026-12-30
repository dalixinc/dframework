package com.dframework.office.numeri;

import com.dframework.office.numeri.Value.Problem;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A formula. It's kept as it was typed, in pieces, so that where it refers to can be put right when cells move, and the
 * rest stays as it was. What it means is worked out from the pieces once.
 */
public final class Formula implements Content {

    /** The longest one, and how deep its brackets go. */
    public static final int LONGEST = 8192;
    public static final int DEEPEST = 64;

    /** A piece of a formula. */
    record Piece(Kind kind, String text, Ref ref) {

        enum Kind {
            NUMBER, TEXT, NAME, TRUTH, REF, PROBLEM, SIGN, OPEN, CLOSE, NEXT, SPACE
        }
    }

    /** What a formula means. */
    sealed interface Part {
        /** A value that's written in it. */
        record Fixed(Value value) implements Part {
        }

        record Cells(Ref ref) implements Part {
        }

        /** Something with one sign: - or + before it, or % after it. */
        record One(char sign, Part part) implements Part {
        }

        record Two(String sign, Part left, Part right) implements Part {
        }

        record Call(String name, Function function, List<Part> parts) implements Part {
        }

        /** Nothing between two commas. */
        record Missing() implements Part {
        }
    }

    private static final Pattern NEXT = Pattern.compile("(?<space>[ \\t\\n\\u00a0]+)"
            + "|(?<text>\"(?:[^\"]|\"\")*+\")"
            + "|(?<problem>#(?:DIV/0!|VALUE!|REF!|NAME\\?|CIRCLE!|N/A|NUM!|TOOMUCH!))"
            + "|(?<sheet>(?:'(?:[^']|'')++'|[\\p{L}_][\\p{L}\\p{N}_.]*+)!)?(?:"
            + "(?<area>\\$?[A-Za-z]{1,3}\\$?[0-9]{1,7}(?::\\$?[A-Za-z]{1,3}\\$?[0-9]{1,7})?|\\$?[A-Za-z]{1,3}:\\$?[A-Za-z]{1,3}|\\$?[0-9]{1,7}:\\$?[0-9]{1,7})"
            + "(?![\\p{L}\\p{N}_.(!])|(?<gone>#REF!))"
            + "|(?<number>(?:[0-9]+(?:\\.[0-9]*)?|\\.[0-9]+)(?:[eE][+-]?[0-9]+)?)"
            + "|(?<name>[\\p{L}_][\\p{L}\\p{N}_.]*)"
            + "|(?<sign><>|<=|>=|[-+*/^&=<>%])|(?<open>\\()|(?<close>\\))|(?<next>[,;])");
    private static final Pattern END = Pattern.compile("(\\$?)([A-Za-z]*)(\\$?)([0-9]*)");

    private final String source;
    private final List<Piece> pieces;
    private final Part part;
    private final boolean moves;

    /** @param pieces its own list, which nothing else changes */
    private Formula(List<Piece> pieces) throws SheetException {
        for (int i = pieces.size() - 3; i >= 0; i--) {   // TRUE() is TRUE
            if (pieces.get(i).kind == Piece.Kind.TRUTH && pieces.get(i + 1).kind == Piece.Kind.OPEN && pieces.get(i + 2).kind == Piece.Kind.CLOSE) {
                pieces.subList(i + 1, i + 3).clear();
            }
        }
        StringBuilder all = new StringBuilder("=");
        pieces.forEach(each -> all.append(each.text));
        this.source = all.toString();
        if (source.length() > LONGEST) {
            throw new SheetException("That formula is too long. The most is " + LONGEST + " characters.");
        }
        this.pieces = List.copyOf(pieces);
        this.part = new Reader(this.pieces).all();
        this.moves = pieces.stream().anyMatch(each -> each.kind == Piece.Kind.NAME && Functions.moves(each.text));
    }

    /** A formula from what was typed, with or without its =. It says what's wrong if it can't be one. */
    public static Formula of(String typed) throws SheetException {
        String text = typed.startsWith("=") ? typed.substring(1) : typed;
        if (text.length() > LONGEST) {
            throw new SheetException("That formula is too long. The most is " + LONGEST + " characters.");
        }
        return new Formula(pieces(text));
    }

    /** The pieces of some of a formula. */
    static List<Piece> pieces(String text) throws SheetException {
        List<Piece> pieces = new ArrayList<>();
        Matcher matcher = NEXT.matcher(text);
        int at = 0;
        while (at < text.length()) {
            if (!matcher.region(at, text.length()).useTransparentBounds(true).lookingAt()) {
                throw new SheetException(text.charAt(at) == '"' ? "A text in the formula has no closing quotation mark."
                        : "DNumeri can't read \u201c" + text.substring(at, Math.min(text.length(), at + 12)) + "\u201d in the formula.");
            }
            pieces.add(piece(matcher));
            at = matcher.end();
        }
        return pieces;
    }

    /** From pieces that were put together from a file. */
    static Formula of(List<Piece> pieces) throws SheetException {
        return new Formula(new ArrayList<>(pieces));
    }

    private static Piece piece(Matcher m) throws SheetException {
        String all = m.group();
        if (m.group("area") != null) {
            String sheet = m.group("sheet") == null ? null : unquoted(m.group("sheet").substring(0, m.group("sheet").length() - 1));
            Ref ref = ref(sheet, m.group("area"));
            return ref == null ? new Piece(Piece.Kind.PROBLEM, Problem.Kind.NO_CELL.mark(), null) : new Piece(Piece.Kind.REF, ref.text(), ref);
        }
        if (m.group("gone") != null || m.group("problem") != null) {
            return new Piece(Piece.Kind.PROBLEM, m.group("gone") != null ? "#REF!" : all.toUpperCase(Locale.ROOT), null);
        }
        if (m.group("name") != null) {
            String name = all.toUpperCase(Locale.ROOT);
            return name.equals("TRUE") || name.equals("FALSE") ? new Piece(Piece.Kind.TRUTH, name, null) : new Piece(Piece.Kind.NAME, name, null);
        }
        Piece.Kind kind = m.group("space") != null ? Piece.Kind.SPACE : m.group("text") != null ? Piece.Kind.TEXT
                : m.group("number") != null ? Piece.Kind.NUMBER : m.group("sign") != null ? Piece.Kind.SIGN
                : m.group("open") != null ? Piece.Kind.OPEN : m.group("close") != null ? Piece.Kind.CLOSE : Piece.Kind.NEXT;
        return new Piece(kind, kind == Piece.Kind.NEXT ? "," : all, null);
    }

    static String unquoted(String sheet) {
        return sheet.startsWith("'") ? sheet.substring(1, sheet.length() - 1).replace("''", "'") : sheet;
    }

    /** Such as $A$1:B9, A:C or 2:5. Null if there are no such cells. */
    static Ref ref(String sheet, String cells) {
        String[] ends = cells.split(":", 2);
        Matcher from = END.matcher(ends[0]);
        Matcher to = END.matcher(ends[ends.length - 1]);
        if (!from.matches() || !to.matches()) {
            return null;
        }
        boolean columns = from.group(4).isEmpty();
        boolean rows = from.group(2).isEmpty();
        int left = rows ? 0 : column(from.group(2));
        int right = rows ? Area.COLUMNS - 1 : column(to.group(2));
        int top = columns ? 0 : Integer.parseInt(from.group(4)) - 1;
        int bottom = columns ? Area.ROWS - 1 : Integer.parseInt(to.group(4)) - 1;
        if (Math.min(top, bottom) < 0 || Math.max(top, bottom) >= Area.ROWS || Math.max(left, right) >= Area.COLUMNS) {
            return null;
        }
        // In 2:5 the $ is before the row, where a cell has its column's.
        boolean fixedTop = rows ? !from.group(1).isEmpty() : !from.group(3).isEmpty();
        boolean fixedBottom = rows ? !to.group(1).isEmpty() : !to.group(3).isEmpty();
        boolean fixedLeft = !rows && !from.group(1).isEmpty();
        boolean fixedRight = !rows && !to.group(1).isEmpty();
        boolean over = top > bottom;
        boolean back = left > right;
        return new Ref(sheet, Area.between(top, left, bottom, right), ends.length == 1, new Ref.Fixed(over ? fixedBottom : fixedTop,
                back ? fixedRight : fixedLeft, over ? fixedTop : fixedBottom, back ? fixedLeft : fixedRight));
    }

    /** A column's number from its letters. */
    static int column(String letters) {
        int column = 0;
        for (char c : letters.toUpperCase(Locale.ROOT).toCharArray()) {
            column = column * 26 + c - 'A' + 1;
        }
        return column - 1;
    }

    /** As it's typed, with its =. */
    public String source() {
        return source;
    }

    List<Piece> pieces() {
        return pieces;
    }

    Part part() {
        return part;
    }

    /** Whether it can come to something else with nothing changed, as NOW does. */
    boolean moves() {
        return moves;
    }

    List<Ref> refs() {
        return pieces.stream().filter(each -> each.kind == Piece.Kind.REF).map(Piece::ref).toList();
    }

    /** What a reference becomes. */
    interface Moved {
        /** The new one, or null if its cells are gone. */
        Ref to(Ref ref);
    }

    /** The same formula, referring to other cells. */
    Formula moved(Moved how) throws SheetException {
        List<Piece> now = null;
        for (int i = 0; i < pieces.size(); i++) {
            Ref ref = pieces.get(i).ref;
            Ref to = ref == null ? null : how.to(ref);
            if (ref != null && !ref.equals(to)) {
                now = now == null ? new ArrayList<>(pieces) : now;
                now.set(i, to == null ? new Piece(Piece.Kind.PROBLEM, Problem.Kind.NO_CELL.mark(), null) : new Piece(Piece.Kind.REF, to.text(), to));
            }
        }
        return now == null ? this : new Formula(now);
    }

    Formula copied(int down, int across) throws SheetException {
        return down == 0 && across == 0 ? this : moved(ref -> ref.copied(down, across));
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Formula formula && formula.source.equals(source);
    }

    @Override
    public int hashCode() {
        return source.hashCode();
    }

    @Override
    public String toString() {
        return source;
    }

    /** Works out what the pieces mean. Signs are taken in the order that other spreadsheets take them, so -2 ^ 2 is 4. */
    private static final class Reader {

        private static final List<List<String>> LOOSEST_FIRST = List.of(List.of("=", "<>", "<", ">", "<=", ">="), List.of("&"), List.of("+", "-"),
                List.of("*", "/"), List.of("^"));

        private final List<Piece> pieces;
        private int at;
        private int deep;

        Reader(List<Piece> pieces) {
            this.pieces = pieces.stream().filter(each -> each.kind != Piece.Kind.SPACE).toList();
        }

        Part all() throws SheetException {
            Part all = two(0);
            if (at < pieces.size()) {
                Piece extra = pieces.get(at);
                throw new SheetException(extra.kind == Piece.Kind.CLOSE ? "The formula has a closing bracket too many."
                        : "Something is missing before \u201c" + extra.text + "\u201d in the formula, such as + or a comma.");
            }
            return all;
        }

        private Piece now() {
            return at < pieces.size() ? pieces.get(at) : null;
        }

        private boolean is(Piece.Kind kind) {
            return at < pieces.size() && pieces.get(at).kind == kind;
        }

        private Part two(int level) throws SheetException {
            if (level == LOOSEST_FIRST.size()) {
                return one();
            }
            Part left = two(level + 1);
            while (is(Piece.Kind.SIGN) && LOOSEST_FIRST.get(level).contains(now().text)) {
                String sign = pieces.get(at++).text;
                left = new Part.Two(sign, left, two(level + 1));
            }
            return left;
        }

        private void deeper() throws SheetException {
            if (++deep > DEEPEST) {
                throw new SheetException("That formula goes too deep. The most is " + DEEPEST + " brackets inside one another.");
            }
        }

        private Part one() throws SheetException {
            if (is(Piece.Kind.SIGN) && (now().text.equals("-") || now().text.equals("+"))) {
                char sign = pieces.get(at++).text.charAt(0);
                deeper();
                Part part = one();
                deep--;
                return new Part.One(sign, part);
            }
            Part part = plain();
            int many = 0;
            while (is(Piece.Kind.SIGN) && now().text.equals("%")) {
                at++;
                part = new Part.One('%', part);
                if (++many > DEEPEST) {
                    throw new SheetException("That formula has too many % signs.");
                }
            }
            return part;
        }

        private Part plain() throws SheetException {
            Piece piece = now();
            if (piece == null) {
                throw new SheetException(pieces.isEmpty() ? "There's nothing after the =." : "The formula stops too soon.");
            }
            at++;
            switch (piece.kind) {
                case NUMBER -> {
                    BigDecimal n = Numbers.read(piece.text);
                    if (n == null) {
                        throw new SheetException("The number " + piece.text + " is too long for a formula.");
                    }
                    return new Part.Fixed(new Value.Number(n));
                }
                case TEXT -> {
                    return new Part.Fixed(new Value.Text(piece.text.substring(1, piece.text.length() - 1).replace("\"\"", "\"")));
                }
                case TRUTH -> {
                    return new Part.Fixed(Value.Truth.of(piece.text.equals("TRUE")));
                }
                case PROBLEM -> {
                    return new Part.Fixed(Problem.of(Problem.Kind.of(piece.text)));
                }
                case REF -> {
                    return new Part.Cells(piece.ref);
                }
                case OPEN -> {
                    deeper();
                    Part inside = two(0);
                    close();
                    return inside;
                }
                case NAME -> {
                    return is(Piece.Kind.OPEN) ? call(piece.text)
                            : new Part.Fixed(new Problem(Problem.Kind.NO_NAME, "DNumeri doesn't know the name " + piece.text + ". Put quotation marks round a text."));
                }
                default -> throw new SheetException("Something is missing before \u201c" + piece.text + "\u201d in the formula.");
            }
        }

        private void close() throws SheetException {
            if (!is(Piece.Kind.CLOSE)) {
                throw new SheetException(now() == null ? "The formula has a bracket that isn't closed."
                        : "Something is missing before \u201c" + now().text + "\u201d in the formula, such as + or a comma.");
            }
            at++;
            deep--;
        }

        private Part call(String name) throws SheetException {
            at++;
            deeper();
            List<Part> parts = new ArrayList<>();
            if (!is(Piece.Kind.CLOSE)) {
                parts.add(argument());
                while (is(Piece.Kind.NEXT)) {
                    at++;
                    parts.add(argument());
                }
            }
            close();
            Function function = Functions.named(name);
            if (function != null && (parts.size() < function.least() || parts.size() > function.most())) {
                throw new SheetException(name + " is written like this: " + function.how());
            }
            return new Part.Call(name, function, List.copyOf(parts));
        }

        private Part argument() throws SheetException {
            return is(Piece.Kind.NEXT) || is(Piece.Kind.CLOSE) ? new Part.Missing() : two(0);
        }
    }
}
