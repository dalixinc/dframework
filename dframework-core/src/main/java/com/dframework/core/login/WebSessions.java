package com.dframework.core.login;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The browsers a web version knows, each by a random 256-bit token in a cookie that no page's script can read and that no other
 * site's page can send. They're kept in memory only, so starting the server again ends them all.
 *
 * @param <T> what's kept for each browser
 */
public final class WebSessions<T> {

    /** A browser left this long is forgotten, and logs in again. */
    public static final Duration IDLE = Duration.ofHours(12);
    /** The most browsers kept at once. Past this, the one left longest is forgotten. */
    public static final int MOST = 1000;

    private static final SecureRandom RANDOM = new SecureRandom();

    private final String cookie;
    private final Clock clock;
    private final Map<String, Kept<T>> kept = new HashMap<>();

    private record Kept<T>(T what, Instant used) {
    }

    /** @param cookie the cookie's name. Every port of a computer shares its cookies, so each App Deck needs its own */
    public WebSessions(String cookie, Clock clock) {
        this.cookie = cookie;
        this.clock = clock;
    }

    /** What's kept for the browser that sent these Cookie headers, if it's known. */
    public synchronized Optional<T> find(List<String> cookies) {
        Instant now = clock.instant();
        kept.values().removeIf(each -> each.used().plus(IDLE).isBefore(now));
        return token(cookies).filter(kept::containsKey).map(token -> {
            T what = kept.get(token).what();
            kept.put(token, new Kept<>(what, now));
            return what;
        });
    }

    /**
     * Keeps this for a browser under a new token, and gives back the Set-Cookie header for it. A token the browser had is
     * forgotten, so one that someone saw before the login is no use after it.
     */
    public synchronized String keep(List<String> cookies, T what, boolean https) {
        forget(cookies);
        kept.values().removeIf(each -> each.what() == what);
        if (kept.size() >= MOST) {
            kept.entrySet().stream().min(Comparator.comparing(each -> each.getValue().used())).map(Map.Entry::getKey)
                    .ifPresent(kept::remove);
        }
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        kept.put(token, new Kept<>(what, clock.instant()));
        return cookie + "=" + token + "; Path=/; HttpOnly; SameSite=Strict" + (https ? "; Secure" : "");
    }

    /** Forgets this browser. */
    public synchronized void forget(List<String> cookies) {
        token(cookies).ifPresent(kept::remove);
    }

    public synchronized int count() {
        return kept.size();
    }

    private Optional<String> token(List<String> cookies) {
        for (String header : cookies) {
            for (String part : header.split(";")) {
                String[] pair = part.strip().split("=", 2);
                if (pair.length == 2 && pair[0].equals(cookie)) {
                    return Optional.of(pair[1]);
                }
            }
        }
        return Optional.empty();
    }
}
