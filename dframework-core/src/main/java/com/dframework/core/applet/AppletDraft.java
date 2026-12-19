package com.dframework.core.applet;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import com.dframework.core.icon.IconColour;
import com.dframework.core.icon.IconSet;

/**
 * An applet being written, as the Meta Creator holds it while someone works on it. Unlike {@link AppletConfig}, which
 * is only ever a whole, correct applet, a draft can be half finished: no name yet, a group with nothing in it, a
 * setting that isn't allowed. {@link AppletCheck} says what's wrong, and {@link AppletWriter} writes it as a file.
 *
 * <p>Each item keeps its own settings, so the same plugin can be on the bar twice and set up differently. In the file
 * they go under {@code "plugins"}, by the item's {@link Item#with() with} name.
 */
public final class AppletDraft {

    /** A group or an item: something on the bar that a problem can be about. */
    public sealed interface Part permits Group, Item {
    }

    private String name = "";
    private String id = "";
    private String swingTheme = "";
    private String fxTheme = "";
    private boolean breadcrumbs = true;
    private IconSet iconSet;
    private final List<Group> groups = new ArrayList<>();

    /** An empty draft: no name, nothing on the bar, and the usual theme and icons. */
    public AppletDraft() {
        // everything starts at its usual value
    }

    /** A new applet called {@code name}, with one empty group to put plugins in. */
    public static AppletDraft create(String name) {
        AppletDraft draft = new AppletDraft();
        draft.setName(name);
        draft.addGroup("Plugins");
        return draft;
    }

    /** {@code applet} as a draft, to change. Its id is kept only if it isn't the one its name would give anyway. */
    public static AppletDraft of(AppletConfig applet) {
        AppletDraft draft = new AppletDraft();
        draft.name = applet.name();
        draft.id = applet.id().equals(AppletReader.idFrom(applet.name())) ? "" : applet.id();
        draft.swingTheme = applet.swingTheme();
        draft.fxTheme = applet.fxTheme();
        draft.breadcrumbs = applet.breadcrumbs();
        draft.iconSet = applet.iconSet().orElse(null);
        for (AppletConfig.Group group : applet.bar()) {
            Group copy = draft.addGroup(group.title());
            for (AppletConfig.Item item : group.items()) {
                Item each = copy.add(item.plugin());
                each.title = item.title();
                each.colour = item.colour();
                each.with = item.with();
                each.values.putAll(item.settings().values());
                each.fixed.addAll(item.settings().fixed());
            }
        }
        return draft;
    }

    public String name() {
        return name;
    }

    public void setName(String name) {
        this.name = Objects.requireNonNull(name, "name");
    }

    /** The id given in the file, or {@code ""} to use the one made from the name. */
    public String id() {
        return id;
    }

    public void setId(String id) {
        this.id = Objects.requireNonNull(id, "id");
    }

    /** A Swing theme's name, such as "FlatLaf Light", or {@code ""} for the usual one. */
    public String swingTheme() {
        return swingTheme;
    }

    public void setSwingTheme(String theme) {
        this.swingTheme = Objects.requireNonNull(theme, "theme");
    }

    /** A JavaFX theme's name, such as "Primer Light", or {@code ""} for the usual one. */
    public String fxTheme() {
        return fxTheme;
    }

    public void setFxTheme(String theme) {
        this.fxTheme = Objects.requireNonNull(theme, "theme");
    }

    public boolean breadcrumbs() {
        return breadcrumbs;
    }

    public void setBreadcrumbs(boolean on) {
        this.breadcrumbs = on;
    }

    /** The icons to start with, or empty for the usual ones. */
    public Optional<IconSet> iconSet() {
        return Optional.ofNullable(iconSet);
    }

    /** @param set {@code null} for the usual ones */
    public void setIconSet(IconSet set) {
        this.iconSet = set;
    }

    /** The groups, in order. Change them with the methods here, not through this list. */
    public List<Group> groups() {
        return Collections.unmodifiableList(groups);
    }

    /** Every item on the bar, in order. */
    public List<Item> items() {
        return groups.stream().flatMap(group -> group.items.stream()).toList();
    }

    /** Adds an empty group at the end. */
    public Group addGroup(String title) {
        Group group = new Group(title);
        groups.add(group);
        return group;
    }

    public void remove(Group group) {
        groups.remove(group);
    }

    /** Moves {@code group} up ({@code -1}) or down ({@code 1}), if there's room. */
    public void move(Group group, int by) {
        moveIn(groups, group, by);
    }

    /** The group {@code item} is in. */
    public Group groupOf(Item item) {
        return groups.stream().filter(group -> group.items.contains(item)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("It isn't on this bar"));
    }

    /** Takes {@code item} off the bar. */
    public void remove(Item item) {
        groupOf(item).items.remove(item);
    }

    /** Moves {@code item} up or down in its group, if there's room. */
    public void move(Item item, int by) {
        moveIn(groupOf(item).items, item, by);
    }

    /** Moves {@code item} to the end of {@code group}. */
    public void moveTo(Item item, Group group) {
        groupOf(item).items.remove(item);
        group.items.add(item);
    }

