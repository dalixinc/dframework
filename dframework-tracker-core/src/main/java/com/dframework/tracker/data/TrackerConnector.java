package com.dframework.tracker.data;

import java.sql.Connection;
import java.sql.SQLException;

/**
 * The one way into Tracker Three's database, as {@code modConnector.bas} was for Tracker Two. Screens never see a
 * connector: they ask {@link TrackerStore}, which asks this.
 */
public interface TrackerConnector {

    /** A new connection. The caller closes it. */
    Connection connect() throws SQLException;

    /** What differs about this database. */
    Dialect dialect();

    /** Where the data is, to show on the title bar, such as "tracker-three.db". */
    String describe();

    /** Whether the database has no tables yet, so it should be created. */
    boolean isNew() throws SQLException;
}
