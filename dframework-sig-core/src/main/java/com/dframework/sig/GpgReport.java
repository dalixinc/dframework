package com.dframework.sig;

import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.UnaryOperator;

import com.dframework.core.exec.CommandLines;

/**
 * The GPG side in words, the same in both toolkits: what a result means, what
 * to do next, the key table's words, and what goes in the audit log.
 */
public final class GpgReport {

    /** A short, plain result and how it reads. */
    public record Status(Tone tone, String headline, String text) {
    }

    public static final String IDLE = "Choose the file, then its signature file (.asc, .sig or .gpg), and press Verify. "
            + "Choose the publisher's public key file too, to check against it without changing your keyring.";

    public static final String CHECKING_KEYRING = "Checking against the keys on your GPG keyring…";

    public static final String CLEARSIGNED = "That's a clearsigned file: the signature is inside the text, not in a "
            + "separate file. Signature Manager checks detached signatures (.asc, .sig or .gpg beside the download) "
            + "in this version. In a terminal, gpg --verify <file> checks it.";

    public static final String INLINE = "That file holds a signed message, with the signature inside it, not a detached "
            + "signature. Signature Manager checks detached signatures (.asc, .sig or .gpg beside the download) in "
            + "this version.";

    public static final String PRIVATE_NOT_SHOWN = "A private key is never shown or written out by Signature Manager. "
            + "It stays on your keyring. Its public half is listed as a public key.";

    public static final String CAPTION = "This is the gpg command that runs:";

