package com.dframework.sig;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.dframework.core.exec.CommandLines;

/**
 * The hash check in words, the same in both toolkits: the result, the terminal
 * command that does the same, and what goes in the audit log.
 */
public final class HashReport {

    /** A short, plain result line and how it reads. */
    public record Status(Tone tone, String headline, String text) {
    }

    public static final String IDLE = "Choose a file, then press Check. Paste the hash the publisher gives, or load "
            + "their checksum file, to compare with it.";

    /** The sentence above the command Under the hood. */
    public static final String CAPTION = "Signature Manager reads the file itself, in Java. In a terminal, this does the same:";

    private HashReport() {
    }

    /** The result, plainly. */
    public static Status status(HashCheck.Result r) {
        String name = name(r.file());
        return switch (r.outcome()) {
            case PASS -> new Status(Tone.GOOD, "Pass", name + "'s " + r.algorithm().label()
                    + " hash matches. The download is the file the publisher hashed.");
            case MISMATCH -> new Status(Tone.BAD, "Mismatch", name + "'s " + r.algorithm().label()
                    + " hash doesn't match. The download may be damaged or changed, or the hash is for another file. "
                    + "Don't use it until you know why.");
            case COMPUTED -> new Status(Tone.NEUTRAL, "Computed", "This is " + name + "'s " + r.algorithm().label()
                    + " hash. Paste the publisher's hash, or load their checksum file, to compare.");
            case CANCELLED -> new Status(Tone.WARNING, "Cancelled", "Stopped after " + size(r.bytes())
                    + ". There's no hash: a part of a file has a different one.");
            case UNREADABLE -> new Status(Tone.BAD, "Couldn't read", r.problem());
        };
    }

    /** How far a check has got: "1.2 GB of 4.0 GB". */
    public static String progress(long read, long size) {
        return size(read) + " of " + size(size);
    }

    /** A size in words: "512 bytes", "3.4 MB", "4.0 GB". */
    public static String size(long bytes) {
        if (bytes < 1024) {
            return bytes + (bytes == 1 ? " byte" : " bytes");
        }
        String[] units = {"KB", "MB", "GB", "TB"};
        double v = bytes;
        int u = -1;
        do {
            v /= 1024;
            u++;
        } while (v >= 1024 && u < units.length - 1);
        return String.format(java.util.Locale.ROOT, "%.1f %s", v, units[u]);
    }

    /**
     * The command that works out the same hash in a terminal here: sha256sum
     * on Linux, shasum on macOS and certutil on Windows, or openssl for the
     * hashes they don't have.
     */
    public static List<String> command(HashAlgorithm a, Path file, HostSystem system) {
        String f = file.toString();
        return switch (system) {
            case LINUX -> switch (a) {
                case SHA_256 -> List.of("sha256sum", f);
                case SHA_512 -> List.of("sha512sum", f);
                case SHA_384 -> List.of("sha384sum", f);
                case SHA_224 -> List.of("sha224sum", f);
                case SHA_1 -> List.of("sha1sum", f);
                case MD5 -> List.of("md5sum", f);
                default -> openssl(a, f);
            };
            case MACOS -> switch (a) {
                case SHA_256 -> List.of("shasum", "-a", "256", f);
                case SHA_512 -> List.of("shasum", "-a", "512", f);
                case SHA_384 -> List.of("shasum", "-a", "384", f);
                case SHA_224 -> List.of("shasum", "-a", "224", f);
                case SHA_1 -> List.of("shasum", "-a", "1", f);
                case SHA_512_256 -> List.of("shasum", "-a", "512256", f);
                case MD5 -> List.of("md5", f);
                default -> openssl(a, f);
            };
            case WINDOWS -> switch (a) {
                case SHA_256 -> List.of("certutil", "-hashfile", f, "SHA256");
                case SHA_512 -> List.of("certutil", "-hashfile", f, "SHA512");
                case SHA_384 -> List.of("certutil", "-hashfile", f, "SHA384");
                case SHA_1 -> List.of("certutil", "-hashfile", f, "SHA1");
                case MD5 -> List.of("certutil", "-hashfile", f, "MD5");
                default -> openssl(a, f);
            };
        };
    }

    private static List<String> openssl(HashAlgorithm a, String f) {
        String name = switch (a) {
            case SHA_512_256 -> "-sha512-256";
            case SHA_224 -> "-sha224";
            default -> "-" + a.javaName().toLowerCase(java.util.Locale.ROOT);
        };
        return List.of("openssl", "dgst", name, f);
    }

    /** {@link #command} as it would be typed. */
    public static String display(HashAlgorithm a, Path file, HostSystem system) {
        return CommandLines.display(command(a, file, system));
    }

    /** What the audit log records for a check: the file's name and size, never what's in it. */
    public static Map<String, Object> details(HashCheck.Result r, HostSystem system) {
        Map<String, Object> d = new LinkedHashMap<>();
        d.put("command", display(r.algorithm(), r.file(), system));
        d.put("file", r.file().toString());
        d.put("algorithm", r.algorithm().label());
        d.put("outcome", switch (r.outcome()) {
            case PASS -> "pass";
            case MISMATCH -> "mismatch";
            case COMPUTED -> "computed";
            case CANCELLED -> "cancelled";
            case UNREADABLE -> "couldn't read";
        });
        d.put("exitCode", r.outcome() == HashCheck.Outcome.PASS || r.outcome() == HashCheck.Outcome.COMPUTED ? 0 : 1);
        d.put("bytes", r.bytes());
        d.put("durationMs", r.durationMs());
        if (!r.computed().isEmpty()) {
            d.put("hash", r.computed());
        }
        if (!r.expected().isEmpty()) {
            d.put("expected", r.expected());
        }
        if (!r.problem().isEmpty()) {
            d.put("problem", r.problem());
        }
        return d;
    }

    private static String name(Path file) {
        Path n = file.getFileName();
        return n == null ? file.toString() : n.toString();
    }
}
