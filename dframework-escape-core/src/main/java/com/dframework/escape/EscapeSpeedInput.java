package com.dframework.escape;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.Optional;

import com.dframework.core.field.Validator;

/**
 * Reads a speed as it's typed, in kilometres a second: {@code 8}, {@code 11.2}, {@code 11,2} with a comma as the
 * decimal mark, or with the words after it, {@code 8 km/s} or {@code 8 kilometres a second}. Anything else, or a
 * speed outside 0 to 100, gets a sentence saying what to type instead.
 */
public final class EscapeSpeedInput {

    private EscapeSpeedInput() {
    }

    /** What was typed: a speed in metres a second, or why it isn't one. */
    public record Result(Optional<Double> metresPerSecond, String problem) {

        static Result of(double metresPerSecond) {
            return new Result(Optional.of(metresPerSecond), "");
        }

        static Result problem(String problem) {
            return new Result(Optional.empty(), problem);
        }

        public boolean isOk() {
            return metresPerSecond.isPresent();
        }

        /** The launch from {@code planet} at this speed. */
        public Launch launch(Planet planet) {
            return new Launch(planet, metresPerSecond.orElseThrow());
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
        for (String words : new String[] {"kilometres a second", "kilometers a second", "kilometres per second",
                "kilometers per second", "km/s"}) {
            if (text.endsWith(words)) {
                text = text.substring(0, text.length() - words.length()).strip();
                break;
            }
        }
        text = text.replace(" ", "");
        if (text.isEmpty()) {
            return Result.problem(EscapeText.NO_SPEED);
        }
        String number = text.replace(',', '.');
        if (!number.matches("[+-]?(\\d+\\.?\\d*|\\.\\d+)")) {
            return Result.problem(String.format(Locale.ROOT, EscapeText.NOT_A_NUMBER, typed.strip()));
        }
        BigDecimal kilometres = new BigDecimal(number);
        if (kilometres.signum() < 0) {
            return Result.problem(EscapeText.TOO_SLOW);
        }
        // Exactly as typed, so 11.19 is 11,190 metres a second and not 11,189.999…
        double metres = kilometres.movePointRight(3).doubleValue();
        if (metres > Launch.MAX_SPEED) {
            return Result.problem(EscapeText.TOO_FAST);
        }
        return Result.of(metres);
    }
}
