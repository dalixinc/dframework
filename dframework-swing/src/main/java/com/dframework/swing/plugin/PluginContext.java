package com.dframework.swing.plugin;

import javax.swing.JComponent;

import com.dframework.core.plugin.PluginServices;
import com.dframework.swing.command.Command;

/**
 * What the Swing host provides to a running {@link DPlugin}: the
 * toolkit-neutral {@link PluginServices} (audit log, settings, AI assistant),
 * plus the component hosting the plugin and the window's command palette.
 */
public interface PluginContext extends PluginServices {

    /** The plugin this context belongs to. */
    @Override
    DPlugin plugin();

    /** The component hosting the plugin; use it as the owner of dialogs and toasts. */
    JComponent component();

    /** Adds a command, with an icon or shortcut if it has one, to the window's command palette. */
    void addCommand(Command command);

    @Override
    default void addCommand(String category, String name, Runnable action) {
        addCommand(Command.of(category, name, action));
    }
}
