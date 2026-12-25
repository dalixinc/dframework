package com.dframework.builder;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * One widget on a built Cartridge's page.
 *
 * @param id     its name, unique on the page, which connectors use to read its value: {@code {id}}
 * @param kind   what it is
 * @param values the properties set on it; any left out have their {@link Property#defaultValue()}
 */
public record Widget(String id, WidgetKind kind, Map<String, String> values) {

    public Widget {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(kind, "kind");
        Map<String, String> set = new LinkedHashMap<>();
        values.forEach((name, value) -> {
            boolean isDefault = kind.property(name).map(p -> p.defaultValue().equals(value)).orElse(false);
            if (!isDefault) {
                set.put(name, value);
            }
        });
        values = Map.copyOf(set);   // a value the same as its default isn't kept, so two that look the same are equal
    }

    public Widget(String id, WidgetKind kind) {
        this(id, kind, Map.of());
    }

    /** The value of property {@code name}: what's set, or its default. */
    public String value(String name) {
        String set = values.get(name);
        if (set != null) {
            return set;
        }
        return kind.property(name).map(Property::defaultValue).orElse("");
    }

    /** Whether property {@code name} is on: {@code "true"}. */
    public boolean isOn(String name) {
        return value(name).equals("true");
    }

    /** The same widget with property {@code name} set to {@code value}. */
    public Widget with(String name, String value) {
        Map<String, String> changed = new LinkedHashMap<>(values);
        changed.put(name, value);
        return new Widget(id, kind, changed);
    }

    public Widget withId(String newId) {
        return new Widget(newId, kind, values);
    }
}
