package com.dframework.office.numeri;

import java.util.Arrays;
import java.util.Map;
import java.util.TreeMap;

/**
 * Where the rows or the columns of a sheet are, in points from the first one. Most are the usual size, so only the others are
 * kept, and finding one is quick however long the sheet is.
 */
public final class Places {

    private final int count;
    private final double usual;
    /** Those that aren't the usual size, in order, and how far each one's end is from where it would have been. */
    private final int[] odd;
    private final double[] moved;

    private Places(int count, double usual, Map<Integer, Double> sizes) {
        this.count = count;
        this.usual = usual;
        this.odd = new int[sizes.size()];
        this.moved = new double[sizes.size()];
        int i = 0;
        double sum = 0;
        for (Map.Entry<Integer, Double> each : new TreeMap<>(sizes).entrySet()) {
            sum += each.getValue() - usual;
            odd[i] = each.getKey();
            moved[i++] = sum;
        }
    }

    public static Places rows(Sheet sheet) {
        return new Places(Area.ROWS, Sheet.USUAL_HEIGHT, sheet.heights());
    }

    public static Places columns(Sheet sheet) {
        return new Places(Area.COLUMNS, Sheet.USUAL_WIDTH, sheet.widths());
    }

    /** Where one starts. The one after the last starts where that ends. */
    public double start(int which) {
        int at = Arrays.binarySearch(odd, which);
        int before = (at < 0 ? -at - 1 : at) - 1;
        return which * usual + (before < 0 ? 0 : moved[before]);
    }

    public double end(int which) {
        return start(which + 1);
    }

    public double size(int which) {
        return end(which) - start(which);
    }

    /** The one that's here. Before the first it's the first, and after the last it's the last. */
    public int at(double where) {
        int low = 0;
        int high = count - 1;
        while (low < high) {
            int middle = (low + high + 1) >>> 1;
            if (start(middle) <= where) {
                low = middle;
            } else {
                high = middle - 1;
            }
        }
        return low;
    }
}
