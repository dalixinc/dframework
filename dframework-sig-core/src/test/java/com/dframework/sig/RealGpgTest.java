package com.dframework.sig;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.dframework.core.exec.CommandRunner;

/**
 * Checks real signatures with the real gpg, if this computer has it. Every
 * keyring here is a throwaway one in a temporary folder: the publisher's,
 * where a key is made and a file signed, and the "person's", which checks.
 * The real keyring of whoever runs the tests is never used.
 */
class RealGpgTest {

    @TempDir
    static Path root;

    static Gpg gpg;
    static Path publisher;
    static Path person;
    static Path download;
    static Path signature;
    static Path publicKey;
    static Path strangerKey;

    @BeforeAll
    static void makeAKeyAndSignAFile() throws Exception {
        Optional<Gpg> found = Gpg.find(System.getenv(), HostSystem.current());
        assumeTrue(found.isPresent(), "gpg isn't installed here");
        gpg = found.get();
        publisher = keyring("publisher");
        person = keyring("person");
        Path stranger = keyring("stranger");
        download = Files.writeString(root.resolve("my download (1).iso"), "pretend this is an ISO\n");
        signature = root.resolve("my download (1).iso.asc");
        publicKey = root.resolve("publisher key.asc");
        strangerKey = root.resolve("stranger.asc");
        gpg(publisher, "--quick-gen-key", "Test Publisher <publisher@example.test>", "ed25519", "sign", "0");
        gpg(stranger, "--quick-gen-key", "Somebody Else <else@example.test>", "ed25519", "sign", "0");
        gpg(publisher, "--armor", "--detach-sign", "--output", signature.toString(), download.toString());
        gpg(publisher, "--armor", "--export", "--output", publicKey.toString());
        gpg(stranger, "--armor", "--export", "--output", strangerKey.toString());
        // The person has a keyring, with somebody else's key on it.
        gpg(person, "--import", strangerKey.toString());
        // The publisher's own keyring is settled, as one in use is: its trust database is up to date.
        gpg(publisher, "--check-trustdb");
        stop(stranger);
    }

    @AfterAll
    static void stopTheAgents() throws Exception {
        if (gpg != null) {
            stop(publisher);
            stop(person);
        }
        for (Path home : made) {
            SignatureCheck.deleteAll(home);
        }
    }

    /** Keyrings made for the tests, deleted afterwards. */
    private static final List<Path> made = new ArrayList<>();

    /**
     * A throwaway keyring, made as Signature Manager makes its temporary ones:
     * on macOS that's in /tmp, as gpg-agent's sockets need a short path.
     */
    private static Path keyring(String name) throws IOException {
        Path home = SignatureCheck.temporaryHome();
        made.add(home);
        return home;
    }

    private static void gpg(Path home, String... args) throws Exception {
        List<String> command = new ArrayList<>(List.of(gpg.program().toString(), "--batch", "--no-tty", "--homedir",
                home.toString(), "--pinentry-mode", "loopback", "--passphrase", ""));
        command.addAll(List.of(args));
        CommandRunner.Outcome o = new CommandRunner().run(command, line -> { });
        assertThat(o.exitCode()).as(String.join(" ", command) + "\n" + String.join("\n", o.lines())).isZero();
    }

    /** gpg starts an agent for a keyring with private keys; stop it, so it doesn't outlive the test. */
    private static void stop(Path home) throws Exception {
        Optional<Path> gpgconf = GpgCommands.gpgconf(gpg);
        if (gpgconf.isPresent()) {
            new CommandRunner().run(GpgCommands.stopAgents(gpgconf.get(), home), l -> { });
            new CommandRunner().run(GpgCommands.removeSocketFolder(gpgconf.get(), home), l -> { });
        }
    }

    private static GpgRunner runner(Path home) {
        return new GpgRunner(Map.of("GNUPGHOME", home.toString()));
    }

    private static SignatureCheck.Result check(Path home, Path file, Optional<Path> key) {
        return SignatureCheck.run(gpg, runner(home), new SignatureCheck.Request(file, signature, key), home,
                GpgListener.NONE);
    }

