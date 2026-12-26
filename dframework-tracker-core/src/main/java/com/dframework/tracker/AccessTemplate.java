package com.dframework.tracker;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

/**
 * The access templates in Tracker Two's data, with the flags its {@code AccessItem} table gives each. A new database
 * starts with these; after that, the database is what counts.
 *
 * <p>Every template that has the other call reports also has {@link AccessFlag#INDIVIDUAL_CALL_REPORT}, which the old
 * data didn't have. A Peon has no flags, so can't log in.
 */
public enum AccessTemplate {
    SUPER_USER(1, "Super User", IntStream.rangeClosed(1, 25).toArray()),
    ADMINISTRATOR(2, "Administrator", 1, 3, 4, 5, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20, 21, 22, 23, 24, 25),
    TEAM_LEADER(3, "Team Leader", 1, 4, 5, 8, 9, 10, 12, 14, 15, 16, 17, 19, 20, 21, 22, 24, 25),
    WORKER(4, "Worker", 1, 8, 9, 12, 14, 15, 16, 17, 20, 21, 24, 25),
    PEON(5, "Peon");

    private final int id;
    private final String description;
    private final Set<AccessFlag> flags;

    AccessTemplate(int id, String description, int... flagIds) {
        this.id = id;
        this.description = description;
        EnumSet<AccessFlag> set = EnumSet.noneOf(AccessFlag.class);
        for (int flagId : flagIds) {
            set.add(AccessFlag.byId(flagId).orElseThrow());
        }
        this.flags = Set.copyOf(set);
    }

    public int id() {
        return id;
    }

    public String description() {
        return description;
    }

    public Set<AccessFlag> flags() {
        return flags;
    }

    public static Optional<AccessTemplate> byId(int id) {
        return Arrays.stream(values()).filter(template -> template.id == id).findFirst();
    }

    /** Such as "1, 3, 4" for the map and the tests. */
    public String flagIds() {
        return flags.stream().map(AccessFlag::id).sorted().map(String::valueOf).collect(Collectors.joining(", "));
    }
}
