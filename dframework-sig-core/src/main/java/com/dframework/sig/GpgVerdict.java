package com.dframework.sig;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * What gpg made of a signature, read from its {@code [GNUPG:]} status lines,
 * which don't depend on gpg's language.
 *
 * @param outcome     what it comes to
 * @param signer      the signer's name and email, as the key gives them, or ""
 * @param keyId       the signing key's long id, or ""
 * @param fingerprint the signing key's (primary key's) fingerprint, or ""
 * @param signed      when the signature was made, if gpg said
 * @param trust       gpg's trust line for the key, such as "TRUST_UNDEFINED", or ""
 * @param why         for an expired or revoked key: which, in words; for a check that failed, gpg's reason
 */
public record GpgVerdict(Outcome outcome, String signer, String keyId, String fingerprint, Optional<Instant> signed,
        String trust, String why) {

    /** What a signature check comes to. */
    public enum Outcome {
        /** Good, by a key this keyring trusts. */
        TRUSTED,
        /** Good, by a key this keyring doesn't mark as trusted. */
        NOT_TRUSTED,
        /** It doesn't match the file. */
        BAD,
        /** gpg hasn't got the key that made it. */
        NO_KEY,
        /** The signature or the key has expired, or the key has been revoked. */
        EXPIRED_OR_REVOKED,
        /** gpg couldn't check it: not a signature, or another error. */
        COULDNT_CHECK,
        /** Stopped. */
        CANCELLED,
        /** gpg took longer than the time limit and was stopped. */
        TIMED_OUT
    }

    private static final String PREFIX = "[GNUPG:] ";

    /** A verdict with nothing but its outcome and why. */
    public static GpgVerdict of(Outcome outcome, String why) {
        return new GpgVerdict(outcome, "", "", "", Optional.empty(), "", why);
    }

    /** Reads gpg's output: the status lines, ignoring everything else. */
    public static GpgVerdict read(List<String> output) {
        String signer = "";
        String keyId = "";
        String fingerprint = "";
        Optional<Instant> signed = Optional.empty();
        String trust = "";
        boolean good = false;
        boolean valid = false;
        boolean bad = false;
        boolean noKey = false;
        boolean noData = false;
        List<String> expiredOrRevoked = new ArrayList<>();
        String errorCode = "";
        for (String line : output) {
            if (!line.startsWith(PREFIX)) {
                continue;
            }
            String[] f = line.substring(PREFIX.length()).strip().split(" ");
            String rest = f.length > 2 ? String.join(" ", java.util.Arrays.copyOfRange(f, 2, f.length)) : "";
            switch (f[0]) {
                case "GOODSIG" -> {
                    good = true;
                    keyId = f.length > 1 ? f[1] : keyId;
                    signer = rest;
                }
                case "EXPKEYSIG", "REVKEYSIG", "EXPSIG" -> {
                    keyId = f.length > 1 ? f[1] : keyId;
                    signer = rest;
                    expiredOrRevoked.add(switch (f[0]) {
                        case "EXPKEYSIG" -> "The key that made it has expired.";
                        case "REVKEYSIG" -> "The key that made it has been revoked by its owner.";
                        default -> "The signature itself has expired.";
                    });
                }
                case "BADSIG" -> {
                    bad = true;
                    keyId = f.length > 1 ? f[1] : keyId;
                    signer = rest;
                }
                case "VALIDSIG" -> {
                    valid = true;
                    fingerprint = f.length > 10 ? f[10] : f.length > 1 ? f[1] : "";
                    if (f.length > 3) {
                        signed = time(f[3]);
                    }
                }
                case "ERRSIG" -> {
                    keyId = f.length > 1 ? f[1] : keyId;
                    errorCode = f.length > 6 ? f[6] : "";
                    if (f.length > 5) {
                        signed = signed.or(() -> time(f[5]));
                    }
                    if (f.length > 7 && !"-".equals(f[7])) {
                        fingerprint = f[7];
                    }
                    if ("9".equals(errorCode)) {
                        noKey = true;
                    }
                }
                case "NO_PUBKEY" -> {
                    noKey = true;
                    keyId = f.length > 1 ? f[1] : keyId;
                }
                case "KEYREVOKED" -> {
                    if (!expiredOrRevoked.contains("The key that made it has been revoked by its owner.")) {
                        expiredOrRevoked.add("The key that made it has been revoked by its owner.");
                    }
                }
                case "NODATA" -> noData = true;
                default -> {
                    if (f[0].startsWith("TRUST_")) {
                        trust = f[0];
                    }
                }
            }
        }
        Outcome outcome;
        String why = "";
        if (bad) {
            outcome = Outcome.BAD;
        } else if (!expiredOrRevoked.isEmpty()) {
            outcome = Outcome.EXPIRED_OR_REVOKED;
            why = String.join(" ", expiredOrRevoked);
        } else if (good && valid) {
            outcome = trust.equals("TRUST_FULLY") || trust.equals("TRUST_ULTIMATE") ? Outcome.TRUSTED : Outcome.NOT_TRUSTED;
        } else if (noKey) {
            outcome = Outcome.NO_KEY;
        } else {
            outcome = Outcome.COULDNT_CHECK;
            why = noData ? "gpg found no signature in the signature file."
                    : !errorCode.isEmpty() ? "gpg couldn't check it (error " + errorCode + ")." : "";
        }
        return new GpgVerdict(outcome, signer, keyId, fingerprint, signed, trust, why);
    }

    /** A time as gpg gives it: seconds since 1970, or "20201231T120000". */
    static Optional<Instant> time(String s) {
        try {
            if (s.matches("\\d+")) {
                long v = Long.parseLong(s);
                return v > 0 ? Optional.of(Instant.ofEpochSecond(v)) : Optional.empty();
            }
            if (s.matches("\\d{8}T\\d{6}")) {
                return Optional.of(LocalDateTime.parse(s, DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss"))
                        .toInstant(ZoneOffset.UTC));
            }
        } catch (RuntimeException e) {
            // Not a time after all.
        }
        return Optional.empty();
    }

    /** The fingerprint in groups of four, as gpg prints it for people: "1F0F 52EF 1B1C …". */
    public static String grouped(String fingerprint) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < fingerprint.length(); i += 4) {
            if (i > 0) {
                b.append(i == fingerprint.length() / 2 ? "  " : " ");
            }
            b.append(fingerprint, i, Math.min(i + 4, fingerprint.length()));
        }
        return b.toString();
    }
}
