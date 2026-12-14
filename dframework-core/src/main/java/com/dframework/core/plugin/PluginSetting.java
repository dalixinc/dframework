package com.dframework.core.plugin;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Collections;
import java.util.prefs.Preferences;
import java.util.regex.Pattern;

/**
 * A setting a plugin has, described well enough for something else to show it, check it and save it: the Plugin
 * Manager draws a form from these, and an applet's file is checked against them.
 *
 * <pre>{@code
 * PluginSetting.whole("limit.seconds", "Time limit", "Seconds before it gives up.", 180, 5, 3600)
 * }</pre>
 *
 * @param name      what it's saved under in {@link PluginServices#preferences()}, and called in an applet's file
 * @param label     what to call it on screen
 * @param plain     what it does, in plain words
 * @param kind      what it can be
 * @param byDefault what it is until someone changes it, as it's saved
 * @param fileOnly  whether only an applet's file can set it, so it isn't offered on screen
 */
public record PluginSetting(String name, String label, String plain, Kind kind, String byDefault, boolean fileOnly) {

    private static final Pattern WHOLE = Pattern.compile("-?\\d{1,18}");

    public PluginSetting {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(label, "label");
        Objects.requireNonNull(plain, "plain");
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(byDefault, "byDefault");
    }

    /** What a setting can be. */
    public sealed interface Kind {
    }

    /** A whole number in a range. */
    public record Whole(long min, long max) implements Kind {
    }

    /**
     * One of a few words.
     *
     * @param options each word as it's saved, and what to call it on screen, in order
     */
    public record Choice(Map<String, String> options) implements Kind {

        public Choice {
            options = Collections.unmodifiableMap(new LinkedHashMap<>(options));
        }
    }

    /** A list of names: in [ ] in a file, with commas between on screen and as it's saved. */
    public record Names() implements Kind {
    }

    public static PluginSetting whole(String name, String label, String plain, long byDefault, long min, long max) {
        return new PluginSetting(name, label, plain, new Whole(min, max), Long.toString(byDefault), false);
    }

    /** @param options each word as it's saved, and what to call it on screen, in order */
    public static PluginSetting choice(String name, String label, String plain, String byDefault, Map<String, String> options) {
        return new PluginSetting(name, label, plain, new Choice(options), byDefault, false);
    }

    /** A list of names, starting empty. */
    public static PluginSetting names(String name, String label, String plain) {
        return new PluginSetting(name, label, plain, new Names(), "", false);
    }

    /** A list of names that only an applet's file can give, and not an empty one. */
    public static PluginSetting namesFromFile(String name, String label, String plain) {
        return new PluginSetting(name, label, plain, new Names(), "", true);
    }

    /**
     * What's wrong with a value in an applet's file, in plain words, or empty if it's allowed.
     *
     * @param value text, a {@link Long}, a {@link Boolean} or a list of texts
     */
    public Optional<String> problem(Object value) {
        return switch (kind) {
            case Whole whole -> value instanceof Long number ? typedProblem(number.toString())
                    : Optional.of("it should be a whole number.");
            case Choice choice -> value instanceof String word ? typedProblem(word) : Optional.of(oneOf(choice));
            case Names names when !(value instanceof List<?>) -> Optional.of("it should be a list in [ ].");
            case Names names -> fileOnly && ((List<?>) value).isEmpty()
                    ? Optional.of("it should be a list in [ ], with something in it.") : Optional.empty();
        };
    }

    /** What's wrong with what someone typed or chose, in plain words, or empty if it's allowed. */
    public Optional<String> typedProblem(String typed) {
        return switch (kind) {
            case Whole(long min, long max) -> {
                String number = typed.strip();
                boolean allowed = WHOLE.matcher(number).matches() && Long.parseLong(number) >= min && Long.parseLong(number) <= max;
                yield allowed ? Optional.empty() : Optional.of("it should be a whole number from " + min + " to " + max + ".");
            }
            case Choice choice -> choice.options().containsKey(typed) ? Optional.empty() : Optional.of(oneOf(choice));
            case Names names -> typed.length() <= Preferences.MAX_VALUE_LENGTH ? Optional.empty()
                    : Optional.of("that's too long to save.");
        };
    }

    private static String oneOf(Choice choice) {
        return "it can be " + String.join(" or ", choice.options().keySet()) + ".";
    }

    /** What it is now. Something saved that isn't allowed counts as the default. */
    public String read(Preferences preferences) {
        String saved = preferences.get(name, byDefault);
        return typedProblem(saved).isEmpty() ? saved.strip() : byDefault;
    }

    /**
     * Saves what was typed or chosen, if it's allowed.
     *
     * @return whether it was
     */
    public boolean save(Preferences preferences, String typed) {
        if (typedProblem(typed).isPresent()) {
            return false;
        }
        preferences.put(name, typed.strip());
        return true;
    }
}
