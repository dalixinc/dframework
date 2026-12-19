package com.dframework.core.applet;

import java.io.IOException;
import java.nio.charset.CharacterCodingException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.prefs.Preferences;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.dframework.core.applet.AppletConfig.Group;
import com.dframework.core.applet.AppletConfig.Item;
import com.dframework.core.icon.IconColour;
import com.dframework.core.icon.IconSet;
import com.dframework.core.json.Json;
import com.dframework.core.json.JsonException;

/**
 * Reads an {@link AppletConfig} from its file: JSON, with {@code //} comments
 * and a comma after the last item allowed.
 *
 * <p>It's strict. A misspelt field, settings that aren't used, or a fixed
 * setting without a value is an error that says where, since an application
 * that came up without something it was meant to have, or allowing something
 * it wasn't, would be worse than one that didn't start.
 */
public final class AppletReader {

    /** The only version of the format so far. */
    private static final long FORMAT = 1;

    private static final String NAME = "[a-z0-9]+(-[a-z0-9]+)*";

    private AppletReader() {
    }

    /** @throws AppletException if it can't be read or something in it is wrong, beginning with the file's name */
    public static AppletConfig read(Path file) throws AppletException {
        String name = String.valueOf(file.getFileName());
        try {
            return read(name, Files.readString(file));
        } catch (CharacterCodingException e) {
            throw new AppletException(name + ": it isn't saved as UTF-8 text", e);
        } catch (IOException e) {
            throw new AppletException(file + " couldn't be read: " + e.getMessage(), e);
        }
    }

    /**
     * Reads {@code text}, such as an applet kept inside a jar.
     *
     * @param fileName to begin any error with
     */
    public static AppletConfig read(String fileName, String text) throws AppletException {
        try {
            return applet(new Part("the file", Json.parse(text)));
        } catch (JsonException e) {
            throw new AppletException(fileName + ": " + e.getMessage(), e);
        } catch (AppletException e) {
            throw new AppletException(fileName + ": " + e.getMessage(), e);
        }
    }

    private static AppletConfig applet(Part file) throws AppletException {
        if (!(file.value("format") instanceof Long format) || format != FORMAT) {
            throw new AppletException("it needs \"format\": " + FORMAT + " at the top");
        }
        String name = file.needed("name");
        String id = file.text("id");
        if (id.isEmpty()) {
            id = idFrom(name);
        }
        if (!id.matches(NAME) || id.length() > Preferences.MAX_NAME_LENGTH) {
            throw new AppletException("it needs an \"id\" of small letters, digits and hyphens, to keep its settings under");
        }

        Part global = file.has("global") ? file.part("global") : new Part("\"global\"", Map.of());
        String swingTheme;
        String fxTheme;
        if (global.value("theme") instanceof Map<?, ?>) {   // one for each toolkit
            Part themes = global.part("theme");
            swingTheme = themes.text("swing");
            fxTheme = themes.text("javafx");
            themes.done();
        } else {
            swingTheme = global.text("theme");
            fxTheme = swingTheme;
        }
        boolean breadcrumbs = global.flag("breadcrumbs", true);
        Optional<IconSet> iconSet = iconSet(global.text("iconSet"));
        global.done();

        Map<String, Map<String, PluginConfig>> settings = settings(file);
        Set<String> used = new HashSet<>();
        List<Group> bar = new ArrayList<>();
        Set<String> titles = new HashSet<>();
        for (Part group : file.parts("bar")) {
            String title = group.needed("group");
            if (!titles.add(title)) {
                throw new AppletException("two groups are both called \"" + title + "\"");
            }
            List<Item> items = new ArrayList<>();
            for (Part item : group.parts("items")) {
                items.add(item(item, settings, used));
            }
            if (items.isEmpty()) {
                throw new AppletException("the group \"" + title + "\" needs \"items\"");
            }
            group.done();
            bar.add(new Group(title, items));
        }
        if (bar.isEmpty()) {
            throw new AppletException("it needs a \"bar\" with at least one group");
        }
        file.done();
        for (Map.Entry<String, Map<String, PluginConfig>> plugin : settings.entrySet()) {
            for (String with : plugin.getValue().keySet()) {
                if (!used.contains(plugin.getKey() + "#" + with)) {
                    throw new AppletException("nothing on the bar uses the settings \"" + with + "\" for " + plugin.getKey());
                }
            }
        }
        return new AppletConfig(id, name, swingTheme, fxTheme, breadcrumbs, iconSet, bar);
    }

    /** The id an applet gets when its file gives none: its name in small letters, with hyphens between the words. */
    static String idFrom(String name) {
        return name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
    }

    private static Item item(Part item, Map<String, Map<String, PluginConfig>> settings, Set<String> used) throws AppletException {
        if (item.has("window")) {
            throw new AppletException("opening another \"window\" from the bar isn't possible yet");
        }
        String plugin = pluginId(item.needed("plugin"));
        String with = item.text("with");
        PluginConfig config = PluginConfig.NONE;
        if (!with.isEmpty()) {
            config = settings.getOrDefault(plugin, Map.of()).get(with);
            if (config == null) {
                throw new AppletException("there are no settings called \"" + with + "\" for " + plugin + " under \"plugins\"");
            }
        }
        Item read = new Item(plugin, item.text("as"), colour(item.text("colour")), with, config);
        item.done();
        if (!used.add(read.instance())) {
            throw new AppletException(plugin + " is on the bar twice with the same settings. Give each its own, with \"with\"");
        }
        return read;
    }

