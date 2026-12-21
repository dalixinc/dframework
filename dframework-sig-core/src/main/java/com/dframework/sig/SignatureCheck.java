package com.dframework.sig;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Checks a detached GPG signature with the gpg on this computer.
 *
 * <ul>
 * <li><b>Against the person's keyring</b>, when no public key file is chosen.
 *     Nothing is changed there: not the keys, not the trust database.
 * <li><b>Against a chosen public key file</b>, in a temporary keyring: a fresh
 *     folder only this user can open, holding only that key. It's deleted
 *     afterwards, whatever happened, so the person's own keyring is never
 *     touched.
 * </ul>
 */
public final class SignatureCheck {

    /**
     * What a check found.
     *
     * @param temporaryKeyring whether a chosen key file was used, in a temporary keyring
     * @param commands         the gpg commands run, in order
     * @param output           everything gpg printed, each command's output after a "$ command" line
     * @param leftover         a temporary folder that couldn't be deleted, if any (it never should be)
     */
    public record Result(GpgVerdict verdict, boolean temporaryKeyring, List<List<String>> commands, List<String> output,
            long durationMs, Optional<Path> leftover) {
    }

    /** The files to check. */
    public record Request(Path file, Path signature, Optional<Path> publicKey) {
    }

    private SignatureCheck() {
    }

    /**
     * Runs a check on this thread. {@code keyringHome} is the person's
     * keyring folder, which must already hold a keyring when no key file is
     * chosen (gpg would otherwise make one).
     */
    public static Result run(Gpg gpg, GpgRunner runner, Request request, Path keyringHome, GpgListener listener) {
        long start = System.nanoTime();
        List<List<String>> commands = new ArrayList<>();
        List<String> output = new ArrayList<>();
        Optional<String> problem = FileCheck.problem(request.file(), "the file to check")
                .or(() -> FileCheck.problem(request.signature(), "the signature file"))
                .or(() -> request.publicKey().flatMap(k -> FileCheck.problem(k, "the public key file")))
                .or(() -> inlineSignature(request.signature()));
        if (problem.isPresent()) {
            return new Result(GpgVerdict.of(GpgVerdict.Outcome.COULDNT_CHECK, problem.get()),
                    request.publicKey().isPresent(), commands, output, 0, Optional.empty());
        }
        if (request.publicKey().isEmpty()) {
            if (!Gpg.hasKeyring(keyringHome)) {
                return new Result(GpgVerdict.of(GpgVerdict.Outcome.NO_KEY, GpgReport.noKeyring(keyringHome)), false,
                        commands, output, 0, Optional.empty());
            }
            listener.note(GpgReport.CHECKING_KEYRING);
            GpgVerdict v = verify(gpg, runner, GpgCommands.verify(gpg, request.signature(), request.file(),
                    Optional.empty()), commands, output, listener);
            return new Result(v, false, commands, output, millis(start), Optional.empty());
        }
        Path key = request.publicKey().get();
        Path temporary = null;
        try {
            temporary = temporaryHome();
            listener.note(GpgReport.temporaryNote(key));
            GpgVerdict imported = importKey(gpg, runner, temporary, key, commands, output, listener);
            if (imported != null) {
                return new Result(imported, true, commands, output, millis(start), Optional.empty());
            }
            GpgVerdict v = verify(gpg, runner, GpgCommands.verify(gpg, request.signature(), request.file(),
                    Optional.of(temporary)), commands, output, listener);
            return new Result(v, true, commands, output, millis(start), Optional.empty());
        } catch (IOException e) {
            return new Result(GpgVerdict.of(GpgVerdict.Outcome.COULDNT_CHECK,
                    "Couldn't make a temporary keyring: " + e.getMessage()), true, commands, output, millis(start),
                    Optional.empty());
        } finally {
            if (temporary != null) {
                tidy(gpg, temporary, commands, output, listener);
                Optional<Path> left = deleteAll(temporary);
                if (left.isPresent()) {
                    output.add("Couldn't delete the temporary keyring at " + left.get() + ".");
                }
            }
        }
    }

