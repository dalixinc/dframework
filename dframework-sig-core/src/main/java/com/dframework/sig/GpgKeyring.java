package com.dframework.sig;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import com.dframework.core.exec.CommandLines;

/**
 * The keys on this computer's GPG keyring, read-only: listing them, and
 * showing a public key as text. Private keys are listed, so you can see
 * they're there, but never shown or written out.
 */
public final class GpgKeyring {

    /**
     * The keyring's keys: its public keys, then its private ones.
     *
     * @param problem why they couldn't be listed, or ""
     */
    public record Listing(List<GpgKey> keys, List<List<String>> commands, List<String> output, String problem,
            long durationMs) {
        public long publicCount() {
            return keys.stream().filter(k -> k.kind() == GpgKey.Kind.PUBLIC).count();
        }

        public long privateCount() {
            return keys.stream().filter(k -> k.kind() == GpgKey.Kind.PRIVATE).count();
        }
    }

    /**
     * A public key, as text.
     *
     * @param armour the key in ASCII armour, as {@code gpg --armor --export} gives it, or "" if it couldn't be had
     */
    public record Shown(GpgKey key, List<String> command, String armour, String problem) {
    }

    private GpgKeyring() {
    }

    /** Lists the keyring's public and private keys. Nothing is run if there's no keyring yet. */
    public static Listing list(Gpg gpg, GpgRunner runner, Path keyringHome, GpgListener listener) {
        long start = System.nanoTime();
        List<List<String>> commands = new ArrayList<>();
        List<String> output = new ArrayList<>();
        if (!Gpg.hasKeyring(keyringHome)) {
            return new Listing(List.of(), commands, output, GpgReport.noKeyring(keyringHome), 0);
        }
        List<GpgKey> keys = new ArrayList<>();
        for (boolean secret : new boolean[] {false, true}) {
            List<String> command = GpgCommands.listKeys(gpg, secret);
            commands.add(command);
            output.add("$ " + CommandLines.display(command));
            listener.started(command);
            try {
                GpgRunner.Run run = runner.run(command, line -> {
                    output.add(line);
                    listener.line(line);
                });
                listener.finished(command, run.outcome(), run.timedOut());
                if (run.timedOut() || run.cancelled()) {
                    return new Listing(keys, commands, output, run.timedOut()
                            ? "gpg took longer than " + runner.limit().toSeconds() + " seconds, so it was stopped."
                            : "Stopped.", millis(start));
                }
                keys.addAll(GpgKey.read(run.outcome().lines()));
            } catch (IOException e) {
                return new Listing(keys, commands, output, "gpg couldn't be started: " + e.getMessage(), millis(start));
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return new Listing(keys, commands, output, "Stopped.", millis(start));
            }
        }
        return new Listing(keys, commands, output, "", millis(start));
    }

    /** Shows a public key as text. A private key gives a problem instead: it's never written out. */
    public static Shown show(Gpg gpg, GpgRunner runner, GpgKey key, GpgListener listener) {
        if (key.kind() == GpgKey.Kind.PRIVATE) {
            return new Shown(key, List.of(), "", GpgReport.PRIVATE_NOT_SHOWN);
        }
        List<String> command = GpgCommands.showPublicKey(gpg, key.fingerprint());
        listener.started(command);
        try {
            GpgRunner.Run run = runner.run(command, listener::line);
            listener.finished(command, run.outcome(), run.timedOut());
            String text = String.join("\n", run.outcome().lines());
            int begin = text.indexOf("-----BEGIN PGP PUBLIC KEY BLOCK-----");
            int end = text.indexOf("-----END PGP PUBLIC KEY BLOCK-----");
            if (begin < 0 || end < 0) {
                return new Shown(key, command, "", "gpg didn't give the key: " + text.strip());
            }
            return new Shown(key, command, text.substring(begin, end + "-----END PGP PUBLIC KEY BLOCK-----".length())
                    + "\n", "");
        } catch (IOException e) {
            return new Shown(key, command, "", "gpg couldn't be started: " + e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new Shown(key, command, "", "Stopped.");
        }
    }

    /** Finds a key in a listing by fingerprint and kind. */
    public static Optional<GpgKey> find(Listing listing, String fingerprint, GpgKey.Kind kind) {
        return listing.keys().stream().filter(k -> k.kind() == kind && k.fingerprint().equals(fingerprint)).findFirst();
    }

    private static long millis(long start) {
        return (System.nanoTime() - start) / 1_000_000;
    }
}
