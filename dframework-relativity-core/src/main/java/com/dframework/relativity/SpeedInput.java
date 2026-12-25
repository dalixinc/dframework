package com.dframework.relativity;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.Optional;

import com.dframework.core.field.Validator;

/**
 * Reads a speed as it's typed: a fraction of the speed of light such as {@code 0.8} or {@code .8}, with a comma
 * as the decimal mark too, or a percentage such as {@code 80%}. Anything else, or a speed outside 0 up to but not
 * including 1, gets a sentence saying what to type instead.
 */
public final class SpeedInput {

    private SpeedInput() {
    }

    /** What was typed: a speed, or why it isn't one. */
    public record Result(Optional<Relativity> relativity, String problem) {

        static Result of(double speed) {
            return new Result(Optional.of(new Relativity(speed)), "");
        }

        static Result problem(String problem) {
            return new Result(Optional.empty(), problem);
        }

        public boolean isOk() {
            return relativity.isPresent();
        }
    }

    /** For a DFramework text field, in either toolkit: the same sentence {@link #read} gives. */
    public static Validator validator() {
        return text -> {
            Result result = read(text);
            return result.isOk() ? Optional.empty() : Optional.of(result.problem());
        };
    }

    public static Result read(String typed) {
        String text = typed == null ? "" : typed.strip().replace(" ", "");
        if (text.isEmpty()) {
            return Result.problem(RelativityText.NO_SPEED);
        }
        boolean percent = text.endsWith("%");
        String number = (percent ? text.substring(0, text.length() - 1) : text).replace(',', '.');
        BigDecimal value;
        try {
            if (!number.matches("[+-]?(\\d+\\.?\\d*|\\.\\d+)([eE][+-]?\\d+)?")) {
                throw new NumberFormatException(number);
            }
            // Exactly as typed, so 99.99% is 0.9999 and not 0.99989999…
            value = new BigDecimal(number);
        } catch (NumberFormatException e) {
            return Result.problem(String.format(Locale.ROOT, RelativityText.NOT_A_NUMBER, typed.strip()));
        }
        double speed = (percent ? value.movePointLeft(2) : value).doubleValue();
        if (speed < 0) {
            return Result.problem(RelativityText.TOO_SLOW);
        }
        if (speed >= 1) {
            boolean meantPercent = !percent && value.compareTo(BigDecimal.ONE) > 0
                    && value.compareTo(BigDecimal.valueOf(100)) < 0;
            return Result.problem(meantPercent
                    ? RelativityText.TOO_FAST + " " + String.format(Locale.ROOT, RelativityText.MEANT_PERCENT, number)
                    : RelativityText.TOO_FAST);
        }
        return Result.of(speed);
    }
}
