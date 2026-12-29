package com.dframework.core.login;

import java.util.Objects;

/**
 * Someone who has logged in to an App Deck.
 *
 * @param id    theirs for good, to keep their work under
 * @param name  what they log in as
 * @param level {@link DeckLogin#OWNER}, {@link DeckLogin#USER}, or one of the App Deck's own
 * @param stamp changes when their password does, or when they're turned off, which ends their other logins
 */
public record Who(String id, String name, String level, String stamp) {

    public Who {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(level, "level");
        Objects.requireNonNull(stamp, "stamp");
    }

    /** Whether they may add people, turn them off, and reset passwords. */
    public boolean owner() {
        return level.equals(DeckLogin.OWNER);
    }

    /** Whose things are whose: the owner's are the ones there were before there was a login, so theirs is empty. */
    public String place() {
        return owner() ? "" : id;
    }

    /** Such as "Dale (Owner)". */
    public String label() {
        return name + " (" + level + ")";
    }
}
