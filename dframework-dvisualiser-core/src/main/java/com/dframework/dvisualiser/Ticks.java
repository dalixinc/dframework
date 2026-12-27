package com.dframework.dvisualiser;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** The numbers on an axis: a round step apart, 1, 2 or 5 times a power of ten. */
public final class Ticks {

    private Ticks() {
    }

    /** The smallest round step that divides {@code span} into no more than {@code most} parts. */
    static double step(double span, int most) {
        double least = span / Math.max(1, most);
        double power = Math.pow(10, Math.floor(Math.log10(least)));
        for (double times : new double[] {1, 2, 5}) {
            if (times * power >= least * (1 - 1e-9)) {
                return times * power;
            }
        }
        return 10 * power;
    }

    /** The places for numbers in this range, no more than about {@code most} of them. */
    static List<Double> in(Range range, double step) {
        List<Double> ticks = new ArrayList<>();
        long first = (long) Math.ceil(range.from() / step - 1e-9);
        for (long i = first; i * step <= range.to() + step * 1e-9; i++) {
            ticks.add(i * step);
        }
        return ticks;
    }

    /** A number on an axis whose numbers are {@code step} apart, with only the decimals it needs. */
    static String label(double value, double step) {
        if (Math.abs(value) < step / 1000) {
            return "0";
        }
        int places = Math.max(0, (int) -Math.floor(Math.log10(step) + 1e-9));
        if (places > 5 || Math.abs(value) >= 1e6) {
            String[] parts = String.format(Locale.ROOT, "%.5e", value).split("e");
            return new BigDecimal(parts[0]).stripTrailingZeros().toPlainString() + "e" + Integer.parseInt(parts[1]);
        }
        return new BigDecimal(value).setScale(places, RoundingMode.HALF_UP).toPlainString();
    }
}
