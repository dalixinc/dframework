package com.dframework.os;

import java.util.List;

import com.dframework.os.OperatingSystem.Family;

/** The three systems OS Commander has to work on. */
final class TestSystems {

    private TestSystems() {
    }

    static OperatingSystem zorin() {
        return new OperatingSystem(Family.LINUX, "Zorin OS 18.1", "18", List.of("zorin", "ubuntu", "debian"), "amd64");
    }

    static OperatingSystem arch() {
        return new OperatingSystem(Family.LINUX, "Arch Linux", "", List.of("arch"), "amd64");
    }

    static OperatingSystem windows() {
        return new OperatingSystem(Family.WINDOWS, "Windows 11", "10.0", List.of(), "amd64");
    }

    /** A pretend Zorin computer with systemd and nothing installed. */
    static FakeComputer zorinComputer() {
        FakeComputer computer = new FakeComputer("Linux", "7.0");
        computer.files.put("/etc/os-release", "PRETTY_NAME=\"Zorin OS 18.1\"\nID=zorin\nID_LIKE=\"ubuntu debian\"\n");
        computer.links.put("/run/systemd/system", "/run/systemd/system");
        return computer;
    }

    static FakeComputer archComputer() {
        FakeComputer computer = new FakeComputer("Linux", "7.0");
        computer.files.put("/etc/os-release", "PRETTY_NAME=\"Arch Linux\"\nID=arch\n");
        computer.links.put("/run/systemd/system", "/run/systemd/system");
        return computer;
    }

    static FakeComputer windowsComputer() {
        return new FakeComputer("Windows 11", "10.0");
    }
}
