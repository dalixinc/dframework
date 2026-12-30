package com.dframework.office.numeri;

import com.dframework.office.numeri.Value.Problem;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

/**
 * What a function was given. Nothing is worked out until it's asked for, so that IF never works out what it doesn't need.
 * Asking for a value that's a problem ends the function with it.
 */
interface Given {

    int count();

    /** What it is, problem or not. */
    Value any(int which);

    /** The cells it refers to, or null if it isn't a reference. */
    Place place(int which);

    /** The cells of a sheet that a reference is to. */
    interface Place {
        Area area();

        /** What's in a cell, problem or not, counting from the corner. It can be outside the area. */
        Value at(int down, int across);

        /** Every cell with something in it. */
        void each(Look look);

        /** The same shape as another area, from this one's corner. */
        Place like(Area shape);

        /** To find things in the first column of the area quickly. */
        Lookup firstColumn();
    }

    /** Looks at a cell's value, and where it is, counting from the corner. */
    interface Look {
        void at(int down, int across, Value value);
    }

    /** The time, which is the same for a whole recalculation. */
    LocalDateTime now();

    default boolean has(int which) {
        return which < count();
    }

    default Value value(int which) {
        Value value = any(which);
        if (value instanceof Problem problem) {
            throw new Stop(problem);
        }
        return value;
    }

    default Value.Number number(int which) {
        return Work.number(value(which));
    }

    default BigDecimal n(int which) {
        return number(which).n();
    }

    /** A whole number: what's after the point is left off. */
    default int whole(int which, int least, int most, String what) {
        BigDecimal n = n(which).setScale(0, RoundingMode.DOWN);
        if (n.compareTo(BigDecimal.valueOf(least)) < 0 || n.compareTo(BigDecimal.valueOf(most)) > 0) {
            throw new Stop(Problem.Kind.WRONG_KIND, what + " has to be from " + least + " to " + most + ", and it's " + Numbers.general(n) + ".");
        }
        return n.intValueExact();
    }

    default String text(int which) {
        return Work.text(value(which));
    }

    default boolean truth(int which) {
        return Work.truth(value(which));
    }
}
