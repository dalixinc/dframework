package com.dframework.sig.fx;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import java.util.prefs.Preferences;

import javafx.application.Platform;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.dframework.core.audit.AuditLog;
import com.dframework.core.exec.CommandRunner;
import com.dframework.core.plugin.PluginCommand;
import com.dframework.fx.plugin.FxPluginHost;
import com.dframework.fx.plugin.FxPluginPane;
import com.dframework.sig.Gpg;
import com.dframework.sig.GpgCommands;
import com.dframework.sig.GpgKey;
import com.dframework.sig.HashAlgorithm;
import com.dframework.sig.HostSystem;
import com.dframework.sig.SigInfo;
import com.dframework.sig.SigSetup;
import com.dframework.sig.SignatureCheck;

class SigPluginTest {

    private static final String ABC_SHA256 = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";

    // A throwaway settings root, so the tests never touch the user's real plugin settings.
    private final Preferences settings = Preferences.userRoot().node("com/dframework/test/sig-fx-" + UUID.randomUUID());
    private final AuditLog audit = AuditLog.inMemory();
    private final FxPluginHost host = new FxPluginHost(audit, settings);
    private final List<Path> keyrings = new ArrayList<>();

    @TempDir
    Path dir;

    @BeforeAll
    static void startJavaFx() {
        try {
            Platform.startup(() -> { });
            Platform.setImplicitExit(false);
        } catch (IllegalStateException alreadyRunning) {
            // fine
        } catch (RuntimeException | UnsatisfiedLinkError noDisplay) {
            assumeTrue(false, "JavaFX can't start here: " + noDisplay);
        }
    }

    @AfterEach
    void cleanUp() throws Exception {
        onFx(() -> {
            host.disposeAll();
            return null;
        });
        settings.removeNode();
        Optional<Path> gpgconf = Gpg.find(System.getenv(), HostSystem.current()).flatMap(GpgCommands::gpgconf);
        for (Path home : keyrings) {
            if (gpgconf.isPresent()) {
                new CommandRunner().run(GpgCommands.stopAgents(gpgconf.get(), home), l -> { });
                new CommandRunner().run(GpgCommands.removeSocketFolder(gpgconf.get(), home), l -> { });
            }
            SignatureCheck.deleteAll(home);
        }
    }

    private static <T> T onFx(Callable<T> work) throws Exception {
        FutureTask<T> task = new FutureTask<>(work);
        Platform.runLater(task);
        return task.get(60, TimeUnit.SECONDS);   // generous: a busy parallel build can hold up the JavaFX thread
    }

    private static void run(Runnable work) throws Exception {
        onFx(() -> {
            work.run();
            return null;
        });
    }

    /** The view, with GNUPGHOME pointing at a throwaway keyring folder, never the real one. */
    private SigView view(Path keyring) throws Exception {
        SigSetup setup = new SigSetup(Map.of("GNUPGHOME", keyring.toString(), "PATH",
                System.getenv().getOrDefault("PATH", "")), HostSystem.current());
        return onFx(() -> {
            FxPluginPane pane = host.mount(new SigPlugin(setup));
            pane.start();
            assertThat(pane.isFailed()).as("view built").isFalse();
            return (SigView) pane.getView().orElseThrow();
        });
    }

    private static void await(SigView view, Predicate<SigView> done) throws Exception {
        long deadline = System.currentTimeMillis() + 60_000;
        while (!onFx(() -> done.test(view))) {
            assertThat(System.currentTimeMillis()).as("waited too long").isLessThan(deadline);
            Thread.sleep(50);
        }
    }

    private List<AuditLog.Entry> recorded(String action) {
        return audit.recent(SigInfo.ID).stream().filter(e -> e.action().equals(action)).toList();
    }

    @Test
    void isFoundByTheHostWithTheSameIdAsTheSwingPlugin() {
        assertThat(FxPluginHost.discover()).anySatisfy(p -> {
            assertThat(p).isInstanceOf(SigPlugin.class);
            assertThat(p.id()).isEqualTo("com.dframework.sig");
            assertThat(p.name()).isEqualTo("Signature Manager");
            assertThat(p.iconId()).isEqualTo("shield");
        });
    }

    @Test
    void offersItsActionsInThePalette() throws Exception {
        view(dir.resolve("keyring"));

        assertThat(host.getCommands()).extracting(PluginCommand::name).containsExactly("Choose File to Check",
                "Check Hash", "Copy Computed Hash", "Load Checksum File", "Verify Signature", "Copy Fingerprint",
                "Show Keyring Keys", "Stop", "Show or Hide Under the Hood");
    }

    @Test
    void checksAHashPassAndMismatchAndRecordsEach() throws Exception {
        Path file = Files.writeString(dir.resolve("abc download.txt"), "abc");
        SigView view = view(dir.resolve("keyring"));

        run(() -> {
            view.chooseFile(file);
            view.hash.setExpected(ABC_SHA256.toUpperCase() + "  abc download.txt");
            view.checkHash();
        });
        await(view, v -> !v.hash.isBusy());
        assertThat(onFx(view.hash::headlineText)).isEqualTo("Pass");
        assertThat(onFx(view.hash::computedHash)).isEqualTo(ABC_SHA256);
        assertThat(onFx(view::underTheHoodCommand)).contains("abc download.txt");

        run(() -> {
            view.hash.setExpected("0".repeat(64));
            view.checkHash();
        });
        await(view, v -> !v.hash.isBusy());
        assertThat(onFx(view.hash::headlineText)).isEqualTo("Mismatch");
        assertThat(recorded(SigInfo.HASH_ACTION)).extracting(e -> e.details().get("outcome"))
                .containsExactlyInAnyOrder("pass", "mismatch");
    }

