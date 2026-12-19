package com.dframework.core.applet;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import com.dframework.core.icon.IconColour;
import com.dframework.core.icon.IconSet;
import com.dframework.core.plugin.Plugin;
import com.dframework.core.plugin.PluginEnvironment;

/**
 * What's wrong with an {@link AppletDraft} before it's saved, every problem at once, each saying which group or item
 * it's about.
 *
 * <p>It doesn't keep its own copy of the rules. It writes the draft with {@link AppletWriter} and reads it back with
 * {@link AppletReader}, as starting the applet would, and asks each installed plugin about its settings with
 * {@link PluginEnvironment#settingProblems}. The reader stops at the first thing wrong in a file, so to find them all
 * it reads the applet's own fields, each group and each item as a small file of its own, then the whole applet for
 * what's only wrong between parts, such as two groups with the same title.
 *
 * <p>Errors stop the file being saved. Warnings don't: the applet still runs.
 */
public final class AppletCheck {

    /**
     * One thing wrong.
     *
     * @param error   whether it stops the file being saved; if not, it's a warning
     * @param where   which part it's about, in words, such as {@code "Disks" in Examine}
     * @param message what's wrong, in plain words
     * @param part    the group or item it's about, or empty for the applet as a whole
     */
    public record Problem(boolean error, String where, String message, Optional<AppletDraft.Part> part) {
    }

    /** The name the small files are read under, taken off the reader's messages again. */
    private static final String FILE = "check";
    /** Stands in for the items of a group, or the bar of an applet, while that alone is checked. */
    private static final String STAND_IN = "check.stand-in";

    private AppletCheck() {
    }

    /** @param installed the plugins installed here, to ask about their settings, and to say which aren't */
    public static List<Problem> check(AppletDraft draft, List<? extends Plugin> installed) {
        List<Problem> problems = new ArrayList<>();

        // The applet's own fields: name, id, themes, breadcrumbs and icons, with a bar that's all right.
        AppletDraft own = copyOf(draft);
        own.addGroup("G").add(STAND_IN);
        read(own).ifPresent(message -> problems.add(new Problem(true, "The applet", message, Optional.empty())));

        Set<String> ids = installed.stream().map(Plugin::id).collect(Collectors.toSet());
        for (AppletDraft.Group group : draft.groups()) {
            // The group's title, and whether it has anything in it.
            AppletDraft alone = shell();
            AppletDraft.Group copy = alone.addGroup(group.title());
            if (!group.items().isEmpty()) {
                copy.add(STAND_IN);
            }
            read(alone).ifPresent(message -> problems.add(new Problem(true, where(group), message, Optional.of(group))));

            for (AppletDraft.Item item : group.items()) {
                problems.addAll(item(draft, item, group, installed, ids));
            }
        }

        // What's only wrong between the parts, leaving out those already found wrong on their own, so the same thing
        // isn't said twice in other words. If it's something already said, once is enough.
        read(without(draft, problems)).ifPresent(message -> {
            if (problems.stream().noneMatch(problem -> problem.message().equals(message))) {
                problems.add(new Problem(true, "The applet", message, Optional.empty()));
            }
        });
        return problems;
    }

    /** Whether any of {@code problems} stops the file being saved. */
    public static boolean hasErrors(List<Problem> problems) {
        return problems.stream().anyMatch(Problem::error);
    }

