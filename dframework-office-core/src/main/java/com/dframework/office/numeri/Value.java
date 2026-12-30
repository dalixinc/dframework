package com.dframework.office.numeri;

import java.math.BigDecimal;

/** A plain value: what someone typed, or what a formula came to. */
public sealed interface Value extends Content {

    /** Nothing. It counts as 0 in a sum, and as no letters in a text. */
    Value EMPTY = new Empty();
    Value TRUE = new Truth(true);
    Value FALSE = new Truth(false);

    /** Nothing at all. */
    record Empty() implements Value {
    }

    /**
     * A number, or a date, which is a number of days: see {@link Dates}.
     *
     * @param n     as {@link Numbers#held} gives it
     * @param looks how a formula's result is best shown when its cell doesn't say, or null. A sum of money is money
     */
    record Number(BigDecimal n, NumberFormat looks) implements Value {

        public Number(BigDecimal n) {
            this(n, null);
        }

        public static Number of(long n) {
            return new Number(BigDecimal.valueOf(n));
        }
    }

    /** Some text. A character that no file could keep is a question mark in a diamond. */
    record Text(String text) implements Value {

        public Text {
            text = clean(text);
        }

        private static String clean(String text) {
            int bad = 0;
            while (bad < text.length() && fine(text, bad)) {
                bad++;
            }
            if (bad == text.length()) {
                return text;
            }
            StringBuilder clean = new StringBuilder(text.length());
            for (int i = 0; i < text.length(); i++) {
                char c = text.charAt(i);
                if (c == '\r') {   // a line ends in one way here
                    clean.append(i + 1 < text.length() && text.charAt(i + 1) == '\n' ? "" : "\n");
                } else {
                    clean.append(fine(text, i) ? c : '\uFFFD');
                }
            }
            return clean.toString();
        }

        private static boolean fine(String text, int at) {
            char c = text.charAt(at);
            if (Character.isHighSurrogate(c)) {
                return at + 1 < text.length() && Character.isLowSurrogate(text.charAt(at + 1));
            }
            if (Character.isLowSurrogate(c)) {
                return at > 0 && Character.isHighSurrogate(text.charAt(at - 1));
            }
            return c >= ' ' && c < '\uFFFE' || c == '\n' || c == '\t';
        }
    }

    /** True or false. */
    record Truth(boolean is) implements Value {

        public static Value of(boolean is) {
            return is ? TRUE : FALSE;
        }
    }

    /**
     * Why there's no answer.
     *
     * @param why in plain words, for when the cell is selected
     */
    record Problem(Kind kind, String why) implements Value {

        /** A kind of problem, and how a cell shows it. Other spreadsheets show most of them the same way. */
        public enum Kind {
            DIVIDED_BY_ZERO("#DIV/0!", "This divides by zero, or by an empty cell."),
            WRONG_KIND("#VALUE!", "This needs a different kind of value, such as a number in place of text."),
            NO_CELL("#REF!", "This refers to a cell or a sheet that isn't there."),
            NO_NAME("#NAME?", "This has a name that DNumeri doesn't know."),
            CIRCLE("#CIRCLE!", "This refers to itself, directly or through other cells, so it can't be worked out."),
            NOT_FOUND("#N/A", "What was looked for isn't there."),
            NUMBER("#NUM!", "This comes to a number that's too large, or that there isn't."),
            TOO_MUCH("#TOOMUCH!", "There's too much here for DNumeri to work out. Use smaller ranges, or fewer formulas.");

            private final String mark;
            private final String words;

            Kind(String mark, String words) {
                this.mark = mark;
                this.words = words;
            }

            public String mark() {
                return mark;
            }

            /** What it means, when nothing more is known. */
            public String words() {
                return words;
            }

            /** The kind that's shown like this, or null. */
            static Kind of(String mark) {
                for (Kind each : values()) {
                    if (each.mark.equalsIgnoreCase(mark)) {
                        return each;
                    }
                }
                return null;
            }
        }

        public static Problem of(Kind kind) {
            return new Problem(kind, kind.words);
        }
    }
}
