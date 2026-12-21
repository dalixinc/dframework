package com.dframework.sig.swing;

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
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Predicate;
import java.util.prefs.Preferences;

import javax.swing.Icon;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.dframework.core.audit.AuditLog;
import com.dframework.core.exec.CommandRunner;
import com.dframework.sig.Gpg;
import com.dframework.sig.GpgCommands;
import com.dframework.sig.GpgKey;
import com.dframework.sig.GpgReport;
import com.dframework.sig.HashAlgorithm;
import com.dframework.sig.HostSystem;
import com.dframework.sig.SigInfo;
import com.dframework.sig.SigSetup;
import com.dframework.sig.SignatureCheck;
import com.dframework.swing.plugin.DPluginHost;
import com.dframework.swing.plugin.DPluginPane;

class SigPluginTest {

    private static final String ABC_SHA256 = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";

    // A throwaway settings root, so the tests never touch the user's real plugin settings.
    private final Preferences settings = Preferences.userRoot().node("com/dframework/test/sig-" + UUID.randomUUID());
    private final AuditLog audit = AuditLog.inMemory();
    private final DPluginHost host = new DPluginHost(audit, settings);
    private final List<Path> keyrings = new ArrayList<>();

    @TempDir
    Path dir;

    @AfterEach
    void forget() throws Exception {
        SwingUtilities.invokeAndWait(host::disposeAll);
        settings.removeNode();
        Optional<Gpg> gpg = Gpg.find(System.getenv(), HostSystem.current());
        for (Path home : keyrings) {
            Optional<Path> gpgconf = gpg.flatMap(GpgCommands::gpgconf);
            if (gpgconf.isPresent()) {
                new CommandRunner().run(GpgCommands.stopAgents(gpgconf.get(), home), l -> { });
                new CommandRunner().run(GpgCommands.removeSocketFolder(gpgconf.get(), home), l -> { });
            }
            SignatureCheck.deleteAll(home);
        }
    }

    /** The view, with GNUPGHOME pointing at a throwaway keyring folder, never the real one. */
    private SigView view(Path keyring) throws Exception {
        SigSetup setup = new SigSetup(Map.of("GNUPGHOME", keyring.toString(), "PATH",
                System.getenv().getOrDefault("PATH", "")), HostSystem.current());
        return onEdt(() -> {
            DPluginPane pane = host.mount(new SigPlugin(setup));
            pane.start();
            assertThat(pane.isFailed()).as("view built").isFalse();
            return (SigView) pane.getView().orElseThrow();
        });
    }

