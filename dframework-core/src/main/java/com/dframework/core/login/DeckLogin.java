package com.dframework.core.login;

import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * An App Deck's choice about the login, in its own details ({@link com.dframework.core.export.OwnProgram}). It's compiled into
 * the App Deck, so an export carries it, and never carries what someone set, or who may come in.
 *
 * <p>It's about running locally: on a person's own computer, answering only that computer. When other computers can connect,
 * there's always a login.
 *
 * @param use       whether there is one, and what happens at first
 * @param ownerOnly whether only the owner can log in, as when the work belongs to one person
 * @param own       levels of the App Deck's own, besides {@link #OWNER} and {@link #USER}
 */
public record DeckLogin(Use use, boolean ownerOnly, List<String> own) {

    /** May add people, turn them off, and reset passwords. */
    public static final String OWNER = "Owner";
    public static final String USER = "User";

    /** What an App Deck does about the login. */
    public enum Use {
        /** It has none. */
        NONE,
        /** It opens without one, until someone turns on "Ask for a login". */
        OFFERED,
        /** It always asks for one, from the first time. */
        ALWAYS,
        /** It always asks, with users and access levels of its own, as Tracker Three does. */
        ITS_OWN
    }

    /** No login at all. */
    public static final DeckLogin NONE = new DeckLogin(Use.NONE, false, List.of());
    /** Off at first, for any number of people. What a new App Deck should have. */
    public static final DeckLogin OFFERED = new DeckLogin(Use.OFFERED, false, List.of());
    /** Off at first, and only for the owner. */
    public static final DeckLogin OFFERED_TO_OWNER = new DeckLogin(Use.OFFERED, true, List.of());
    /** Its own login, always. */
    public static final DeckLogin ITS_OWN = new DeckLogin(Use.ITS_OWN, false, List.of());

    public DeckLogin {
        Objects.requireNonNull(use, "use");
        own = List.copyOf(own);
        if (own.contains(OWNER) || own.contains(USER)) {
            throw new IllegalArgumentException("Every App Deck has " + OWNER + " and " + USER + " already.");
        }
    }

    /** With levels of the App Deck's own. What each may do is up to the App Deck, which asks {@link Who#level}. */
    public DeckLogin withLevels(String... levels) {
        return new DeckLogin(use, ownerOnly, List.of(levels));
    }

    /** Every level someone can be given. */
    public List<String> levels() {
        return ownerOnly ? List.of(OWNER) : Stream.concat(Stream.of(OWNER, USER), own.stream()).toList();
    }

    /** Whether it uses the shared login. */
    public boolean shared() {
        return use == Use.OFFERED || use == Use.ALWAYS;
    }

    /** Whether a new copy asks for a login. */
    public boolean asksAtFirst() {
        return use == Use.ALWAYS || use == Use.ITS_OWN;
    }
}
