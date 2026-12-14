package com.dframework.os;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.dframework.os.Probe.Space;

class SystemInfoTest {

    private static final long GB = 1024L * 1024 * 1024;

    private static SystemInfo.Report look(FakeComputer computer) throws InterruptedException {
        return new SystemInfo(computer, Clock.systemUTC()).gather("1920 × 1080");
    }

    private static Fact fact(SystemInfo.Report report, String name) {
        return report.facts().stream().filter(f -> f.name().equals(name)).findFirst()
                .orElseThrow(() -> new AssertionError("no fact " + name + " in " + report.facts()));
    }

    private static String value(SystemInfo.Report report, String name) {
        Fact fact = fact(report, name);
        assertThat(fact.available()).as(fact.toString()).isTrue();
        return fact.value();
    }

    private static FakeComputer zorin() {
        FakeComputer c = new FakeComputer("Linux", "7.0.0-38-generic");
        c.files.put("/etc/os-release", "PRETTY_NAME=\"Zorin OS 18.1\"\nID=zorin\nID_LIKE=\"ubuntu debian\"\n");
        c.files.put("/proc/sys/kernel/hostname", "zorin-vm\n");
        c.files.put("/sys/class/dmi/id/sys_vendor", "innotek GmbH\n");
        c.files.put("/sys/class/dmi/id/product_name", "VirtualBox\n");
        c.files.put("/proc/meminfo", "MemTotal:       21919760 kB\nMemFree:         1077644 kB\n"
                + "MemAvailable:    8280192 kB\nSwapTotal:             0 kB\nSwapFree:              0 kB\n");
        c.files.put("/proc/uptime", "93784.77 12063.40\n");
        c.files.put("/proc/self/mounts", """
                sysfs /sys sysfs rw 0 0
                tmpfs /run tmpfs rw 0 0
                /dev/sda2 / ext4 rw,relatime 0 0
                /dev/loop0 /snap/core/1 squashfs ro 0 0
                systemd-1 /mnt/auto autofs rw 0 0
                /dev/sda2 /var/snap/data ext4 rw 0 0
                Documents /media/My\\040Files vboxsf rw 0 0
                nas:/films /films nfs4 rw 0 0
                """);
        c.spaces.put("/", new Space(60 * GB, 16 * GB, 12 * GB));
        c.spaces.put("/media/My Files", new Space(1000 * GB, 10 * GB, 10 * GB));
        c.programs.put("lscpu", List.of("CPU(s):                4", "On-line CPU(s) list:   0-3",
                "Model name:            Intel(R) Core(TM) i9-10920X CPU @ 3.50GHz", "Thread(s) per core:    1",
                "Core(s) per socket:    4", "Socket(s):             1"));
        c.programs.put("lspci", List.of("00:00.0 \"Host bridge\" \"Intel Corporation\" \"440FX\" \"\" \"\"",
                "00:02.0 \"VGA compatible controller\" \"VMware\" \"SVGA II Adapter\" -p00 \"VMware\" \"SVGA II Adapter\""));
        c.programs.put("apt", List.of());
        c.programs.put("flatpak", List.of());
        c.links.put("/etc/alternatives/x-terminal-emulator", "/usr/bin/terminator");
        c.links.put("/run/systemd/system", "/run/systemd/system");
        c.env.put("SHELL", "/bin/bash");
        c.env.put("XDG_CURRENT_DESKTOP", "zorin:GNOME");
        c.env.put("XDG_SESSION_TYPE", "x11");
        return c;
    }

    @Test
    void zorin18() throws Exception {
        FakeComputer computer = zorin();
        SystemInfo.Report report = look(computer);

        assertThat(report.facts()).allSatisfy(f -> assertThat(f.available()).as(f.toString()).isTrue());
        assertThat(value(report, "Operating system")).isEqualTo("Zorin OS 18.1 (amd64)");
        assertThat(value(report, "Kernel")).isEqualTo("Linux 7.0.0-38-generic");
        assertThat(value(report, "Model")).isEqualTo("innotek GmbH VirtualBox");
        assertThat(value(report, "Processor"))
                .isEqualTo("Intel(R) Core(TM) i9-10920X CPU @ 3.50GHz, 4 cores, 4 threads");
        assertThat(value(report, "Memory")).as("available memory, not merely free")
                .isEqualTo("13.0 GB used of 20.9 GB (62%), 7.9 GB free");
        assertThat(value(report, "Swap")).isEqualTo("None");
        assertThat(value(report, "Graphics")).isEqualTo("VMware SVGA II Adapter");
        assertThat(value(report, "Desktop")).isEqualTo("zorin, GNOME on X11");
        assertThat(value(report, "Terminal")).isEqualTo("terminator");
        assertThat(value(report, "Packages")).isEqualTo("apt, flatpak");
        assertThat(value(report, "Services")).isEqualTo("systemd");
        assertThat(value(report, "Running for")).isEqualTo("1 day, 2 hours, 3 minutes");
        assertThat(value(report, "Screen")).isEqualTo("1920 × 1080");
        assertThat(report.ran()).extracting(SystemInfo.Ran::display).containsExactly("lscpu", "lspci -mm");
    }

