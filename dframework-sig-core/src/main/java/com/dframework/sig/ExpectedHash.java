package com.dframework.sig;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * The hash a download should have, cleaned up from whatever was pasted: the
 * hash alone, in upper or lower case; with spaces or colons between groups,
 * as some sites show it; a line from a checksum file, in either style; or
 * several lines of one, from which the chosen file's line is taken.
 *
 * @param hex       the hash, in lower case
 * @param fileName  the file name the text gave, if it gave one
 * @param algorithm the algorithm the text named, if it named one
 */
public record ExpectedHash(String hex, Optional<String> fileName, Optional<HashAlgorithm> algorithm) {

    /** What reading pasted text gave: a hash, or what's wrong with the text. */
    public sealed interface Reading {
    }

    /** Nothing was pasted: the check just works the hash out. */
    public record Empty() implements Reading {
    }

    /** A hash was found. */
    public record Found(ExpectedHash hash) implements Reading {
    }

    /** The text isn't a hash; {@code message} says why, plainly. */
    public record Problem(String message) implements Reading {
    }

    public static final String NOT_A_HASH = "That isn't a hash. Paste the hash itself, or a line from a checksum "
            + "file such as SHA256SUMS, or load the checksum file.";

    /**
     * Reads pasted text.
     *
     * @param chosenFile the name of the file being checked, to pick its line when several lines are pasted
     */
    public static Reading read(String text, Optional<String> chosenFile) {
        if (text == null || text.isBlank()) {
            return new Empty();
        }
        List<String> lines = text.lines().map(String::strip)
                .filter(l -> !l.isEmpty() && !l.startsWith("#")).toList();
        if (lines.size() > 1) {
            return several(text, chosenFile);
        }
        String line = lines.isEmpty() ? text.strip() : lines.get(0);
        // Grouped: "E3:B0:C4:42 …" or "e3b0 c442 …". Only hex and separators, so it can't be a sum line.
        if (line.matches("[0-9A-Fa-f]{2,}([\\s:\\-][0-9A-Fa-f]{2,})+")) {
            return found(new ExpectedHash(line.replaceAll("[\\s:\\-]", "").toLowerCase(Locale.ROOT),
                    Optional.empty(), Optional.empty()));
        }
        Optional<ChecksumLine> parsed = ChecksumLine.parse(line);
        if (parsed.isEmpty()) {
            return new Problem(NOT_A_HASH);
        }
        ChecksumLine c = parsed.get();
        return found(new ExpectedHash(c.hex(), c.fileName().isEmpty() ? Optional.empty() : Optional.of(c.fileName()),
                c.algorithm()));
    }

    private static Reading several(String text, Optional<String> chosenFile) {
        ChecksumFile file;
        try {
            file = ChecksumFile.parse(text, "");
        } catch (IllegalArgumentException e) {
            return new Problem(NOT_A_HASH);
        }
        if (chosenFile.isEmpty()) {
            return new Problem("That's several lines. Choose the file to check first, so its line can be found.");
        }
        Optional<ChecksumLine> mine = file.find(chosenFile.get());
        if (mine.isEmpty()) {
            return new Problem("None of those lines is for " + chosenFile.get() + ". They're for: "
                    + String.join(", ", file.names()) + ".");
        }
        ChecksumLine c = mine.get();
        return found(new ExpectedHash(c.hex(), Optional.of(c.fileName()),
                c.algorithm().or(file::suggestedAlgorithm)));
    }

    private static Reading found(ExpectedHash h) {
        int n = h.hex().length();
        if (HashAlgorithm.withHexLength(n).isEmpty()) {
            return new Problem("That's " + n + " hex digits, which isn't the length of any hash here. "
                    + "MD5 has 32, SHA-1 40, SHA-224 56, SHA-256 64, SHA-384 96 and SHA-512 128.");
        }
        return new Found(h);
    }

    /** What's wrong with checking this hash with {@code algorithm}, if anything: its length, or another named algorithm. */
    public Optional<String> problemWith(HashAlgorithm algorithm) {
        if (algorithm().isPresent() && algorithm().get() != algorithm) {
            return Optional.of("The pasted line is " + article(algorithm().get()) + " hash, not " + algorithm.label()
                    + ". Choose " + algorithm().get().label() + ".");
        }
        if (hex.length() != algorithm.hexLength()) {
            String could = HashAlgorithm.withHexLength(hex.length()).stream().map(HashAlgorithm::label)
                    .collect(Collectors.joining(" or "));
            return Optional.of("That hash has " + hex.length() + " hex digits, but " + article(algorithm) + " hash has "
                    + algorithm.hexLength() + ". It looks like " + could + ".");
        }
        return Optional.empty();
    }

    /** "a SHA-256" but "an MD5", as it's said aloud. */
    private static String article(HashAlgorithm a) {
        return (a == HashAlgorithm.MD5 ? "an " : "a ") + a.label();
    }

    /** A warning when the text named a file that isn't the one chosen. */
    public Optional<String> nameWarning(String chosenFile) {
        return fileName().filter(n -> !n.equals(chosenFile))
                .map(n -> "The pasted line is for " + n + ", but the file chosen is " + chosenFile
                        + ". Check it's the right hash.");
    }
}
