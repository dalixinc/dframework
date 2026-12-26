package com.dframework.orbits;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.Optional;

import com.dframework.core.field.Validator;

/**
 * Reads a height above the surface as it's typed, in kilometres: {@code 400}, {@code 35,786} or {@code 35 786} with
 * the thousands marked, {@code 0,5} with a comma as the decimal mark, or with the words after it, {@code 400 km} or
 * {@code 400 kilometres}. A comma followed by exactly three digits marks thousands. Anything else, or a height outside
 * 0 to 100,000, gets a sentence saying what to type instead.
 */
public final class OrbitHeightInput {

    private OrbitHeightInput() {
    }

    /** What was typed: a height in metres, or why it isn't one. */
    public record Result(Optional<Double> metres, String problem) {

        static Result of(double metres) {
            return new Result(Optional.of(metres), "");
        }

        static Result problem(String problem) {
            return new Result(Optional.empty(), problem);
        }

        public boolean isOk() {
            return metres.isPresent();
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
        String text = typed == null ? "" : typed.strip().toLowerCase(Locale.ROOT);
        for (String words : new String[] {"kilometres", "kilometers", "km"}) {
            if (text.endsWith(words)) {
                text = text.substring(0, text.length() - words.length()).strip();
                break;
            }
        }
        text = text.replace(" ", "").replace("\u00a0", "");
        if (text.isEmpty()) {
            return Result.problem(OrbitText.NO_HEIGHT);
        }
        String number = text.matches("[+-]?\\d{1,3}(,\\d{3})+") ? text.replace(",", "") : text.replace(',', '.');
        if (!number.matches("[+-]?(\\d+\\.?\\d*|\\.\\d+)")) {
            return Result.problem(String.format(Locale.ROOT, OrbitText.NOT_A_HEIGHT, typed.strip()));
        }
        BigDecimal kilometres = new BigDecimal(number);
        if (kilometres.signum() < 0) {
            return Result.problem(OrbitText.TOO_LOW);
        }
        double metres = kilometres.movePointRight(3).doubleValue();
        if (metres > Orbit.MAX_HEIGHT) {
            return Result.problem(OrbitText.TOO_HIGH);
        }
        return Result.of(metres);
    }
}
