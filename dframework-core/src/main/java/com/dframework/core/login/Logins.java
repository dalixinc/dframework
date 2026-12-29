package com.dframework.core.login;

import com.dframework.core.export.OwnProgram;
import com.dframework.core.json.Json;
import com.dframework.core.json.JsonException;
import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.FileLock;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Clock;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Who may log in to one App Deck, and whether it asks. They're in {@value #FILE}, in the App Deck's folder in the home folder,
 * with only a hash of each password. The Swing, JavaFX and web versions all read it each time, so all three follow the setting,
 * and someone turned off is out at once.
 *
 * <p>If the file is there but can't be read, nobody comes in: it never counts as having no login.
 */
public final class Logins {

    public static final String FILE = "login.json";
    /** The longest name someone can have. */
    public static final int MOST_NAME = 60;

    /** Two in one program would trip over the file's lock, which is for other programs. */
    private static final Object IN_THIS_PROGRAM = new Object();
    private static final String REFUSED = "That user name and password don't match.";

    private final String program;
    private final DeckLogin rules;
    private final Path file;
    private final Waits waits;

    /** Someone who may log in, as the owner sees them. */
    public record Person(String id, String name, String level, boolean on) {
    }

    private record Known(Person person, String hash, String stamp) {

        private Who who() {
            return new Who(person.id(), person.name(), person.level(), stamp);
        }

        private Known with(String newHash, boolean on) {
            return new Known(new Person(person.id(), person.name(), person.level(), on), newHash, UUID.randomUUID().toString());
        }
    }

    private record Kept(boolean asks, List<Known> people) {

        private Optional<Known> owner() {
            return people.stream().filter(each -> each.who().owner()).findFirst();
        }

        private Optional<Known> named(String name) {
            return people.stream().filter(each -> each.person().name().equalsIgnoreCase(name.strip())).findFirst();
        }

        private Optional<Known> id(String id) {
            return people.stream().filter(each -> each.person().id().equals(id)).findFirst();
        }

        private Kept with(Known changed) {
            List<Known> now = new ArrayList<>(people);
            now.replaceAll(each -> each.person().id().equals(changed.person().id()) ? changed : each);
            if (id(changed.person().id()).isEmpty()) {
                now.add(changed);
            }
            return new Kept(asks, List.copyOf(now));
        }
    }

    /** Something that changes what's kept, and what it gives back. */
    @FunctionalInterface
    private interface Change {
        Kept make(Kept now) throws LoginException;
    }

    /**
     * @param program its name, for what's said
     * @param folder  the App Deck's folder
     */
    public Logins(String program, DeckLogin rules, Path folder, Clock clock) {
        if (!rules.shared()) {
            throw new IllegalArgumentException(program + " doesn't use the shared login.");
        }
        this.program = program;
        this.rules = rules;
        this.file = folder.resolve(FILE);
        this.waits = new Waits(clock);
    }

    /** This App Deck's, for the person using this computer. */
    public static Logins of(OwnProgram program) {
        return of(program, Path.of(System.getProperty("user.home"), ".dframework", program.id()));
    }

    /** An App Deck's, kept in this folder instead. */
    public static Logins of(OwnProgram program, Path folder) {
        return new Logins(program.name(), program.login(), folder, Clock.systemUTC());
    }

    public String program() {
        return program;
    }

    public DeckLogin rules() {
        return rules;
    }

    /** Whether it asks for a login when it runs locally. */
    public boolean asks() throws LoginException {
        return read().asks();
    }

    public boolean hasOwner() throws LoginException {
        return read().owner().isPresent();
    }

    /** Them as they are now, if the login they have is still good. */
    public Optional<Who> still(Who who) throws LoginException {
        return read().id(who.id()).filter(known -> known.person().on() && allowed(known) && known.stamp().equals(who.stamp()))
                .map(Known::who);
    }

    /**
     * Logs in.
     *
     * @param from where it's from, such as a computer's address. After several wrong ones, it has to wait
     */
    public Who logIn(String from, String name, char[] password) throws LoginException {
        return check(from, read().named(name), password).who();
    }

