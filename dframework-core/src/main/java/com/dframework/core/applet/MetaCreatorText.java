package com.dframework.core.applet;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import com.dframework.core.plugin.PluginInfo;
import com.dframework.core.plugin.PluginSetting;

/**
 * The Meta Creator's words, and the small decisions behind them, shared by its Swing and JavaFX screens so the two
 * say the same thing.
 */
public final class MetaCreatorText {

    public static final String TITLE = "Meta Creator";
    public static final String INTRO = "Build an application from plugins, and save it as a file that either Master Studio can run.";
    public static final String USUAL = "(the usual)";
    public static final String ID_HINT = "Leave it empty to make one from the name.";
    public static final String OTHER_THEME_HINT = "The other Master Studio checks this name when it runs the file.";
    public static final String TITLE_HINT = "Leave it empty for the plugin's own name.";
    public static final String WITH_HINT = "The name this copy's settings are kept under: small letters, digits and hyphens."
            + " Each copy of a plugin needs its own.";
    public static final String NO_SETTINGS = "This plugin doesn't describe any settings, so there's nothing to set here.";
    public static final String NOT_INSTALLED = "This plugin isn't installed here, so its settings can't be shown."
            + " Any it has in the file are kept as they are.";
    public static final String NOT_SET = "Leave it empty to keep the plugin's own default.";
    public static final String FIXED_HINT = "Fixed: someone using the applet can't change it.";
    public static final String NOTHING_SELECTED = "Choose a group or a plugin on the left to change it.";
    public static final String NO_PROBLEMS = "No problems. It's ready to save.";
    public static final String NOT_SAVED_YET = "Save the applet first. Then the commands to run it appear here.";
    public static final String NOT_SAVED = "It wasn't saved, because of the problems on the Problems tab.";
    public static final String DISCARD = "Your changes to this applet haven't been saved. Leave them?";
    public static final String COMMENTS = "This file has comments in it. A file saved here can't keep them.";
    public static final String SAVE_COPY = "Save a copy beside it";
    public static final String SAVE_OVER = "Save over it";
    public static final String COPIED = "Copied. Paste the commands into a terminal in the DFramework folder.";
    public static final String TEST_RUN_STARTED = "Starting it in a window of its own. Closing that window leaves this one open.";

    /** The icon sets an applet can name, after {@link #USUAL}, as the file spells them. */
    public static final List<String> ICON_SETS = List.of("jewels", "spectrum", "classic");

    private MetaCreatorText() {
    }

    /** What the window or tab says about the file: its name, and whether there's anything unsaved. */
    public static String status(Optional<Path> file, boolean changed) {
        String where = file.map(path -> "Editing " + path).orElse("A new applet, not saved yet");
        return where + (changed ? ". It has changes that aren't saved." : ".");
    }

    /** What a check found, in a line: the counts of errors and warnings. */
    public static String summary(List<AppletCheck.Problem> problems) {
        long errors = problems.stream().filter(AppletCheck.Problem::error).count();
        long warnings = problems.size() - errors;
        if (problems.isEmpty()) {
            return NO_PROBLEMS;
        }
        String counts = count(errors, "error") + (errors > 0 && warnings > 0 ? " and " : "") + count(warnings, "warning");
        return counts + (errors > 0 ? ". Fix the errors to save it." : ". It can still be saved and run.");
    }

    private static String count(long n, String what) {
        return n == 0 ? "" : n + " " + what + (n == 1 ? "" : "s");
    }

    /** One problem on a line, such as {@code Error. "Disks" in Examine: it should be a whole number.} */
    public static String line(AppletCheck.Problem problem) {
        return (problem.error() ? "Error. " : "Warning. ") + problem.where() + ": " + problem.message();
    }