    private static List<Problem> item(AppletDraft draft, AppletDraft.Item item, AppletDraft.Group group,
            List<? extends Plugin> installed, Set<String> ids) {
        List<Problem> problems = new ArrayList<>();
        String where = where(item, group);
        Optional<AppletDraft.Part> part = Optional.of(item);
        if (!item.values().isEmpty() && item.with().isEmpty()) {
            // Not a rule of the reader, whose files can't say this: settings are always kept under a name.
            problems.add(new Problem(true, where, "its settings need a name to be kept under, in \"with\".", part));
        } else {
            AppletDraft alone = shell();
            copyInto(item, alone.addGroup("G"));
            try {
                AppletConfig.Item read = AppletReader.read(FILE, AppletWriter.write(alone)).items().get(0);
                for (String message : PluginEnvironment.settingProblems(read, installed)) {
                    problems.add(new Problem(true, where, message, part));
                }
            } catch (AppletException e) {
                problems.add(new Problem(true, where, plain(e), part));
            }
        }
        if (!item.plugin().isBlank() && !ids.contains(item.plugin())) {
            problems.add(new Problem(false, where, item.plugin() + " isn't installed here. The applet still runs, and shows"
                    + " that it's missing.", part));
        }
        if (item.colour() != IconColour.DEFAULT && draft.iconSet().equals(Optional.of(IconSet.CLASSIC))) {
            problems.add(new Problem(false, where, "the Classic icons come in one colour only, so it won't look "
                    + item.colour().displayName().toLowerCase(Locale.ROOT) + ".", part));
        }
        return problems;
    }

    /** What {@link AppletReader} says is wrong with {@code draft} as a file, or empty if it reads it. */
    private static Optional<String> read(AppletDraft draft) {
        try {
            AppletReader.read(FILE, AppletWriter.write(draft));
            return Optional.empty();
        } catch (AppletException e) {
            return Optional.of(plain(e));
        }
    }

    /** The reader's message, without the name of the small file it began with. */
    private static String plain(AppletException e) {
        String message = e.getMessage();
        return message.startsWith(FILE + ": ") ? message.substring(FILE.length() + 2) : message;
    }

    /** {@code draft} without the groups and items that have errors of their own. A group left empty gets a stand-in. */
    private static AppletDraft without(AppletDraft draft, List<Problem> problems) {
        Set<AppletDraft.Part> wrong = problems.stream().filter(Problem::error).flatMap(problem -> problem.part().stream())
                .collect(Collectors.toSet());
        AppletDraft copy = copyOf(draft);
        for (AppletDraft.Group group : draft.groups()) {
            if (!wrong.contains(group)) {
                AppletDraft.Group kept = copy.addGroup(group.title());
                group.items().stream().filter(item -> !wrong.contains(item)).forEach(item -> copyInto(item, kept));
                if (kept.items().isEmpty()) {
                    kept.add(STAND_IN);
                }
            }
        }
        return copy;
    }

    /** An applet that's all right, to put one part in. */
    private static AppletDraft shell() {
        AppletDraft shell = new AppletDraft();
        shell.setName("Check");
        return shell;
    }

    /** {@code draft}'s own fields, with nothing on its bar. */
    private static AppletDraft copyOf(AppletDraft draft) {
        AppletDraft copy = new AppletDraft();
        copy.setName(draft.name());
        copy.setId(draft.id());
        copy.setSwingTheme(draft.swingTheme());
        copy.setFxTheme(draft.fxTheme());
        copy.setBreadcrumbs(draft.breadcrumbs());
        copy.setIconSet(draft.iconSet().orElse(null));
        return copy;
    }

    private static void copyInto(AppletDraft.Item item, AppletDraft.Group group) {
        AppletDraft.Item copy = group.add(item.plugin());
        copy.setTitle(item.title());
        copy.setColour(item.colour());
        copy.setWith(item.with());
        for (Map.Entry<String, Object> setting : item.values().entrySet()) {
            copy.set(setting.getKey(), setting.getValue());
        }
        item.fixed().forEach(name -> copy.setFixed(name, true));
    }

    /** Such as {@code Group "Examine"}. */
    public static String where(AppletDraft.Group group) {
        return group.title().isBlank() ? "A group with no title" : "Group \"" + group.title() + "\"";
    }

    /** Such as {@code "Disks" in Examine}, or the plugin's id if it has no name of its own on the bar. */
    public static String where(AppletDraft.Item item, AppletDraft.Group group) {
        String name = item.title().isEmpty() ? item.plugin() : item.title();
        return "\"" + name + "\" in " + (group.title().isBlank() ? "a group with no title" : group.title());
    }
}
