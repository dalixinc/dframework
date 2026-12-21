package com.dframework.sig;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ChecksumFileTest {

    private static final String A = "a".repeat(64);
    private static final String B = "b".repeat(64);

    @TempDir
    Path dir;

    @Test
    void readsTheSha256sumStyle() throws Exception {
        Path sums = Files.writeString(dir.resolve("SHA256SUMS"),
                "# Ubuntu\n\n" + A + " *ubuntu-24.04-desktop-amd64.iso\n" + B + "  ubuntu-24.04-live-server-amd64.iso\n");

        ChecksumFile file = ChecksumFile.read(sums);

        assertThat(file.entries()).hasSize(2);
        assertThat(file.find("ubuntu-24.04-live-server-amd64.iso")).get().extracting(ChecksumLine::hex).isEqualTo(B);
        assertThat(file.find("UBUNTU-24.04-DESKTOP-AMD64.ISO")).get().extracting(ChecksumLine::hex).isEqualTo(A);
        assertThat(file.suggestedAlgorithm()).contains(HashAlgorithm.SHA_256);
    }

    @Test
    void readsTheBsdStyleEvenWhenClearsigned() {
        String fedora = """
                -----BEGIN PGP SIGNED MESSAGE-----
                Hash: SHA256

                # Fedora-Workstation-Live-41-1.4.x86_64.iso: 2394628096 bytes
                SHA256 (Fedora-Workstation-Live-41-1.4.x86_64.iso) = %s
                -----BEGIN PGP SIGNATURE-----

                iQIzBAEBCAAdFiEE%s
                =abcd
                -----END PGP SIGNATURE-----
                """.formatted(A, "c".repeat(60));

        ChecksumFile file = ChecksumFile.parse(fedora, "Fedora-Workstation-41-1.4-x86_64-CHECKSUM");

        assertThat(file.entries()).containsExactly(new ChecksumLine(A, "Fedora-Workstation-Live-41-1.4.x86_64.iso",
                Optional.of(HashAlgorithm.SHA_256)));
        assertThat(file.suggestedAlgorithm()).contains(HashAlgorithm.SHA_256);
    }

    @Test
    void suggestsTheAlgorithmItsNameSays() {
        assertThat(ChecksumFile.parse("a".repeat(128) + "  x", "SHA512SUMS").suggestedAlgorithm()).contains(HashAlgorithm.SHA_512);
        assertThat(ChecksumFile.parse(A + "  x", "x.iso.sha3-256").suggestedAlgorithm()).contains(HashAlgorithm.SHA3_256);
        assertThat(ChecksumFile.parse("d".repeat(32), "x.zip.md5").suggestedAlgorithm()).contains(HashAlgorithm.MD5);
        assertThat(ChecksumFile.parse("e".repeat(40) + "  x", "list.txt").suggestedAlgorithm()).contains(HashAlgorithm.SHA_1);
    }

    @Test
    void usesTheOnlyLineWhenItHasNoName() {
        ChecksumFile file = ChecksumFile.parse(A + "\n", "download.iso.sha256");

        assertThat(file.find("download.iso")).get().extracting(ChecksumLine::hex).isEqualTo(A);
        assertThat(file.names()).isEmpty();
    }

    @Test
    void listsWhatItHoldsWhenTheFileIsntThere() {
        ChecksumFile file = ChecksumFile.parse(A + "  one.iso\n" + B + "  sub/two.iso\n", "SHA256SUMS");

        assertThat(file.find("three.iso")).isEmpty();
        assertThat(file.names()).containsExactly("one.iso", "two.iso");
    }

    @Test
    void saysPlainlyWhenItIsntAChecksumFile() throws Exception {
        Path notes = Files.writeString(dir.resolve("README.md"), "# Hello\nJust some words.\n");
        assertThatThrownBy(() -> ChecksumFile.read(notes)).isInstanceOf(IllegalArgumentException.class)
                .hasMessageStartingWith("README.md isn't a checksum file");

        Path huge = Files.write(dir.resolve("SHA256SUMS"), new byte[(int) ChecksumFile.MAX_BYTES + 10]);
        assertThatThrownBy(() -> ChecksumFile.read(huge)).isInstanceOf(IOException.class)
                .hasMessage("SHA256SUMS is bigger than 1 MB, so it isn't a checksum file.");
    }

    @Test
    void offersWhatsBesideADownload() throws Exception {
        Path iso = Files.writeString(dir.resolve("my disk.iso"), "x");
        Files.writeString(dir.resolve("my disk.iso.asc"), "sig");
        Files.writeString(dir.resolve("my disk.iso.sha256"), A);
        Files.writeString(dir.resolve("SHA256SUMS"), A + "  my disk.iso");
        Files.writeString(dir.resolve("Fedora-41-x86_64-CHECKSUM"), A + "  my disk.iso");
        Files.writeString(dir.resolve("unrelated.txt"), "x");
        Files.writeString(dir.resolve("SHASUMS256.txt"), A + "  my disk.iso");

        assertThat(Beside.signatures(iso)).extracting(p -> p.getFileName().toString()).containsExactly("my disk.iso.asc");
        assertThat(Beside.checksums(iso)).extracting(p -> p.getFileName().toString())
                .containsExactly("my disk.iso.sha256", "Fedora-41-x86_64-CHECKSUM", "SHA256SUMS", "SHASUMS256.txt");
    }

    @Test
    void showsTheCommandThatDoesTheSameOnEachSystem() {
        Path f = Path.of("/tmp/my file.iso");
        assertThat(HashReport.display(HashAlgorithm.SHA_256, f, HostSystem.LINUX)).isEqualTo("sha256sum '/tmp/my file.iso'");
        assertThat(HashReport.display(HashAlgorithm.SHA_512_256, f, HostSystem.MACOS))
                .isEqualTo("shasum -a 512256 '/tmp/my file.iso'");
        assertThat(HashReport.command(HashAlgorithm.MD5, f, HostSystem.WINDOWS))
                .containsExactly("certutil", "-hashfile", f.toString(), "MD5");
        assertThat(HashReport.command(HashAlgorithm.SHA3_384, f, HostSystem.LINUX))
                .containsExactly("openssl", "dgst", "-sha3-384", f.toString());
        assertThat(HashReport.size(1536)).isEqualTo("1.5 KB");
        assertThat(HashReport.progress(3L << 30, 4L << 30)).isEqualTo("3.0 GB of 4.0 GB");
    }
}
