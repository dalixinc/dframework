package com.dframework.os;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Pattern;

import com.dframework.core.field.Validator;

/**
 * What may be typed for an operation. No rule allows a value that begins with
 * a hyphen, which a program would take for an option, or an invisible
 * character.
 */
public sealed interface InputRule {

    /** A whole number in a range. */
    record Number(int min, int max) implements InputRule {
    }

    /** A name, such as a program's or a service's: letters, digits and {@code . _ @ : + \ -}. */
    record Name() implements InputRule {
    }

    /** A Windows drive letter. */
    record Drive() implements InputRule {
    }

    /** A folder, by its full path. */
    record Folder() implements InputRule {
    }

    /** One of a list. */
    record Choice(List<String> choices) implements InputRule {

        public Choice {
            choices = List.copyOf(choices);
        }
    }

    Pattern NAME = Pattern.compile("[\\p{L}\\p{N}._@:+\\\\-]{1,200}");
    Pattern DRIVE = Pattern.compile("[A-Za-z]:?\\\\?");
    Pattern FULL_PATH = Pattern.compile("(/|[A-Za-z]:[\\\\/]).{0,1000}");

    /** What's wrong with {@code text}, in plain words, or empty if it's allowed. */
    default Optional<String> problem(String text) {
        String value = text == null ? "" : text.strip();
        if (value.isEmpty()) {
            return Optional.of("type something here.");
        }
        if (value.startsWith("-")) {
            return Optional.of("it can't begin with a hyphen.");
        }
        if (value.codePoints().anyMatch(c -> Character.isISOControl(c) || Character.getType(c) == Character.FORMAT)) {
            return Optional.of("it has an invisible character in it. Type it rather than pasting it.");
        }
        String problem = switch (this) {
            case Number(int min, int max) ->
                    value.matches("[0-9]{1,9}") && Integer.parseInt(value) >= min && Integer.parseInt(value) <= max
                            ? null : "type a whole number from " + min + " to " + max + ".";
            case Name() -> NAME.matcher(value).matches() ? null
                    : "use only letters, digits and . _ @ : + \\ - with no spaces.";
            case Drive() -> DRIVE.matcher(value).matches() ? null : "type a drive letter, such as C.";
            case Folder() -> FULL_PATH.matcher(value).matches() ? null
                    : "type the folder's full path, such as /home or C:\\Users.";
            case Choice(List<String> choices) -> choices.contains(value) ? null
                    : "pick one of " + String.join(", ", choices) + ".";
        };
        return Optional.ofNullable(problem);
    }

    /** An allowed value as the command needs it: {@code q:} becomes {@code Q}. */
    default String clean(String text) {
        String value = text.strip();
        return this instanceof Drive ? value.substring(0, 1).toUpperCase(Locale.ROOT) : value;
    }

    /** The same rule for a text field. */
    default Validator validator() {
        return text -> problem(text).map(p -> p.substring(0, 1).toUpperCase(Locale.ROOT) + p.substring(1));
    }
}
