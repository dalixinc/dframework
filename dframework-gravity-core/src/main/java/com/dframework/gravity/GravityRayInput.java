package com.dframework.gravity;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.Optional;

import com.dframework.core.field.Validator;

/**
 * Reads how close the starlight passes to the Sun's centre, as it's typed, in Sun radii: {@code 1}, {@code 2.5} or
 * {@code 2,5}, with or without "Sun radii" after it. Anything else, or a distance outside 1 to 10, gets a sentence
 * saying what to type instead.
 */
public final class GravityRayInput {

    private GravityRayInput() {
    }

    /** What was typed: a distance in Sun radii, or why it isn't one. */
    public record Result(Optional<Double> sunRadii, String problem) {

        static Result of(double sunRadii) {
            return new Result(Optional.of(sunRadii), "");
        }

        static Result problem(String problem) {
            return new Result(Optional.empty(), problem);
        }

        public boolean isOk() {
            return sunRadii.isPresent();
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
        for (String words : new String[] {"sun radii", "sun radius", "radii", "radius"}) {
            if (text.endsWith(words)) {
                text = text.substring(0, text.length() - words.length()).strip();
                break;
            }
        }
        text = text.replace(" ", "").replace("\u00a0", "").replace(',', '.');
        if (text.isEmpty()) {
            return Result.problem(GravityText.NO_DISTANCE);
        }
        if (!text.matches("[+-]?(\\d+\\.?\\d*|\\.\\d+)")) {
            return Result.problem(String.format(Locale.ROOT, GravityText.NOT_A_DISTANCE, typed.strip()));
        }
        BigDecimal radii = new BigDecimal(text);
        if (radii.compareTo(BigDecimal.valueOf(GravityPlace.CLOSEST)) < 0) {
            return Result.problem(GravityText.TOO_CLOSE);
        }
        if (radii.compareTo(BigDecimal.valueOf(GravityPlace.FURTHEST)) > 0) {
            return Result.problem(GravityText.TOO_FAR);
        }
        return Result.of(radii.doubleValue());
    }
}
