package com.dframework.builder;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * One of a built Cartridge's connectors: a SQL query or a REST request, which a button runs.
 *
 * @param id     its name, which buttons use to run it
 * @param kind   SQL or REST
 * @param values the properties set on it; any left out have their {@link Property#defaultValue()}
 */
public record Connector(String id, ConnectorKind kind, Map<String, String> values) {

    public Connector {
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

    public Connector(String id, ConnectorKind kind) {
        this(id, kind, Map.of());
    }

    public String value(String name) {
        String set = values.get(name);
        if (set != null) {
            return set;
        }
        return kind.property(name).map(Property::defaultValue).orElse("");
    }

    public Connector with(String name, String value) {
        Map<String, String> changed = new LinkedHashMap<>(values);
        changed.put(name, value);
        return new Connector(id, kind, changed);
    }

    public Connector withId(String newId) {
        return new Connector(newId, kind, values);
    }
}
