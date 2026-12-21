package com.dframework.sig;

import java.io.ByteArrayOutputStream;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * A key on the GPG keyring, as {@code gpg --with-colons} lists it: a public
 * key, or a private (secret) key. A key pair is listed twice, once as each.
 *
 * @param kind         public or private
 * @param fingerprint  the primary key's fingerprint
 * @param keyId        its long id
 * @param validity     gpg's one-letter validity, such as "u" (ultimate), "e" (expired) or "r" (revoked)
 * @param algorithm    such as "ed25519" or "RSA 3072"
 * @param created      when it was made
 * @param expires      when it expires, if it does
 * @param capabilities what it can do, in gpg's letters: "scSC" (sign, certify)
 * @param userIds      the names and emails on it, the first being the main one
 * @param subkeys      its subkeys
 * @param where        for a private key: "" when it's on this computer, else where it is
 */
public record GpgKey(Kind kind, String fingerprint, String keyId, String validity, String algorithm, Instant created,
        Optional<Instant> expires, String capabilities, List<String> userIds, List<Subkey> subkeys, String where) {

    /** Public or private. */
    public enum Kind {
        PUBLIC("Public key"), PRIVATE("Private key");

        private final String label;

        Kind(String label) {
            this.label = label;
        }

        /** As the table shows it. */
        public String label() {
            return label;
        }
    }

    /** A subkey, such as the one a key pair encrypts with. */
    public record Subkey(String fingerprint, String keyId, String validity, String algorithm, Instant created,
            Optional<Instant> expires, String capabilities) {
    }

    public GpgKey {
        userIds = List.copyOf(userIds);
        subkeys = List.copyOf(subkeys);
    }

    /** The main name and email on it, or its id if it has none. */
    public String owner() {
        return userIds.isEmpty() ? keyId : userIds.get(0);
    }

    /** Whether it has been revoked by its owner. */
    public boolean revoked() {
        return validity.equals("r");
    }

    /** Whether it has expired. */
    public boolean expired() {
        return validity.equals("e");
    }

    /**
     * Reads {@code gpg --with-colons --fixed-list-mode --with-fingerprint}'s
     * output, from {@code --list-keys} or {@code --list-secret-keys}.
     */
    public static List<GpgKey> read(List<String> output) {
        List<GpgKey> keys = new ArrayList<>();
        Builder key = null;
        Builder sub = null;
        for (String line : output) {
            String[] f = line.split(":", -1);
            switch (f[0]) {
                case "pub", "sec" -> {
                    if (key != null) {
                        keys.add(key.build());
                    }
                    key = new Builder(f[0].equals("sec") ? Kind.PRIVATE : Kind.PUBLIC, f);
                    sub = null;
                }
                case "sub", "ssb" -> {
                    if (key != null) {
                        sub = new Builder(key.kind, f);
                        key.subkeys.add(sub);
                    }
                }
                case "fpr" -> {
                    Builder target = sub != null ? sub : key;
                    if (target != null && target.fingerprint.isEmpty()) {
                        target.fingerprint = field(f, 10);
                    }
                }
                case "uid" -> {
                    if (key != null) {
                        key.userIds.add(unescape(field(f, 10)));
                    }
                }
                default -> {
                    // tru, grp, sig and the rest aren't shown.
                }
            }
        }
        if (key != null) {
            keys.add(key.build());
        }
        return keys;
    }

    /** gpg writes ":" and other special characters in a user id as "\x3a". */
    static String unescape(String s) {
        if (!s.contains("\\x")) {
            return s;
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (int i = 0; i < s.length(); i++) {
            if (s.startsWith("\\x", i) && i + 3 < s.length() && s.substring(i + 2, i + 4).matches("[0-9A-Fa-f]{2}")) {
                out.write(Integer.parseInt(s.substring(i + 2, i + 4), 16));
                i += 3;
            } else {
                byte[] b = String.valueOf(s.charAt(i)).getBytes(StandardCharsets.UTF_8);
                out.write(b, 0, b.length);
            }
        }
        return out.toString(StandardCharsets.UTF_8);
    }

    /** gpg's algorithm numbers, with the curve when it gives one: "ed25519", "RSA 3072". */
    static String algorithm(String number, String bits, String curve) {
        if (!curve.isEmpty()) {
            return curve;
        }
        String name = switch (number) {
            case "1", "2", "3" -> "RSA";
            case "16", "20" -> "Elgamal";
            case "17" -> "DSA";
            case "18" -> "ECDH";
            case "19" -> "ECDSA";
            case "22" -> "EdDSA";
            default -> "algorithm " + number;
        };
        return bits.isEmpty() || bits.equals("0") ? name : name + " " + bits;
    }

    private static String field(String[] f, int oneBased) {
        return f.length >= oneBased ? f[oneBased - 1] : "";
    }

    private static final class Builder {
        final Kind kind;
        final String keyId;
        final String validity;
        final String algorithm;
        final Instant created;
        final Optional<Instant> expires;
        final String capabilities;
        final String serial;
        String fingerprint = "";
        final List<String> userIds = new ArrayList<>();
        final List<Builder> subkeys = new ArrayList<>();

        Builder(Kind kind, String[] f) {
            this.kind = kind;
            this.validity = field(f, 2);
            this.algorithm = GpgKey.algorithm(field(f, 4), field(f, 3), field(f, 17));
            this.keyId = field(f, 5);
            this.created = GpgVerdict.time(field(f, 6)).orElse(Instant.EPOCH);
            this.expires = GpgVerdict.time(field(f, 7));
            this.capabilities = field(f, 12);
            this.serial = field(f, 15);
        }

        GpgKey build() {
            String where = kind == Kind.PUBLIC || serial.isEmpty() || serial.equals("+") ? ""
                    : serial.equals("#") ? "Not on this computer: only a stub is kept here."
                    : "On a smartcard (serial " + serial + ").";
            List<Subkey> subs = subkeys.stream().map(b -> new Subkey(b.fingerprint, b.keyId, b.validity, b.algorithm,
                    b.created, b.expires, b.capabilities)).toList();
            return new GpgKey(kind, fingerprint, keyId, validity, algorithm, created, expires, capabilities, userIds,
                    subs, where);
        }
    }
}
