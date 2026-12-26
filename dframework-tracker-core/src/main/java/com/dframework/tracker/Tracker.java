package com.dframework.tracker;

import com.dframework.tracker.data.SampleData;
import com.dframework.tracker.data.SqliteConnector;
import com.dframework.tracker.data.TrackerConnector;
import com.dframework.tracker.data.TrackerStore;
import java.sql.SQLException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Tracker Three while it runs: its settings, its database, and who is logged in. Every Cartridge shares the one
 * {@link #get() for this application}, so logging in once logs in all of them.
 */
public final class Tracker {

    private static Tracker shared;

    private final TrackerSettings settings;
    private final TrackerStore store;
    private final Clock clock;
    private final List<Runnable> sessionListeners = new CopyOnWriteArrayList<>();
    private volatile Session session;

    private Tracker(TrackerSettings settings, TrackerStore store, Clock clock) {
        this.settings = settings;
        this.store = store;
        this.clock = clock;
    }

    /**
     * Opens Tracker Three's database where the settings say, creating it, with the sample data, if it isn't there.
     */
    public static Tracker open(TrackerSettings settings, Clock clock) throws SQLException {
        if (!TrackerSettings.SQLITE.equals(settings.databaseType())) {
            throw new SQLException("Tracker Three can't use " + settings.databaseType() + " databases yet, only SQLite.");
        }
        return open(new SqliteConnector(settings.databaseLocation()), settings, clock);
    }

    /** Opens the database behind this connector, creating it, with the sample data, if it's new. */
    public static Tracker open(TrackerConnector connector, TrackerSettings settings, Clock clock) throws SQLException {
        TrackerStore store = new TrackerStore(connector);
        if (connector.isNew()) {
            store.create();
            SampleData.fill(store, clock);
        }
        return new Tracker(settings, store, clock);
    }

    /** The one this application shares, opened the first time it's asked for. */
    public static synchronized Tracker get() throws SQLException {
        if (shared == null) {
            shared = open(TrackerSettings.forThisUser(), Clock.systemDefaultZone());
        }
        return shared;
    }

    /** The shared one, if it's open. */
    public static synchronized Optional<Tracker> ifOpen() {
        return Optional.ofNullable(shared);
    }

    /** Makes this the shared one, for the application and the tests. */
    public static synchronized void share(Tracker tracker) {
        shared = tracker;
    }

    public TrackerSettings settings() {
        return settings;
    }

    public TrackerStore store() {
        return store;
    }

    public Clock clock() {
        return clock;
    }

    public LocalDateTime now() {
        return LocalDateTime.now(clock).withNano(0);
    }

    public Optional<Session> session() {
        return Optional.ofNullable(session);
    }

    /** Logs someone in, remembers them as the last user, and tells every Cartridge. */
    public void logIn(Session newSession) {
        session = Objects.requireNonNull(newSession);
        settings.setLastUser(newSession.loginName());
        sessionListeners.forEach(Runnable::run);
    }

    /** Remembers when Tracker Three was closed, as Tracker Two's {@code LastAccess\Time} did. */
    public void closing() {
        settings.setLastAccess(now());
        settings.flush();
    }

    /** Runs when someone logs in. */
    public void onSessionChange(Runnable listener) {
        sessionListeners.add(listener);
    }

    public void removeSessionListener(Runnable listener) {
        sessionListeners.remove(listener);
    }
}
