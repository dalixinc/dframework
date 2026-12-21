package com.dframework.sig;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;

class GpgKeyTest {

    @Test
    void readsThePublicKeys() throws Exception {
        List<GpgKey> keys = GpgKey.read(GpgVerdictTest.sample("list-public.txt"));

        assertThat(keys).extracting(GpgKey::owner).containsExactly("Test Publisher <publisher@example.test>",
                "Gone Publisher <gone@example.test>", "Old Publisher <old@example.test>", "RSA Person <rsa@example.test>");
        assertThat(keys).allMatch(k -> k.kind() == GpgKey.Kind.PUBLIC);
        GpgKey mine = keys.get(0);
        assertThat(mine.fingerprint()).isEqualTo("1F0F52EF1B1C9C0101619C86B657AB921BB7E91C");
        assertThat(mine.algorithm()).isEqualTo("ed25519");
        assertThat(mine.created()).isEqualTo(Instant.ofEpochSecond(1797869037));
        assertThat(mine.subkeys()).singleElement().satisfies(s -> {
            assertThat(s.algorithm()).isEqualTo("cv25519");
            assertThat(s.fingerprint()).isEqualTo("FF6CA5E93E25B0D05D503399587B6A5562223792");
            assertThat(s.expires()).contains(Instant.ofEpochSecond(1860941076));
        });
        assertThat(keys.get(1).revoked()).isTrue();
        assertThat(keys.get(2).expired()).isTrue();
        assertThat(keys.get(3).algorithm()).isEqualTo("RSA 3072");
        assertThat(GpgReport.state(keys.get(1), ZoneOffset.UTC)).isEqualTo("Revoked");
        assertThat(GpgReport.state(keys.get(3), ZoneOffset.UTC)).isEqualTo("Expires 20 Dec 2028");
        assertThat(GpgReport.state(mine, ZoneOffset.UTC)).isEqualTo("Doesn't expire");
    }

    @Test
    void readsThePrivateKeys() throws Exception {
        List<GpgKey> keys = GpgKey.read(GpgVerdictTest.sample("list-secret.txt"));

        assertThat(keys).singleElement().satisfies(k -> {
            assertThat(k.kind()).isEqualTo(GpgKey.Kind.PRIVATE);
            assertThat(k.owner()).isEqualTo("Test Publisher <publisher@example.test>");
            assertThat(k.where()).isEmpty();
            assertThat(k.subkeys()).hasSize(1);
        });
        assertThat(GpgReport.keyDetails(keys.get(0), ZoneOffset.UTC)).contains(
                Map.entry("Type", "Private key"), Map.entry("Can", "Sign, certify, encrypt"),
                Map.entry("Subkey", "cv25519, encrypt, expires 20 Dec 2028 (587B6A5562223792)"));
    }

    @Test
    void saysWhereAPrivateKeyIsWhenItIsntOnThisComputer() {
        List<GpgKey> keys = GpgKey.read(List.of("sec:u:255:22:AAAAAAAAAAAAAAAA:1700000000:::u:::scSC:::#::ed25519:::0:",
                "fpr:::::::::" + "A".repeat(40) + ":", "uid:u::::1700000000::X::Me \\x3a Myself <me@example.test>:",
                "sec:u:4096:1:BBBBBBBBBBBBBBBB:1700000000:::u:::scSC:::D2760001240100000006:::::0:"));

        assertThat(keys.get(0).where()).isEqualTo("Not on this computer: only a stub is kept here.");
        assertThat(keys.get(0).owner()).isEqualTo("Me : Myself <me@example.test>");
        assertThat(keys.get(1).where()).isEqualTo("On a smartcard (serial D2760001240100000006).");
        assertThat(keys.get(1).algorithm()).isEqualTo("RSA 4096");
    }