    @Test
    void disksAreShownOnceAndNetworkDrivesAreNotMeasured() throws Exception {
        FakeComputer computer = zorin();
        SystemInfo.Report report = look(computer);

        assertThat(report.facts()).extracting(Fact::name).filteredOn(n -> n.startsWith("Disk"))
                .containsExactly("Disk /", "Disk /media/My Files", "Disk /films");
        assertThat(value(report, "Disk /")).as("the same sum as df: used / (used + usable)")
                .isEqualTo("44.0 GB used of 60.0 GB (79%), 12.0 GB free, ext4");
        assertThat(fact(report, "Disk /media/My Files").check()).isEqualTo("df -h '/media/My Files'");
        assertThat(value(report, "Disk /films")).contains("not measured");
        assertThat(computer.measured).as("a dead server or an automount must not be touched")
                .containsExactly("/", "/media/My Files");
    }

    @Test
    void archWithoutLspciOrAnAlternativesFolder() throws Exception {
        FakeComputer c = new FakeComputer("Linux", "6.17.9-arch1-1");
        c.files.put("/etc/os-release", "NAME=\"Arch Linux\"\nPRETTY_NAME=\"Arch Linux\"\nID=arch\nBUILD_ID=rolling\n");
        c.files.put("/proc/self/mounts", "/dev/nvme0n1p2 / btrfs rw,subvol=/@ 0 0\n"
                + "/dev/nvme0n1p2 /home btrfs rw,subvol=/@home 0 0\n");
        c.spaces.put("/", new Space(500 * GB, 300 * GB, 300 * GB));
        c.files.put("/sys/bus/pci/devices/0000:00:1f.0/class", "0x060100\n");
        c.files.put("/sys/bus/pci/devices/0000:03:00.0/class", "0x030000\n");
        c.files.put("/sys/bus/pci/devices/0000:03:00.0/vendor", "0x1002\n");
        c.files.put("/sys/bus/pci/devices/0000:03:00.0/device", "0x73df\n");
        c.programs.put("pacman", List.of());
        c.programs.put("konsole", List.of());
        c.env.put("XDG_CURRENT_DESKTOP", "KDE");
        c.env.put("XDG_SESSION_TYPE", "wayland");
        SystemInfo.Report report = look(c);

        assertThat(value(report, "Operating system")).isEqualTo("Arch Linux (amd64)");
        assertThat(report.facts()).extracting(Fact::name).filteredOn(n -> n.startsWith("Disk")).containsExactly("Disk /");
        assertThat(value(report, "Graphics")).isEqualTo("AMD (model 0x73df). For its name: sudo pacman -S pciutils");
        assertThat(value(report, "Desktop")).isEqualTo("KDE on Wayland");
        assertThat(value(report, "Terminal")).isEqualTo("konsole");
        assertThat(value(report, "Packages")).isEqualTo("pacman");
        assertThat(fact(report, "Processor").text()).as("no lscpu").isEqualTo("Not available: lscpu didn't say");
        assertThat(computer(c)).doesNotContain("lspci");
    }

    private static List<String> computer(FakeComputer c) {
        return c.ran.stream().map(command -> command.get(0)).toList();
    }