    /** One at a time, so that many at once can't get in more guesses than the waits allow. */
    private synchronized Known check(String from, Optional<Known> known, char[] password) throws LoginException {
        Optional<String> wait = waits.waiting(from);
        if (wait.isPresent()) {
            throw new LoginException(wait.get());
        }
        boolean right;
        if (known.isPresent()) {
            right = Passwords.matches(password, known.get().hash());
        } else {
            Passwords.matchNobody(password);
            right = false;
        }
        if (!right) {
            waits.wrong(from);
            throw new LoginException(REFUSED);
        }
        if (!known.get().person().on() || !allowed(known.get())) {
            throw new LoginException("This login isn't allowed in. Ask the owner.");
        }
        waits.right(from);
        return known.get();
    }

    private boolean allowed(Known known) {
        return !rules.ownerOnly() || known.who().owner();
    }

    /**
     * Has it ask for a login from now on. The first time, this sets up the owner, with this name and password. After that, it
     * takes the owner's own.
     */
    public Who turnOn(String from, String name, char[] password, char[] again) throws LoginException {
        Optional<Known> owner = read().owner();
        if (owner.isEmpty()) {
            return setUpOwner(name, password, again);
        }
        Known known = check(from, read().named(name), password);
        if (!known.who().owner()) {
            throw new LoginException("Only the owner can turn this on.");
        }
        change(now -> new Kept(true, now.people()));
        return known.who();
    }

    private Who setUpOwner(String name, char[] password, char[] again) throws LoginException {
        Known owner = known(name, DeckLogin.OWNER, password, again);
        change(now -> {
            if (now.owner().isPresent()) {
                throw new LoginException(program + " has an owner already.");   // another version of it got there meanwhile
            }
            return new Kept(true, now.with(owner).people());
        });
        return owner.who();
    }

    /** Has it open without a login again. Nobody is forgotten, and nothing anyone did is touched. */
    public void turnOff(Who who) throws LoginException {
        if (rules.use() != DeckLogin.Use.OFFERED) {
            throw new LoginException(program + " always asks for a login.");
        }
        owned(who, now -> new Kept(false, now.people()));
    }

    /** Changes their own password, and ends their other logins. */
    public Who changePassword(String from, Who who, char[] old, char[] password, char[] again) throws LoginException {
        Known known = check(from, read().id(who.id()), old);
        problem(password, again);
        Known changed = known.with(Passwords.hash(password), true);
        change(now -> now.with(changed));
        return changed.who();
    }

    /** Everyone, for the owner. */
    public List<Person> people(Who who) throws LoginException {
        return owner(read(), who).people().stream().map(Known::person).toList();
    }

    /** Adds someone, with a password that the owner gives them. */
    public void add(Who who, String name, String level, char[] password, char[] again) throws LoginException {
        if (rules.ownerOnly()) {
            throw new LoginException("Only the owner can log in to " + program + ".");
        }
        if (level.equals(DeckLogin.OWNER) || !rules.levels().contains(level)) {
            throw new LoginException("Choose a level.");
        }
        owner(read(), who);
        Known added = known(name, level, password, again);
        owned(who, now -> {
            if (now.named(name).isPresent()) {
                throw new LoginException("Someone else already logs in as " + name.strip() + ".");
            }
            return now.with(added);
        });
    }

    /** Gives someone a new password, and ends their logins. */
    public void reset(Who who, String id, char[] password, char[] again) throws LoginException {
        owner(read(), who);
        problem(password, again);
        String hash = Passwords.hash(password);
        owned(who, now -> now.with(other(now, id).with(hash, other(now, id).person().on())));
    }

    /** Turns someone off, which ends their logins, or on again. Their work stays. */
    public void let(Who who, String id, boolean on) throws LoginException {
        owned(who, now -> now.with(other(now, id).with(other(now, id).hash(), on)));
    }

    /**
     * Before other computers can connect: there has to be an owner with a password already, or one in the settings. Whether it
     * asks when it runs locally stays as it is.
     */
    public void readyForOthers(OwnerSetting setting) throws LoginException {
        if (hasOwner()) {
            return;
        }
        char[] first = setting.passwordOrRefuse(program);
        Known owner = known(setting.name().orElse("owner"), DeckLogin.OWNER, first, first);
        change(now -> now.owner().isPresent() ? now : now.with(owner));
    }

