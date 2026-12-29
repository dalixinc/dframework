package com.dframework.core.login;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

/** Makes a place wait after too many wrong passwords from it, longer each time, so that nobody can go on guessing. */
public final class Waits {

    /** Wrong ones allowed from one place before it has to wait. */
    public static final int TRIES = 5;
    /** The longest wait. */
    public static final Duration LONGEST = Duration.ofMinutes(15);
    /** After this long without a wrong one, a place starts again. */
    private static final Duration FORGOTTEN = Duration.ofDays(1);

    private final Clock clock;
    private final Map<String, Tries> tries = new HashMap<>();

    private record Tries(int wrong, Instant last, Instant waitUntil) {
    }

    public Waits(Clock clock) {
        this.clock = clock;
    }

    /** Why this place, such as a computer's address, must wait before it tries again, if it must. */
    public synchronized Optional<String> waiting(String from) {
        Tries seen = tries.get(from);
        Instant now = clock.instant();
        if (seen == null || !now.isBefore(seen.waitUntil())) {
            return Optional.empty();
        }
        long seconds = Math.max(1, Duration.between(now, seen.waitUntil()).toSeconds());
        return Optional.of("Too many wrong logins from here. Try again in " + seconds + " seconds.");
    }

    /** Counts a wrong one. */
    public synchronized void wrong(String from) {
        Instant now = clock.instant();
        tries.values().removeIf(each -> each.last().plus(FORGOTTEN).isBefore(now));
        Tries seen = tries.get(from);
        int wrong = seen == null ? 1 : seen.wrong() + 1;
        long seconds = wrong < TRIES ? 0 : Math.min(LONGEST.toSeconds(), 30L << Math.min(5, wrong - TRIES));
        tries.put(from, new Tries(wrong, now, now.plusSeconds(seconds)));
    }

    /** Someone came in from here, so it starts again. */
    public synchronized void right(String from) {
        tries.remove(from);
    }
}
