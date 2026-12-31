package com.dframework.sets;

import java.util.ArrayList;
import java.util.List;

/**
 * Dividing one whole number by another, a digit at a time, until nothing is left over or a remainder comes round again.
 *
 * @param top        what's divided, without any minus sign
 * @param bottom     what it's divided by
 * @param digits     the digits, starting with the whole part
 * @param remainders what's left over after each digit
 * @param from       which digit after the point the repeating starts at, from 0, or -1 if it stops
 */
record Division(int top, int bottom, boolean negative, List<Integer> digits, List<Integer> remainders, int from) {

    static Division of(int top, int bottom) {
        List<Integer> digits = new ArrayList<>();
        List<Integer> remainders = new ArrayList<>();
        int left = Math.abs(top);
        while (true) {
            digits.add(left / bottom);
            int over = left % bottom;
            int before = remainders.indexOf(over);
            remainders.add(over);
            if (over == 0 || before >= 0) {
                return new Division(Math.abs(top), bottom, top < 0, digits, remainders, over == 0 ? -1 : before);
            }
            left = over * 10;
        }
    }

    boolean stops() {
        return from < 0;
    }

    private String digits(int start, int end) {
        StringBuilder text = new StringBuilder();
        digits.subList(start + 1, end + 1).forEach(text::append);
        return text.toString();
    }

    /** The digits that repeat, or nothing. */
    String block() {
        return stops() ? "" : digits(from, digits.size() - 1);
    }

    /** The remainders that go round. */
    List<Integer> loop() {
        return stops() ? List.of() : remainders.subList(from, remainders.size() - 1);
    }

    /** Such as 0.375, or 0.1818…, with enough of the digits to see what repeats. */
    String decimal() {
        String text = (negative ? "−" : "") + digits.get(0);
        if (stops()) {
            return digits.size() == 1 ? text : text + "." + digits(0, digits.size() - 1);
        }
        return text + "." + digits(0, from) + block().repeat(block().length() == 1 ? 3 : 2) + "…";
    }
}
