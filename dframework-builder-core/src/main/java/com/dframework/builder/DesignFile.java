package com.dframework.builder;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.dframework.core.json.Json;
import com.dframework.core.json.JsonException;

/**
 * Reads and writes a built Cartridge's file: JSON, as App Decks are, so it can be read and edited by hand. It
 * looks like this:
 *
 * <pre>{@code
 * {
 *   "format": 1,
 *   "cartridge": "book-finder",
 *   "name": "Book Finder",
 *   "description": "Find a book in the sample bookshop by part of its title.",
 *   "group": "Built",
 *   "widgets": [
 *     {"id": "title", "kind": "field", "label": "Title"},
 *     {"id": "find", "kind": "button", "label": "Find", "action": "run", "connector": "books", "show": "results"},
 *     {"id": "results", "kind": "table"}
 *   ],
 *   "connectors": [
 *     {"id": "books", "kind": "sql", "database": "sample",
 *      "sql": "SELECT title, year FROM books WHERE title LIKE '%' || {title} || '%'"}
 *   ]
 * }
 * }</pre>
 *
 * <p>Properties left out have their defaults, and this writes only those that are set. Comments ({@code //}) are
 * allowed when reading, but aren't kept.
 */
public final class DesignFile {

    private static final Set<String> TOP = Set.of("format", "cartridge", "name", "description", "group", "icon", "widgets",
            "connectors");

    private DesignFile() {
    }

    /**
     * Reads a design.
     *
     * @throws DesignException saying what's wrong, and where
     */
    public static CartridgeDesign read(String text) throws DesignException {
        Object parsed;
        try {
            parsed = Json.parse(text);
        } catch (JsonException e) {
            throw new DesignException("This isn't a Cartridge file: " + e.getMessage(), e);
        }
        if (!(parsed instanceof Map<?, ?> top)) {
            throw new DesignException("This isn't a Cartridge file: it should be one JSON object, in { }.");
        }
        for (Object key : top.keySet()) {
            if (!TOP.contains(key)) {
                throw new DesignException("A Cartridge file has no \"" + key + "\". It can have "
                        + String.join(", ", List.of("format", "cartridge", "name", "description", "group", "icon", "widgets",
                        "connectors")) + ".");
            }
        }
        Object format = top.get("format");
        if (!(format instanceof Long n)) {
            throw new DesignException("This isn't a Cartridge file: it has no \"format\": " + CartridgeDesign.FORMAT
                    + ".");
        }
        if (n != CartridgeDesign.FORMAT) {
            throw new DesignException("This Cartridge file is format " + n + ", and this version of DFramework reads "
                    + "format " + CartridgeDesign.FORMAT + ". A newer DFramework may read it.");
        }
        String id = text(top, "cartridge", "the Cartridge", true);
        String name = text(top, "name", "the Cartridge", true);
        String description = text(top, "description", "the Cartridge", false);
        String group = text(top, "group", "the Cartridge", false);
        String icon = text(top, "icon", "the Cartridge", false);

        List<Widget> widgets = new ArrayList<>();
        for (Map<?, ?> w : objects(top, "widgets")) {
            String wid = text(w, "id", "a widget", true);
            String kindKey = text(w, "kind", "widget " + wid, true);
            WidgetKind kind = WidgetKind.of(kindKey).orElseThrow(() -> new DesignException("Widget " + wid
                    + " is a \"" + kindKey + "\", which isn't a kind of widget. It can be " + kinds() + "."));
            widgets.add(new Widget(wid, kind, values(w, "widget " + wid,
                    kind.properties().stream().map(Property::name).toList())));
        }
        List<Connector> connectors = new ArrayList<>();
        for (Map<?, ?> c : objects(top, "connectors")) {
            String cid = text(c, "id", "a connector", true);
            String kindKey = text(c, "kind", "connector " + cid, true);
            ConnectorKind kind = ConnectorKind.of(kindKey).orElseThrow(() -> new DesignException("Connector " + cid
                    + " is a \"" + kindKey + "\", which isn't a kind of connector. It can be sql or rest."));
            connectors.add(new Connector(cid, kind, values(c, "connector " + cid,
                    kind.properties().stream().map(Property::name).toList())));
        }
        return new CartridgeDesign(id, name, description, group, icon, widgets, connectors);
    }

