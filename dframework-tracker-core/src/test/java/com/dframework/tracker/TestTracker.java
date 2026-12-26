package com.dframework.tracker;

import com.dframework.tracker.data.LoginResult;
import com.dframework.tracker.data.SqliteConnector;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.prefs.Preferences;

/** A Tracker Three on a new sample database in a test's folder, at a fixed time, with its own preferences. */
final class TestTracker {

    static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-26T12:00:00Z"), ZoneOffset.UTC);
    static final char[] PASSWORD = "correct horse".toCharArray();

    private TestTracker() {
    }

    static Tracker open(Path folder) throws Exception {
        Preferences node = Preferences.userRoot().node("com/dframework/trackerthree-test/" + folder.getFileName());
        node.removeNode();
        node = Preferences.userRoot().node("com/dframework/trackerthree-test/" + folder.getFileName());
        TrackerSettings settings = new TrackerSettings(node);
        settings.setDatabaseLocation(folder.resolve("tracker.db"));
        return Tracker.open(new SqliteConnector(folder.resolve("tracker.db")), settings, CLOCK);
    }

    /** Logs in as a sample user, giving them a password first. */
    static Session login(Tracker tracker, String name) throws Exception {
        LoginResult first = tracker.store().login(name, new char[0]);
        if (first instanceof LoginResult.NeedsPassword needs) {
            tracker.store().setPassword(needs.accessControlId(), PASSWORD);
        }
        LoginResult result = tracker.store().login(name, PASSWORD);
        if (!(result instanceof LoginResult.In in)) {
            throw new AssertionError(name + " couldn't log in: " + result);
        }
        tracker.logIn(in.session());
        return in.session();
    }
}
