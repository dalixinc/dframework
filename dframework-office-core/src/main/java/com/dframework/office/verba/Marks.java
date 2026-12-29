package com.dframework.office.verba;

import com.dframework.office.verba.ParaFormat.ListItem;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** What's in front of an item in a list. */
final class Marks {

    private static final String[] BULLETS = {"•", "◦", "▪"};
    private static final int[] VALUES = {1000, 900, 500, 400, 100, 90, 50, 40, 10, 9, 5, 4, 1};
    private static final String[] ROMAN = {"m", "cm", "d", "cd", "c", "xc", "l", "xl", "x", "ix", "v", "iv", "i"};

    private Marks() {
    }

    /** Counts the items of every list, as they come. */
    static final class Counter {
        private final Map<Integer, int[]> counts = new HashMap<>();

        /** The next item's number. One that's further out starts those inside it again. */
        int next(ListItem item) {
            int[] count = counts.computeIfAbsent(item.list(), list -> {
                int[] none = new int[ListItem.DEEPEST + 1];
                Arrays.fill(none, -1);
                return none;
            });
            int level = item.level();
            count[level] = count[level] < 0 ? item.mark().start() : count[level] + 1;
            Arrays.fill(count, level + 1, count.length, -1);
            return count[level];
        }
    }

    static String bullet(int level) {
        return BULLETS[level % BULLETS.length];
    }

    static String text(ListItem item, int number) {
        String count = switch (item.mark().count()) {
            case BULLET -> bullet(item.level());
            case DECIMAL -> String.valueOf(number);
            case LOWER_LETTER -> letters(number);
            case UPPER_LETTER -> letters(number).toUpperCase(Locale.ROOT);
            case LOWER_ROMAN -> roman(number);
            case UPPER_ROMAN -> roman(number).toUpperCase(Locale.ROOT);
        };
        return item.mark().before() + count + item.mark().after();
    }

    /** a to z, then aa, bb and so on, as word processors have it. */
    private static String letters(int number) {
        return number < 1 ? "0" : String.valueOf((char) ('a' + (number - 1) % 26)).repeat(Math.min(20, (number - 1) / 26 + 1));
    }

    private static String roman(int number) {
        if (number < 1 || number > 4999) {
            return String.valueOf(number);
        }
        StringBuilder text = new StringBuilder();
        int left = number;
        for (int i = 0; i < VALUES.length; i++) {
            while (left >= VALUES[i]) {
                text.append(ROMAN[i]);
                left -= VALUES[i];
            }
        }
        return text.toString();
    }
}