    @Test
    void warnsAboutMd5AndNotesSha1AndRemembersTheChoice() throws Exception {
        SigView view = view(dir.resolve("keyring"));

        run(() -> view.hash.setAlgorithm(HashAlgorithm.MD5));
        assertThat(onFx(view.hash::cautionText)).contains("MD5 is a weak, deprecated hash");
        run(() -> view.hash.setAlgorithm(HashAlgorithm.SHA_1));
        assertThat(onFx(view.hash::cautionText)).contains("SHA-1 can be fooled on purpose");
        run(() -> view.hash.setAlgorithm(HashAlgorithm.SHA3_512));
        assertThat(onFx(view.hash::cautionText)).isEmpty();
        assertThat(settings.node(SigInfo.ID).get("algorithm", "")).isEqualTo("SHA3-512");
    }

    @Test
    void offersAndLoadsTheChecksumFileBesideTheDownload() throws Exception {
        Path file = Files.writeString(dir.resolve("abc.iso"), "abc");
        Path sums = Files.writeString(dir.resolve("SHA256SUMS"), "1".repeat(64) + "  other.iso\n" + ABC_SHA256
                + " *abc.iso\n");
        SigView view = view(dir.resolve("keyring"));

        run(() -> {
            view.chooseFile(file);
            view.hash.loadChecksums(sums);
            view.checkHash();
        });
        await(view, v -> !v.hash.isBusy());

        assertThat(onFx(view.hash::checksumEntries)).isEqualTo(2);
        assertThat(onFx(view.hash::headlineText)).isEqualTo("Pass");
    }

    @Test
    void verifiesWithoutAKeyringByRefusingToMakeOne() throws Exception {
        assumeTrue(Gpg.find(System.getenv(), HostSystem.current()).isPresent(), "gpg isn't installed here");
        Path keyring = dir.resolve("no keyring");
        Path file = Files.writeString(dir.resolve("a.iso"), "a");
        Path sig = Files.writeString(dir.resolve("a.iso.asc"), "-----BEGIN PGP SIGNATURE-----\n\n-----END PGP SIGNATURE-----\n");
        SigView view = view(keyring);
        await(view, v -> v.gpg.gpgKnown());
        assertThat(onFx(view::whichGpgText)).contains(keyring.toString());

        run(() -> {
            view.chooseFile(file);
            view.verify();
        });
        await(view, v -> !v.gpg.isBusy() && v.gpg.lastResult().isPresent());

        assertThat(onFx(view.gpg::headlineText)).isEqualTo("Signing key not found");
        assertThat(keyring).doesNotExist();
        assertThat(recorded(SigInfo.VERIFY_ACTION)).singleElement()
                .satisfies(e -> assertThat(e.details()).containsEntry("signature", sig.toString())
                        .containsEntry("temporaryKeyring", "false"));
        run(() -> view.gpg.setKey(Optional.of(sig)));
        assertThat(onFx(view.gpg::keyNoteText)).contains("temporary keyring", "not touched");
    }

    @Test
    void listsTheKeyringsKeysWithAKeyForPublicAndAPadlockForPrivate() throws Exception {
        Optional<Gpg> gpg = Gpg.find(System.getenv(), HostSystem.current());
        assumeTrue(gpg.isPresent(), "gpg isn't installed here");
        // Made as Signature Manager makes a temporary keyring: only this user can open it, and on macOS in /tmp,
        // as gpg-agent's sockets need a short path. Deleted after the test.
        Path keyring = SignatureCheck.temporaryHome();
        keyrings.add(keyring);
        CommandRunner.Outcome made = new CommandRunner().run(List.of(gpg.get().program().toString(), "--batch",
                "--no-tty", "--homedir", keyring.toString(), "--pinentry-mode", "loopback", "--passphrase", "",
                "--quick-gen-key", "Key Owner <owner@example.test>", "ed25519", "sign", "0"), l -> { });
        assertThat(made.exitCode()).isZero();
        SigView view = view(keyring);
        await(view, v -> v.gpg.gpgKnown());

        run(view::showKeys);
        await(view, v -> !v.keys.isBusy() && !v.keys.keys().isEmpty());

        List<GpgKey> keys = onFx(view.keys::keys);
        assertThat(keys).extracting(GpgKey::kind).containsExactly(GpgKey.Kind.PUBLIC, GpgKey.Kind.PRIVATE);
        assertThat(onFx(view.keys::statusText)).startsWith("1 public key and 1 private key on your keyring.");
        assertThat(KeysTab.iconId(keys.get(0))).isEqualTo("key");
        assertThat(KeysTab.iconId(keys.get(1))).isEqualTo("lock");

        KeyWindow pub = onFx(() -> KeyWindow.build(view, gpg.get(), keys.get(0), ZoneOffset.UTC));
        long deadline = System.currentTimeMillis() + 30_000;
        while (!onFx(pub::keyText).startsWith("-----BEGIN PGP PUBLIC KEY BLOCK-----")) {
            assertThat(System.currentTimeMillis()).as(onFx(pub::keyText)).isLessThan(deadline);
            Thread.sleep(50);
        }
        KeyWindow priv = onFx(() -> KeyWindow.build(view, gpg.get(), keys.get(1), ZoneOffset.UTC));
        assertThat(onFx(priv::keyText)).isEmpty();
        assertThat(recorded(SigInfo.GPG_ACTION)).extracting(e -> e.details().get("command"))
                .anyMatch(c -> c.contains("--list-keys")).anyMatch(c -> c.contains("--list-secret-keys"))
                .anyMatch(c -> c.contains("--export")).noneMatch(c -> c.contains("--export-secret"));
    }
}
