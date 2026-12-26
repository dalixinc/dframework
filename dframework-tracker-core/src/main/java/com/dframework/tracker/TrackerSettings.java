package com.dframework.tracker;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

/**
 * Tracker Three's settings on this computer, kept with Java Preferences, so each system keeps them in its own way: in
 * the registry on Windows, in a property list on macOS, and in files under {@code ~/.java} on Linux. Tracker Two kept
 * them in the Windows registry through {@code CRegSettings}; the sections keep its names.
 *
 * <p>No password is kept here. Tracker Two kept the database's password in the registry as plain text; SQLite has
 * none, and a server database's password should be asked for, or kept in the system's keychain, when one is added.
 */
public final class TrackerSettings {

    /** Where they're kept, under the user's preferences. */
    public static final String NODE = "com/dframework/trackerthree";

    /** The database types Tracker Three can use, so far. */
    public static final String SQLITE = "SQLite";

    /** The colours My Calls shows calls in, as Tracker Two's {@code Colours} section had them. */
    public enum Colour {
        VERY_LOW_PRIORITY("VeryLowPriority", "Very low priority", "#7A7A7A"),
        LOW_PRIORITY("LowPriority", "Low priority", "#2E7D32"),
        HIGH_PRIORITY("HighPriority", "High priority", "#D35400"),
        CRITICAL_PRIORITY("CriticalPriority", "Critical priority", "#C0392B"),
        UNSEEN_CALL("UnseenCall", "A call you haven't seen", "#1565C0");

        private final String key;
        private final String label;
        private final String byDefault;

        Colour(String key, String label, String byDefault) {
            this.key = key;
            this.label = label;
            this.byDefault = byDefault;
        }

        public String key() {
            return key;
        }

        public String label() {
            return label;
        }

        public String byDefault() {
            return byDefault;
        }
    }

    private final Preferences root;

    public TrackerSettings(Preferences root) {
        this.root = Objects.requireNonNull(root);
    }

    /** This user's settings. */
    public static TrackerSettings forThisUser() {
        return new TrackerSettings(Preferences.userRoot().node(NODE));
    }

    /** Where a new database goes: {@code ~/.dframework/tracker-three/tracker-three.db}. */
    public static Path defaultDatabase() {
        return Path.of(System.getProperty("user.home"), ".dframework", "tracker-three", "tracker-three.db");
    }

    public Preferences root() {
        return root;
    }

    public String databaseType() {
        return root.node("Database").get("Type", SQLITE);
    }

    public Path databaseLocation() {
        String location = root.node("Database").get("Location", "");
        return location.isBlank() ? defaultDatabase() : Path.of(location);
    }

    public void setDatabaseLocation(Path location) {
        if (location == null || location.equals(defaultDatabase())) {
            root.node("Database").remove("Location");
        } else {
            root.node("Database").put("Location", location.toString());
        }
    }

    public String lastUser() {
        return root.node("LastAccess").get("User", "");
    }

    public void setLastUser(String loginName) {
        root.node("LastAccess").put("User", loginName);
    }

    /** When Tracker Three was last closed, or {@code ""}. */
    public String lastAccess() {
        return root.node("LastAccess").get("Time", "");
    }

    public void setLastAccess(LocalDateTime time) {
        root.node("LastAccess").put("Time", time.withNano(0).toString().replace('T', ' '));
    }

    /** A colour, as {@code #RRGGBB}. */
    public String colour(Colour colour) {
        String value = root.node("Colours").get(colour.key(), colour.byDefault());
        return isColour(value) ? value : colour.byDefault();
    }

    public void setColour(Colour colour, String value) {
        if (!isColour(value)) {
            throw new IllegalArgumentException(colour.label() + " needs a colour such as #1565C0, not " + value);
        }
        root.node("Colours").put(colour.key(), value.toUpperCase(java.util.Locale.ROOT));
    }

    /** Puts every colour back as it was. */
    public void resetColours() {
        for (Colour colour : Colour.values()) {
            root.node("Colours").remove(colour.key());
        }
    }

    public void flush() {
        try {
            root.flush();
        } catch (BackingStoreException e) {
            // Preferences are written later by the JDK anyway.
        }
    }

    public static boolean isColour(String value) {
        return value != null && value.strip().matches("#[0-9A-Fa-f]{6}");
    }
}
