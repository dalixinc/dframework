package com.dframework.core.applet;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.StringJoiner;

import com.dframework.core.icon.IconColour;
import com.dframework.core.json.Json;

/**
 * Writes an {@link AppletDraft} as an applet file that {@link AppletReader} reads, laid out as a person would write
 * it, like {@code applets/disk-doctor.json}:
 *
 * <pre>{@code
 * {
 *   "format": 1,
 *   "name": "Disk Doctor",
 *   "global": {
 *     "theme": {"swing": "FlatLaf Light", "javafx": "Primer Light"},
 *     "iconSet": "jewels"
 *   },
 *   "bar": [
 *     {"group": "Examine", "items": [
 *       {"plugin": "com.dframework.os", "as": "Disks", "colour": "amber", "with": "disks"}
 *     ]}
 *   ],
 *   "plugins": {
 *     "com.dframework.os": {
 *       "disks": {"allow": ["Disks"], "safety.level": "look", "fixed": ["safety.level"]}
 *     }
 *   }
 * }
 * }</pre>
 *
 * <p>Anything left at its usual value isn't written: an item with no {@code "as"}, {@code "colour"} or
 * {@code "with"}, breadcrumbs that are on, or a {@code "global"} with nothing in it. A theme is written once if both
 * toolkits have the same one. The file can't keep comments: {@link Json#hasComments} tells whether one being
 * replaced has any.
 *
 * <p>It writes whatever the draft holds, even a half-finished one, so it can show what would be saved.
 * {@link AppletCheck} says whether the result is an applet.
 */
public final class AppletWriter {

    private static final String INDENT = "  ";

    private AppletWriter() {
    }

    /** {@code draft} as the text of a file, ending in a line break. */
    public static String write(AppletDraft draft) {
        List<String> fields = new ArrayList<>();
        fields.add(field("format", "1"));
        fields.add(field("name", Json.write(draft.name())));
        if (!draft.id().isEmpty()) {
            fields.add(field("id", Json.write(draft.id())));
        }
        global(draft).ifPresent(fields::add);
        fields.add(field("bar", bar(draft)));
        plugins(draft).ifPresent(fields::add);
        return "{\n" + INDENT + String.join(",\n" + INDENT, fields) + "\n}\n";
    }

    /** Writes {@code draft} to {@code file}, as UTF-8, replacing what's there. */
    public static void save(AppletDraft draft, Path file) throws IOException {
        Files.writeString(file, write(draft), StandardCharsets.UTF_8);
    }

    private static Optional<String> global(AppletDraft draft) {
        List<String> fields = new ArrayList<>();
        String swing = draft.swingTheme();
        String fx = draft.fxTheme();
        if (swing.equals(fx) && !swing.isEmpty()) {
            fields.add(field("theme", Json.write(swing)));
        } else if (!swing.isEmpty() || !fx.isEmpty()) {
            Map<String, Object> each = new LinkedHashMap<>();
            if (!swing.isEmpty()) {
                each.put("swing", swing);
            }
            if (!fx.isEmpty()) {
                each.put("javafx", fx);
            }
            fields.add(field("theme", object(each)));
        }
        if (!draft.breadcrumbs()) {
            fields.add(field("breadcrumbs", "false"));
        }
        draft.iconSet().ifPresent(set -> fields.add(field("iconSet", Json.write(set.name().toLowerCase(Locale.ROOT)))));
        if (fields.isEmpty()) {
            return Optional.empty();
        }
        String inside = INDENT + INDENT;
        return Optional.of(field("global", "{\n" + inside + String.join(",\n" + inside, fields) + "\n" + INDENT + "}"));
    }

    /** Each group on a line of its own, then each of its items. */
    private static String bar(AppletDraft draft) {
        StringJoiner groups = new StringJoiner(",\n", "[\n", "\n" + INDENT + "]");
        for (AppletDraft.Group group : draft.groups()) {
            StringJoiner items = new StringJoiner(",\n", "", "");
            for (AppletDraft.Item item : group.items()) {
                items.add(INDENT.repeat(3) + item(item));
            }
            String inside = group.items().isEmpty() ? "]}" : "\n" + items + "\n" + INDENT + INDENT + "]}";
            groups.add(INDENT + INDENT + "{" + field("group", Json.write(group.title())) + ", \"items\": [" + inside);
        }
        return draft.groups().isEmpty() ? "[]" : groups.toString();
    }

    private static String item(AppletDraft.Item item) {
        Map<String, Object> fields = new LinkedHashMap<>();
        fields.put("plugin", item.plugin());
        if (!item.title().isEmpty()) {
            fields.put("as", item.title());
        }
        if (item.colour() != IconColour.DEFAULT) {
            fields.put("colour", item.colour().name().toLowerCase(Locale.ROOT));
        }
        if (!item.with().isEmpty()) {
            fields.put("with", item.with());
        }
        return object(fields);
    }

    /** Each plugin's settings, by the names its items give them: each on a line. Empty if no item has any. */
    private static Optional<String> plugins(AppletDraft draft) {
        Map<String, Map<String, PluginConfig>> byPlugin = new LinkedHashMap<>();
        for (AppletDraft.Item item : draft.items()) {
            if (!item.with().isEmpty() || !item.values().isEmpty()) {
                byPlugin.computeIfAbsent(item.plugin(), plugin -> new LinkedHashMap<>()).put(item.with(), item.settings());
            }
        }
        if (byPlugin.isEmpty()) {
            return Optional.empty();
        }
        StringJoiner plugins = new StringJoiner(",\n", "{\n", "\n" + INDENT + "}");
        byPlugin.forEach((plugin, named) -> {
            StringJoiner settings = new StringJoiner(",\n", "", "");
            named.forEach((with, config) -> settings.add(INDENT.repeat(3) + field(with, settings(config))));
            plugins.add(INDENT + INDENT + field(plugin, "{\n" + settings + "\n" + INDENT + INDENT + "}"));
        });
        return Optional.of(field("plugins", plugins.toString()));
    }

    /** One item's settings on one line, with {@code "fixed"} last. */
    private static String settings(PluginConfig config) {
        Map<String, Object> fields = new LinkedHashMap<>(config.values());
        if (!config.fixed().isEmpty()) {
            fields.put("fixed", List.copyOf(config.fixed()));
        }
        return object(fields);
    }

    private static String field(String name, String value) {
        return Json.write(name) + ": " + value;
    }

    /** On one line, with a space after each colon and comma, as a person would write it. */
    private static String object(Map<String, Object> fields) {
        StringJoiner out = new StringJoiner(", ", "{", "}");
        fields.forEach((name, value) -> out.add(field(name, value(value))));
        return out.toString();
    }

    private static String value(Object value) {
        if (value instanceof List<?> list) {
            StringJoiner out = new StringJoiner(", ", "[", "]");
            list.forEach(each -> out.add(Json.write(each)));
            return out.toString();
        }
        return Json.write(value);
    }
}
