package com.dframework.core.login;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The login's screens, without a user interface: logging in, and the Login window with the setting, the password and the people.
 * It says what's on each one, and does what a button asks. Swing, JavaFX and the browser draw what it says, so all three have the
 * same rules and the same words.
 */
public final class LoginDesk {

    /** What the Login window and its button on the Outlook bar are called. */
    public static final String TITLE = "Login";
    /** Its icon. */
    public static final String ICON = "lock";
    /** What the button that logs out says. */
    public static final String LOG_OUT = "Log out";

    private static final String NAME = "name", PASSWORD = "password", NEW = "new", AGAIN = "again", PERSON = "person",
            LEVEL = "level", FRESH = "fresh", FRESH_AGAIN = "freshAgain", FIRST = "first", FIRST_AGAIN = "firstAgain", ADDED = "added";

    private final Logins logins;
    private final boolean local;
    private final String from;
    private final String notice;
    private Optional<Who> who;

    /** How something is typed. */
    public enum Kind { TEXT, PASSWORD, CHOICE }

    /** A choice, or one of a {@link Field}'s. */
    public record Option(String id, String label) {
    }

    /** Something to type or choose. */
    public record Field(String key, String label, Kind kind, List<Option> options) {

        private static Field text(String key, String label) {
            return new Field(key, label, Kind.TEXT, List.of());
        }

        private static Field password(String key, String label) {
            return new Field(key, label, Kind.PASSWORD, List.of());
        }

        private static Field choice(String key, String label, List<Option> options) {
            return new Field(key, label, Kind.CHOICE, options);
        }
    }

    /** A part of a screen. Enter in one of its fields presses its first button. */
    public record Section(String heading, String text, List<Field> fields, List<Option> buttons) {
    }

    /**
     * @param in whether the App Deck may be used. If not, this is all there is to see
     */
    public record Screen(String title, boolean in, List<Section> sections) {
    }

    /** What came of pressing a button. */
    public enum What { STAY, IN, OUT }

    /** @param bad whether it's a problem */
    public record Said(What what, String message, boolean bad) {
    }

    /**
     * @param local whether only this computer can connect. If not, there's always a login, and it can't be turned off
     * @param from  where this is, such as a computer's address, for the waits after wrong passwords
     * @param who   whoever is logged in, if anyone is
     */
    public LoginDesk(Logins logins, boolean local, String from, Optional<Who> who) {
        this(logins, local, from, who, "");
    }

    /** @param notice what to tell someone before they log in, or nothing */
    public LoginDesk(Logins logins, boolean local, String from, Optional<Who> who, String notice) {
        this.notice = notice;
        this.logins = logins;
        this.local = local;
        this.from = from;
        this.who = who;
    }

    /** Whoever is logged in now. */
    public Optional<Who> who() {
        return who;
    }

    /** Whether nobody may go on without logging in. */
    public boolean needed() throws LoginException {
        return !local || logins.asks();
    }

    /** Whether the App Deck may be used: nobody has to log in, or they have, and still may. It forgets a login that has ended. */
    public boolean in() throws LoginException {
        if (!needed()) {
            who = Optional.empty();
            return true;
        }
        if (who.isPresent()) {
            who = logins.still(who.get());
        }
        return who.isPresent();
    }

    /** What to show now. */
    public Screen screen() throws LoginException {
        String program = logins.program();
        if (!in()) {
            return new Screen("Log in to " + program, false, List.of(!local || logins.hasOwner()
                    ? new Section("", notice, List.of(Field.text(NAME, "User name"), Field.password(PASSWORD, "Password")),
                            List.of(new Option("in", "Log in")))
                    : new Section("", "Choose the owner's user name and password, at least " + Passwords.SHORTEST + " characters.",
                            firstOwner(), List.of(new Option("on", "Set up and log in")))));
        }
        List<Section> sections = new ArrayList<>();
        if (who.isEmpty()) {
            sections.add(logins.hasOwner()
                    ? new Section("Ask for a login", "Off. Anyone who can use this computer can open " + program
                            + ". To turn it on again, log in as the owner.",
                            List.of(Field.text(NAME, "Owner's user name"), Field.password(NEW, "Password")), List.of(new Option("on", "Turn on")))
                    : new Section("Ask for a login", "Off. Anyone who can use this computer can open " + program
                            + ". To turn it on, choose a user name and a password, at least " + Passwords.SHORTEST
                            + " characters. That makes you the owner. A login doesn't encrypt the files on this computer.",
                            firstOwner(), List.of(new Option("on", "Turn on"))));
            return new Screen(TITLE, true, sections);
        }
        Who me = who.get();
        sections.add(new Section("", "Logged in as " + me.label() + ".", List.of(), List.of(new Option("out", LOG_OUT))));
        sections.add(new Section("Change your password", "", List.of(Field.password(PASSWORD, "Password now"),
                Field.password(NEW, "New password"), Field.password(AGAIN, "New password again")),
                List.of(new Option("change", "Change password"))));
        if (me.owner() && !logins.rules().ownerOnly()) {
            people(me, sections);
        }
        boolean mayTurnOff = local && logins.rules().use() == DeckLogin.Use.OFFERED;
        sections.add(new Section("Ask for a login", !local ? "Always on, because other computers can connect."
                : !mayTurnOff ? "Always on, in " + program + "."
                : me.owner() ? "On. If you turn it off, " + program + " opens without a login on this computer. Nothing is lost."
                : "On. Only the owner can turn it off.", List.of(),
                mayTurnOff && me.owner() ? List.of(new Option("off", "Turn off")) : List.of()));
        return new Screen(TITLE, true, sections);
    }

