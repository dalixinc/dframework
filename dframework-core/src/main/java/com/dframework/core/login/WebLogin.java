package com.dframework.core.login;

import java.time.Clock;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;

/**
 * The login of an App Deck's web version, for its server to ask about every request. It knows nothing of the server itself:
 * a {@link Caller} is what it needs from a request, and a {@link Reply} is what to send back.
 */
public final class WebLogin {

    /** Who can connect. */
    public enum Reach {
        /** Only this computer. The App Deck's setting says whether there's a login. */
        LOCAL,
        /** Other computers. There's always a login. */
        NETWORK,
        /** Other computers, through a web server on this one, which has the HTTPS. There's always a login. */
        PROXY;

        /** Whether other computers can connect, so that there's always a login. */
        public boolean others() {
            return this != LOCAL;
        }

        /** Whether the server listens on this computer's own address only. */
        public boolean listensHere() {
            return this != NETWORK;
        }

        /** The reach that this option asks for, if it's one of them. */
        public static Optional<Reach> option(String argument) {
            return switch (argument) {
                case "--network" -> Optional.of(NETWORK);
                case "--proxy" -> Optional.of(PROXY);
                default -> Optional.empty();
            };
        }
    }

    private static final Pattern HERE = Pattern.compile("(?i)(localhost|127\\.0\\.0\\.1|\\[::1])(:\\d+)?");

    private final Logins logins;
    private final Reach reach;
    private final WebSessions<Who> sessions;

    /**
     * What's needed from a request.
     *
     * @param header  gives a header's first value, or {@code null}
     * @param cookies the Cookie headers
     * @param address the address it's from
     */
    public record Caller(UnaryOperator<String> header, List<String> cookies, String address) {

        /**
         * Whether it's from this computer's own browser, as far as can be told: it asks for this computer by name, which
         * another site's page can't do by pointing its own name here, and no web server says it passed it on.
         */
        public boolean here() {
            String host = header.apply("Host");
            return host != null && HERE.matcher(host).matches() && header.apply("Forwarded") == null
                    && header.apply("X-Forwarded-For") == null && header.apply("X-Forwarded-Host") == null;
        }

        /** Whether it came over HTTPS, to a web server that passed it on. */
        public boolean https() {
            return "https".equalsIgnoreCase(header.apply("X-Forwarded-Proto"));
        }

        /** Where it's from, for the waits after wrong passwords. Only a proxy of our own is believed about it. */
        public String from(Reach reach) {
            String passedOn = header.apply("X-Forwarded-For");
            return reach == Reach.PROXY && passedOn != null ? passedOn.substring(passedOn.lastIndexOf(',') + 1).strip() : address;
        }
    }

    /** @param cookie a Set-Cookie header to send too, if it isn't empty */
    public record Reply(Map<String, Object> json, String cookie) {
    }

    /**
     * Before the server starts.
     *
     * @throws LoginException if other computers can connect and there's no owner, nor one in the settings
     */
    public WebLogin(Logins logins, Reach reach, OwnerSetting setting, String cookie, Clock clock) throws LoginException {
        this.logins = logins;
        this.reach = reach;
        this.sessions = new WebSessions<>(cookie, clock);
        if (reach.others()) {
            logins.readyForOthers(setting);
        }
    }

    /** Why this server won't answer them at all, if it won't. */
    public Optional<String> refusal(Caller caller) {
        return reach.others() || caller.here() ? Optional.empty()
                : Optional.of(logins.program() + " answers only this computer, at localhost.");
    }

    /** Whether nobody may go on without logging in. */
    public boolean needed() throws LoginException {
        return reach.others() || logins.asks();
    }

    /**
     * Lets them in, for one request.
     *
     * @return who they are, or nobody if there's no login
     * @throws LoginException if they have to log in first
     */
    public Optional<Who> enter(Caller caller) throws LoginException {
        LoginDesk desk = desk(caller);
        if (!desk.in()) {
            throw new LoginException("Log in first.");
        }
        return desk.who();
    }

    /** The login, or the Login window: see {@link LoginDesk#describe}. */
    public Reply screen(Caller caller) throws LoginException {
        return new Reply(desk(caller).describe(), "");
    }

    /** Presses a button there: {@code {"button": "in", "typed": {"name": "..."}}}. The answer has what to show now, too. */
    public Reply press(Caller caller, Map<?, ?> asked) throws LoginException {
        LoginDesk desk = desk(caller);
        Map<String, char[]> typed = new HashMap<>();
        if (asked.get("typed") instanceof Map<?, ?> fields) {
            fields.forEach((key, value) -> typed.put(String.valueOf(key), String.valueOf(value).toCharArray()));
        }
        Optional<Who> before = desk.who();
        LoginDesk.Said said = desk.press(String.valueOf(asked.get("button")), typed);
        String cookie = "";
        if (desk.who().isEmpty()) {
            sessions.forget(caller.cookies());
        } else if (!desk.who().equals(before)) {
            cookie = sessions.keep(caller.cookies(), desk.who().get(), caller.https());
        }
        Map<String, Object> json = desk.describe();
        json.put("what", said.what().name());
        json.put("message", said.message());
        json.put("bad", said.bad());
        return new Reply(json, cookie);
    }

    private LoginDesk desk(Caller caller) {
        return new LoginDesk(logins, !reach.others(), caller.from(reach), sessions.find(caller.cookies()));
    }
}
