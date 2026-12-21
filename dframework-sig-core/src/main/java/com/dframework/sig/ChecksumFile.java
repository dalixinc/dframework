package com.dframework.sig;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * A checksum file such as SHA256SUMS, MD5SUMS, {@code file.iso.sha256} or
 * Fedora's {@code -CHECKSUM}: one hash per line, in the {@code sha256sum} or
 * the BSD style. Blank lines, lines starting with {@code #}, and the wrapping
 * of a file that's clearsigned with GPG are skipped.
 *
 * @param name    the file's name, which may say the algorithm ("SHA512SUMS")
 * @param entries its hashes, in order
 */
public record ChecksumFile(String name, List<ChecksumLine> entries) {

    /** More than this isn't read: a checksum file is a small text file, not a download. */
    public static final long MAX_BYTES = 1 << 20;

    public ChecksumFile {
        entries = List.copyOf(entries);
    }

    /**
     * Reads a checksum file, read-only.
     *
     * @throws IOException              if it can't be read, or is too big to be a checksum file
     * @throws IllegalArgumentException if it has no hashes in it: it isn't a checksum file
     */
    public static ChecksumFile read(Path file) throws IOException {
        String name = file.getFileName().toString();
        byte[] bytes;
        try (InputStream in = Files.newInputStream(file)) {
            bytes = in.readNBytes((int) MAX_BYTES + 1);
        }
        if (bytes.length > MAX_BYTES) {
            throw new IOException(name + " is bigger than 1 MB, so it isn't a checksum file.");
        }
        return parse(new String(bytes, StandardCharsets.UTF_8), name);
    }

    /** Reads a checksum file's text. {@code name} is the file's name, or "" for pasted text. */
    public static ChecksumFile parse(String text, String name) {
        List<ChecksumLine> entries = new ArrayList<>();
        boolean inSignature = false;
        for (String raw : text.lines().toList()) {
            String line = raw.strip();
            if (line.startsWith("-----BEGIN PGP SIGNATURE")) {
                inSignature = true;
            } else if (line.startsWith("-----END PGP SIGNATURE")) {
                inSignature = false;
                continue;
            }
            if (inSignature || line.isEmpty() || line.startsWith("#") || line.startsWith("-----")
                    || line.startsWith("Hash:")) {
                continue;
            }
            ChecksumLine.parse(line).ifPresent(entries::add);
        }
        if (entries.isEmpty()) {
            throw new IllegalArgumentException((name.isEmpty() ? "That" : name)
                    + " isn't a checksum file: it has no lines like \"<hash>  <file name>\" or "
                    + "\"SHA256 (<file name>) = <hash>\".");
        }
        return new ChecksumFile(name, entries);
    }

    /**
     * The line for {@code fileName}: by its name, exactly, then ignoring case;
     * or the only line, if the file has one line with no name.
     */
    public Optional<ChecksumLine> find(String fileName) {
        for (ChecksumLine e : entries) {
            if (e.fileName().equals(fileName)) {
                return Optional.of(e);
            }
        }
        for (ChecksumLine e : entries) {
            if (e.fileName().equalsIgnoreCase(fileName)) {
                return Optional.of(e);
            }
        }
        if (entries.size() == 1 && entries.get(0).name().isEmpty()) {
            return Optional.of(entries.get(0));
        }
        return Optional.empty();
    }

    /** The names it has hashes for, to say what's there when the chosen file isn't. */
    public List<String> names() {
        return entries.stream().map(ChecksumLine::fileName).filter(n -> !n.isEmpty()).distinct().toList();
    }

    /**
     * The algorithm it's most likely for: the one its name says (SHA512SUMS,
     * {@code .md5}), or its lines say, or the usual one for its hashes' length.
     */
    public Optional<HashAlgorithm> suggestedAlgorithm() {
        Optional<HashAlgorithm> byName = fromFileName(name);
        if (byName.isPresent()) {
            return byName;
        }
        List<HashAlgorithm> named = entries.stream().flatMap(e -> e.algorithm().stream()).distinct().toList();
        if (named.size() == 1) {
            return Optional.of(named.get(0));
        }
        List<Integer> lengths = entries.stream().map(e -> e.hex().length()).distinct().toList();
        return lengths.size() == 1 ? usual(lengths.get(0)) : Optional.empty();
    }

    /** The algorithm a checksum file's name says, as in "SHA256SUMS", "x.iso.sha512" or "MD5SUMS.txt". */
    public static Optional<HashAlgorithm> fromFileName(String fileName) {
        String n = fileName.toUpperCase(Locale.ROOT);
        if (n.endsWith(".TXT")) {
            n = n.substring(0, n.length() - 4);
        }
        int dot = n.lastIndexOf('.');
        Optional<HashAlgorithm> ext = dot >= 0 ? HashAlgorithm.fromName(n.substring(dot + 1)) : Optional.empty();
        return ext.isPresent() ? ext : HashAlgorithm.fromName(n);
    }

    /** The usual algorithm for a hash this long: SHA-256 for 64 hex digits, not SHA3-256. */
    public static Optional<HashAlgorithm> usual(int hexLength) {
        return switch (hexLength) {
            case 32 -> Optional.of(HashAlgorithm.MD5);
            case 40 -> Optional.of(HashAlgorithm.SHA_1);
            case 56 -> Optional.of(HashAlgorithm.SHA_224);
            case 64 -> Optional.of(HashAlgorithm.SHA_256);
            case 96 -> Optional.of(HashAlgorithm.SHA_384);
            case 128 -> Optional.of(HashAlgorithm.SHA_512);
            default -> Optional.empty();
        };
    }
}
