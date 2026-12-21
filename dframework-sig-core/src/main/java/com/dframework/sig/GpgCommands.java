package com.dframework.sig;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Every gpg command Signature Manager runs, as argument lists: never through a
 * shell, and with every file as a full path, so a name starting with a hyphen
 * can't be read as an option. None of them changes the person's keyring, and
 * none fetches a key from the internet.
 */
public final class GpgCommands {

    private GpgCommands() {
    }

    /** {@code gpg --version}: which gpg, and its keyring folder. */
    public static List<String> version(Gpg gpg) {
        return List.of(gpg.program().toString(), "--version");
    }

    /**
     * Checks a detached signature. With {@code homedir}, against that keyring
     * (a temporary one); without, against the person's own.
     * {@code --no-auto-check-trustdb} stops gpg rewriting the trust database,
     * and {@code --no-auto-key-retrieve} stops it fetching the signer's key,
     * even if gpg.conf asks for it.
     */
    public static List<String> verify(Gpg gpg, Path signature, Path file, Optional<Path> homedir) {
        List<String> c = start(gpg, homedir);
        c.addAll(List.of("--no-auto-check-trustdb", "--no-auto-key-retrieve", "--status-fd", "1", "--verify",
                full(signature), full(file)));
        return List.copyOf(c);
    }

    /** Imports a public key file into a temporary keyring, never the person's own. */
    public static List<String> importKey(Gpg gpg, Path temporaryHome, Path keyFile) {
        List<String> c = start(gpg, Optional.of(temporaryHome));
        c.addAll(List.of("--status-fd", "1", "--import", full(keyFile)));
        return List.copyOf(c);
    }

    /** Lists the keyring's public keys, or its private ones, in gpg's machine-readable form. */
    public static List<String> listKeys(Gpg gpg, boolean secret) {
        List<String> c = start(gpg, Optional.empty());
        c.addAll(List.of("--no-auto-check-trustdb", "--with-colons", "--fixed-list-mode", "--with-fingerprint",
                secret ? "--list-secret-keys" : "--list-keys"));
        return List.copyOf(c);
    }

    /**
     * Writes one public key out as text, to show it: only to the screen, and
     * only a public key. Private keys are never asked for.
     */
    public static List<String> showPublicKey(Gpg gpg, String fingerprint) {
        if (!fingerprint.matches("[0-9A-Fa-f]{16,64}")) {
            throw new IllegalArgumentException("Not a key fingerprint: " + fingerprint);
        }
        List<String> c = start(gpg, Optional.empty());
        c.addAll(List.of("--no-auto-check-trustdb", "--armor", "--export", fingerprint));
        return List.copyOf(c);
    }

    /**
     * gpgconf, beside gpg, to stop the agent gpg starts for a temporary
     * keyring and remove its socket folder, once the check is done.
     */
    public static java.util.Optional<Path> gpgconf(Gpg gpg) {
        String name = gpg.program().getFileName().toString();
        Path beside = gpg.program().resolveSibling(name.replaceFirst("^gpg2?", "gpgconf"));
        return java.nio.file.Files.isExecutable(beside) ? java.util.Optional.of(beside)
                : com.dframework.core.exec.CommandRunner.locate("gpgconf");
    }

    /** Stops every gpg program started for a temporary keyring. */
    public static List<String> stopAgents(Path gpgconf, Path temporaryHome) {
        return List.of(gpgconf.toString(), "--homedir", full(temporaryHome), "--kill", "all");
    }

    /** Removes the folder of sockets gpg made, outside the keyring, for a temporary keyring. */
    public static List<String> removeSocketFolder(Path gpgconf, Path temporaryHome) {
        return List.of(gpgconf.toString(), "--homedir", full(temporaryHome), "--remove-socketdir");
    }

    private static List<String> start(Gpg gpg, Optional<Path> homedir) {
        List<String> c = new ArrayList<>(List.of(gpg.program().toString(), "--batch", "--no-tty"));
        homedir.ifPresent(h -> {
            c.add("--homedir");
            c.add(full(h));
        });
        return c;
    }

    private static String full(Path p) {
        return p.toAbsolutePath().normalize().toString();
    }
}