    /** By plugin id, then by the name the bar asks for them with. */
    private static Map<String, Map<String, PluginConfig>> settings(Part file) throws AppletException {
        Map<String, Map<String, PluginConfig>> all = new LinkedHashMap<>();
        if (!file.has("plugins")) {
            return all;
        }
        Part plugins = file.part("plugins");
        for (String id : plugins.names()) {
            Part named = plugins.part(pluginId(id));
            Map<String, PluginConfig> configs = new LinkedHashMap<>();
            for (String name : named.names()) {
                // It becomes part of the name of a settings node, after the plugin's id and a #.
                if (!name.matches(NAME) || id.length() + 1 + name.length() > Preferences.MAX_NAME_LENGTH) {
                    throw new AppletException("\"" + name + "\" can't name settings: use a few small letters, digits and hyphens");
                }
                configs.put(name, config(id + ", " + name, named.part(name)));
            }
            all.put(id, configs);
        }
        return all;
    }

    private static PluginConfig config(String where, Part part) throws AppletException {
        List<String> fixed = part.texts("fixed");
        Map<String, Object> values = new LinkedHashMap<>();
        for (String name : part.names()) {
            if (name.equals("fixed")) {
                continue;
            }
            Object value = part.value(name);
            if (value instanceof List<?>) {
                value = part.texts(name);
            } else if (!(value instanceof String || value instanceof Long || value instanceof Boolean)) {
                throw new AppletException("\"" + name + "\" in " + where
                        + " should be text, a whole number, true or false, or a list of texts");
            }
            values.put(name, value);
        }
        for (String name : fixed) {
            if (!values.containsKey(name)) {
                throw new AppletException("\"" + name + "\" is fixed in " + where + ", but not given a value");
            }
        }
        return new PluginConfig(values, new LinkedHashSet<>(fixed));
    }

    private static String pluginId(String id) throws AppletException {
        if (!id.matches("[A-Za-z0-9_.-]+") || id.length() > Preferences.MAX_NAME_LENGTH) {
            throw new AppletException("\"" + id + "\" isn't a plugin's id. They look like com.dframework.os");
        }
        return id;
    }

    private static Optional<IconSet> iconSet(String word) throws AppletException {
        if (word.isEmpty()) {
            return Optional.empty();
        }
        Optional<IconSet> set = Stream.of(IconSet.values()).filter(each -> word(each).equals(word)).findFirst();
        if (set.isEmpty()) {
            throw new AppletException("\"iconSet\" can be " + Stream.of(IconSet.values()).map(AppletReader::word)
                    .collect(Collectors.joining(", ")) + ", not \"" + word + "\"");
        }
        return set;
    }

    private static IconColour colour(String word) throws AppletException {
        if (word.isEmpty()) {
            return IconColour.DEFAULT;
        }
        List<IconColour> choices = Stream.of(IconColour.values()).filter(each -> each != IconColour.DEFAULT).toList();
        for (IconColour each : choices) {
            if (word(each).equals(word)) {
                return each;
            }
        }
        throw new AppletException("\"colour\" can be " + choices.stream().map(AppletReader::word).collect(Collectors.joining(", "))
                + ", not \"" + word + "\"");
    }

    private static String word(Enum<?> set) {
        return set.name().toLowerCase(Locale.ROOT);
    }

    /** Something in { }, that knows which of its fields have been asked for. */
    private static final class Part {

        private final String where;
        private final Map<String, Object> map = new LinkedHashMap<>();
        private final Set<String> asked = new HashSet<>();

        Part(String where, Object value) throws AppletException {
            if (!(value instanceof Map<?, ?> object)) {
                throw new AppletException(where + " should be something in { }");
            }
            this.where = where;
            object.forEach((name, v) -> map.put((String) name, v));
        }

        Set<String> names() {
            return map.keySet();
        }

        boolean has(String name) {
            return map.containsKey(name);
        }

        Object value(String name) {
            asked.add(name);
            return map.get(name);
        }

        Part part(String name) throws AppletException {
            return new Part("\"" + name + "\"", value(name));
        }

        String needed(String name) throws AppletException {
            String text = text(name);
            if (text.isBlank()) {
                throw new AppletException(where + " needs \"" + name + "\"");
            }
            return text;
        }

        /** The text, or {@code ""} if it isn't there. */
        String text(String name) throws AppletException {
            Object value = value(name);
            if (has(name) && !(value instanceof String)) {
                throw new AppletException("\"" + name + "\" should be text in double quotes");
            }
            return has(name) ? (String) value : "";
        }

        boolean flag(String name, boolean otherwise) throws AppletException {
            Object value = value(name);
            if (has(name) && !(value instanceof Boolean)) {
                throw new AppletException("\"" + name + "\" should be true or false");
            }
            return has(name) ? (Boolean) value : otherwise;
        }

        private List<?> list(String name) throws AppletException {
            Object value = value(name);
            if (has(name) && !(value instanceof List<?>)) {
                throw new AppletException("\"" + name + "\" should be a list in [ ]");
            }
            return has(name) ? (List<?>) value : List.of();
        }

        List<Part> parts(String name) throws AppletException {
            List<Part> parts = new ArrayList<>();
            for (Object value : list(name)) {
                parts.add(new Part("each of \"" + name + "\"", value));
            }
            return parts;
        }

        List<String> texts(String name) throws AppletException {
            List<String> texts = new ArrayList<>();
            for (Object value : list(name)) {
                if (!(value instanceof String text) || text.isBlank()) {
                    throw new AppletException("\"" + name + "\" should be a list of texts in double quotes");
                }
                texts.add(text);
            }
            return texts;
        }

        /** Once everything has been read: anything left over is a spelling mistake. */
        void done() throws AppletException {
            for (String name : map.keySet()) {
                if (!asked.contains(name)) {
                    throw new AppletException("\"" + name + "\" isn't something " + where + " can have");
                }
            }
        }
    }
}
