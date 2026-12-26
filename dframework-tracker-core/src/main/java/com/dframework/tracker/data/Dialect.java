package com.dframework.tracker.data;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Date;
import java.sql.Time;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/**
 * What differs between databases. Everything else Tracker Three asks of a database is plain SQL with parameters, so a
 * new database needs a connector, a dialect and a schema script, and no screen changes.
 */
public interface Dialect {

    /** Its name, such as "SQLite". */
    String name();

    /** The resource, beside {@link TrackerStore}, holding the statements that create the tables. */
    String schemaResource();

    /** Binds a date and time. */
    default void setDateTime(PreparedStatement statement, int index, LocalDateTime value) throws SQLException {
        statement.setTimestamp(index, value == null ? null : Timestamp.valueOf(value));
    }

    /** Reads a date and time, or {@code null}. */
    default LocalDateTime getDateTime(ResultSet row, String column) throws SQLException {
        Timestamp value = row.getTimestamp(column);
        return value == null ? null : value.toLocalDateTime();
    }

    /** Binds a date. */
    default void setDate(PreparedStatement statement, int index, LocalDate value) throws SQLException {
        statement.setDate(index, value == null ? null : Date.valueOf(value));
    }

    /** Reads a date, or {@code null}. */
    default LocalDate getDate(ResultSet row, String column) throws SQLException {
        Date value = row.getDate(column);
        return value == null ? null : value.toLocalDate();
    }

    /** Binds a time of day. */
    default void setTime(PreparedStatement statement, int index, LocalTime value) throws SQLException {
        statement.setTime(index, value == null ? null : Time.valueOf(value));
    }

    /** Reads a time of day, or {@code null}. */
    default LocalTime getTime(ResultSet row, String column) throws SQLException {
        Time value = row.getTime(column);
        return value == null ? null : value.toLocalTime();
    }
}