    private static List<Field> firstOwner() {
        return List.of(Field.text(NAME, "Owner's user name"), Field.password(NEW, "Password"), Field.password(AGAIN, "Password again"));
    }

    private void people(Who me, List<Section> sections) throws LoginException {
        List<Option> others = logins.people(me).stream().filter(each -> !each.id().equals(me.id())).map(each ->
                new Option(each.id(), each.name() + " (" + each.level() + (each.on() ? ")" : ", turned off)"))).toList();
        sections.add(new Section("People", others.isEmpty() ? "Nobody else can log in yet." : "Someone who's turned off can't log in. "
                + "Their work is kept.", others.isEmpty() ? List.of() : List.of(Field.choice(PERSON, "Person", others),
                Field.password(FRESH, "New password for them"), Field.password(FRESH_AGAIN, "New password again")),
                others.isEmpty() ? List.of() : List.of(new Option("reset", "Reset password"), new Option("let", "Turn on"),
                        new Option("stop", "Turn off person"))));
        sections.add(new Section("Add someone", "Tell them their password. They can change it here.",
                List.of(Field.text(ADDED, "User name"), Field.choice(LEVEL, "Level", logins.rules().levels().stream()
                                .filter(level -> !level.equals(DeckLogin.OWNER)).map(level -> new Option(level, level)).toList()),
                        Field.password(FIRST, "Their password"), Field.password(FIRST_AGAIN, "Their password again")),
                List.of(new Option("add", "Add"))));
    }

    /**
     * Presses a button.
     *
     * @param typed what's in the fields. It's wiped afterwards
     */
    public Said press(String button, Map<String, char[]> typed) {
        try {
            boolean in = in();
            if (!in && !button.equals("in") && !button.equals("on")) {
                throw new LoginException("Log in first.");
            }
            return switch (button) {
                case "in" -> {
                    who = Optional.of(logins.logIn(from, text(typed, NAME), secret(typed, PASSWORD)));
                    yield new Said(What.IN, "Logged in as " + who.get().label() + ".", false);
                }
                case "on" -> {
                    if (!local) {   // there, the owner's first password is in the settings
                        throw new LoginException("Log in first.");
                    }
                    if (who.isPresent()) {
                        throw new LoginException("It's on already.");
                    }
                    who = Optional.of(logins.turnOn(from, text(typed, NAME), secret(typed, NEW), secret(typed, AGAIN)));
                    yield new Said(What.IN, logins.program() + " asks for a login from now on.", false);
                }
                default -> as(who.orElseThrow(() -> new LoginException("Log in first.")), button, typed);
            };
        } catch (LoginException e) {
            return new Said(What.STAY, e.getMessage(), true);
        } finally {
            typed.values().forEach(each -> Arrays.fill(each, '\0'));
        }
    }

    private Said as(Who me, String button, Map<String, char[]> typed) throws LoginException {
        String message = switch (button) {
            case "out" -> {
                who = Optional.empty();
                yield "";
            }
            case "change" -> {
                who = Optional.of(logins.changePassword(from, me, secret(typed, PASSWORD), secret(typed, NEW), secret(typed, AGAIN)));
                yield "Your password is changed.";
            }
            case "off" -> {
                if (!local) {
                    throw new LoginException("It can't be turned off while other computers can connect.");
                }
                logins.turnOff(me);
                who = Optional.empty();
                yield logins.program() + " opens without a login from now on.";
            }
            case "reset" -> {
                logins.reset(me, text(typed, PERSON), secret(typed, FRESH), secret(typed, FRESH_AGAIN));
                yield "Their password is changed.";
            }
            case "let", "stop" -> {
                logins.let(me, text(typed, PERSON), button.equals("let"));
                yield button.equals("let") ? "They can log in." : "They can't log in any more.";
            }
            case "add" -> {
                logins.add(me, text(typed, ADDED), text(typed, LEVEL), secret(typed, FIRST), secret(typed, FIRST_AGAIN));
                yield text(typed, ADDED).strip() + " can log in.";
            }
            default -> throw new LoginException("There's no such button.");
        };
        return new Said(button.equals("out") ? What.OUT : What.STAY, message, false);
    }

    /** A screen as JSON, for a browser to draw. */
    public Map<String, Object> describe() throws LoginException {
        Screen now = screen();
        Map<String, Object> all = new LinkedHashMap<>();
        all.put("title", now.title());
        all.put("in", now.in());
        all.put("who", who.map(Who::label).orElse(""));
        all.put("place", who.map(Who::place).orElse(""));
        all.put("sections", now.sections().stream().map(section -> Map.of("heading", section.heading(), "text", section.text(),
                "fields", section.fields().stream().map(field -> Map.of("key", field.key(), "label", field.label(),
                        "kind", field.kind().name(), "options", options(field.options()))).toList(),
                "buttons", options(section.buttons()))).toList());
        return all;
    }

    private static List<Map<String, String>> options(List<Option> options) {
        return options.stream().map(each -> Map.of("id", each.id(), "label", each.label())).toList();
    }

    private static char[] secret(Map<String, char[]> typed, String key) {
        return typed.getOrDefault(key, new char[0]);
    }

    private static String text(Map<String, char[]> typed, String key) {
        return new String(secret(typed, key));
    }
}
