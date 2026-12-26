package com.dframework.tracker.data;

import java.time.LocalDateTime;

/**
 * Which calls to list, as My Calls and the call reports choose them. A 0 id or a {@code null} time means "any".
 *
 * @param ownedBy  whether {@code personId} is the calls' owner, or else who logged them
 * @param personId whose calls
 * @param openOnly leave out closed calls
 * @param from     logged at or after
 * @param to       logged before
 */
public record CallFilter(boolean ownedBy, int personId, boolean openOnly, LocalDateTime from, LocalDateTime to,
        int statusId, int priorityId, int customerId, int categoryId) {

    /** Every call. */
    public static final CallFilter ALL = new CallFilter(true, 0, false, null, null, 0, 0, 0, 0);

    public CallFilter withCustomer(int id) {
        return new CallFilter(ownedBy, personId, openOnly, from, to, statusId, priorityId, id, categoryId);
    }
}
