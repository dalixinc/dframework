package com.dframework.tracker.data;

import java.time.LocalDateTime;

/**
 * A call, Tracker Two's {@code Reference}. Its id is its reference number, and 0 when it's new. A contact id of 0
 * means none.
 */
public record Call(int id, LocalDateTime logged, LocalDateTime due, int loggedById, int ownerId, int categoryId,
        int customerId, int contactId, int priorityId, int statusId, String description, boolean checked) {

    public boolean hasDue() {
        return due != null;
    }
}
