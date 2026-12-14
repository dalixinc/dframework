package com.dframework.os;

import java.util.Map;

/**
 * How someone has set an operation's switches and typed values. Anything not
 * mentioned has its default, so {@link #DEFAULTS} suits any operation.
 *
 * @param switches by option id
 * @param values   by input id
 */
public record Choices(Map<String, Boolean> switches, Map<String, String> values) {

    public static final Choices DEFAULTS = new Choices(Map.of(), Map.of());

    public Choices {
        switches = Map.copyOf(switches);
        values = Map.copyOf(values);
    }

    public boolean isOn(Operation.Option option) {
        return switches.getOrDefault(option.id(), option.byDefault());
    }

    public String value(Operation.Input input) {
        return values.getOrDefault(input.id(), input.byDefault());
    }
}