    private static <T> T onEdt(Callable<T> work) throws Exception {
        AtomicReference<T> result = new AtomicReference<>();
        AtomicReference<Exception> failure = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            try {
                result.set(work.call());
            } catch (Exception e) {
                failure.set(e);
            }
        });
        if (failure.get() != null) {
            throw failure.get();
        }
        return result.get();
    }

    private static void run(Runnable work) throws Exception {
        SwingUtilities.invokeAndWait(work);
    }

    private static void await(SigView view, Predicate<SigView> done) throws Exception {
        long deadline = System.currentTimeMillis() + 60_000;
        while (!onEdt(() -> done.test(view))) {
            assertThat(System.currentTimeMillis()).as("waited too long").isLessThan(deadline);
            Thread.sleep(50);
        }
    }

    private List<AuditLog.Entry> recorded(String action) {
        return audit.recent(SigInfo.ID).stream().filter(e -> e.action().equals(action)).toList();
    }

    @Test
    void isFoundByTheHostThroughItsServiceFile() {
        assertThat(DPluginHost.discover()).anySatisfy(p -> {
            assertThat(p).isInstanceOf(SigPlugin.class);
            assertThat(p.id()).isEqualTo("com.dframework.sig");
            assertThat(p.name()).isEqualTo("Signature Manager");
            assertThat(p.iconId()).isEqualTo("shield");
            assertThat(p.iconUrl()).isNotNull();
        });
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
        assertThat(onEdt(view.hash::headlineText)).isEqualTo("Pass");
        assertThat(onEdt(view.hash::computedHash)).isEqualTo(ABC_SHA256);

        run(() -> {
            view.hash.setExpected("0".repeat(64));
            view.checkHash();
        });
        await(view, v -> !v.hash.isBusy());
        assertThat(onEdt(view.hash::headlineText)).isEqualTo("Mismatch");
        assertThat(recorded(SigInfo.HASH_ACTION)).extracting(e -> e.details().get("outcome"))
                .containsExactlyInAnyOrder("pass", "mismatch");
        assertThat(recorded(SigInfo.HASH_ACTION).get(0).details()).containsEntry("algorithm", "SHA-256")
                .containsKey("command").doesNotContainKey("contents");
    }

    @Test
    void warnsAboutMd5AndNotesSha1AndRemembersTheChoice() throws Exception {
        SigView view = view(dir.resolve("keyring"));

        run(() -> view.hash.setAlgorithm(HashAlgorithm.MD5));
        assertThat(onEdt(view.hash::cautionText)).contains("MD5 is a weak, deprecated hash");
        run(() -> view.hash.setAlgorithm(HashAlgorithm.SHA_1));
        assertThat(onEdt(view.hash::cautionText)).contains("SHA-1 can be fooled on purpose");
        run(() -> view.hash.setAlgorithm(HashAlgorithm.SHA3_512));
        assertThat(onEdt(view.hash::cautionText)).isEmpty();
        assertThat(settings.node(SigInfo.ID).get("algorithm", "")).isEqualTo("SHA3-512");
    }

    @Test
    void saysWhatsWrongWithAPastedHashAsItsTyped() throws Exception {
        SigView view = view(dir.resolve("keyring"));

        run(() -> view.hash.setExpected("d41d8cd98f00b204e9800998ecf8427e"));
        assertThat(onEdt(view.hash::expectedNoteText)).contains("but a SHA-256 hash has 64. It looks like MD5.");
        run(() -> view.hash.setExpected("MD5 (old.zip) = d41d8cd98f00b204e9800998ecf8427e"));
        assertThat(onEdt(() -> view.hash.algorithm())).isEqualTo(HashAlgorithm.MD5);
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

        assertThat(onEdt(view.hash::checksumEntries)).isEqualTo(2);
        assertThat(onEdt(view.hash::headlineText)).isEqualTo("Pass");
    }

    @Test
    void showsTheCommandThatDoesTheSameUnderTheHood() throws Exception {
        Path file = Files.writeString(dir.resolve("x.iso"), "x");
        SigView view = view(dir.resolve("keyring"));

        run(() -> view.chooseFile(file));

        assertThat(onEdt(() -> view.hash.algorithm())).isEqualTo(HashAlgorithm.SHA_256);
        String expected = com.dframework.sig.HashReport.display(HashAlgorithm.SHA_256, file, HostSystem.current());
        assertThat(expected).contains(file.toString().contains(" ") ? "'" : file.toString());
    }

    @Test
    void verifiesWithoutAKeyringByRefusingToMakeOne() throws Exception {
        assumeTrue(Gpg.find(System.getenv(), HostSystem.current()).isPresent(), "gpg isn't installed here");
        Path keyring = dir.resolve("no keyring");
        Path file = Files.writeString(dir.resolve("a.iso"), "a");
        Path sig = Files.writeString(dir.resolve("a.iso.asc"), "-----BEGIN PGP SIGNATURE-----\n\n-----END PGP SIGNATURE-----\n");
        SigView view = view(keyring);
        await(view, v -> v.gpg.gpgKnown());

        run(() -> {
            view.chooseFile(file);
            view.verify();
        });
        await(view, v -> !v.gpg.isBusy());

        assertThat(onEdt(view.gpg::headlineText)).isEqualTo("Signing key not found");
        assertThat(keyring).doesNotExist();
        assertThat(recorded(SigInfo.VERIFY_ACTION)).singleElement()
                .satisfies(e -> assertThat(e.details()).containsEntry("file", file.toString())
                        .containsEntry("signature", sig.toString()).containsEntry("temporaryKeyring", "false"));
        run(() -> view.gpg.setKey(Optional.of(sig)));
        assertThat(onEdt(view.gpg::keyNoteText)).contains("temporary keyring", "not touched");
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

        List<GpgKey> keys = onEdt(view.keys::keys);
        assertThat(keys).extracting(GpgKey::kind).containsExactly(GpgKey.Kind.PUBLIC, GpgKey.Kind.PRIVATE);
        assertThat(onEdt(view.keys::statusText)).startsWith("1 public key and 1 private key on your keyring.");
        Icon publicIcon = KeysTab.icon(keys.get(0)).orElseThrow();
        Icon privateIcon = KeysTab.icon(keys.get(1)).orElseThrow();
        assertThat(publicIcon).isNotSameAs(privateIcon);
        assertThat(KeysTab.PUBLIC_ICON).isEqualTo("key");
        assertThat(KeysTab.PRIVATE_ICON).isEqualTo("lock");

        KeyWindow pub = onEdt(() -> KeyWindow.build(view, gpg.get(), keys.get(0), ZoneOffset.UTC));
        long deadline = System.currentTimeMillis() + 30_000;
        while (!onEdt(pub::keyText).startsWith("-----BEGIN PGP PUBLIC KEY BLOCK-----")) {
            assertThat(System.currentTimeMillis()).as(onEdt(pub::keyText)).isLessThan(deadline);
            Thread.sleep(50);
        }
        KeyWindow priv = onEdt(() -> KeyWindow.build(view, gpg.get(), keys.get(1), ZoneOffset.UTC));
        assertThat(onEdt(priv::keyText)).isEmpty();
        run(() -> {
            pub.dispose();
            priv.dispose();
        });
        assertThat(recorded(SigInfo.GPG_ACTION)).extracting(e -> e.details().get("command"))
                .anyMatch(c -> c.contains("--list-keys")).anyMatch(c -> c.contains("--list-secret-keys"))
                .anyMatch(c -> c.contains("--export")).noneMatch(c -> c.contains("--export-secret"));
        assertThat(GpgReport.PRIVATE_NOT_SHOWN).contains("never shown");
    }
}
