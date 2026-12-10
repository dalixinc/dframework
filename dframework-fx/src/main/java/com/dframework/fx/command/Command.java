package com.dframework.fx.command;

import java.util.Objects;

import javafx.scene.image.Image;
import javafx.scene.input.KeyCombination;

import com.dframework.core.plugin.PluginCommand;

/**
 * Something the user can do from the JavaFX {@link DCommandPalette}: the
 * twin of the Swing {@code Command}.
 *
 * @param name     what the palette shows, e.g. "Dracula"
 * @param category shown before the name, e.g. "Theme"; may be {@code null}
 * @param icon     a small picture; may be {@code null}
 * @param shortcut the key that does the same outside the palette, shown as a hint; may be {@code null}
 * @param checked  for a check or radio item, whether it is on; otherwise {@code null}
 * @param action   what running the command does, called on the JavaFX thread
 */
public record Command(String name, String category, Image icon, KeyCombination shortcut, Boolean checked,
        Runnable action) {

    /** Between the category and the name, as in "Theme › Dracula". */
    public static final String SEPARATOR = " › ";

    public Command {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(action, "action");
    }

    /** A command with just a name. */
    public static Command of(String name, Runnable action) {
        return new Command(name, null, null, null, null, action);
    }

    /** A command with a category, e.g. {@code Command.of("Edit", "Undo", this::undo)}. */
    public static Command of(String category, String name, Runnable action) {
        return new Command(name, category, null, null, null, action);
    }

    /** A command a plugin offered through its context. */
    public static Command of(PluginCommand command) {
        return of(command.category(), command.name(), command.action());
    }

    /** The text the query is matched against: the category, then the name. */
    public String searchText() {
        return category == null || category.isEmpty() ? name : category + SEPARATOR + name;
    }
}
