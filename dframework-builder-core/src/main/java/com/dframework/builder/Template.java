package com.dframework.builder;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Fills in a connector's text. {@code {title}} stands for what's in the widget called title, and, in a REST
 * request's headers, {@code {env:NAME}} for the environment variable NAME, so a key is read when it runs and never
 * kept in the file.
 *
 * <p>How a value goes in depends on where: in SQL it's sent to the database as a value, never written into the
 * statement; in an address it's made safe for an address; in headers and a body it goes in as it is.
 */
public final class Template {

    /** {@code {name}}, a widget's value. */
    static final Pattern PLACE = Pattern.compile("\\{([A-Za-z][A-Za-z0-9_-]*)}");

    /** {@code {env:NAME}}, an environment variable's value. */
    static final Pattern ENV = Pattern.compile("\\{env:([A-Za-z_][A-Za-z0-9_]*)}");

    private Template() {
    }

    /** A SQL statement with a {@code ?} for each value, and the values in order. */
    public record Sql(String sql, List<String> values) {
        public Sql {
            values = List.copyOf(values);
        }
    }

    /** The widget names {@code text} uses, in the order it first uses them. */
    public static Set<String> names(String text) {
        Set<String> out = new LinkedHashSet<>();
        Matcher m = PLACE.matcher(text);
        while (m.find()) {
            out.add(m.group(1));
        }
        return out;
    }

    /** The environment variables {@code text} uses. */
    public static Set<String> environment(String text) {
        Set<String> out = new LinkedHashSet<>();
        Matcher m = ENV.matcher(text);
        while (m.find()) {
            out.add(m.group(1));
        }
        return out;
    }

    /**
     * A name used inside quotes in {@code sql}, if there is one. It wouldn't work there, since a value can't go
     * inside a string, so it's reported instead: {@code '%' || {title} || '%'} is the way to write it.
     */
    public static Optional<String> quotedName(String sql) {
        char quote = 0;
        for (int i = 0; i < sql.length(); i++) {
            char c = sql.charAt(i);
            if (quote != 0) {
                if (c == quote) {
                    quote = 0;
                } else if (c == '{') {
                    Matcher m = PLACE.matcher(sql).region(i, sql.length());
                    if (m.lookingAt()) {
                        return Optional.of(m.group(1));
                    }
                }
            } else if (c == '\'' || c == '"') {
                quote = c;
            }
        }
        return Optional.empty();
    }

    /** {@code template} with each {@code {name}} turned into a {@code ?}, and the values to send, in order. */
    public static Sql sql(String template, Function<String, String> values) {
        List<String> found = new ArrayList<>();
        Matcher m = PLACE.matcher(template);
        StringBuilder out = new StringBuilder();
        while (m.find()) {
            found.add(values.apply(m.group(1)));
            m.appendReplacement(out, "?");
        }
        m.appendTail(out);
        return new Sql(out.toString(), found);
    }

    /** {@code template} with each {@code {name}} replaced by its value, made safe for an address. */
    public static String address(String template, Function<String, String> values) {
        return replace(PLACE, template, name -> URLEncoder.encode(values.apply(name), StandardCharsets.UTF_8)
                .replace("+", "%20"));
    }

    /** {@code template} with each {@code {name}} replaced by its value as it is. */
    public static String text(String template, Function<String, String> values) {
        return replace(PLACE, template, values);
    }

    /**
     * Headers with each {@code {env:NAME}} replaced by that variable, then each {@code {name}} by its widget's
     * value.
     *
     * @param environment the variables, such as {@code System::getenv}; it returns {@code null} for one that isn't
     *                    set
     * @throws IllegalStateException naming the variable that isn't set
     */
    public static String headers(String template, Function<String, String> values,
            Function<String, String> environment) {
        String withEnv = replace(ENV, template, name -> {
            String v = environment.apply(name);
            if (v == null || v.isEmpty()) {
                throw new IllegalStateException("The environment variable " + name + " isn't set. Set it before "
                        + "DFramework starts, then try again.");
            }
            return v;
        });
        return text(withEnv, values);
    }

    private static String replace(Pattern pattern, String template, Function<String, String> values) {
        Matcher m = pattern.matcher(template);
        StringBuilder out = new StringBuilder();
        while (m.find()) {
            m.appendReplacement(out, Matcher.quoteReplacement(values.apply(m.group(1))));
        }
        m.appendTail(out);
        return out.toString();
    }
}