    private static Known other(Kept now, String id) throws LoginException {
        Known known = now.id(id).orElseThrow(() -> new LoginException("Choose someone first."));
        if (known.who().owner()) {
            throw new LoginException("That's the owner, who can't be turned off, and changes their own password.");
        }
        return known;
    }

    private Known known(String name, String level, char[] password, char[] again) throws LoginException {
        String typed = name.strip();
        if (typed.isEmpty()) {
            throw new LoginException("Type a user name.");
        }
        if (typed.length() > MOST_NAME || typed.chars().anyMatch(Character::isISOControl)) {
            throw new LoginException("That name is too long, or has something in it that can't be typed. Choose another.");
        }
        problem(password, again);
        return new Known(new Person(UUID.randomUUID().toString(), typed, level, true), Passwords.hash(password),
                UUID.randomUUID().toString());
    }

    private static void problem(char[] password, char[] again) throws LoginException {
        String problem = Passwords.problem(password, again);
        if (!problem.isEmpty()) {
            throw new LoginException(problem);
        }
    }

    private Kept owner(Kept now, Who who) throws LoginException {
        if (now.id(who.id()).filter(known -> known.who().equals(who) && known.person().on() && known.who().owner()).isEmpty()) {
            throw new LoginException("Only the owner can do that.");
        }
        return now;
    }

    private void owned(Who who, Change change) throws LoginException {
        change(now -> change.make(owner(now, who)));
    }

    // ---- the file ------------------------------------------------------------------------------

    private void change(Change change) throws LoginException {
        synchronized (IN_THIS_PROGRAM) {
            try {
                Files.createDirectories(file.toAbsolutePath().getParent());
                try (FileChannel channel = FileChannel.open(file.resolveSibling("login.lock"), StandardOpenOption.CREATE,
                        StandardOpenOption.WRITE); FileLock held = channel.lock()) {
                    assert held.isValid();
                    write(change.make(read()));
                }
            } catch (IOException e) {
                throw new LoginException("The login couldn't be saved in " + file + ": " + e.getMessage(), e);
            }
        }
    }

    private Kept read() throws LoginException {
        if (Files.notExists(file)) {
            return new Kept(rules.asksAtFirst(), List.of());
        }
        try {
            if (Json.parse(Files.readString(file, StandardCharsets.UTF_8)) instanceof Map<?, ?> all
                    && all.get("asks") instanceof Boolean asks && all.get("people") instanceof List<?> people) {
                List<Known> known = new ArrayList<>();
                for (Object each : people) {
                    if (!(each instanceof Map<?, ?> one)) {
                        throw new IOException("a person is missing");
                    }
                    known.add(new Known(new Person(text(one, "id"), text(one, "name"), text(one, "level"),
                            Boolean.TRUE.equals(one.get("on"))), text(one, "hash"), text(one, "stamp")));
                }
                return new Kept(asks || rules.use() == DeckLogin.Use.ALWAYS, List.copyOf(known));
            }
            throw new IOException("something is missing");
        } catch (IOException | JsonException e) {
            throw new LoginException(program + " can't read who may log in, from " + file + ": " + e.getMessage(), e);
        }
    }

    private static String text(Map<?, ?> one, String key) throws IOException {
        if (one.get(key) instanceof String text) {
            return text;
        }
        throw new IOException("someone's " + key + " is missing");
    }

    private void write(Kept now) throws IOException {
        List<Object> people = new ArrayList<>();
        for (Known each : now.people()) {
            Map<String, Object> one = new LinkedHashMap<>();
            one.put("id", each.person().id());
            one.put("name", each.person().name());
            one.put("level", each.person().level());
            one.put("on", each.person().on());
            one.put("hash", each.hash());
            one.put("stamp", each.stamp());
            people.add(one);
        }
        Map<String, Object> all = new LinkedHashMap<>();
        all.put("asks", now.asks());
        all.put("people", people);
        Path fresh = file.resolveSibling(FILE + ".new");
        Files.deleteIfExists(fresh);
        if (FileSystems.getDefault().supportedFileAttributeViews().contains("posix")) {
            Files.createFile(fresh, PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")));
        }
        Files.writeString(fresh, Json.write(all), StandardCharsets.UTF_8);
        try {
            Files.move(fresh, file, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(fresh, file, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
