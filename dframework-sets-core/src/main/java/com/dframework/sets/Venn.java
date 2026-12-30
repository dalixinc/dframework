package com.dframework.sets;

import java.util.ArrayList;
import java.util.List;

/**
 * The parts of a Venn diagram, and expressions for them.
 *
 * <p>A part is a number whose bits say which circles it's inside: 1 for A, 2 for B, 4 for C. So 3 is inside A and B only, and 0 is
 * outside them all. A colouring is a number too, with a bit for each part that's coloured. Everything here is exact, and small enough
 * to try every one.
 */
public final class Venn {

    public static final String UNION = "\u222a";
    public static final String INTERSECTION = "\u2229";
    public static final String WITHOUT = "\u2216";
    public static final String COMPLEMENT = "\u2032";
    public static final String EMPTY = "\u2205";
    public static final String EVERYTHING = "U";

    private Venn() {
    }

    /** How many parts there are with this many circles. */
    public static int parts(int circles) {
        return 1 << circles;
    }

    /** Every part coloured. */
    public static int all(int circles) {
        return (1 << parts(circles)) - 1;
    }

    /** The colouring that's all of one circle, 0 for A. */
    public static int circle(int which, int circles) {
        int colours = 0;
        for (int part = 0; part < parts(circles); part++) {
            if ((part >> which & 1) == 1) {
                colours |= 1 << part;
            }
        }
        return colours;
    }

    /**
     * An expression, and what it colours.
     *
     * @param operator one of this class's signs, or empty for a letter, the empty set or everything
     * @param text     how it's written, with brackets round any part that's made of two
     * @param signs    how many letters and signs it has, which is how simple it is
     */
    public record Name(int colours, String operator, String text, int signs, Name left, Name right) {

        private String inside() {
            return operator.isEmpty() || operator.equals(COMPLEMENT) ? text : "(" + text + ")";
        }
    }

    private static Name letter(int colours, String text) {
        return new Name(colours, "", text, 1, null, null);
    }

    private static Name not(Name of, int circles) {
        return new Name(all(circles) & ~of.colours, COMPLEMENT, of.inside() + COMPLEMENT, of.signs + 1, of, null);
    }

    private static Name pair(Name left, String operator, Name right) {
        int colours = switch (operator) {
            case UNION -> left.colours | right.colours;
            case INTERSECTION -> left.colours & right.colours;
            default -> left.colours & ~right.colours;
        };
        // A run of the same sign needs no brackets, as it means the same in any order. Differences do.
        String first = left.operator.equals(operator) && !operator.equals(WITHOUT) ? left.text : left.inside();
        String second = right.operator.equals(operator) && !operator.equals(WITHOUT) ? right.text : right.inside();
        return new Name(colours, operator, first + " " + operator + " " + second, left.signs + right.signs + 1, left, right);
    }

    private static final List<Name[]> SIMPLEST = List.of(new Name[0], simplest(1), simplest(2), simplest(3));

    /** The simplest name for a colouring: the one with the fewest letters and signs. There are often others that are equal. */
    public static Name name(int colours, int circles) {
        return SIMPLEST.get(circles)[colours];
    }

    /** Builds every expression from simpler ones, the simplest first, and keeps the first for each colouring. */
    private static Name[] simplest(int circles) {
        Name[] best = new Name[all(circles) + 1];
        List<List<Name>> bySigns = new ArrayList<>();
        bySigns.add(List.of());
        int found = 0;
        List<Name> letters = new ArrayList<>();
        for (int i = 0; i < circles; i++) {
            letters.add(letter(circle(i, circles), String.valueOf((char) ('A' + i))));
        }
        letters.add(letter(0, EMPTY));
        letters.add(letter(all(circles), EVERYTHING));
        for (int signs = 1; found < best.length; signs++) {
            List<Name> tries = new ArrayList<>();
            if (signs == 1) {
                tries.addAll(letters);
            } else {
                // "Not in A or B" reads better than "not in A, without B", so these come first.
                bySigns.get(signs - 1).stream().filter(each -> each.operator.equals(UNION) || each.operator.equals(INTERSECTION))
                        .forEach(each -> tries.add(not(each, circles)));
                for (String operator : List.of(UNION, INTERSECTION, WITHOUT)) {
                    for (int left = 1; left < signs - 1; left++) {
                        for (Name a : bySigns.get(left)) {
                            for (Name b : bySigns.get(signs - 1 - left)) {
                                tries.add(pair(a, operator, b));
                            }
                        }
                    }
                }
                bySigns.get(signs - 1).forEach(each -> tries.add(not(each, circles)));
            }
            List<Name> kept = new ArrayList<>();
            for (Name each : tries) {
                if (best[each.colours] == null) {
                    best[each.colours] = each;
                    kept.add(each);
                    found++;
                }
            }
            bySigns.add(kept);
        }
        return best;
    }