    @Test
    void countsTheKeysInWords() {
        GpgKey pub = GpgKey.read(List.of("pub:u:255:22:A:1:::u:::sc:::::ed25519:::0:", "fpr:::::::::AB:")).get(0);
        GpgKeyring.Listing listing = new GpgKeyring.Listing(List.of(pub, pub), List.of(), List.of(), "", 0);

        assertThat(GpgReport.keysStatus(listing)).isEqualTo(
                "2 public keys and 0 private keys on your keyring. Double-click a public key to see it as text.");
    }

    @Test
    void runsGpgWithFullPathsAndNothingThatChangesOrFetchesKeys() {
        Gpg gpg = new Gpg(Path.of("/usr/bin/gpg"), "");
        Path sig = Path.of("-rf.asc").toAbsolutePath();

        List<String> mine = GpgCommands.verify(gpg, Path.of("-rf.asc"), Path.of("-rf"), Optional.empty());
        assertThat(mine).containsSubsequence(gpg.program().toString(), "--batch", "--no-tty", "--no-auto-check-trustdb",
                "--no-auto-key-retrieve", "--status-fd", "1", "--verify", sig.toString());
        assertThat(mine).noneMatch(a -> a.startsWith("-r") && !a.startsWith("--"));
        assertThat(GpgCommands.verify(gpg, sig, sig, Optional.of(Path.of("/tmp/k")))).containsSubsequence("--homedir",
                Path.of("/tmp/k").toAbsolutePath().toString());
        assertThat(GpgCommands.importKey(gpg, Path.of("/tmp/k"), Path.of("/x/key.asc"))).contains("--homedir", "--import");
        List<List<String>> all = List.of(mine, GpgCommands.listKeys(gpg, true), GpgCommands.showPublicKey(gpg, "AB12CD34EF56AB78"));
        for (List<String> c : all) {
            assertThat(c).doesNotContain("--auto-key-retrieve", "--recv-keys", "--refresh-keys", "--delete-keys",
                    "--sign-key", "--edit-key", "--export-secret-keys", "--yes", "--import-ownertrust");
        }
        assertThatThrownBy(() -> GpgCommands.showPublicKey(gpg, "--export-secret-keys"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void looksForGpgWhereInstallersPutIt() {
        assertThat(Gpg.usualPlaces(Map.of("ProgramFiles", "C:\\Program Files"), HostSystem.WINDOWS))
                .contains(Path.of("C:\\Program Files", "GnuPG", "bin", "gpg.exe"));
        assertThat(Gpg.usualPlaces(Map.of(), HostSystem.MACOS)).contains(Path.of("/opt/homebrew/bin/gpg"));
        // Git for Windows' gpg reads C:\ paths as relative ones, so Signature Manager looks past it.
        assertThat(Gpg.isMsys(Path.of("C:\\Program Files\\Git\\usr\\bin\\gpg.exe"), HostSystem.WINDOWS)).isTrue();
        assertThat(Gpg.isMsys(Path.of("C:/msys64/usr/bin/gpg.exe"), HostSystem.WINDOWS)).isTrue();
        assertThat(Gpg.isMsys(Path.of("C:\\Program Files (x86)\\GnuPG\\bin\\gpg.exe"), HostSystem.WINDOWS)).isFalse();
        assertThat(Gpg.isMsys(Path.of("/usr/bin/gpg"), HostSystem.LINUX)).isFalse();
        assertThat(Gpg.keyringHome(Map.of("GNUPGHOME", "/k"), HostSystem.LINUX)).isEqualTo(Path.of("/k"));
        assertThat(Gpg.keyringHome(Map.of("APPDATA", "C:\\Users\\a\\AppData\\Roaming"), HostSystem.WINDOWS))
                .isEqualTo(Path.of("C:\\Users\\a\\AppData\\Roaming", "gnupg"));
        assertThat(new Gpg(Path.of("gpg"), "").withVersionFrom(List.of("gpg (GnuPG) 2.4.4", "libgcrypt 1.10.3"))
                .version()).isEqualTo("gpg (GnuPG) 2.4.4");
    }
}
