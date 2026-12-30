package com.dframework.office.numeri;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** A column that's looked in, read once however many formulas look in it. */
final class Lookup {

    private record At(Value value, int down) {
    }

    private final Map<Object, Integer> first = new HashMap<>();
    private final List<At> numbers = new ArrayList<>();
    private final List<At> texts = new ArrayList<>();

    void add(int down, Value value) {
        Object key = key(value);
        if (key != null) {
            first.putIfAbsent(key, down);
        }
        if (value instanceof Value.Number) {
            numbers.add(new At(value, down));
        } else if (value instanceof Value.Text) {
            texts.add(new At(value, down));
        }
    }

    private static Object key(Value value) {
        return switch (value) {
            case Value.Number number -> Numbers.key(number.n());
            case Value.Text text -> text.text().toUpperCase(Locale.ROOT).toLowerCase(Locale.ROOT);
            case Value.Truth truth -> truth.is();
            default -> null;
        };
    }

    /** The first row with just this value, or -1. */
    int same(Value value) {
        Value wanted = value == Value.EMPTY ? new Value.Number(BigDecimal.ZERO) : value;
        if (wanted instanceof Value.Text text && Criterion.wild(text.text())) {
            for (At each : texts) {
                if (Criterion.like(text.text(), ((Value.Text) each.value).text())) {
                    return each.down;
                }
            }
            return -1;
        }
        return first.getOrDefault(key(wanted), -1);
    }

    /** The last row that isn't past this value, if the column is in order, or -1. */
    int upTo(Value value) {
        Value wanted = value == Value.EMPTY ? new Value.Number(BigDecimal.ZERO) : value;
        List<At> all = wanted instanceof Value.Number ? numbers : wanted instanceof Value.Text ? texts : List.of();
        int from = 0;
        int to = all.size();
        while (from < to) {
            int middle = (from + to) >>> 1;
            if (Work.compare(all.get(middle).value, wanted) <= 0) {
                from = middle + 1;
            } else {
                to = middle;
            }
        }
        return from == 0 ? -1 : all.get(from - 1).down;
    }
}