    @Test
    void asksForTheDefaultTerminalInTurn() throws Exception {
        FakeComputer c = zorin();
        c.env.put("TERMINAL", "xterm");
        assertThat(value(look(c), "Terminal")).as("Debian's alternative before TERMINAL").isEqualTo("terminator");
        c.files.put("/home/dale/.config/xdg-terminals.list", "# mine\n-foot.desktop\nkitty.desktop\n");
        assertThat(value(look(c), "Terminal")).as("two settings that disagree: say both")
                .isEqualTo("kitty for the desktop; terminator as x-terminal-emulator");
        c.files.put("/home/dale/.config/xdg-terminals.list", "org.gnome.Terminal.desktop\n");
        c.links.put("/etc/alternatives/x-terminal-emulator", "/usr/bin/gnome-terminal.wrapper");
        assertThat(value(look(c), "Terminal")).as("the same program").isEqualTo("org.gnome.Terminal");
        c.links.remove("/etc/alternatives/x-terminal-emulator");
        assertThat(value(look(c), "Terminal")).isEqualTo("org.gnome.Terminal");

        FakeComputer bare = new FakeComputer("Linux", "6");
        assertThat(fact(look(bare), "Terminal").available()).isFalse();
        bare.programs.put("foot", List.of());
        bare.programs.put("alacritty", List.of());
        assertThat(value(look(bare), "Terminal")).isEqualTo("alacritty, foot installed; no default is set");
    }

    private static final List<String> BEHEMOTH = List.of(
            "\uFEFFOS\tMicrosoft Windows 11 Pro\t26100\t93784\t67000000\t33500000",
            "RELEASE\t24H2\t2314",
            "MODEL\tASUS\tPRIME X299-DELUXE II",
            "CPU\tIntel(R) Core(TM) i9-10920X CPU @ 3.50GHz\t12\t24",
            "DISK\tC:\tWindows\t" + 1000 * GB + "\t" + 250 * GB + "\tNTFS",
            "DISK\tQ:\tTOSHIBA EXTERNAL_USB\t" + 4000 * GB + "\t" + 1000 * GB + "\tNTFS",
            "GPU\tNVIDIA GeForce RTX 3080",
            "WT",
            "TERMINAL\t{E12CFF52-A866-4C77-9A90-F570A7AA2C6B}",
            "PS\t5.1.26100.2161");

    private static FakeComputer windows(List<String> output) {
        FakeComputer c = new FakeComputer("Windows 11", "10.0");
        c.env.put("COMPUTERNAME", "BEHEMOTH");
        c.env.put("ComSpec", "C:\\WINDOWS\\system32\\cmd.exe");
        c.programs.put("powershell.exe", output);
        return c;
    }

    @Test
    void windows11() throws Exception {
        SystemInfo.Report report = look(windows(BEHEMOTH));

        assertThat(report.facts()).allSatisfy(f -> assertThat(f.available()).as(f.toString()).isTrue());
        assertThat(value(report, "Operating system")).isEqualTo("Windows 11 Pro 24H2 (amd64)");
        assertThat(value(report, "Build")).isEqualTo("26100.2314");
        assertThat(value(report, "Computer name")).isEqualTo("BEHEMOTH");
        assertThat(value(report, "Processor")).endsWith("12 cores, 24 threads");
        assertThat(value(report, "Memory")).isEqualTo("31.9 GB used of 63.9 GB (50%), 31.9 GB free");
        assertThat(value(report, "Disk Q: TOSHIBA EXTERNAL_USB"))
                .isEqualTo("2.9 TB used of 3.9 TB (75%), 1000.0 GB free, NTFS");
        assertThat(value(report, "Terminal")).isEqualTo("Windows Terminal");
        assertThat(value(report, "Shell")).startsWith("Windows PowerShell 5.1");
        assertThat(value(report, "Running for")).startsWith("1 day, 2 hours, 3 minutes.");
        assertThat(report.ran()).as("one PowerShell for everything").hasSize(1);
    }

    @Test
    void aWindowsQuestionThatFailsCostsOnlyItsOwnFact() throws Exception {
        List<String> noCards = new ArrayList<>(BEHEMOTH);
        noCards.removeIf(line -> line.startsWith("GPU") || line.startsWith("RELEASE"));
        SystemInfo.Report report = look(windows(noCards));

        assertThat(fact(report, "Graphics").text()).isEqualTo("Not available: PowerShell couldn't read it");
        assertThat(value(report, "Operating system")).isEqualTo("Windows 11 Pro (amd64)");
        assertThat(value(report, "Memory")).isNotBlank();
    }

    @Test
    void windowsWithoutPowerShellSaysSoInsteadOfFailing() throws Exception {
        FakeComputer c = windows(BEHEMOTH);
        c.programs.clear();
        SystemInfo.Report report = look(c);

        assertThat(value(report, "Operating system")).isEqualTo("Windows 11 (amd64)");
        assertThat(report.facts()).filteredOn(f -> !f.available()).extracting(Fact::name)
                .contains("Build", "Processor", "Memory", "Disks", "Graphics", "Terminal", "Running for");
        assertThat(report.ran()).singleElement().satisfies(r -> assertThat(r.succeeded()).isFalse());
    }