    /** Reads the design in {@code file}. */
    public static CartridgeDesign read(Path file) throws DesignException {
        try {
            return read(Files.readString(file, StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new DesignException("Couldn't read " + file + ": " + e.getMessage(), e);
        }
    }

    /** Writes {@code design} as a file {@link #read} reads, indented, a widget or connector a line. */
    public static String write(CartridgeDesign design) {
        StringBuilder out = new StringBuilder("{\n");
        out.append("  \"format\": ").append(CartridgeDesign.FORMAT).append(",\n");
        out.append("  \"cartridge\": ").append(Json.write(design.id())).append(",\n");
        out.append("  \"name\": ").append(Json.write(design.name())).append(",\n");
        if (!design.description().isEmpty()) {
            out.append("  \"description\": ").append(Json.write(design.description())).append(",\n");
        }
        out.append("  \"group\": ").append(Json.write(design.group())).append(",\n");
        if (!design.icon().equals(CartridgeDesign.DEFAULT_ICON)) {
            out.append("  \"icon\": ").append(Json.write(design.icon())).append(",\n");
        }
        out.append("  \"widgets\": [");
        List<String> lines = new ArrayList<>();
        for (Widget w : design.widgets()) {
            Map<String, Object> fields = new LinkedHashMap<>();
            fields.put("id", w.id());
            fields.put("kind", w.kind().key());
            for (Property p : w.kind().properties()) {
                String v = w.values().get(p.name());
                if (v != null && !v.equals(p.defaultValue())) {
                    fields.put(p.name(), v);
                }
            }
            lines.add(Json.write(fields));
        }
        list(out, lines);
        out.append("],\n  \"connectors\": [");
        lines.clear();
        for (Connector c : design.connectors()) {
            Map<String, Object> fields = new LinkedHashMap<>();
            fields.put("id", c.id());
            fields.put("kind", c.kind().key());
            for (Property p : c.kind().properties()) {
                String v = c.values().get(p.name());
                if (v != null && !v.equals(p.defaultValue())) {
                    fields.put(p.name(), v);
                }
            }
            lines.add(Json.write(fields));
        }
        list(out, lines);
        out.append("]\n}\n");
        return out.toString();
    }

    /** Saves {@code design} to {@code file}, all at once, so a file is never left half written. */
    public static void save(CartridgeDesign design, Path file) throws DesignException {
        try {
            Path folder = file.toAbsolutePath().getParent();
            Files.createDirectories(folder);
            Path saving = Files.createTempFile(folder, ".saving-", ".json");
            try {
                Files.writeString(saving, write(design), StandardCharsets.UTF_8);
                try {
                    Files.move(saving, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                } catch (AtomicMoveNotSupportedException e) {
                    Files.move(saving, file, StandardCopyOption.REPLACE_EXISTING);
                }
            } finally {
                Files.deleteIfExists(saving);
            }
        } catch (IOException e) {
            throw new DesignException("Couldn't save " + file + ": " + e.getMessage(), e);
        }
    }

    private static void list(StringBuilder out, List<String> lines) {
        if (lines.isEmpty()) {
            return;
        }
        out.append('\n');
        for (int i = 0; i < lines.size(); i++) {
            out.append("    ").append(lines.get(i)).append(i < lines.size() - 1 ? ",\n" : "\n");
        }
        out.append("  ");
    }

    private static String kinds() {
        List<String> keys = new ArrayList<>();
        for (WidgetKind k : WidgetKind.values()) {
            keys.add(k.key());
        }
        return String.join(", ", keys);
    }

    private static String text(Map<?, ?> map, String key, String what, boolean required) throws DesignException {
        Object v = map.get(key);
        if (v == null) {
            if (required) {
                throw new DesignException(capital(what) + " has no \"" + key + "\".");
            }
            return "";
        }
        if (!(v instanceof String s)) {
            throw new DesignException("The \"" + key + "\" of " + what + " should be text, in quotes.");
        }
        return s;
    }

    private static List<Map<?, ?>> objects(Map<?, ?> top, String key) throws DesignException {
        Object v = top.get(key);
        if (v == null) {
            return List.of();
        }
        if (!(v instanceof List<?> list)) {
            throw new DesignException("\"" + key + "\" should be a list, in [ ].");
        }
        List<Map<?, ?>> out = new ArrayList<>();
        for (Object item : list) {
            if (!(item instanceof Map<?, ?> m)) {
                throw new DesignException("Each of the " + key + " should be an object, in { }.");
            }
            out.add(m);
        }
        return out;
    }

    private static Map<String, String> values(Map<?, ?> map, String what, List<String> allowed)
            throws DesignException {
        Map<String, String> out = new LinkedHashMap<>();
        for (Map.Entry<?, ?> e : map.entrySet()) {
            String key = String.valueOf(e.getKey());
            if (key.equals("id") || key.equals("kind")) {
                continue;
            }
            if (!allowed.contains(key)) {
                throw new DesignException(capital(what) + " has a \"" + key + "\", which it doesn't take."
                        + (allowed.isEmpty() ? " It takes nothing but its id and kind." : " It can have "
                        + String.join(", ", allowed) + "."));
            }
            Object v = e.getValue();
            if (v instanceof Boolean b) {
                out.put(key, b.toString());
            } else if (v instanceof String s) {
                out.put(key, s);
            } else {
                throw new DesignException("The \"" + key + "\" of " + what + " should be text, in quotes.");
            }
        }
        return out;
    }

    private static String capital(String s) {
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }
}
