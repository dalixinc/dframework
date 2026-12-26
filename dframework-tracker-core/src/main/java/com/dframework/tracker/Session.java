package com.dframework.tracker;

import java.util.Set;

/**
 * Who is logged in, and what their access template lets them do.
 *
 * @param accessControlId their login's id
 * @param employeeId      their id as a user
 * @param loginName       such as "alex"
 * @param name            their whole name
 * @param template        their access template's name
 * @param flags           what it lets them do
 */
public record Session(int accessControlId, int employeeId, String loginName, String name, String template,
        Set<AccessFlag> flags) {

    public Session {
        flags = Set.copyOf(flags);
    }

    public boolean may(AccessFlag flag) {
        return flags.contains(flag);
    }

    public boolean may(Screen screen) {
        return screen.allowedWith(flags);
    }

    /** Such as "Alex Morgan (alex)", as Tracker Two's status bar showed. */
    public String who() {
        return name + " (" + loginName + ")";
    }
}