    /** What the bar would show for {@code item}: its own name, or else its plugin's, or else its plugin's id. */
    public static String label(AppletDraft.Item item, List<PluginInfo> installed) {
        if (!item.title().isEmpty()) {
            return item.title();
        }
        return installed.stream().filter(plugin -> plugin.id().equals(item.plugin())).map(PluginInfo::name).findFirst()
                .orElse(item.plugin().isEmpty() ? "(no plugin)" : item.plugin());
    }

    /** A plugin in the list to choose from, marked if it's turned off: an applet can still use it. */
    public static String choice(PluginInfo plugin) {
        return plugin.name() + (plugin.isOn() ? "" : " (off here)");
    }

    /** A name for another copy of {@code item} on the bar, such as "Disks 2", that nothing on it has yet. */
    public static String againTitle(AppletDraft draft, AppletDraft.Item item, List<PluginInfo> installed) {
        String base = label(item, installed);
        List<String> taken = draft.items().stream().map(each -> label(each, installed)).toList();
        String title = base + " 2";
        for (int n = 3; taken.contains(title); n++) {
            title = base + " " + n;
        }
        return title;
    }

    /**
     * What someone typed for {@code setting}, as the file holds it, or {@code null} to leave it out. A whole number
     * that isn't one is kept as text, so checking says what's wrong with it rather than it vanishing.
     */
    public static Object value(PluginSetting setting, String typed) {
        String text = typed.strip();
        if (text.isEmpty()) {
            return null;
        }
        return switch (setting.kind()) {
            case PluginSetting.Whole whole -> text.matches("-?\\d{1,18}") ? (Object) Long.valueOf(text) : text;
            case PluginSetting.Choice choice -> text;
            case PluginSetting.Names names -> Arrays.stream(text.split(",")).map(String::strip).filter(name -> !name.isEmpty())
                    .toList();
        };
    }

    /** A value from the file, to show in a field: a list with commas between. */
    public static String typed(Object value) {
        if (value == null) {
            return "";
        }
        return value instanceof List<?> list ? String.join(", ", list.stream().map(String::valueOf).toList()) : value.toString();
    }

    /** What a setting is, and what it is if it's left out. */
    public static String about(PluginSetting setting) {
        String usual = setting.byDefault().isEmpty() ? "" : " If it's left empty: " + setting.byDefault() + ".";
        String names = setting.kind() instanceof PluginSetting.Names ? " Put commas between names." : "";
        return setting.plain() + names + usual + (setting.fileOnly() ? " Only an applet's file can give this." : "");
    }

    /**
     * The two commands that run {@code file}, from the DFramework folder: one for each demo. A path with spaces is
     * quoted, since Gradle splits {@code --args} at spaces.
     */
    public static String commands(Path file) {
        String path = file.toAbsolutePath().toString();
        String quoted = path.contains(" ") ? "'" + path + "'" : path;
        return "./gradlew :dframework-demo:run --args=\"--applet " + quoted + "\"\n"
                + "./gradlew :dframework-fx-demo:run --args=\"--applet " + quoted + "\"";
    }

    /** Where to save a copy of {@code file} beside it, such as {@code disk-doctor-copy.json}, that isn't taken. */
    public static Path copyBeside(Path file) {
        String name = file.getFileName().toString();
        String stem = name.endsWith(".json") ? name.substring(0, name.length() - 5) : name;
        Path copy = file.resolveSibling(stem + "-copy.json");
        for (int n = 2; Files.exists(copy); n++) {
            copy = file.resolveSibling(stem + "-copy-" + n + ".json");
        }
        return copy;
    }

    /**
     * The folder to open and save applets in first: the {@code applets} folder that comes with DFramework, if it can
     * be found from where the demo was started, or else the home folder.
     */
    public static Path startingFolder() {
        Path here = Path.of("").toAbsolutePath();
        for (Path folder = here; folder != null; folder = folder.getParent()) {
            if (Files.isRegularFile(folder.resolve("applets").resolve("disk-doctor.json"))) {
                return folder.resolve("applets");
            }
        }
        return Path.of(System.getProperty("user.home"));
    }
}
