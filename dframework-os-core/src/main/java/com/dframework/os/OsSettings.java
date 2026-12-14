package com.dframework.os;

import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * OS Commander's settings, kept with the plugin's others so Swing and JavaFX
 * share them. One that's missing or out of range counts as its default.
 *
 * <p>It starts at only looking. There's deliberately no setting that lets
 * operations use administrator rights.
 */
public final class OsSettings implements Safety {

    /** A number someone can change. */
    public enum Setting {

        SECONDS("limit.seconds", "Time limit", "Seconds before an operation is stopped. Adding up a big folder can take a few minutes.",
                180, 5, 3600),
        LINES("limit.lines", "Most lines", "Lines of output to keep. After that the operation is stopped.", 20_000, 100, 200_000),
        HISTORY("history.size", "Runs to remember", "How many runs the History tab keeps, newest first. 0 keeps none.", 200, 0, 5000);

        private final String key;
        private final String label;
        private final String plain;
        private final int byDefault;
        private final InputRule.Number rule;

        Setting(String key, String label, String plain, int byDefault, int min, int max) {
            this.key = key;
            this.label = label;
            this.plain = plain;
            this.byDefault = byDefault;
            this.rule = new InputRule.Number(min, max);
        }

        public String label() {
            return label;
        }

        /** What it does, in plain words. */
        public String plain() {
            return plain;
        }

        public int byDefault() {
            return byDefault;
        }

        public InputRule rule() {
            return rule;
        }
    }

    /** What the Settings tab says about safety, where a switch for it might be expected. */
    public static final String SAFETY = "OS Commander never asks for administrator rights. Before it first runs one of your own "
            + "operations it shows you the command, and asks again if the operation changes. Every command it runs is "
            + "recorded in the audit log.";

    public static final String LEVEL_LABEL = "Safety";
    public static final String LEVEL_PLAIN = "\u201cOnly look\u201d runs nothing that changes the system. \u201cAsk before each change\u201d "
            + "allows it, but shows the exact command and asks every time, even from the history.";
    public static final String NEVER_LABEL = "Never run";
    public static final String NEVER_PLAIN = "Categories, or operations by their id, with commas between. These never run, "
            + "whatever the safety level.";
    public static final String RESET_HINT = "Also goes back to only looking, and asks again about your own operations. "
            + "Never run stays as it is.";

    private static final String LEVEL = "safety.level";
    private static final String NEVER = "safety.never";
    private static final String APPROVED = "approved";

    private final Preferences preferences;

    public OsSettings(Preferences preferences) {
        this.preferences = preferences;
    }

    public int get(Setting setting) {
        int value = preferences.getInt(setting.key, setting.byDefault);
        return value < setting.rule.min() || value > setting.rule.max() ? setting.byDefault : value;
    }

    /**
     * Saves what was typed, if it's allowed.
     *
     * @return whether it was
     */
    public boolean set(Setting setting, String typed) {
        if (setting.rule.problem(typed).isPresent()) {
            return false;
        }
        preferences.putInt(setting.key, Integer.parseInt(setting.rule.clean(typed)));
        return true;
    }

    /** Anything but "ask" counts as only looking. */
    @Override
    public Level level() {
        return preferences.get(LEVEL, "").equals(Level.ASK.word()) ? Level.ASK : Level.LOOK;
    }

    public void setLevel(Level level) {
        preferences.put(LEVEL, level.word());
    }

    @Override
    public Set<String> never() {
        return names(neverText());
    }

    /** As it was typed. */
    public String neverText() {
        return preferences.get(NEVER, "");
    }

    /** @return whether it was saved: it can't be if it's extremely long */
    public boolean setNever(String typed) {
        if (typed.length() > Preferences.MAX_VALUE_LENGTH) {
            return false;
        }
        preferences.put(NEVER, typed);
        return true;
    }

    /**
     * What to say about a name in {@code typed} that isn't on the menu, since a misspelt one would stop nothing.
     * It's saved all the same: it may be for another computer.
     */
    public static Optional<String> unknown(String typed, OperationMenu menu) {
        if (typed.length() > Preferences.MAX_VALUE_LENGTH) {
            return Optional.of("That's too long to save.");
        }
        if (menu.size() == 0) {
            return Optional.empty();   // not read yet
        }
        Set<String> known = new HashSet<>();
        menu.categories().forEach((category, entries) -> {
            known.add(category.strip().toLowerCase(Locale.ROOT));
            entries.forEach(entry -> known.add(entry.operation().id()));
        });
        return names(typed).stream().filter(name -> !known.contains(name)).findFirst()
                .map(name -> "There's no category or operation called " + name + " on this computer.");
    }

    private static Set<String> names(String typed) {
        return Stream.of(typed.split(",")).map(name -> name.strip().toLowerCase(Locale.ROOT)).filter(name -> !name.isEmpty())
                .collect(Collectors.toCollection(LinkedHashSet::new));
    }

    /** By what it is rather than its id, so it's forgotten as soon as the operation changes. */
    @Override
    public boolean isApproved(Operation operation) {
        return preferences.node(APPROVED).get(operation.fingerprint(), null) != null;
    }

    @Override
    public void approve(Operation operation) {
        preferences.node(APPROVED).put(operation.fingerprint(), "yes");
    }

    /**
     * Puts every setting back to its default, except what's never to be run: going back to the defaults
     * shouldn't allow more than before.
     *
     * @throws IllegalStateException if what was approved couldn't be forgotten
     */
    public void reset() {
        preferences.remove(LEVEL);
        try {
            preferences.node(APPROVED).clear();
        } catch (BackingStoreException e) {
            throw new IllegalStateException("Your own operations couldn't be made to ask again", e);
        }
        List.of(Setting.values()).forEach(setting -> preferences.remove(setting.key));
    }

    /** When to stop an operation. */
    public Probe.Limits limits() {
        return new Probe.Limits(get(Setting.LINES), get(Setting.SECONDS));
    }
}