    /**
     * Puts the same plugin on the bar again, just after {@code item}, with a copy of its settings under a name of its
     * own, so each copy can be set up differently. Gives {@code item} a settings name too if it hasn't one, since both
     * now need one.
     *
     * @param title what to call the new one on the bar
     */
    public Item addAgain(Item item, String title) {
        if (item.with.isEmpty()) {
            item.with = suggestWith(item.plugin, item.title.isEmpty() ? "first" : item.title, item);
        }
        Group group = groupOf(item);
        Item copy = new Item(item.plugin);
        copy.title = title;
        copy.colour = item.colour;
        copy.values.putAll(item.values);
        copy.fixed.addAll(item.fixed);
        group.items.add(group.items.indexOf(item) + 1, copy);
        copy.with = suggestWith(item.plugin, title, copy);
        return copy;
    }

    /**
     * Gives {@code item} a new name on the bar. If its settings name is still the one suggested from its old name, it
     * follows, so "Disks 2" renamed "Logs" keeps its settings under "logs". A settings name someone chose stays.
     */
    public void retitle(Item item, String title) {
        boolean suggested = !item.with.isEmpty() && item.with.equals(suggestWith(item.plugin, item.title, item));
        item.setTitle(title);
        if (suggested) {
            item.with = suggestWith(item.plugin, title, item);
        }
    }

    /**
     * A name for {@code item}'s settings made from {@code title}, such as "disks" from "Disks", that no other copy of
     * {@code plugin} on the bar uses. It follows the file's rule for names: small letters, digits and hyphens.
     */
    public String suggestWith(String plugin, String title, Item item) {
        String base = AppletReader.idFrom(title);
        if (base.isEmpty()) {
            base = "settings";
        }
        Set<String> taken = new LinkedHashSet<>();
        for (Item other : items()) {
            if (other != item && other.plugin.equals(plugin)) {
                taken.add(other.with);
            }
        }
        String name = base;
        for (int n = 2; taken.contains(name); n++) {
            name = base + "-" + n;
        }
        return name;
    }

    private static <T> void moveIn(List<T> list, T thing, int by) {
        int from = list.indexOf(thing);
        int to = from + by;
        if (from >= 0 && to >= 0 && to < list.size()) {
            list.remove(from);
            list.add(to, thing);
        }
    }

    /** A group on the bar. */
    public static final class Group implements Part {

        private String title;
        private final List<Item> items = new ArrayList<>();

        private Group(String title) {
            this.title = Objects.requireNonNull(title, "title");
        }

        public String title() {
            return title;
        }

        public void setTitle(String title) {
            this.title = Objects.requireNonNull(title, "title");
        }

        /** Its items, in order. Change them with the methods here and on the draft. */
        public List<Item> items() {
            return Collections.unmodifiableList(items);
        }

        /** Adds {@code plugin} at the end of the group, with its own name and no settings. */
        public Item add(String plugin) {
            Item item = new Item(plugin);
            items.add(item);
            return item;
        }
    }

    /** A plugin on the bar, and the settings this copy of it is given. */
    public static final class Item implements Part {

        private String plugin;
        private String title = "";
        private IconColour colour = IconColour.DEFAULT;
        private String with = "";
        /** Text, a {@link Long}, a {@link Boolean} or a list of texts, in the order they were given. */
        private final Map<String, Object> values = new LinkedHashMap<>();
        private final Set<String> fixed = new LinkedHashSet<>();

        private Item(String plugin) {
            this.plugin = Objects.requireNonNull(plugin, "plugin");
        }

        /** The plugin's id, such as "com.dframework.os". */
        public String plugin() {
            return plugin;
        }

        /** Puts another plugin here. Its settings go, since they were the old plugin's. */
        public void setPlugin(String plugin) {
            if (!plugin.equals(this.plugin)) {
                this.plugin = plugin;
                values.clear();
                fixed.clear();
            }
        }

        /** What to call it on the bar, or {@code ""} for the plugin's own name. */
        public String title() {
            return title;
        }

        public void setTitle(String title) {
            this.title = Objects.requireNonNull(title, "title");
        }

        public IconColour colour() {
            return colour;
        }

        public void setColour(IconColour colour) {
            this.colour = Objects.requireNonNull(colour, "colour");
        }

        /** The name its settings are kept under in the file, or {@code ""} if it has none. */
        public String with() {
            return with;
        }

        public void setWith(String with) {
            this.with = Objects.requireNonNull(with, "with");
        }

        /** Its settings, in order: text, a {@link Long}, a {@link Boolean} or a list of texts. */
        public Map<String, Object> values() {
            return Collections.unmodifiableMap(values);
        }

        /** The settings someone using the applet can't change. */
        public Set<String> fixed() {
            return Collections.unmodifiableSet(fixed);
        }

        /** Gives a setting a value, or takes it out of the file with {@code null}, which unfixes it too. */
        public void set(String setting, Object value) {
            if (value == null) {
                values.remove(setting);
                fixed.remove(setting);
            } else {
                values.put(setting, value instanceof List<?> list ? List.copyOf(list) : value);
            }
        }

        /** Fixes a setting, or frees it. Only a setting with a value can be fixed. */
        public void setFixed(String setting, boolean fix) {
            if (fix && values.containsKey(setting)) {
                fixed.add(setting);
            } else {
                fixed.remove(setting);
            }
        }

        /** Its settings as the file gives them. */
        public PluginConfig settings() {
            return new PluginConfig(values, fixed);
        }

        /** What its saved choices are kept under, as {@link AppletConfig.Item#instance()} says. */
        public String instance() {
            return with.isEmpty() ? plugin : plugin + "#" + with;
        }
    }
}