    // ---- reading them -----------------------------------------------------------------------

    /** What an expression colours. Signs are done from the left, and brackets say otherwise. */
    public static int read(String expression, int circles) {
        int[] at = {0};
        String text = expression.replace(" ", "");
        int colours = read(text, at, circles);
        if (at[0] != text.length()) {
            throw new IllegalArgumentException("Can't read " + expression);
        }
        return colours;
    }

    private static int read(String text, int[] at, int circles) {
        int colours = readOne(text, at, circles);
        while (at[0] < text.length() && text.charAt(at[0]) != ')') {
            String operator = text.substring(at[0], at[0] + 1);
            at[0]++;
            int right = readOne(text, at, circles);
            colours = switch (operator) {
                case UNION -> colours | right;
                case INTERSECTION -> colours & right;
                case WITHOUT -> colours & ~right;
                default -> throw new IllegalArgumentException("Can't read " + operator + " in " + text);
            };
        }
        return colours;
    }

    private static int readOne(String text, int[] at, int circles) {
        if (at[0] >= text.length()) {
            throw new IllegalArgumentException("Something's missing in " + text);
        }
        char c = text.charAt(at[0]++);
        int colours;
        if (c == '(') {
            colours = read(text, at, circles);
            if (at[0] >= text.length()) {
                throw new IllegalArgumentException("No ) in " + text);
            }
            at[0]++;
        } else if (c >= 'A' && c < 'A' + circles) {
            colours = circle(c - 'A', circles);
        } else if (c == EVERYTHING.charAt(0)) {
            colours = all(circles);
        } else if (c == EMPTY.charAt(0)) {
            colours = 0;
        } else {
            throw new IllegalArgumentException("Can't read " + c + " in " + text);
        }
        while (at[0] < text.length() && text.charAt(at[0]) == COMPLEMENT.charAt(0)) {
            at[0]++;
            colours = all(circles) & ~colours;
        }
        return colours;
    }

    // ---- in words ---------------------------------------------------------------------------

    /**
     * Something that's in or out of some of the circles, such as "in A and not in C".
     *
     * @param in    the circles it's inside, as bits
     * @param about the circles it says anything about, as bits
     */
    public record Term(int in, int about) {

        int colours(int circles) {
            int colours = 0;
            for (int part = 0; part < parts(circles); part++) {
                if ((part & about) == in) {
                    colours |= 1 << part;
                }
            }
            return colours;
        }
    }

    /**
     * The fewest terms that together are exactly this colouring, saying as little as they can. "Any of these" is a way of saying it
     * that can be read aloud with no brackets.
     */
    public static List<Term> terms(int colours, int circles) {
        List<Term> usable = new ArrayList<>();
        int letters = parts(circles) - 1;
        for (int size = 0; size <= circles; size++) {
            for (int about = 0; about <= letters; about++) {
                if (Integer.bitCount(about) != size) {
                    continue;
                }
                for (int in = letters; in >= 0; in--) {
                    Term term = new Term(in, about);
                    if ((in & ~about) == 0 && (term.colours(circles) & ~colours) == 0) {
                        usable.add(term);
                    }
                }
            }
        }
        for (int many = 0; ; many++) {
            List<Term> found = cover(usable, 0, many, colours, circles);
            if (found != null) {
                return found;
            }
        }
    }

    private static List<Term> cover(List<Term> usable, int from, int many, int left, int circles) {
        if (left == 0) {
            return List.of();
        }
        if (many == 0) {
            return null;
        }
        for (int i = from; i < usable.size(); i++) {
            Term term = usable.get(i);
            List<Term> rest = cover(usable, i + 1, many - 1, left & ~term.colours(circles), circles);
            if (rest != null) {
                List<Term> all = new ArrayList<>(List.of(term));
                all.addAll(rest);
                return all;
            }
        }
        return null;
    }
}
