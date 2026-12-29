package com.dframework.core.login;

import java.nio.file.Path;
import java.util.Optional;

/** Who is using the App Deck in this program's window. A web version has many people at once, so it's told with each request. */
public final class LoginNow {

    private static final String PEOPLE = "people";

    private static volatile Who who;

    private LoginNow() {
    }

    /** Whoever logged in, or nobody if there's no login. */
    public static Optional<Who> who() {
        return Optional.ofNullable(who);
    }

    public static void set(Who now) {
        who = now;
    }

    /** Where, in the App Deck's folder, this person's own things go. */
    public static Path folder(Path deck) {
        return folder(deck, who());
    }

    /** The owner's things are where they are without a login, so turning it on or off leaves them in place. */
    public static Path folder(Path deck, Optional<Who> who) {
        return who.map(Who::place).filter(place -> !place.isEmpty()).map(place -> deck.resolve(PEOPLE).resolve(place)).orElse(deck);
    }

    /** Whether a file is in someone else's folder in the App Deck's, so that whoever is logged in mustn't open it. */
    public static boolean someoneElses(Path deck, Path file) {
        Path people = deck.resolve(PEOPLE).toAbsolutePath().normalize();
        Path whole = file.toAbsolutePath().normalize();
        Who me = who;
        return me != null && whole.startsWith(people) && (me.owner() || !whole.startsWith(people.resolve(me.place())));
    }
}
