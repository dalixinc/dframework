package com.dframework.webapi;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * A request's query string, read strictly: only the parameters an address knows, each at most once. Anything else
 * is refused, never ignored, so a page can't pass something an endpoint didn't plan for.
 */
final class Query {

    private final Map<String, String> values;
    private final String refusal;

    private Query(Map<String, String> values, String refusal) {
        this.values = values;
        this.refusal = refusal;
    }

    /** Reads {@code rawQuery}, such as {@code address=example.com%3A8443}, allowing only {@code known}. */
    static Query read(String rawQuery, Set<String> known) {
        Map<String, String> values = new LinkedHashMap<>();
        if (rawQuery == null || rawQuery.isEmpty()) {
            return new Query(values, null);
        }
        for (String pair : rawQuery.split("&")) {
            int equals = pair.indexOf('=');
            String key;
            String value;
            try {
                key = URLDecoder.decode(equals < 0 ? pair : pair.substring(0, equals), StandardCharsets.UTF_8);
                value = equals < 0 ? "" : URLDecoder.decode(pair.substring(equals + 1), StandardCharsets.UTF_8);
            } catch (IllegalArgumentException badEscape) {
                return new Query(values, "The request couldn't be read.");
            }
            if (!known.contains(key)) {
                return new Query(values, "Unknown parameter: " + key);
            }
            if (values.put(key, value) != null) {
                return new Query(values, "Given twice: " + key);
            }
        }
        return new Query(values, null);
    }

    /** Why it was refused, if it was. */
    Optional<String> refusal() {
        return Optional.ofNullable(refusal);
    }

    String get(String key) {
        return values.getOrDefault(key, "");
    }
}
