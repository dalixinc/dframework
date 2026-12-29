package com.dframework.core.host;

import com.dframework.core.export.OwnProgram;
import com.dframework.core.login.LoginException;
import com.dframework.core.login.OwnerSetting;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Hosted mode: an App Deck's web version on a computer that isn't the person's own, such as a cloud host, behind that host's
 * HTTPS. It's on only when {@value #HOSTED} says so, and every setting is an environment variable, so nothing here is about
 * one host. {@link #read} says everything that's wrong at once, as finding out one deployment at a time is slow.
 *
 * @param program       the App Deck
 * @param port          where to listen, on every address
 * @param addresses     the web addresses it answers, in lower case and without a port
 * @param owner         the owner's name and first password. Both are there
 * @param data          the folder that lasts, which the host provides
 * @param visitorHeader the header that the host's proxy puts the visitor's address in. The last address in it is the proxy's own work
 * @param people        the most browsers that can be logged in at once. The owner can always log in
 * @param uploadMb      the most one request can send
 * @param idle          how long someone can leave it before they have to log in again
 * @param memoryMb      the most memory to use, or 0 for whatever Java was given
 */
public record Hosting(OwnProgram program, int port, List<String> addresses, OwnerSetting owner, Path data, String visitorHeader,
        int people, int uploadMb, Duration idle, int memoryMb) {

    /** {@code yes} turns hosted mode on. */
    public static final String HOSTED = "DFRAMEWORK_HOSTED";
    public static final String PORT = "PORT";
    public static final String ADDRESSES = "DFRAMEWORK_ADDRESSES";
    public static final String DATA = "DFRAMEWORK_DATA";
    public static final String VISITOR_HEADER = "DFRAMEWORK_VISITOR_HEADER";
    public static final String MOST_PEOPLE = "DFRAMEWORK_MOST_PEOPLE";
    public static final String MOST_UPLOAD = "DFRAMEWORK_MOST_UPLOAD_MB";
    public static final String IDLE = "DFRAMEWORK_IDLE_MINUTES";
    public static final String MEMORY = "DFRAMEWORK_MEMORY_MB";

    /** What a host asks to see whether it's running. */
    public static final String HEALTH = "/health";

    private static final Pattern ADDRESS = Pattern.compile("(?:https?://)?([a-z0-9](?:[a-z0-9.-]*[a-z0-9])?)(?::\\d{1,5})?/?");
    private static final Pattern HOST = Pattern.compile("([a-z0-9.-]+?)\\.?(?::\\d{1,5})?");

    public Hosting {
        addresses = List.copyOf(addresses);
    }

    /**
     * Hosted mode as these settings have it, such as {@code System.getenv()}, or nothing if it isn't turned on.
     *
     * @throws HostingException if it's on and can't start like this, saying everything that's wrong
     */
    public static Optional<Hosting> read(OwnProgram program, Map<String, String> settings) throws HostingException {
        String hosted = text(settings, HOSTED).toLowerCase(Locale.ROOT);
        if (hosted.isEmpty() || hosted.equals("no")) {
            return Optional.empty();
        }
        List<String> wrong = new ArrayList<>();
        if (!hosted.equals("yes")) {
            wrong.add(HOSTED + " must be yes or no.");
        }
        int port = number(settings, PORT, 0, 1, 65_535, wrong);
        if (text(settings, PORT).isEmpty()) {
            wrong.add("Set " + PORT + " to the port to listen on. Most hosts set it themselves.");
        }
        List<String> addresses = addresses(text(settings, ADDRESSES), wrong);
        OwnerSetting owner = owner(program, settings, wrong);
        Path data = data(text(settings, DATA), wrong);
        String header = text(settings, VISITOR_HEADER);
        if (!header.isEmpty() && !header.matches("[A-Za-z0-9-]+")) {
            wrong.add(VISITOR_HEADER + " must be the name of a header, such as X-Real-IP.");
        }
        int people = number(settings, MOST_PEOPLE, 20, 1, 1000, wrong);
        int upload = number(settings, MOST_UPLOAD, 25, 1, 1000, wrong);
        int idle = number(settings, IDLE, 120, 5, 7 * 24 * 60, wrong);
        int memory = number(settings, MEMORY, 0, 128, 1 << 20, wrong);
        if (!wrong.isEmpty()) {
            throw new HostingException(String.join(System.lineSeparator() + "  ", wrong));
        }
        return Optional.of(new Hosting(program, port, addresses, owner, data, header.isEmpty() ? "X-Forwarded-For" : header,
                people, upload, Duration.ofMinutes(idle), memory));
    }

    private static String text(Map<String, String> settings, String name) {
        return settings.getOrDefault(name, "").strip();
    }

    private static int number(Map<String, String> settings, String name, int usual, int least, int most, List<String> wrong) {
        String typed = text(settings, name);
        if (typed.isEmpty()) {
            return usual;
        }
        if (typed.matches("\\d{1,9}") && Integer.parseInt(typed) >= least && Integer.parseInt(typed) <= most) {
            return Integer.parseInt(typed);
        }
        wrong.add(name + " must be a whole number from " + least + " to " + most + ".");
        return usual;
    }

    private static List<String> addresses(String typed, List<String> wrong) {
        List<String> found = new ArrayList<>();
        for (String each : typed.toLowerCase(Locale.ROOT).split("[,\\s]+")) {
            Matcher address = ADDRESS.matcher(each);
            if (address.matches()) {
                found.add(address.group(1));
            } else if (!each.isEmpty()) {
                wrong.add(ADDRESSES + " has something that isn't a web address, such as dpaint.example.com: " + each);
            }
        }
        if (typed.isEmpty()) {
            wrong.add("Set " + ADDRESSES + " to the web address people will open, such as dpaint.example.com.");
        }
        return found;
    }

    private static OwnerSetting owner(OwnProgram program, Map<String, String> settings, List<String> wrong) {
        try {
            OwnerSetting owner = OwnerSetting.read(settings);
            if (owner.name().isEmpty()) {
                wrong.add("Set " + OwnerSetting.NAME + " to the owner's user name.");
            }
            if (owner.password().isEmpty()) {
                wrong.add("Set " + OwnerSetting.PASSWORD + " to the owner's first password, or " + OwnerSetting.PASSWORD_FILE
                        + " to a file with it in.");
            } else {
                owner.passwordOrRefuse(program.name());
            }
            return owner;
        } catch (LoginException e) {
            wrong.add(e.getMessage());
            return new OwnerSetting(Optional.empty(), Optional.empty());
        }
    }

    private static Path data(String typed, List<String> wrong) {
        try {
            if (typed.isEmpty()) {
                wrong.add("Set " + DATA + " to the folder that lasts, such as /data.");
            } else if (!Path.of(typed).isAbsolute()) {
                wrong.add(DATA + " must be a whole path, such as /data.");
            }
            return Path.of(typed);
        } catch (InvalidPathException e) {
            wrong.add(DATA + " isn't a folder's path.");
            return Path.of("");
        }
    }

    /** Whether a request for this address, from its Host header, is for here. */
    public boolean answers(String host) {
        Matcher asked = HOST.matcher(host == null ? "" : host.strip().toLowerCase(Locale.ROOT));
        return asked.matches() && addresses.contains(asked.group(1));
    }

    /** What to say on the login page: where people's work goes, and what becomes of it. */
    public String notice() {
        return "What you do in " + program.name() + " is sent to the server at this address. "
                + program.web().map(OwnProgram.Server::hosted).orElse("");
    }

    /** What to say to someone who can't come in because enough people have. */
    public String tooManyPeople() {
        return program.name() + " has as many people logged in as its settings allow: " + people
                + ". Try again when someone has logged out.";
    }

    /** What to say about something that's too large. */
    public String tooLarge() {
        return "That's too large. The most that " + program.name() + "'s settings allow here is " + uploadMb + " MB.";
    }

    /** What to say when there's no memory for more. */
    public String full() {
        return program.name() + "'s server has no memory left for that. Save your work, then try again in a few minutes.";
    }
}
