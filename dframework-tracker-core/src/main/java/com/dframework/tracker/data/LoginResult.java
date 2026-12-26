package com.dframework.tracker.data;

import com.dframework.tracker.Session;

/** What came of trying to log in. */
public sealed interface LoginResult {

    /** In. */
    record In(Session session) implements LoginResult {
    }

    /** The login has no password yet, so one must be chosen first. */
    record NeedsPassword(int accessControlId, String loginName) implements LoginResult {
    }

    /** Not in, and why, without saying whether the name or the password was wrong. */
    record Refused(String reason) implements LoginResult {
    }
}