    @Test
    void theWindowsScriptHasNoDoubleQuotesAndOnlyReads() {
        String script = String.join("; ", WindowsFacts.SCRIPT);
        assertThat(script).doesNotContain("\"");
        assertThat(script).doesNotContainPattern("(?i)\\b(Set|New|Remove|Stop|Start|Clear|Restart|Invoke)-");
    }

    @Test
    void aMac() throws Exception {
        FakeComputer c = new FakeComputer("Mac OS X", "26.1");
        c.programs.put("sw_vers", List.of("ProductName:\t\tmacOS", "ProductVersion:\t\t26.1", "BuildVersion:\t\t25B78"));
        c.programs.put("uname", List.of("25.1.0"));
        c.programs.put("sysctl", List.of("machdep.cpu.brand_string: Apple M4", "hw.physicalcpu: 10", "hw.logicalcpu: 10",
                "hw.memsize: " + 16 * GB, "hw.model: Mac16,10", "kern.boottime: { sec = 1765600000, usec = 5 } Sat Dec 13"));
        c.programs.put("df", List.of("Filesystem 1024-blocks Used Available Capacity Mounted on",
                "/dev/disk3s1s1 1000000 200000 700000 23% /", "/dev/disk3s6 1000000 1 700000 1% /System/Volumes/VM",
                "/dev/disk5s1 500000 100000 400000 20% /Volumes/My Backup"));
        c.programs.put("system_profiler", List.of("Graphics/Displays:", "      Chipset Model: Apple M4"));
        SystemInfo.Report report = look(c);

        assertThat(value(report, "Operating system")).isEqualTo("macOS 26.1 (amd64)");
        assertThat(value(report, "Processor")).isEqualTo("Apple M4, 10 cores, 10 threads");
        assertThat(value(report, "Memory")).isEqualTo("16.0 GB");
        assertThat(value(report, "Graphics")).isEqualTo("Apple M4");
        assertThat(report.facts()).extracting(Fact::name).contains("Disk /", "Disk /Volumes/My Backup")
                .doesNotContain("Disk /System/Volumes/VM");
        assertThat(OsReport.summary(report)).contains("Untested on a real Mac");
    }

    @Test
    void anUnknownSystemStillGetsItsJavaFacts() throws Exception {
        SystemInfo.Report report = look(new FakeComputer("FreeBSD", "14.2"));
        assertThat(report.facts()).extracting(Fact::name).containsExactly("Operating system", "Java", "Screen");
        assertThat(OsReport.summary(report)).startsWith("OS Commander doesn't know FreeBSD yet.");
    }

    @Test
    void thisComputerCanBeLookedAt() throws Exception {
        SystemInfo.Report report = new SystemInfo().gather("");
        assertThat(report.facts()).isNotEmpty().allSatisfy(f -> assertThat(f.value()).isNotBlank());
        assertThat(fact(report, "Screen").available()).isFalse();
    }

    @Test
    void sizesAndTimesInWords() {
        assertThat(SystemInfo.size(512)).isEqualTo("512 bytes");
        assertThat(SystemInfo.size(1024)).isEqualTo("1.0 KB");
        assertThat(SystemInfo.size(GB - 1)).as("never 1024.0 MB").isEqualTo("1.0 GB");
        assertThat(SystemInfo.duration(59)).isEqualTo("Less than a minute");
        assertThat(SystemInfo.duration(3660)).isEqualTo("1 hour, 1 minute");
        assertThat(SystemInfo.duration(2 * 86400)).isEqualTo("2 days");
    }

    @Test
    void theCopiedTextLinesUpAndTheAuditLeavesOutTheOutput() throws Exception {
        SystemInfo.Report report = look(zorin());
        String text = OsReport.text(report);
        assertThat(text.lines().map(line -> line.indexOf(line.substring(line.indexOf(':') + 1).strip(),
                line.indexOf(':'))).distinct().count()).as(text).isEqualTo(1);
        assertThat(OsReport.details(report.ran().get(0)))
                .containsOnlyKeys("command", "outcome", "exitCode", "durationMs").containsEntry("command", "lscpu");
    }
}