    public static final String KEYS_CAPTION = "This lists your keyring's keys, read-only:";

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.UK);
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.UK);

    private GpgReport() {
    }

    /** The banner shown when gpg isn't found, plain. */
    public static final String MISSING_GPG = missingGpg(UnaryOperator.identity(), UnaryOperator.identity());

    /**
     * Shown when gpg isn't found, with the headline passed through
     * {@code strong} and each install command through {@code code}, as DNS
     * Dig's banner is. Hash checks still work.
     */
    public static String missingGpg(UnaryOperator<String> strong, UnaryOperator<String> code) {
        return strong.apply("gpg (GnuPG) was not found on this computer.") + " Hash checks still work. To check "
                + "signatures, install it, then reopen Signature Manager: " + code.apply("sudo apt install gnupg")
                + " (Debian, Ubuntu), " + code.apply("sudo dnf install gnupg2") + " (Fedora), "
                + code.apply("brew install gnupg") + " (macOS), or Gpg4win from gnupg.org (Windows).";
    }

    /** Said, and shown, whenever a chosen key file is used. */
    public static String temporaryNote(Path keyFile) {
        return "Verifying against " + name(keyFile) + " in a temporary keyring. Your own GPG keyring is not touched.";
    }

    /** Shown under the key file box while it's filled in. */
    public static final String KEY_FILE_NOTE = "Signature Manager will check against this key file in a temporary "
            + "keyring, deleted afterwards. Your own GPG keyring is not touched.";

    /** When there's no keyring yet. */
    public static String noKeyring(Path home) {
        return "There's no GPG keyring on this computer yet (" + home + "), so there are no keys to check against. "
                + "Choose the publisher's public key file to check in a temporary keyring.";
    }

    /** When a chosen key file isn't a key. */
    public static String notAKey(Path keyFile) {
        return name(keyFile) + " isn't a public key file that gpg can read, so nothing was checked. Choose the "
                + "publisher's key file, usually ending .asc or .gpg.";
    }

    /** The result, plainly. */
    public static Status status(SignatureCheck.Result r) {
        GpgVerdict v = r.verdict();
        String who = v.signer().isEmpty() ? "" : " by " + v.signer();
        return switch (v.outcome()) {
            case TRUSTED -> new Status(Tone.GOOD, "Good signature, trusted key",
                    "The signature is good" + who + ", and the key is trusted on this keyring.");
            case NOT_TRUSTED -> r.temporaryKeyring()
                    ? new Status(Tone.GOOD, "Good signature from the chosen key",
                            "The signature matches the chosen key file" + who + ", checked in a temporary keyring. "
                                    + "Check the key's fingerprint with the publisher, by another route such as their "
                                    + "website, to know the key is really theirs.")
                    : v.trust().isEmpty()
                    ? new Status(Tone.WARNING, "Good signature, trust not known",
                            "The signature is good" + who + ". gpg didn't say whether the key is trusted, because your "
                                    + "keyring's trust database needs updating, which Signature Manager leaves alone. "
                                    + "Run gpg --check-trustdb in a terminal, then check again.")
                    : new Status(Tone.WARNING, "Good signature, key not trusted",
                            "The signature is good" + who + ", but this key isn't marked as trusted on this keyring. "
                                    + "Check the fingerprint with the publisher. (If you do trust it, gpg may only need "
                                    + "its trust database updating, which Signature Manager leaves alone: run gpg "
                                    + "--check-trustdb in a terminal.)");
            case BAD -> new Status(Tone.BAD, "Bad signature",
                    "The signature doesn't match this file. The file may be damaged or changed. Don't use it.");
            case NO_KEY -> new Status(Tone.WARNING, "Signing key not found", noKeyText(r));
            case EXPIRED_OR_REVOKED -> new Status(Tone.BAD, "Expired or revoked",
                    "The signature matches" + who + ", but " + lowerFirst(v.why())
                            + " Ask the publisher for a current signature or key.");
            case COULDNT_CHECK -> new Status(Tone.BAD, "Couldn't check", v.why().isEmpty()
                    ? "gpg couldn't check this. Its output is below." : v.why());
            case CANCELLED -> new Status(Tone.WARNING, "Stopped", "Stopped before gpg finished, so nothing was checked.");
            case TIMED_OUT -> new Status(Tone.BAD, "Took too long", "gpg took longer than "
                    + GpgRunner.TIME_LIMIT.toSeconds() + " seconds, so it was stopped. Nothing was checked.");
        };
    }

    private static String noKeyText(SignatureCheck.Result r) {
        GpgVerdict v = r.verdict();
        if (!v.why().isEmpty()) {
            return v.why();
        }
        String id = v.keyId().isEmpty() ? "" : " (key " + v.keyId() + ")";
        if (r.temporaryKeyring()) {
            return "The chosen key file didn't make this signature" + id + ". Choose the key file the publisher "
                    + "gives for this download.";
        }
        return "gpg doesn't have the public key that made this signature" + id + ". Either choose the publisher's "
                + "public key file (.asc or .gpg) here, to check in a temporary keyring without changing your own; or "
                + "check its fingerprint by another route, then import it yourself with gpg --import <key file> in a "
                + "terminal.";
    }

    /** The details under the result: signer, fingerprint, date, in rows. */
    public static List<Map.Entry<String, String>> details(SignatureCheck.Result r, ZoneId zone) {
        GpgVerdict v = r.verdict();
        List<Map.Entry<String, String>> rows = new ArrayList<>();
        if (!v.signer().isEmpty()) {
            rows.add(Map.entry("Signed by", v.signer()));
        }
        if (!v.fingerprint().isEmpty()) {
            rows.add(Map.entry("Fingerprint", GpgVerdict.grouped(v.fingerprint())));
        } else if (!v.keyId().isEmpty()) {
            rows.add(Map.entry("Key id", v.keyId()));
        }
        v.signed().ifPresent(t -> rows.add(Map.entry("Signed on", dateTime(t, zone))));
        if (!v.trust().isEmpty()) {
            rows.add(Map.entry("Trust", trust(v.trust())));
        }
        rows.add(Map.entry("Checked against", r.temporaryKeyring() ? "The chosen key file, in a temporary keyring "
                + "(deleted)" : "Your GPG keyring"));
        return rows;
    }

    static String trust(String line) {
        return switch (line) {
            case "TRUST_ULTIMATE" -> "Ultimate (one of your own keys)";
            case "TRUST_FULLY" -> "Full";
            case "TRUST_MARGINAL" -> "Marginal";
            case "TRUST_NEVER" -> "Never: you marked this key as not to be trusted";
            case "TRUST_UNDEFINED" -> "Not set";
            default -> line;
        };
    }

    /** What the audit log records for one gpg command of a check. */
    public static Map<String, Object> details(List<String> command, com.dframework.core.exec.CommandRunner.Outcome o,
            boolean timedOut, String step) {
        Map<String, Object> d = new LinkedHashMap<>();
        d.put("command", CommandLines.display(command));
        d.put("step", step);
        d.put("outcome", timedOut ? "timed out" : o.cancelled() ? "cancelled" : o.exitCode() == 0 ? "ok" : "failed");
        d.put("exitCode", o.exitCode());
        d.put("durationMs", o.durationMs());
        return d;
    }

    /** What the audit log records for a whole signature check: the files' names, the outcome, never what's in them. */
    public static Map<String, Object> details(SignatureCheck.Request request, SignatureCheck.Result r) {
        Map<String, Object> d = new LinkedHashMap<>();
        d.put("command", r.commands().isEmpty() ? "" : CommandLines.display(r.commands().get(r.commands().size() - 1)));
        d.put("file", request.file().toString());
        d.put("signature", request.signature().toString());
        request.publicKey().ifPresent(k -> d.put("publicKey", k.toString()));
        d.put("temporaryKeyring", r.temporaryKeyring());
        d.put("outcome", r.verdict().outcome().name().toLowerCase(Locale.ROOT).replace('_', ' '));
        d.put("exitCode", r.verdict().outcome() == GpgVerdict.Outcome.TRUSTED
                || r.verdict().outcome() == GpgVerdict.Outcome.NOT_TRUSTED ? 0 : 1);
        d.put("durationMs", r.durationMs());
        if (!r.verdict().fingerprint().isEmpty()) {
            d.put("fingerprint", r.verdict().fingerprint());
        }
        if (!r.verdict().signer().isEmpty()) {
            d.put("signer", r.verdict().signer());
        }
        return d;
    }

    // ---- the Keys tab ------------------------------------------------------------------------------

    /** The status line over the key table. */
    public static String keysStatus(GpgKeyring.Listing l) {
        if (!l.problem().isEmpty()) {
            return l.problem();
        }
        return l.publicCount() + plural(l.publicCount(), " public key", " public keys") + " and " + l.privateCount()
                + plural(l.privateCount(), " private key", " private keys")
                + " on your keyring. Double-click a public key to see it as text.";
    }

    /** A key's state, in words: "Revoked", "Expired", "Expires 3 Jan 2028" or "Valid". */
    public static String state(GpgKey k, ZoneId zone) {
        if (k.revoked()) {
            return "Revoked";
        }
        if (k.expired()) {
            return "Expired";
        }
        return k.expires().map(t -> "Expires " + DATE.format(t.atZone(zone))).orElse("Doesn't expire");
    }

    /** What a key can do, from gpg's letters: "Sign, certify". */
    public static String uses(String capabilities) {
        List<String> uses = new ArrayList<>();
        String c = capabilities.toLowerCase(Locale.ROOT);
        if (c.contains("s")) {
            uses.add("sign");
        }
        if (c.contains("c")) {
            uses.add("certify");
        }
        if (c.contains("e")) {
            uses.add("encrypt");
        }
        if (c.contains("a")) {
            uses.add("authenticate");
        }
        String s = String.join(", ", uses);
        return s.isEmpty() ? "" : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    /** A key's details, in rows, for the window a double-click opens. */
    public static List<Map.Entry<String, String>> keyDetails(GpgKey k, ZoneId zone) {
        List<Map.Entry<String, String>> rows = new ArrayList<>();
        rows.add(Map.entry("Type", k.kind().label()));
        for (int i = 0; i < k.userIds().size(); i++) {
            rows.add(Map.entry(i == 0 ? "Owner" : "Also", k.userIds().get(i)));
        }
        rows.add(Map.entry("Fingerprint", GpgVerdict.grouped(k.fingerprint())));
        rows.add(Map.entry("Key id", k.keyId()));
        rows.add(Map.entry("Algorithm", k.algorithm()));
        rows.add(Map.entry("Can", uses(k.capabilities())));
        rows.add(Map.entry("Made", DATE.format(k.created().atZone(zone))));
        rows.add(Map.entry("State", state(k, zone)));
        if (!k.where().isEmpty()) {
            rows.add(Map.entry("Where", k.where()));
        }
        for (GpgKey.Subkey s : k.subkeys()) {
            rows.add(Map.entry("Subkey", s.algorithm() + ", " + uses(s.capabilities()).toLowerCase(Locale.ROOT)
                    + (s.validity().equals("r") ? ", revoked" : s.validity().equals("e") ? ", expired"
                    : s.expires().map(t -> ", expires " + DATE.format(t.atZone(zone))).orElse("")) + " (" + s.keyId()
                    + ")"));
        }
        return rows;
    }

    /** What the audit log records for listing the keys or showing one. */
    public static Map<String, Object> keysDetails(List<String> command, com.dframework.core.exec.CommandRunner.Outcome o,
            boolean timedOut) {
        return details(command, o, timedOut, command.contains("--export") ? "show public key" : "list keys");
    }

    static String dateTime(Instant t, ZoneId zone) {
        return DATE_TIME.format(t.atZone(zone));
    }

    private static String plural(long n, String one, String many) {
        return n == 1 ? one : many;
    }

    private static String lowerFirst(String s) {
        return s.isEmpty() ? s : Character.toLowerCase(s.charAt(0)) + s.substring(1);
    }

    private static String name(Path p) {
        Path n = p.getFileName();
        return n == null ? p.toString() : n.toString();
    }
}
