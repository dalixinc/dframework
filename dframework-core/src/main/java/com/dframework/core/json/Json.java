package com.dframework.core.json;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Reads and writes JSON. It reads the kind people write by hand as well as the
 * kind programs do: beyond the standard it allows {@code //} comments and a comma after the last
 * item, the two things that make a settings file bearable to edit.
 *
 * <p>Objects become maps in the order written, arrays lists, whole numbers
 * {@link Long}, other numbers {@link Double}, and the rest {@link String},
 * {@link Boolean} and {@code null}. Nothing read can be changed afterwards.
 *
 * <p>A name written twice in one object is an error rather than the last one
 * winning: in a file edited by hand it's always a mistake.
 */
public final class Json {

    /** Deep enough for any real file, and shallow enough not to overflow the stack. */
    private static final int MAX_DEPTH = 100;

    private final String text;
    private int at;

    private Json(String text) {
        this.text = text;
    }

    /** Reads {@code text}, which must hold exactly one value. */
    public static Object parse(String text) throws JsonException {
        Json json = new Json(text.startsWith("\uFEFF") ? text.substring(1) : text);   // Notepad's invisible first character
        Object value = json.value(0);
        json.space();
        if (json.at < json.text.length()) {
            throw json.problem("there's something after the end");
        }
        return value;
    }

    /**
     * Whether {@code text} has a {@code //} comment in it, outside its texts in quotes. Writing what was read loses
     * them, so this says when saving over a file would.
     */
    public static boolean hasComments(String text) {
        boolean quoted = false;
        for (int at = 0; at < text.length(); at++) {
            char c = text.charAt(at);
            if (quoted && c == '\\') {
                at++;   // whatever comes next is part of the text, even a quote
            } else if (c == '"') {
                quoted = !quoted;
            } else if (!quoted && text.startsWith("//", at)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Writes what {@link #parse} reads, on one line.
     *
     * @param value maps with text names, lists, text, numbers, true or false, and {@code null}
     * @throws IllegalArgumentException if there's anything else in it
     */
    public static String write(Object value) {
        StringBuilder out = new StringBuilder();
        write(value, out);
        return out.toString();
    }

    private static void write(Object value, StringBuilder out) {
        switch (value) {
            case null -> out.append("null");
            case String words -> quote(words, out);
            case Boolean flag -> out.append(flag);
            case Integer whole -> out.append(whole);
            case Long whole -> out.append(whole);
            case Double number when Double.isFinite(number) -> out.append(number);
            case Map<?, ?> map -> {
                out.append('{');
                String comma = "";
                for (Map.Entry<?, ?> entry : map.entrySet()) {
                    out.append(comma);
                    quote((String) entry.getKey(), out);
                    out.append(':');
                    write(entry.getValue(), out);
                    comma = ",";
                }
                out.append('}');
            }
            case List<?> list -> {
                out.append('[');
                String comma = "";
                for (Object item : list) {
                    out.append(comma);
                    write(item, out);
                    comma = ",";
                }
                out.append(']');
            }
            default -> throw new IllegalArgumentException("Can't write a " + value.getClass().getName() + " as JSON");
        }
    }

    private static void quote(String words, StringBuilder out) {
        out.append('"');
        for (int i = 0; i < words.length(); i++) {
            char c = words.charAt(i);
            switch (c) {
                case '"' -> out.append("\\\"");
                case '\\' -> out.append("\\\\");
                case '\n' -> out.append("\\n");
                case '\r' -> out.append("\\r");
                case '\t' -> out.append("\\t");
                default -> {
                    if (c < 0x20) {
                        out.append(String.format("\\u%04x", (int) c));
                    } else {
                        out.append(c);
                    }
                }
            }
        }
        out.append('"');
    }

    private Object value(int depth) throws JsonException {
        if (depth > MAX_DEPTH) {
            throw problem("too many brackets inside each other");
        }
        space();
        if (at >= text.length()) {
            throw problem("the file ends too soon");
        }
        char c = text.charAt(at);
        return switch (c) {
            case '{' -> object(depth);
            case '[' -> array(depth);
            case '"' -> string();
            case 't' -> word("true", true);
            case 'f' -> word("false", false);
            case 'n' -> word("null", null);
            default -> {
                if (c == '-' || c >= '0' && c <= '9') {
                    yield number();
                }
                throw problem("expected a value here, not " + c);
            }
        };
    }

    private Map<String, Object> object(int depth) throws JsonException {
        Map<String, Object> map = new LinkedHashMap<>();
        at++;
        while (!closes('}')) {
            if (text.charAt(at) != '"') {
                throw problem("expected a name in double quotes");
            }
            int start = at;
            String name = string();
            if (map.containsKey(name)) {
                at = start;
                throw problem("\"" + name + "\" is here twice");
            }
            space();
            if (at >= text.length() || text.charAt(at) != ':') {
                throw problem("expected a : after \"" + name + "\"");
            }
            at++;
            map.put(name, value(depth + 1));
            comma('}');
        }
        return Collections.unmodifiableMap(map);
    }

    private List<Object> array(int depth) throws JsonException {
        List<Object> list = new ArrayList<>();
        at++;
        while (!closes(']')) {
            list.add(value(depth + 1));
            comma(']');
        }
        return Collections.unmodifiableList(list);   // not List.copyOf: null is allowed
    }

    /** Whether {@code end} is next; if so, moves past it. */
    private boolean closes(char end) throws JsonException {
        space();
        if (at >= text.length()) {
            throw problem("the file ends before the " + end);
        }
        if (text.charAt(at) == end) {
            at++;
            return true;
        }
        return false;
    }

    private void comma(char end) throws JsonException {
        space();
        if (at < text.length() && text.charAt(at) == ',') {
            at++;
        } else if (at >= text.length() || text.charAt(at) != end) {
            throw problem("expected a comma or a " + end);
        }
    }

    private String string() throws JsonException {
        StringBuilder out = new StringBuilder();
        at++;
        while (at < text.length()) {
            char c = text.charAt(at);
            if (c == '"') {
                at++;
                return out.toString();
            }
            if (c < 0x20) {
                throw problem("the text in quotes doesn't end on its line");
            }
            at++;
            out.append(c == '\\' ? escaped() : c);
        }
        throw problem("the text in quotes never ends");
    }

    private char escaped() throws JsonException {
        char c = at < text.length() ? text.charAt(at++) : 0;
        switch (c) {
            case '"', '\\', '/':
                return c;
            case 'b':
                return '\b';
            case 'f':
                return '\f';
            case 'n':
                return '\n';
            case 'r':
                return '\r';
            case 't':
                return '\t';
            case 'u':
                if (at + 4 <= text.length() && text.substring(at, at + 4).matches("[0-9A-Fa-f]{4}")) {
                    at += 4;
                    return (char) Integer.parseInt(text.substring(at - 4, at), 16);
                }
                break;
            default:
        }
        at--;
        throw problem("a \\ here must be doubled: \\\\");
    }

    private Object word(String word, Object value) throws JsonException {
        if (!text.startsWith(word, at)) {
            throw problem("expected " + word + ", or text in double quotes");
        }
        at += word.length();
        return value;
    }

    private Object number() throws JsonException {
        int start = at;
        while (at < text.length() && "+-.eE0123456789".indexOf(text.charAt(at)) >= 0) {
            at++;
        }
        String number = text.substring(start, at);
        if (!number.matches("-?(0|[1-9]\\d*)(\\.\\d+)?([eE][+-]?\\d+)?")) {
            at = start;
            throw problem(number + " isn't a number");
        }
        try {
            return Long.valueOf(number);
        } catch (NumberFormatException notWhole) {
            return Double.valueOf(number);
        }
    }

    /** Skips spaces, line ends and comments. */
    private void space() {
        while (at < text.length()) {
            if (" \t\r\n".indexOf(text.charAt(at)) >= 0) {
                at++;
            } else if (text.startsWith("//", at)) {
                int end = text.indexOf('\n', at);
                at = end < 0 ? text.length() : end;
            } else {
                return;
            }
        }
    }

    private JsonException problem(String what) {
        int end = Math.min(at, text.length());
        int line = 1 + (int) text.substring(0, end).chars().filter(c -> c == '\n').count();
        return new JsonException(what, line, end - text.lastIndexOf('\n', end - 1));
    }
}
