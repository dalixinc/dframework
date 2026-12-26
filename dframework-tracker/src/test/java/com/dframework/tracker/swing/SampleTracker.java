package com.dframework.tracker.swing;

import com.dframework.tracker.Session;
import com.dframework.tracker.Tracker;
import com.dframework.tracker.TrackerSettings;
import com.dframework.tracker.data.LoginResult;
import com.dframework.tracker.data.SqliteConnector;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.prefs.Preferences;

/** A Tracker Three on a new sample database in a test's folder, at a fixed time, shared as the Cartridges' one. */
final class SampleTracker {

    static final Clock CLOCK = Clock.fixed(Instant.parse("2026-12-26T12:00:00Z"), ZoneOffset.UTC);
    private static final char[] PASSWORD = "correct horse".toCharArray();

    private SampleTracker() {
    }

    static Tracker open(Path folder) throws Exception {
        String node = "com/dframework/trackerthree-test/swing-" + folder.getFileName();
        Preferences.userRoot().node(node).removeNode();
        TrackerSettings settings = new TrackerSettings(Preferences.userRoot().node(node));
        settings.setDatabaseLocation(folder.resolve("tracker.db"));
        Tracker tracker = Tracker.open(new SqliteConnector(folder.resolve("tracker.db")), settings, CLOCK);
        Tracker.share(tracker);
        return tracker;
    }

    static void forget(Path folder) throws Exception {
        Preferences.userRoot().node("com/dframework/trackerthree-test/swing-" + folder.getFileName()).removeNode();
    }

    static Session login(Tracker tracker, String name) throws Exception {
        if (tracker.store().login(name, new char[0]) instanceof LoginResult.NeedsPassword needs) {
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
