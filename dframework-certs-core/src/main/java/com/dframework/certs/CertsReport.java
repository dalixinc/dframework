package com.dframework.certs;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.prefs.Preferences;

import com.dframework.core.exec.CommandLines;

/**
 * What the Certificate Inspector says, in words, and what it records: shared
 * by the Swing and JavaFX views so the two read and audit alike.
 */
public final class CertsReport {

    /** How a status line should look. */
    public enum Tone {
        NEUTRAL, GOOD, WARNING, BAD
    }

    /** A status line: its words and how they should look. */
    public record Status(Tone tone, String text) {
    }

    /** Fewer days than this left counts as soon: time to renew. */
    public static final int SOON_DAYS = 30;

    public static final Status IDLE = new Status(Tone.NEUTRAL,
            "Type a server, such as example.com, and press Inspect.");

    /** The address shown the first time. */
    public static final String DEFAULT_ADDRESS = "example.com";

    private static final String ADDRESS_KEY = "address";
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.ENGLISH);

    private CertsReport() {
    }

    // ---- the status line ---------------------------------------------------------------------

    /** What the status line says after an inspection. */
    public static Status status(CertInspector.Inspection i, ZoneId zone) {
        String where = i.target().display();
        if (i.failure().isPresent()) {
            return new Status(Tone.BAD, failure(i));
        }
        if (i.problem().isPresent()) {
            return new Status(Tone.BAD, where + " isn't trusted: " + problem(i));
        }
        Optional<CertInfo> first = firstToExpire(i);
        if (first.isEmpty()) {
            return new Status(Tone.GOOD, where + " is trusted.");
        }
        CertInfo c = first.get();
        long days = daysLeft(c, i.at());
        String who = c == i.chain().get(0) ? "Its certificate" : "The chain's first certificate to go, " + c.subjectName() + ",";
        String text = where + " is trusted. " + who + " expires " + inDays(days) + " (" + date(c.notAfter(), zone) + ").";
        return new Status(days < SOON_DAYS ? Tone.WARNING : Tone.GOOD, text);
    }

    /** Why the chain isn't trusted, in words. */
    public static String problem(CertInspector.Inspection i) {
        CertInspector.Problem p = i.problem().orElseThrow();
        return switch (p) {
            case EXPIRED -> expiredOne(i).map(c -> c.subjectName() + " expired " + ago(c, i.at()) + ".")
                    .orElse("a certificate in the chain has expired.");
            case NOT_YET_VALID -> "a certificate in the chain isn't valid yet. Check this computer's clock.";
            case WRONG_NAME -> "the certificate isn't for " + i.target().host() + names(i);
            case UNTRUSTED -> untrusted(i);
            case OTHER -> i.detail();
        };
    }

    private static String untrusted(CertInspector.Inspection i) {
        if (i.chain().size() == 1 && i.chain().get(0).selfSigned()) {
            return "the certificate is self-signed: nobody vouches for it but itself. Fine for a test "
                    + "server you made, not for a public one.";
        }
        CertInfo last = i.chain().isEmpty() ? null : i.chain().get(i.chain().size() - 1);
        if (last != null && last.selfSigned()) {
            return "it leads to " + last.subjectName() + ", a root this computer's Java doesn't trust.";
        }
        return "it isn't signed by an authority Java trusts. The server may be leaving out an intermediate"
                + (last == null ? "" : " (the last one it sent was signed by " + last.issuerName() + ")")
                + ", or the authority is a private one.";
    }

    private static String names(CertInspector.Inspection i) {
        if (i.chain().isEmpty() || i.chain().get(0).names().isEmpty()) {
            return ".";
        }
        List<String> names = i.chain().get(0).names();
        return ": it's for " + String.join(", ", names.subList(0, Math.min(4, names.size())))
                + (names.size() > 4 ? " and " + (names.size() - 4) + " more" : "") + ".";
    }

    /** Why there's no chain, in words. */
    public static String failure(CertInspector.Inspection i) {
        String where = i.target().display();
        return switch (i.failure().orElseThrow()) {
            case UNKNOWN_HOST -> "There's no server called " + i.target().host() + ": the name doesn't resolve.";
            case REFUSED -> "Nothing at " + where + " accepted the connection. Is the port right?";
            case TIMEOUT -> where + " didn't answer in time.";
            case NOT_TLS -> where + " answered, but not with TLS. Is it the right port? (HTTPS is usually 443.)";
            case HANDSHAKE -> where + " refused the TLS handshake: " + i.detail();
            case CANCELLED -> "Stopped.";
            case OTHER -> "Couldn't inspect " + where + ": " + i.detail();
        };
    }

    // ---- each certificate ------------------------------------------------------------------------

    /** The certificate's place in the chain. */
    public static String role(CertInspector.Inspection i, CertInfo c) {
        List<CertInfo> path = i.path();
        int index = path.indexOf(c);
        if (index == 0) {
            return "Server";
        }
        if (i.anchor().filter(a -> a == c).isPresent()) {
            return "Root (trusted, not sent)";
        }
        return c.selfSigned() ? "Root" : "Intermediate";
    }

    /** Whole days from {@code now} until it expires; negative once it has. */
    public static long daysLeft(CertInfo c, Instant now) {
        return Math.floorDiv(Duration.between(now, c.notAfter()).toSeconds(), 86_400);
    }

    /** "in 62 days", "today", "tomorrow"; for an expired one, "3 days ago". */
    public static String inDays(long days) {
        if (days < 0) {
            return -days == 1 ? "yesterday" : -days + " days ago";
        }
        return days == 0 ? "today" : days == 1 ? "tomorrow" : "in " + days + " days";
    }

    /** The Expires column: "62 days left", "Expired 3 days ago", "Not valid yet". */
    public static String expiry(CertInfo c, Instant now) {
        if (c.isNotYetValid(now)) {
            return "Not valid yet";
        }
        long days = daysLeft(c, now);
        if (days < 0) {
            return "Expired " + inDays(days);
        }
        return days == 0 ? "Expires today" : days == 1 ? "1 day left" : days + " days left";
    }

    /** How the Expires cell should look. */
    public static Tone expiryTone(CertInfo c, Instant now) {
        long days = daysLeft(c, now);
        return c.isNotYetValid(now) || days < 0 ? Tone.BAD : days < SOON_DAYS ? Tone.WARNING : Tone.NEUTRAL;
    }

    /** The certificate that expires first: the chain lasts only as long as it. */
    public static Optional<CertInfo> firstToExpire(CertInspector.Inspection i) {
        return i.path().stream().min(Comparator.comparing(CertInfo::notAfter));
    }

    private static Optional<CertInfo> expiredOne(CertInspector.Inspection i) {
        return i.chain().stream().filter(c -> c.isExpired(i.at())).findFirst();
    }

    private static String ago(CertInfo c, Instant now) {
        return inDays(daysLeft(c, now));
    }

    public static String date(Instant instant, ZoneId zone) {
        return DATE.format(instant.atZone(zone));
    }

    public static String dateTime(Instant instant, ZoneId zone) {
        return DATE_TIME.format(instant.atZone(zone));
    }

    /**
     * The details pane for one certificate: label and value pairs, in the
     * order a person reads them.
     */
    public static List<Map.Entry<String, String>> details(CertInspector.Inspection i, CertInfo c, ZoneId zone) {
        List<Map.Entry<String, String>> rows = new ArrayList<>();
        rows.add(Map.entry("Role", role(i, c)));
        rows.add(Map.entry("Issued to", c.subject()));
        rows.add(Map.entry("Issued by", c.issuer()));
        rows.add(Map.entry("Valid from", dateTime(c.notBefore(), zone)));
        rows.add(Map.entry("Expires", dateTime(c.notAfter(), zone) + "  (" + expiry(c, i.at()) + ")"));
        if (!c.names().isEmpty()) {
            rows.add(Map.entry("For names", String.join(", ", c.names())));
        }
        rows.add(Map.entry("Key", c.key()));
        rows.add(Map.entry("Signed with", c.signature()));
        rows.add(Map.entry("Can sign others", c.authority() ? "Yes (a certificate authority)" : "No"));
        rows.add(Map.entry("Serial", c.serial()));
        rows.add(Map.entry("SHA-256", c.sha256()));
        return rows;
    }

    /** The connection, in words: "TLSv1.3 with TLS_AES_256_GCM_SHA384, in 85 ms". */
    public static String connection(CertInspector.Inspection i) {
        return i.connected() ? i.protocol() + " with " + i.cipher() + ", in " + i.durationMs() + " ms" : "";
    }

    // ---- the command and the record -----------------------------------------------------------------

    /**
     * The {@code openssl} command that shows the same chain:
     * {@code openssl s_client -connect example.com:443 -servername example.com -showcerts}.
     * An IP address sends no name, so it gets no {@code -servername}.
     */
    public static List<String> command(CertTarget target) {
        List<String> command = new ArrayList<>(List.of("openssl", "s_client", "-connect", target.display()));
        if (!target.isAddress()) {
            command.addAll(List.of("-servername", target.host()));
        }
        command.add("-showcerts");
        return command;
    }

    /** The command as typed, with {@code < /dev/null} so it doesn't wait for input. */
    public static String display(CertTarget target) {
        return CommandLines.display(command(target)) + " < /dev/null";
    }

    /** The command for whatever is typed so far, or a hint if it isn't an address yet. */
    public static String preview(String address) {
        return CertTarget.parse(address).map(CertsReport::display)
                .orElse("openssl s_client -connect <server>:443 -servername <server> -showcerts < /dev/null");
    }

    /** The caption above Under the hood's command. */
    public static final String CAPTION = "The inspector uses Java's own TLS, as an HTTPS client would. "
            + "This command shows the same chain:";

    /** The details an inspection is audited with. */
    public static Map<String, Object> details(CertInspector.Inspection i) {
        Map<String, Object> d = new LinkedHashMap<>();
        d.put("command", display(i.target()));
        d.put("target", i.target().display());
        d.put("outcome", i.failure().isPresent() ? "failed" : "ok");
        d.put("exitCode", i.failure().isPresent() ? 1 : 0);
        d.put("durationMs", i.durationMs());
        d.put("trusted", i.trusted());
        i.problem().ifPresent(p -> d.put("problem", p.name().toLowerCase(Locale.ROOT)));
        i.failure().ifPresent(f -> d.put("failure", f.name().toLowerCase(Locale.ROOT)));
        d.put("certificates", i.chain().size());
        firstToExpire(i).ifPresent(c -> d.put("daysLeft", daysLeft(c, i.at())));
        if (i.connected()) {
            d.put("protocol", i.protocol());
        }
        return d;
    }

    // ---- settings ----------------------------------------------------------------------------------

    public static String restore(Preferences preferences) {
        return preferences.get(ADDRESS_KEY, DEFAULT_ADDRESS);
    }

    public static void save(Preferences preferences, String address) {
        preferences.put(ADDRESS_KEY, address.strip());
    }
}
