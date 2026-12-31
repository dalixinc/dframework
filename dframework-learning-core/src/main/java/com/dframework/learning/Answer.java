package com.dframework.learning;

import com.dframework.learning.Practice.Verdict;
import java.util.Map;
import java.util.Optional;

/**
 * What a typed answer is worth. Every number is compared exactly, however it was written, so 2/4 is 1/2, and 0.999… is 1.
 *
 * <p>The kinds are {@code number}, for any way of writing it; {@code ratio}, which has to be written as a fraction; {@code decimal},
 * which has to be written as a decimal; {@code name}, another way to write the same fraction; and {@code between}, anything between two numbers.
 */
public final class Answer {

    private static final String UNREAD = "Type a number, such as 3, −3, 3/4 or 0.75.";
    private static final String REPEAT = "Type the part that repeats twice, so it's clear what comes next, such as 0.1818…";
    private static final String AS_RATIO = "Type it as a fraction, such as 3/4.";
    private static final String AS_DECIMAL = "Type it as a decimal, such as 0.75.";

    private Answer() {
    }

    static boolean isTyped(String kind) {
        return switch (kind) {
            case "number", "ratio", "decimal", "name", "between" -> true;
            default -> false;
        };
    }

    public static Verdict judge(Exercise exercise, String typed) {
        Optional<Fraction> read = Fraction.read(typed);
        if (read.isEmpty()) {
            return Verdict.unread(typed.strip().matches(".*\\d(\u2026|\\.\\.\\.)") ? REPEAT : UNREAD);
        }
        Fraction given = read.get();
        String[] wanted = exercise.wanted().split(" ");
        Fraction first = known(wanted[0]);
        boolean right = switch (exercise.kind()) {
            case "between" -> given.compareTo(first) > 0 && given.compareTo(known(wanted[1])) < 0;
            case "name" -> given.equals(first) && !typed.replace(" ", "").equals(wanted[0]);
            default -> given.equals(first);
        };
        if (exercise.kind().equals("ratio") && !typed.contains("/")) {
            return Verdict.unread(AS_RATIO);
        }
        if (exercise.kind().equals("decimal") && !typed.contains(".") && !typed.contains("\u2026")) {
            return Verdict.unread(AS_DECIMAL);
        }
        if (right) {
            return Verdict.RIGHT;
        }
        return Verdict.wrong(exercise.wrong().entrySet().stream().filter(each -> known(each.getKey()).equals(given)).map(Map.Entry::getValue).findFirst()
                .orElse(switch (exercise.kind()) {
                    case "between" -> typed.strip() + " isn't between " + wanted[0] + " and " + wanted[1] + ".";
                    case "name" -> given.equals(first) ? "That's the name it has already." : typed.strip() + " is a different number.";
                    default -> "It isn't " + typed.strip() + ".";
                }));
    }

    private static Fraction known(String number) {
        return Fraction.read(number).orElseThrow(() -> new IllegalArgumentException(number));
    }
}
