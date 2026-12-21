package com.dframework.sig;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * What a publisher usually puts beside a download: its signature
 * ({@code file.asc}, {@code .sig} or {@code .gpg}) and its checksum file
 * ({@code file.sha256}, or SHA256SUMS for the whole folder). These are only
 * offered: nothing is loaded until someone chooses it.
 */
public final class Beside {

    private static final List<String> SIGNATURES = List.of(".asc", ".sig", ".gpg");
    private static final List<String> OWN_CHECKSUMS = List.of(".sha256", ".sha512", ".sha384", ".sha224", ".sha1",
            ".md5", ".sha256sum", ".sha512sum", ".md5sum", ".sha256.txt", ".sha512.txt", ".md5.txt");
    private static final Set<String> FOLDER_CHECKSUMS = Set.of("sha256sums", "sha512sums", "sha384sums",
            "sha224sums", "sha1sums", "md5sums", "sha256sums.txt", "sha512sums.txt", "md5sums.txt", "checksum",
            "checksums", "checksums.txt", "sha256sum.txt", "sha512sum.txt", "md5sum.txt",
            // Node.js's names.
            "shasums256.txt", "shasums.txt");
    /** A folder with more than this many files isn't looked through. */
    private static final int MAX_LOOKED_AT = 5_000;

    private Beside() {
    }

    /** The signature files beside {@code file}, such as {@code file.asc}, first found first. */
    public static List<Path> signatures(Path file) {
        return existing(file, SIGNATURES);
    }

    /**
     * The checksum files beside {@code file}: its own ({@code file.sha256})
     * first, then the folder's (SHA256SUMS, or a name ending {@code -CHECKSUM}).
     */
    public static List<Path> checksums(Path file) {
        List<Path> found = new ArrayList<>(existing(file, OWN_CHECKSUMS));
        Path folder = file.toAbsolutePath().getParent();
        if (folder == null) {
            return found;
        }
        List<Path> shared = new ArrayList<>();
        int looked = 0;
        try (DirectoryStream<Path> files = Files.newDirectoryStream(folder)) {
            for (Path p : files) {
                if (++looked > MAX_LOOKED_AT) {
                    break;
                }
                String n = p.getFileName().toString().toLowerCase(Locale.ROOT);
                if ((FOLDER_CHECKSUMS.contains(n) || n.endsWith("-checksum") || n.endsWith("-checksums"))
                        && Files.isRegularFile(p)) {
                    shared.add(p);
                }
            }
        } catch (IOException | SecurityException e) {
            // Offering is a convenience: a folder that can't be listed just offers nothing.
        }
        shared.sort(null);
        found.addAll(shared);
        return found;
    }

    private static List<Path> existing(Path file, List<String> endings) {
        String name = file.getFileName().toString();
        return endings.stream().map(e -> file.resolveSibling(name + e)).filter(Files::isRegularFile).toList();
    }
}
