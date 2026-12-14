package com.dframework.core.applet;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * The settings an applet's file gives one of its plugins.
 *
 * @param values by the setting's name, such as "limit.seconds": text, a whole number ({@link Long}), true or false,
 *               or a list of texts
 * @param fixed  the settings someone using the applet can't change; the rest are only where it starts
 */
public record PluginConfig(Map<String, Object> values, Set<String> fixed) {

    /** Nothing configured. */
    public static final PluginConfig NONE = new PluginConfig(Map.of(), Set.of());

    /**
     * One configured setting.
     *
     * @param value text, a {@link Long}, a {@link Boolean} or a list of texts
     * @param fixed whether someone using the applet is kept from changing it
     */
    public record Value(Object value, boolean fixed) {
    }

    public Optional<Value> value(String name) {
        return Optional.ofNullable(values.get(name)).map(value -> new Value(value, fixed.contains(name)));
    }

    public PluginConfig {
        Map<String, Object> copy = new LinkedHashMap<>();
        values.forEach((name, value) -> copy.put(name, value instanceof List<?> list ? List.copyOf(list) : value));
        values = Collections.unmodifiableMap(copy);   // in the order written
        fixed = Collections.unmodifiableSet(new LinkedHashSet<>(fixed));
    }
}
