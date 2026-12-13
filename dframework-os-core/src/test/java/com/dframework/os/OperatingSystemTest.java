package com.dframework.os;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.dframework.os.OperatingSystem.Family;
import com.dframework.os.OperatingSystem.Packaging;

class OperatingSystemTest {

    private static OperatingSystem linux(String release) {
        FakeComputer computer = new FakeComputer("Linux", "6.17.9");
        computer.files.put("/etc/os-release", release);
        return OperatingSystem.detect(computer);
    }

    @Test
    void zorinIsBuiltOnUbuntuAndDebian() {
        OperatingSystem os = linux("""
                PRETTY_NAME="Zorin OS 18.1"
                NAME="Zorin OS"
                VERSION_ID="18"
                ID=zorin
                ID_LIKE="ubuntu debian"
                """);
        assertThat(os.family()).isEqualTo(Family.LINUX);
        assertThat(os.name()).isEqualTo("Zorin OS 18.1");
        assertThat(os.version()).isEqualTo("18");
        assertThat(os.lineage()).containsExactly("zorin", "ubuntu", "debian");
        assertThat(os.packaging()).isEqualTo(Packaging.APT);
    }

    @Test
    void archHasNoVersionAndUsesPacman() {
        OperatingSystem os = linux("""
                NAME="Arch Linux"
                PRETTY_NAME="Arch Linux"
                ID=arch
                BUILD_ID=rolling
                ANSI_COLOR="38;2;23;147;209"
                """);
        assertThat(os.name()).isEqualTo("Arch Linux");
        assertThat(os.version()).isEmpty();
        assertThat(os.packaging()).isEqualTo(Packaging.PACMAN);
        assertThat(os.packaging().install("pciutils")).isEqualTo("sudo pacman -S pciutils");
    }

    @Test
    void otherDistributionsGoByWhatTheyAreBuiltOn() {
        assertThat(linux("ID=endeavouros\nID_LIKE=arch\n").packaging()).isEqualTo(Packaging.PACMAN);
        assertThat(linux("ID=fedora\nVERSION_ID=43\n").packaging()).isEqualTo(Packaging.DNF);
        assertThat(linux("ID=\"opensuse-tumbleweed\"\nID_LIKE=\"opensuse suse\"\n").packaging())
                .isEqualTo(Packaging.ZYPPER);
        assertThat(linux("ID=nixos\n").packaging()).isEqualTo(Packaging.UNKNOWN);
    }

    @Test
    void aLinuxWithNoReleaseFileIsStillLinux() {
        OperatingSystem os = OperatingSystem.detect(new FakeComputer("Linux", "6.1"));
        assertThat(os.family()).isEqualTo(Family.LINUX);
        assertThat(os.name()).isEqualTo("Linux");
        assertThat(os.lineage()).containsExactly("linux");
    }

    @Test
    void windowsMacAndTheRest() {
        assertThat(OperatingSystem.detect(new FakeComputer("Windows 11", "10.0")).family()).isEqualTo(Family.WINDOWS);
        assertThat(OperatingSystem.detect(new FakeComputer("Mac OS X", "26.1")).name()).isEqualTo("macOS 26.1");
        OperatingSystem bsd = OperatingSystem.detect(new FakeComputer("FreeBSD", "14.2"));
        assertThat(bsd.family()).isEqualTo(Family.OTHER);
        assertThat(bsd.isSupported()).isFalse();
    }

    @Test
    void readsQuotesEscapesAndComments() {
        assertThat(OperatingSystem.parseRelease("# a comment\nA='one two'\nB=\"say \\\"hi\\\"\"\nnonsense\nC=\n"))
                .containsEntry("A", "one two").containsEntry("B", "say \"hi\"").containsEntry("C", "").hasSize(3);
    }
}
