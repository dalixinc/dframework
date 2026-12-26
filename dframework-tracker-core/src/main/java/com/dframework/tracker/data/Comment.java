package com.dframework.tracker.data;

import java.time.LocalDateTime;

/** A comment on a call. */
public record Comment(int id, int callId, LocalDateTime time, int addedById, String addedBy, String details) {
}
