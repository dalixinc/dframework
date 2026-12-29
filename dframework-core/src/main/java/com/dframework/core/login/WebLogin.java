package com.dframework.core.login;

import com.dframework.core.host.Hosting;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.time.Clock;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.UnaryOperator;
import java.util.regex.Matcher;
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
        PROXY,
        /** Anyone, on a cloud host: see {@link Hosting}. There's always a login. */
        HOSTED;

        /** Whether other computers can connect, so that there's always a login. */
        public boolean others() {
            return this != LOCAL;
        }

        /** Whether the server listens on this computer's own address only. */
        public boolean listensHere() {
            return this == LOCAL || this == PROXY;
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

    private static final Pattern FOUR = Pattern.compile("(\\d{1,3}(?:\\.\\d{1,3}){3})(?::\\d+)?");
    private static final Pattern HERE = Pattern.compile("(?i)(localhost|127\\.0\\.0\\.1|\\[::1])(:\\d+)?");

    private final Logins logins;
    private final Reach reach;
    private final Optional<Hosting> hosting;
    private final WebSessions<Who> sessions;

    /**
     * What's needed from a request.
     *
     * @param header  gives a header's value, with commas between if there are several, or {@code null}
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

        /**
         * Whether its cookie must go over HTTPS only. In hosted mode it always must, except on the computer that someone is
         * trying it out on, which has no HTTPS.
         */
        public boolean secure(Optional<Hosting> hosting) {
            String host = header.apply("Host");
            return https() || hosting.isPresent() && (host == null || !HERE.matcher(host).matches());
        }

        /**
         * Where it's from, for the waits after wrong passwords. Only a proxy of our own is believed about it, and only about
         * the last address there, which is the one the proxy saw. A visitor can send any others.
         */
        public String from(Reach reach, Optional<Hosting> hosting) {
            String named = hosting.map(Hosting::visitorHeader).orElse("X-Forwarded-For");
            String passedOn = reach == Reach.PROXY || reach == Reach.HOSTED ? header.apply(named) : null;
            return passedOn == null ? address : network(passedOn.substring(passedOn.lastIndexOf(',') + 1).strip()).orElse(address);
        }

        /** An address without a port. An IPv6 one is its first half, as one visitor has all of the rest to choose from. */
        private static Optional<String> network(String address) {
            Matcher four = FOUR.matcher(address);
            if (four.matches()) {
                return Optional.of(four.group(1));
            }
            String six = address.startsWith("[") ? address.replaceFirst("^\\[(.*)](:\\d+)?$", "$1") : address;
            if (!six.contains(":") || !six.matches("[0-9A-Fa-f:.]+")) {
                return Optional.empty();
            }
            try {
                byte[] bytes = InetAddress.getByName(six).getAddress();   // it's an address already, so nothing is looked up
                return Optional.of(bytes.length == 4 ? InetAddress.getByAddress(bytes).getHostAddress()
                        : HexFormat.of().formatHex(bytes, 0, 8) + "::/64");
            } catch (UnknownHostException e) {
                return Optional.empty();
            }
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
        this(logins, reach, Optional.empty(), setting, cookie, clock);
    }

    /** In hosted mode, with its settings. */
    public WebLogin(Logins logins, Hosting hosting, String cookie, Clock clock) throws LoginException {
        this(logins, Reach.HOSTED, Optional.of(hosting), hosting.owner(), cookie, clock);
    }

    private WebLogin(Logins logins, Reach reach, Optional<Hosting> hosting, OwnerSetting setting, String cookie, Clock clock)
            throws LoginException {
        this.logins = logins;
        this.reach = reach;
        this.hosting = hosting;
        this.sessions = new WebSessions<>(cookie, clock, hosting.map(Hosting::idle).orElse(WebSessions.IDLE), who -> true);
        if (reach.others()) {
            logins.readyForOthers(setting);
        }
    }

    /** Hosted mode's settings, if it's on. */
    public Optional<Hosting> hosting() {
        return hosting;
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
        return enter(caller, true);
    }

    /** @param used whether someone did something, rather than their page saying by itself that it's still open */
    public Optional<Who> enter(Caller caller, boolean used) throws LoginException {
        LoginDesk desk = desk(caller, used);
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
        if (before.isEmpty() && desk.who().filter(who -> !who.owner()).isPresent()
                && hosting.filter(host -> sessions.countLoggedIn() >= host.people()).isPresent()) {
            desk = desk(caller);
            said = new LoginDesk.Said(LoginDesk.What.STAY, hosting.get().tooManyPeople(), true);
        }
        String cookie = "";
        if (desk.who().isEmpty()) {
            sessions.forget(caller.cookies());
        } else if (!desk.who().equals(before)) {
            cookie = sessions.keep(caller.cookies(), desk.who().get(), caller.secure(hosting));
        }
        Map<String, Object> json = desk.describe();
        json.put("what", said.what().name());
        json.put("message", said.message());
        json.put("bad", said.bad());
        return new Reply(json, cookie);
    }

    private LoginDesk desk(Caller caller) {
        return desk(caller, true);
    }

    private LoginDesk desk(Caller caller, boolean used) {
        return new LoginDesk(logins, !reach.others(), caller.from(reach, hosting), sessions.find(caller.cookies(), used),
                hosting.map(Hosting::notice).orElse(""));
    }
}
