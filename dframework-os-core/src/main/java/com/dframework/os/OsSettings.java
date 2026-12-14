package com.dframework.os;

import java.util.List;
import java.util.prefs.Preferences;

/**
 * OS Commander's settings, kept with the plugin's others so Swing and JavaFX
 * share them. One that's missing or out of range counts as its default.
 *
 * <p>There's deliberately no setting that lets operations change the system or
 * use administrator rights: this version only looks.
 */
public final class OsSettings {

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
    public static final String SAFETY = "OS Commander only looks. It never changes the system, and never asks for administrator "
            + "rights. Every command it runs is recorded in the audit log.";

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

    /** Puts every setting back to its default. */
    public void reset() {
        List.of(Setting.values()).forEach(setting -> preferences.remove(setting.key));
    }

    /** When to stop an operation. */
    public Probe.Limits limits() {
        return new Probe.Limits(get(Setting.LINES), get(Setting.SECONDS));
    }
}