    /** Every file in a folder and its hash, to show nothing in it changed. */
    private static Map<String, String> contents(Path folder) throws Exception {
        Map<String, String> all = new TreeMap<>();
        try (Stream<Path> files = Files.walk(folder)) {
            for (Path p : files.filter(Files::isRegularFile).toList()) {
                if (p.getFileName().toString().startsWith("S.") || p.getFileName().toString().endsWith(".lock")) {
                    continue;   // the agent's sockets and gpg's lock files come and go
                }
                all.put(folder.relativize(p).toString(),
                        HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(p))));
            }
        }
        return all;
    }

    @Test
    void checksAgainstTheOwnKeyring() {
        SignatureCheck.Result r = check(publisher, download, Optional.empty());

        assertThat(r.verdict().outcome()).as(String.join("\n", r.output())).isEqualTo(GpgVerdict.Outcome.TRUSTED);
        assertThat(r.verdict().signer()).isEqualTo("Test Publisher <publisher@example.test>");
        assertThat(r.verdict().fingerprint()).hasSize(40);
        assertThat(r.verdict().signed()).isPresent();
        assertThat(r.temporaryKeyring()).isFalse();
        assertThat(r.commands()).singleElement().satisfies(c -> assertThat(c).contains("--verify"));
    }

    @Test
    void checksAgainstAChosenKeyFileInATemporaryKeyringAndLeavesTheOwnOneAlone() throws Exception {
        Map<String, String> before = contents(person);

        SignatureCheck.Result r = check(person, download, Optional.of(publicKey));

        assertThat(r.verdict().outcome()).as(String.join("\n", r.output())).isEqualTo(GpgVerdict.Outcome.NOT_TRUSTED);
        assertThat(r.temporaryKeyring()).isTrue();
        assertThat(GpgReport.status(r).headline()).isEqualTo("Good signature from the chosen key");
        // Import the key, check, then stop the temporary keyring's agent and remove its socket folder.
        assertThat(r.commands()).hasSizeGreaterThanOrEqualTo(2);
        assertThat(r.commands().get(0)).contains("--import");
        assertThat(r.commands().get(1)).contains("--verify");
        if (GpgCommands.gpgconf(gpg).isPresent()) {
            assertThat(r.commands().subList(2, r.commands().size())).extracting(c -> c.get(c.size() - 1))
                    .containsExactly("all", "--remove-socketdir");
        }
        Path temporary = Path.of(r.commands().get(0).get(r.commands().get(0).indexOf("--homedir") + 1));
        assertThat(temporary).doesNotExist();
        assertThat(temporary.getFileName().toString()).startsWith("dframework-sig-");
        assertThat(r.leftover()).isEmpty();
        assertThat(contents(person)).isEqualTo(before);
    }

    @Test
    void saysWhenTheTrustDatabaseNeedsUpdatingRatherThanUpdatingIt() throws Exception {
        Path fresh = keyring("fresh");
        gpg(fresh, "--quick-gen-key", "Fresh Key <fresh@example.test>", "ed25519", "sign", "0");
        Path sig = root.resolve("fresh.asc");
        gpg(fresh, "--armor", "--detach-sign", "--output", sig.toString(), download.toString());
        Map<String, String> before = contents(fresh);
        try {
            SignatureCheck.Result r = SignatureCheck.run(gpg, runner(fresh),
                    new SignatureCheck.Request(download, sig, Optional.empty()), fresh, GpgListener.NONE);

            assertThat(r.verdict().outcome()).isEqualTo(GpgVerdict.Outcome.NOT_TRUSTED);
            assertThat(GpgReport.status(r).tone()).isEqualTo(Tone.WARNING);
            assertThat(GpgReport.status(r).text()).contains("gpg --check-trustdb");
            assertThat(contents(fresh)).isEqualTo(before);
        } finally {
            stop(fresh);
        }
    }

    @Test
    void findsAChangedFileBad() throws Exception {
        Path changed = Files.writeString(root.resolve("changed.iso"), "pretend this is an ISO!\n");

        assertThat(check(publisher, changed, Optional.empty()).verdict().outcome()).isEqualTo(GpgVerdict.Outcome.BAD);
        assertThat(check(person, changed, Optional.of(publicKey)).verdict().outcome()).isEqualTo(GpgVerdict.Outcome.BAD);
    }

    @Test
    void saysWhenTheKeyIsntThere() throws Exception {
        Map<String, String> before = contents(person);

        SignatureCheck.Result own = check(person, download, Optional.empty());
        SignatureCheck.Result wrongKey = check(person, download, Optional.of(strangerKey));

        assertThat(own.verdict().outcome()).isEqualTo(GpgVerdict.Outcome.NO_KEY);
        assertThat(GpgReport.status(own).text()).contains("gpg doesn't have the public key");
        assertThat(wrongKey.verdict().outcome()).isEqualTo(GpgVerdict.Outcome.NO_KEY);
        assertThat(GpgReport.status(wrongKey).text()).startsWith("The chosen key file didn't make this signature");
        assertThat(contents(person)).isEqualTo(before);
    }

    @Test
    void refusesAKeyFileThatIsntAKey() throws Exception {
        Path notAKey = Files.writeString(root.resolve("notes.asc"), "just words\n");

        SignatureCheck.Result r = check(person, download, Optional.of(notAKey));

        assertThat(r.verdict().outcome()).isEqualTo(GpgVerdict.Outcome.COULDNT_CHECK);
        assertThat(r.verdict().why()).isEqualTo(GpgReport.notAKey(notAKey));
        assertThat(r.commands()).noneMatch(c -> c.contains("--verify"));
    }

    @Test
    void doesntRunGpgWhereThereIsNoKeyringYet() throws Exception {
        Path nothing = root.resolve("no keyring here");

        SignatureCheck.Result r = check(nothing, download, Optional.empty());

        assertThat(r.verdict().outcome()).isEqualTo(GpgVerdict.Outcome.NO_KEY);
        assertThat(r.verdict().why()).startsWith("There's no GPG keyring on this computer yet");
        assertThat(r.commands()).isEmpty();
        assertThat(nothing).doesNotExist();
        assertThat(GpgKeyring.list(gpg, runner(nothing), nothing, GpgListener.NONE).commands()).isEmpty();
        assertThat(nothing).doesNotExist();
    }

    @Test
    void saysAClearsignedFileIsntADetachedSignature() throws Exception {
        Path clear = root.resolve("clear.txt.asc");
        gpg(publisher, "--clearsign", "--output", clear.toString(), download.toString());

        SignatureCheck.Result r = SignatureCheck.run(gpg, runner(publisher),
                new SignatureCheck.Request(download, clear, Optional.empty()), publisher, GpgListener.NONE);

        assertThat(r.verdict().why()).isEqualTo(GpgReport.CLEARSIGNED);
        assertThat(r.commands()).isEmpty();
    }

    @Test
    void listsTheKeyringsPublicAndPrivateKeysAndShowsOnlyPublicOnes() throws Exception {
        Map<String, String> before = contents(publisher);

        GpgKeyring.Listing l = GpgKeyring.list(gpg, runner(publisher), publisher, GpgListener.NONE);

        assertThat(l.problem()).isEmpty();
        assertThat(l.keys()).extracting(GpgKey::kind).containsExactly(GpgKey.Kind.PUBLIC, GpgKey.Kind.PRIVATE);
        assertThat(l.keys()).allSatisfy(k -> assertThat(k.owner()).isEqualTo("Test Publisher <publisher@example.test>"));
        GpgKeyring.Shown shown = GpgKeyring.show(gpg, runner(publisher), l.keys().get(0), GpgListener.NONE);
        assertThat(shown.problem()).isEmpty();
        assertThat(shown.armour()).startsWith("-----BEGIN PGP PUBLIC KEY BLOCK-----")
                .endsWith("-----END PGP PUBLIC KEY BLOCK-----\n").doesNotContain("PRIVATE");
        GpgKeyring.Shown secret = GpgKeyring.show(gpg, runner(publisher), l.keys().get(1), GpgListener.NONE);
        assertThat(secret.armour()).isEmpty();
        assertThat(secret.command()).isEmpty();
        assertThat(secret.problem()).isEqualTo(GpgReport.PRIVATE_NOT_SHOWN);
        assertThat(contents(publisher)).isEqualTo(before);
    }

    @Test
    void stopsGpgAfterTheTimeLimit() throws Exception {
        assumeTrue(HostSystem.current() != HostSystem.WINDOWS, "uses a shell script standing in for gpg");
        Path slow = root.resolve("slow-gpg");
        Files.writeString(slow, "#!/bin/sh\nexec sleep 30\n");
        assertThat(slow.toFile().setExecutable(true)).isTrue();
        Files.createDirectories(root.resolve("slow-home"));
        Files.writeString(root.resolve("slow-home").resolve("pubring.kbx"), "");
        long start = System.nanoTime();

        SignatureCheck.Result r = SignatureCheck.run(new Gpg(slow, ""), new GpgRunner(Map.of(), Duration.ofMillis(300)),
                new SignatureCheck.Request(download, signature, Optional.empty()), root.resolve("slow-home"),
                GpgListener.NONE);

        assertThat(r.verdict().outcome()).isEqualTo(GpgVerdict.Outcome.TIMED_OUT);
        assertThat(TimeUnit.NANOSECONDS.toSeconds(System.nanoTime() - start)).isLessThan(10);
        assertThat(GpgReport.status(r).headline()).isEqualTo("Took too long");
    }

    @Test
    void stopsWhenAskedAndStillDeletesTheTemporaryKeyring() throws Exception {
        assumeTrue(HostSystem.current() != HostSystem.WINDOWS, "uses a shell script standing in for gpg");
        Path slow = root.resolve("slow-import-gpg");
        Files.writeString(slow, "#!/bin/sh\nexec sleep 30\n");
        assertThat(slow.toFile().setExecutable(true)).isTrue();
        GpgRunner runner = new GpgRunner(Map.of());
        List<List<String>> started = new ArrayList<>();
        GpgListener listener = new GpgListener() {
            @Override
            public void started(List<String> command) {
                started.add(command);
                Thread.ofVirtual().start(() -> {
                    try {
                        Thread.sleep(200);
                    } catch (InterruptedException e) {
                        return;
                    }
                    runner.cancel();
                });
            }
        };

        SignatureCheck.Result r = SignatureCheck.run(new Gpg(slow, ""), runner,
                new SignatureCheck.Request(download, signature, Optional.of(publicKey)), person, listener);

        assertThat(r.verdict().outcome()).isEqualTo(GpgVerdict.Outcome.CANCELLED);
        Path temporary = Path.of(started.get(0).get(started.get(0).indexOf("--homedir") + 1));
        assertThat(temporary).doesNotExist();
    }
}
