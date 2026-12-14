package com.dframework.core.applet;

import java.util.List;
import java.util.prefs.AbstractPreferences;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

/**
 * A plugin's saved settings with its applet's file in front of them, so the
 * plugin can go on reading its settings as it always has. A value the file
 * fixes always wins. For the rest, what someone chose comes first, then the
 * file's starting value, then the plugin's own.
 *
 * <p>The file's values are never copied into the saved settings, so changing a
 * starting value in the file reaches everyone who hasn't chosen otherwise.
 */
public final class ConfiguredPreferences extends AbstractPreferences {

    private final Preferences saved;
    private final PluginConfig config;

    public ConfiguredPreferences(Preferences saved, PluginConfig config) {
        super(null, "");
        this.saved = saved;
        this.config = config;
    }

    private ConfiguredPreferences(ConfiguredPreferences parent, String name) {
        super(parent, name);
        this.saved = parent.saved.node(name);
        this.config = PluginConfig.NONE;   // the file only has settings at the top
    }

    /** A list becomes one text, with commas between. */
    private String configured(String key) {
        Object value = config.values().get(key);
        return value == null ? null
                : value instanceof List<?> list ? String.join(", ", list.stream().map(String::valueOf).toList()) : value.toString();
    }

    @Override
    protected String getSpi(String key) {
        return config.fixed().contains(key) ? configured(key) : saved.get(key, configured(key));
    }

    /** Does nothing for a fixed one. */
    @Override
    protected void putSpi(String key, String value) {
        if (!config.fixed().contains(key)) {
            saved.put(key, value);
        }
    }

    /** Forgets what someone chose, so it's back to the file's starting value. */
    @Override
    protected void removeSpi(String key) {
        saved.remove(key);
    }

    @Override
    protected void removeNodeSpi() throws BackingStoreException {
        saved.removeNode();
    }

    /** The saved ones only. */
    @Override
    protected String[] keysSpi() throws BackingStoreException {
        return saved.keys();
    }

    @Override
    protected String[] childrenNamesSpi() throws BackingStoreException {
        return saved.childrenNames();
    }

    @Override
    protected AbstractPreferences childSpi(String name) {
        return new ConfiguredPreferences(this, name);
    }

    @Override
    protected void syncSpi() throws BackingStoreException {
        saved.sync();
    }

    @Override
    protected void flushSpi() throws BackingStoreException {
        saved.flush();
    }
}
