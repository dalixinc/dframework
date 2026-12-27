package com.dframework.dvisualiser;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.DoubleUnaryOperator;

/** Chooses the ranges of x and y that show some curves, when none are given. */
final class Ranges {

    private static final Range USUAL = new Range(-10, 10);
    /** How far each side of zero to look for something to show, near first. */
    private static final double[] REACHES = {10, 100, 1000};
    private static final int LOOKS = 2000;
    /** A curve with more than this in one reach goes on repeating, as sin(x) does. */
    private static final int REPEATING = 12;

    private Ranges() {
    }

    /**
     * A range of x with every curve's own features in it: where it crosses zero, turns, starts or stops. With none, or
     * with only one near zero, it's -10 to 10.
     */
    static Range ofX(List<DoubleUnaryOperator> curves) {
        List<Double> found = new ArrayList<>();
        for (DoubleUnaryOperator curve : curves) {
            double seen = 0;
            for (double reach : REACHES) {
                double already = seen;
                List<Double> here = features(curve, reach).stream().filter(x -> already == 0 || Math.abs(x) > already).toList();
                if (here.size() > REPEATING) {
                    break;
                }
                found.addAll(here);
                seen = reach;
            }
        }
        if (found.isEmpty()) {
            return USUAL;
        }
        double low = found.stream().mapToDouble(x -> x).min().orElseThrow();
        double high = found.stream().mapToDouble(x -> x).max().orElseThrow();
        double extent = high - low;
        if (extent < 0.03) {
            // One place to look at: near zero it's the usual range, and elsewhere as much on each side of it.
            return Math.abs(low) <= 5 ? USUAL : new Range(Math.floor(low - 10), Math.ceil(high + 10));
        }
        double room = extent / 2;
        double step = Ticks.step(extent + 2 * room, 20);
        Range chosen = new Range(Math.floor((low - room) / step) * step, Math.ceil((high + room) / step) * step);
        // Many features near zero are a wave: the usual range shows enough of it.
        return found.size() > 5 && low >= USUAL.from() && high <= USUAL.to() ? USUAL : chosen;
    }

    private static List<Double> features(DoubleUnaryOperator curve, double reach) {
        List<Double> found = new ArrayList<>();
        double step = 2 * reach / LOOKS;
        double before = Double.NaN;
        int going = 0;
        for (int i = 0; i <= LOOKS; i++) {
            double x = (i - LOOKS / 2) * step;
            double y = curve.applyAsDouble(x);
            if (i > 0 && Double.isNaN(y) != Double.isNaN(before)) {
                found.add(x);
                going = 0;
            } else if (!Double.isNaN(y) && !Double.isNaN(before)) {
                double change = y - before;
                boolean real = Math.abs(change) > 1e-12 * Math.max(1, Math.abs(y));
                int now = real ? (int) Math.signum(change) : 0;
                if (now != 0 && going != 0 && now != going) {
                    found.add(x - step);
                }
                if (now != 0) {
                    going = now;
                }
                if (y == 0 && before != 0 || y * before < 0) {
                    found.add(y == 0 ? x : x - step / 2);
                }
            }
            before = y;
        }
        return places(found, 3 * step);
    }

    /** One place for each group of features close together: around a gap or a jump, several are found side by side. */
    private static List<Double> places(List<Double> found, double close) {
        List<Double> places = new ArrayList<>();
        List<Double> sorted = found.stream().sorted().toList();
        int first = 0;
        for (int i = 1; i <= sorted.size(); i++) {
            if (i == sorted.size() || sorted.get(i) - sorted.get(i - 1) > close) {
                places.add((sorted.get(first) + sorted.get(i - 1)) / 2);
                first = i;
            }
        }
        return places;
    }

    /**
     * A range of y for these values, one array for each curve. Where a curve shoots off, as 1/x does by zero, the range
     * stops short of the few values that would flatten all the rest.
     */
    static Range ofY(List<double[]> curves) {
        double low = Double.POSITIVE_INFINITY;
        double high = Double.NEGATIVE_INFINITY;
        for (double[] all : curves) {
            double[] ys = Arrays.stream(all).filter(y -> Math.abs(y) < 1e150).sorted().toArray();
            if (ys.length == 0) {
                continue;
            }
            double least = ys[0];
            double most = ys[ys.length - 1];
            double fifth = ys[(int) (0.05 * (ys.length - 1))];
            double ninetyFifth = ys[(int) (0.95 * (ys.length - 1))];
            double middle = ninetyFifth - fifth;
            if (middle > 0 && most - least > 6 * middle) {
                least = Math.max(least, fifth - middle);
                most = Math.min(most, ninetyFifth + middle);
            }
            low = Math.min(low, least);
            high = Math.max(high, most);
        }
        if (low > high) {
            return USUAL;
        }
        if (high - low <= 1e-9 * Math.max(Math.abs(high), Math.abs(low))) {
            low = Math.min(low, 0);   // flat: zero gives it a scale
            high = Math.max(high, 0);
            if (low == high) {
                return new Range(-1, 1);
            }
        }
        // Zero as well, if that doesn't squash the curves, so that the x axis is where it's expected.
        if (low > 0 && low <= high - low) {
            low = 0;
        } else if (high < 0 && -high <= high - low) {
            high = 0;
        }
        double room = (high - low) * 0.06;
        return new Range(low - room, high + room);
    }
}
