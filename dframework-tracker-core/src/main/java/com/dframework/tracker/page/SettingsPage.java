package com.dframework.tracker.page;

import com.dframework.tracker.Tracker;
import com.dframework.tracker.TrackerSettings;
import com.dframework.tracker.TrackerSettings.Colour;
import com.dframework.tracker.data.GlobalSetting;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Edit Registry, as Tracker Two's {@code frmRegistrySet} was: this computer's settings, now kept with Java
 * Preferences rather than in the registry, and the settings for everyone, kept in the database.
 */
public final class SettingsPage extends Page {

    public static final String TYPE = "database.type", LOCATION = "database.location", LAST_TIME = "last.time",
            LAST_USER = "last.user";

    public SettingsPage(Tracker tracker) {
        super(tracker);
    }

    @Override
    public String title() {
        return "Tracker Three Setup";
    }

    @Override
    public String intro() {
        return "This computer's settings are kept with Java Preferences. A new database location is used the next time "
                + "Tracker Three starts.";
    }

    @Override
    public List<Section> sections() {
        List<Field> colours = new ArrayList<>();
        for (Colour colour : Colour.values()) {
            colours.add(Field.text(colourKey(colour), colour.label()).hint("such as " + colour.byDefault()));
        }
        List<Field> everyone = new ArrayList<>();
        for (GlobalSetting setting : GlobalSetting.values()) {
            everyone.add(Field.check(globalKey(setting), setting.description()));
        }
        return List.of(Section.twoColumns("Database", Field.shown(TYPE, "Type"), Field.text(LOCATION, "File")),
                new Section("My Calls colours", 2, colours),
                Section.twoColumns("Last access", Field.shown(LAST_TIME, "Last closed"), Field.shown(LAST_USER, "Last user")),
                new Section("For everyone", 1, everyone));
    }

    @Override
    public List<Action> actions() {
        return List.of(Action.primary("save", "Save", v -> save()),
                Action.normal("defaults", "Usual colours", v -> defaults()),
                Action.normal("reload", "Read again", v -> {
                    opened();
                    return Outcome.NOTHING;
                }));
    }

    @Override
    public Set<String> locked() {
        return Set.of(TYPE, LAST_TIME, LAST_USER);
    }

    @Override
    public void opened() throws SQLException {
        TrackerSettings settings = tracker.settings();
        values.put(TYPE, settings.databaseType()).put(LOCATION, settings.databaseLocation().toString())
                .put(LAST_TIME, settings.lastAccess()).put(LAST_USER, settings.lastUser());
        for (Colour colour : Colour.values()) {
            values.put(colourKey(colour), settings.colour(colour));
        }
        for (GlobalSetting setting : GlobalSetting.values()) {
            values.put(globalKey(setting), store.globalFlag(setting));
        }
    }

    private Outcome save() throws SQLException {
        for (Colour colour : Colour.values()) {
            if (!TrackerSettings.isColour(values.text(colourKey(colour)))) {
                return Outcome.problem(colour.label() + " needs a colour such as " + colour.byDefault() + ".");
            }
        }
        String location = values.text(LOCATION);
        if (location.isEmpty() || !location.toLowerCase(java.util.Locale.ROOT).endsWith(".db")) {
            return Outcome.problem("The database file needs a name ending in .db.");
        }
        TrackerSettings settings = tracker.settings();
        Path oldLocation = settings.databaseLocation();
        settings.setDatabaseLocation(Path.of(location));
        for (Colour colour : Colour.values()) {
            settings.setColour(colour, values.text(colourKey(colour)));
        }
        for (GlobalSetting setting : GlobalSetting.values()) {
            store.setGlobal(setting, values.yes(globalKey(setting)) ? "1" : "0");
        }
        settings.flush();
        return Outcome.done(oldLocation.equals(settings.databaseLocation()) ? "Saved."
                : "Saved. Tracker Three uses the new database the next time it starts.");
    }

    private Outcome defaults() {
        for (Colour colour : Colour.values()) {
            values.put(colourKey(colour), colour.byDefault());
        }
        return Outcome.info("The usual colours are back. Press Save to keep them.");
    }

    private static String colourKey(Colour colour) {
        return "colour." + colour.key();
    }

    private static String globalKey(GlobalSetting setting) {
        return "global." + setting.key();
    }
}
