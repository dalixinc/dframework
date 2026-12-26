package com.dframework.tracker.data;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * A line on a time sheet. A call or customer id of 0 means none; kilometres are {@code null} when not given.
 */
public record TimeLine(int id, int employeeId, LocalDate date, LocalTime start, LocalTime finish, String description,
        boolean completed, Integer kmIn, Integer kmOut, int callId, int customerId) {

    /** From start to finish, or nothing if it finishes before it starts. */
    public Duration duration() {
        Duration duration = Duration.between(start, finish);
        return duration.isNegative() ? Duration.ZERO : duration;
    }

    /** The kilometres driven, if both readings are given. */
    public Integer km() {
        return kmIn == null || kmOut == null ? null : kmOut - kmIn;
    }
}
