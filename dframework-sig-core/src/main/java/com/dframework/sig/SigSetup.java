package com.dframework.sig;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.dframework.core.exec.CommandLines;
import com.dframework.core.exec.CommandRunner;

/**
 * What both screens need to know about this computer: its kind, its
 * environment (tests point {@code GNUPGHOME} at a throwaway keyring), the gpg
 * found, and the keyring folder.
 */
public record SigSetup(Map<String, String> environment, HostSystem system) {

    /** Stands for the file in a command shown before one is chosen. */
    public static final String FILE = "FILE";

    /** Stands for the signature file in a command shown before one is chosen. */
    public static final String SIGNATURE = "SIGNATURE";

    public SigSetup {
        environment = Map.copyOf(environment);
    }

    /** This computer's. */
    public static SigSetup current() {
        return new SigSetup(System.getenv(), HostSystem.current());
    }

    /** The extra environment gpg runs with: only {@code GNUPGHOME}, when it's set. */
    public Map<String, String> gpgEnvironment() {
        String home = environment.get("GNUPGHOME");
        return home == null ? Map.of() : Map.of("GNUPGHOME", home);
    }

    /** A runner for one check, with the time limit. */
    public GpgRunner runner() {
        return new GpgRunner(gpgEnvironment());
    }

    /** The person's keyring folder. */
    public Path keyringHome() {
        return Gpg.keyringHome(environment, system);
    }

    /**
     * Finds gpg and asks its version. Runs a command, so call it off the
     * screen's thread.
     */
    public Optional<Gpg> findGpg() {
        Optional<Gpg> found = Gpg.find(environment, system);
        if (found.isEmpty()) {
            return found;
        }
        try {
            CommandRunner.Outcome o = new CommandRunner(50).run(GpgCommands.version(found.get()), gpgEnvironment(),
                    l -> { });
            return Optional.of(found.get().withVersionFrom(o.lines()));
        } catch (java.io.IOException e) {
            return Optional.empty();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return found;
        }
    }

    /** Which gpg, and which keyring, in words, for Under the hood. */
    public String describe(Optional<Gpg> gpg) {
        Path home = keyringHome();
        String keyring = "Your keyring: " + home + (Gpg.hasKeyring(home) ? "." : " (there's none yet).");
        return gpg.map(g -> "gpg: " + g.program() + (g.version().isEmpty() ? "" : ", " + g.version()) + ". " + keyring)
                .orElse("gpg isn't installed here. " + keyring);
    }

    /** The verify command, as it will run, for Under the hood before anything has. */
    public String previewVerify(Optional<Gpg> gpg, Path file, Path signature, Optional<Path> key) {
        Gpg g = gpg.orElse(new Gpg(Path.of("gpg"), ""));
        List<String> c = GpgCommands.verify(g, signature, file,
                key.map(k -> Path.of(System.getProperty("java.io.tmpdir"), "dframework-sig-…")));
        // Placeholders stay as they are, not made into full paths.
        return CommandLines.display(c.stream().map(a -> a.equals(Path.of(FILE).toAbsolutePath().normalize().toString())
                ? FILE : a.equals(Path.of(SIGNATURE).toAbsolutePath().normalize().toString()) ? SIGNATURE : a).toList());
    }

    /** The command that lists the public keys, for Under the hood. */
    public String previewList(Optional<Gpg> gpg) {
        return CommandLines.display(GpgCommands.listKeys(gpg.orElse(new Gpg(Path.of("gpg"), "")), false));
    }
}
