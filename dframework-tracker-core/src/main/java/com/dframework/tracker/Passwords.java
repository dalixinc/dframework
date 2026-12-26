package com.dframework.tracker;

import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * Password hashes, so Tracker Three never keeps a password. Tracker Two kept them as plain text in
 * {@code AccessControl} and compared them directly.
 *
 * <p>A hash is PBKDF2 with HMAC-SHA-256, a random salt for each password, and many rounds, written as
 * {@code pbkdf2-sha256$rounds$salt$hash} with the salt and hash in Base64.
 */
public final class Passwords {

    /** The shortest password Tracker Three accepts. */
    public static final int SHORTEST = 8;

    private static final String ALGORITHM = "PBKDF2WithHmacSHA256";
    private static final String PREFIX = "pbkdf2-sha256";
    private static final int ROUNDS = 210_000;
    private static final int SALT_BYTES = 16;
    private static final int HASH_BITS = 256;
    private static final SecureRandom RANDOM = new SecureRandom();

    private Passwords() {
    }

    /** A new hash of this password, with its own salt. */
    public static String hash(char[] password) {
        byte[] salt = new byte[SALT_BYTES];
        RANDOM.nextBytes(salt);
        return PREFIX + "$" + ROUNDS + "$" + Base64.getEncoder().encodeToString(salt) + "$"
                + Base64.getEncoder().encodeToString(derive(password, salt, ROUNDS));
    }

    /** Whether this password matches the hash. A missing or damaged hash matches nothing. */
    public static boolean matches(char[] password, String stored) {
        if (stored == null) {
            return false;
        }
        String[] parts = stored.split("\\$");
        if (parts.length != 4 || !parts[0].equals(PREFIX)) {
            return false;
        }
        try {
            int rounds = Integer.parseInt(parts[1]);
            byte[] salt = Base64.getDecoder().decode(parts[2]);
            byte[] expected = Base64.getDecoder().decode(parts[3]);
            return MessageDigest.isEqual(expected, derive(password, salt, rounds));
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    /** What's wrong with a new password, or {@code ""} if nothing. */
    public static String problem(char[] password, char[] again) {
        if (password.length < SHORTEST) {
            return "A password needs at least " + SHORTEST + " characters.";
        }
        if (!Arrays.equals(password, again)) {
            return "The two passwords aren't the same.";
        }
        return "";
    }

    private static byte[] derive(char[] password, byte[] salt, int rounds) {
        PBEKeySpec spec = new PBEKeySpec(password, salt, rounds, HASH_BITS);
        try {
            return SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Java has no " + ALGORITHM, e);
        } finally {
            spec.clearPassword();
        }
    }
}