    /**
     * gpg may start its agent for the temporary keyring, which would outlive
     * it, and makes a folder for its sockets elsewhere: stop the one and remove
     * the other. A fresh runner, so this happens even after Stop.
     */
    private static void tidy(Gpg gpg, Path temporary, List<List<String>> commands, List<String> output,
            GpgListener listener) {
        Optional<Path> gpgconf = GpgCommands.gpgconf(gpg);
        if (gpgconf.isEmpty()) {
            return;
        }
        GpgRunner tidier = new GpgRunner(java.util.Map.of(), java.time.Duration.ofSeconds(10));
        for (List<String> command : List.of(GpgCommands.stopAgents(gpgconf.get(), temporary),
                GpgCommands.removeSocketFolder(gpgconf.get(), temporary))) {
            try {
                run(tidier, command, commands, output, listener);
            } catch (IOException e) {
                output.add("Couldn't run " + gpgconf.get() + ": " + e.getMessage());
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }

    /** Clearsigned or inline-signed files aren't checked in this version: say so, rather than let gpg puzzle. */
    static Optional<String> inlineSignature(Path signature) {
        byte[] head;
        try (InputStream in = Files.newInputStream(signature)) {
            head = in.readNBytes(4096);
        } catch (IOException e) {
            return Optional.of(signature + " couldn't be read: " + e.getMessage());
        }
        String text = new String(head, StandardCharsets.ISO_8859_1);
        if (text.contains("-----BEGIN PGP SIGNED MESSAGE-----")) {
            return Optional.of(GpgReport.CLEARSIGNED);
        }
        if (text.contains("-----BEGIN PGP MESSAGE-----")) {
            return Optional.of(GpgReport.INLINE);
        }
        return Optional.empty();
    }

    private static GpgVerdict importKey(Gpg gpg, GpgRunner runner, Path home, Path key, List<List<String>> commands,
            List<String> output, GpgListener listener) {
        List<String> command = GpgCommands.importKey(gpg, home, key);
        GpgRunner.Run run;
        try {
            run = run(runner, command, commands, output, listener);
        } catch (IOException e) {
            return GpgVerdict.of(GpgVerdict.Outcome.COULDNT_CHECK, "gpg couldn't be started: " + e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return GpgVerdict.of(GpgVerdict.Outcome.CANCELLED, "");
        }
        if (run.timedOut()) {
            return GpgVerdict.of(GpgVerdict.Outcome.TIMED_OUT, "");
        }
        if (run.cancelled()) {
            return GpgVerdict.of(GpgVerdict.Outcome.CANCELLED, "");
        }
        boolean importedOne = run.outcome().lines().stream().anyMatch(l -> l.startsWith("[GNUPG:] IMPORT_OK "));
        if (!importedOne) {
            return GpgVerdict.of(GpgVerdict.Outcome.COULDNT_CHECK, GpgReport.notAKey(key));
        }
        return null;
    }

    private static GpgVerdict verify(Gpg gpg, GpgRunner runner, List<String> command, List<List<String>> commands,
            List<String> output, GpgListener listener) {
        try {
            GpgRunner.Run run = run(runner, command, commands, output, listener);
            if (run.timedOut()) {
                return GpgVerdict.of(GpgVerdict.Outcome.TIMED_OUT, "");
            }
            if (run.cancelled()) {
                return GpgVerdict.of(GpgVerdict.Outcome.CANCELLED, "");
            }
            return GpgVerdict.read(run.outcome().lines());
        } catch (IOException e) {
            return GpgVerdict.of(GpgVerdict.Outcome.COULDNT_CHECK, "gpg couldn't be started: " + e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return GpgVerdict.of(GpgVerdict.Outcome.CANCELLED, "");
        }
    }

    private static GpgRunner.Run run(GpgRunner runner, List<String> command, List<List<String>> commands,
            List<String> output, GpgListener listener) throws IOException, InterruptedException {
        commands.add(command);
        output.add("$ " + com.dframework.core.exec.CommandLines.display(command));
        listener.started(command);
        GpgRunner.Run run = runner.run(command, line -> {
            output.add(line);
            listener.line(line);
        });
        listener.finished(command, run.outcome(), run.timedOut());
        return run;
    }

    /**
     * A fresh folder for a temporary keyring, which only this user can open
     * where the system allows it. On macOS it's made in {@code /tmp}: gpg-agent
     * keeps its sockets in the keyring folder there, and a socket's path may be
     * at most 104 characters, which Java's usual temporary folder
     * ({@code /var/folders/...}) leaves too little room for.
     *
     * @throws IOException if the folder can't be made
     */
    public static Path temporaryHome() throws IOException {
        Path parent = HostSystem.current() == HostSystem.MACOS && Files.isDirectory(Path.of("/tmp"))
                && Files.isWritable(Path.of("/tmp")) ? Path.of("/tmp") : null;
        if (FileSystems.getDefault().supportedFileAttributeViews().contains("posix")) {
            var owner = PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rwx------"));
            return parent == null ? Files.createTempDirectory("dframework-sig-", owner)
                    : Files.createTempDirectory(parent, "dframework-sig-", owner);
        }
        return Files.createTempDirectory("dframework-sig-");
    }

    /**
     * Deletes a folder and everything in it, trying again briefly while
     * Windows still holds a file open.
     *
     * @return the folder, if anything is left
     */
    public static Optional<Path> deleteAll(Path folder) {
        for (int attempt = 0; attempt < 3; attempt++) {
            try (Stream<Path> all = Files.walk(folder)) {
                for (Path p : all.sorted(Comparator.reverseOrder()).toList()) {
                    Files.deleteIfExists(p);
                }
            } catch (IOException e) {
                // gpg may still hold a file for a moment on Windows: try again.
            }
            if (!Files.exists(folder)) {
                return Optional.empty();
            }
            try {
                Thread.sleep(200);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                break;
            }
        }
        return Files.exists(folder) ? Optional.of(folder) : Optional.empty();
    }

    private static long millis(long start) {
        return (System.nanoTime() - start) / 1_000_000;
    }
}
