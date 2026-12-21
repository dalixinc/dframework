package com.dframework.sig;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

/**
 * The hashes Signature Manager can work out, as Java's {@code MessageDigest}
 * names them, in the order the screens list them. SHA-256 comes first, as the
 * usual choice.
 */
public enum HashAlgorithm {

    SHA_256("SHA-256", "SHA-256", 256),
    SHA_512("SHA-512", "SHA-512", 512),
    SHA_384("SHA-384", "SHA-384", 384),
    SHA_224("SHA-224", "SHA-224", 224),
    SHA_1("SHA-1", "SHA-1", 160),
    SHA_512_256("SHA-512/256", "SHA-512/256", 256),
    SHA3_256("SHA3-256", "SHA3-256", 256),
    SHA3_512("SHA3-512", "SHA3-512", 512),
    SHA3_384("SHA3-384", "SHA3-384", 384),
    SHA3_224("SHA3-224", "SHA3-224", 224),
    MD5("MD5", "MD5", 128);

    /** Shown whenever MD5 is chosen or run. */
    public static final String MD5_WARNING = "MD5 is a weak, deprecated hash. Use it only for an older download "
            + "that publishes nothing stronger, and never to prove who made a file.";

    /** Shown when SHA-1 is chosen. */
    public static final String SHA1_NOTE = "SHA-1 can be fooled on purpose, so it only shows a download wasn't "
            + "damaged, not who made it.";

    private final String label;
    private final String javaName;
    private final int bits;

    HashAlgorithm(String label, String javaName, int bits) {
        this.label = label;
        this.javaName = javaName;
        this.bits = bits;
    }

    /** As people see it, such as "SHA-256". */
    public String label() {
        return label;
    }

    /** As {@code MessageDigest.getInstance} wants it. */
    public String javaName() {
        return javaName;
    }

    /** How many hex digits a hash of this kind has: 64 for SHA-256. */
    public int hexLength() {
        return bits / 4;
    }

    /** MD5 and SHA-1, which can be fooled on purpose. */
    public boolean isWeak() {
        return this == MD5 || this == SHA_1;
    }

    /** The warning or note to show when this one is chosen, if any. */
    public Optional<String> caution() {
        return switch (this) {
            case MD5 -> Optional.of(MD5_WARNING);
            case SHA_1 -> Optional.of(SHA1_NOTE);
            default -> Optional.empty();
        };
    }

    @Override
    public String toString() {
        return label;
    }

    /**
     * Reads a name as checksum files and tools write it: "SHA256", "sha256",
     * "SHA-256", "SHA2-256", "sha256sum", "SHA256SUMS", "SHA3-256", "MD5",
     * "SHA512/256" or "SHA512-256".
     */
    public static Optional<HashAlgorithm> fromName(String name) {
        if (name == null) {
            return Optional.empty();
        }
        String n = name.strip().toUpperCase(Locale.ROOT);
        if (n.endsWith("SUMS")) {
            n = n.substring(0, n.length() - 4);
        } else if (n.endsWith("SUM")) {
            n = n.substring(0, n.length() - 3);
        }
        n = n.replace("SHA2-", "SHA").replace("SHA-2-", "SHA");
        // "SHA3-256" or "SHA3_256": never "SHA384", which also starts with SHA3.
        boolean sha3 = n.matches("SHA-?3[-_].*");
        if (sha3) {
            n = "SHA3" + n.substring(n.indexOf('3') + 1);
        }
        String rest = (sha3 ? n.substring(4) : n.startsWith("SHA") ? n.substring(3) : n).replace("-", "").replace("_", "");
        if (n.equals("MD5")) {
            return Optional.of(MD5);
        }
        if (!n.startsWith("SHA")) {
            return Optional.empty();
        }
        if (sha3) {
            return switch (rest) {
                case "256" -> Optional.of(SHA3_256);
                case "512" -> Optional.of(SHA3_512);
                case "384" -> Optional.of(SHA3_384);
                case "224" -> Optional.of(SHA3_224);
                default -> Optional.empty();
            };
        }
        return switch (rest) {
            case "1" -> Optional.of(SHA_1);
            case "256" -> Optional.of(SHA_256);
            case "512" -> Optional.of(SHA_512);
            case "384" -> Optional.of(SHA_384);
            case "224" -> Optional.of(SHA_224);
            case "512/256", "512256" -> Optional.of(SHA_512_256);
            default -> Optional.empty();
        };
    }

    /** The algorithms whose hashes have this many hex digits, to say what a hash of the wrong length might be. */
    public static java.util.List<HashAlgorithm> withHexLength(int length) {
        return Arrays.stream(values()).filter(a -> a.hexLength() == length).toList();
    }
}
