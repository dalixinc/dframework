package com.dframework.os;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Stream;

/**
 * The operating system this computer runs.
 *
 * @param family  Windows, Linux, macOS, or something else
 * @param name    its name, with the version if it has one: "Zorin OS 18.1", "Arch Linux", "Windows 11"
 * @param version its version, or {@code ""} for a rolling release such as Arch
 * @param lineage on Linux, the distribution's id and those it's built on, nearest first:
 *                {@code [zorin, ubuntu, debian]}; otherwise empty
 * @param arch    the processor architecture Java reports, such as "amd64"
 */
public record OperatingSystem(Family family, String name, String version, List<String> lineage, String arch) {

    /** The kinds of system OS Commander knows about. */
    public enum Family {
        WINDOWS("Windows"), LINUX("Linux"), MACOS("macOS"), OTHER("an unsupported system");

        private final String displayName;

        Family(String displayName) {
            this.displayName = displayName;
        }

        @Override
        public String toString() {
            return displayName;
        }
    }

    /** How a Linux distribution manages its packages. */
    public enum Packaging {
        /** Debian, Ubuntu, Zorin, Mint… */
        APT("apt", "sudo apt install "),
        /** Arch, Manjaro, EndeavourOS… */
        PACMAN("pacman", "sudo pacman -S "),
        /** Fedora, Red Hat… */
        DNF("dnf", "sudo dnf install "),
        ZYPPER("zypper", "sudo zypper install "),
        /** Not Linux, or not one we know. */
        UNKNOWN("", "");

        private final String program;
        private final String install;

        Packaging(String program, String install) {
            this.program = program;
            this.install = install;
        }

        /** The program that manages packages, or {@code ""}. */
        public String program() {
            return program;
        }

        /** The command to install {@code packageName}, or {@code ""} if we can't say. */
        public String install(String packageName) {
            return install.isEmpty() ? "" : install + packageName;
        }
    }

    public OperatingSystem {
        lineage = List.copyOf(lineage);
    }

    /** This computer's. */
    public static OperatingSystem current() {
        return detect(Probe.real());
    }

    /** The system {@code probe} describes. */
    public static OperatingSystem detect(Probe probe) {
        String osName = probe.property("os.name");
        String osVersion = probe.property("os.version");
        String arch = probe.property("os.arch");
        String lower = osName.toLowerCase(Locale.ROOT);
        if (lower.startsWith("windows")) {
            return new OperatingSystem(Family.WINDOWS, osName, osVersion, List.of(), arch);
        }
        if (lower.startsWith("mac") || lower.startsWith("darwin")) {
            return new OperatingSystem(Family.MACOS, ("macOS " + osVersion).strip(), osVersion, List.of(), arch);
        }
        if (lower.startsWith("linux")) {
            Map<String, String> release = probe.read("/etc/os-release").or(() -> probe.read("/usr/lib/os-release"))
                    .map(OperatingSystem::parseRelease).orElse(Map.of());
            String version = release.getOrDefault("VERSION_ID", "");
            String name = release.getOrDefault("PRETTY_NAME", release.getOrDefault("NAME", "Linux"));
            List<String> lineage = Stream.concat(Stream.of(release.getOrDefault("ID", "linux")),
                            Arrays.stream(release.getOrDefault("ID_LIKE", "").split("\\s+")))
                    .filter(id -> !id.isBlank()).map(id -> id.toLowerCase(Locale.ROOT)).distinct().toList();
            return new OperatingSystem(Family.LINUX, name, version, lineage, arch);
        }
        return new OperatingSystem(Family.OTHER, osName.isBlank() ? "Unknown" : osName, osVersion, List.of(), arch);
    }

    public boolean isWindows() {
        return family == Family.WINDOWS;
    }

    public boolean isLinux() {
        return family == Family.LINUX;
    }

    public boolean isMac() {
        return family == Family.MACOS;
    }

    /** Whether OS Commander works here at all. */
    public boolean isSupported() {
        return family != Family.OTHER;
    }

    /** Whether this Linux distribution is {@code id}, or is built on it: Zorin is "debian" and "ubuntu" too. */
    public boolean isLike(String id) {
        return lineage.contains(id);
    }

    /** How this distribution manages its packages, going by what it's built on. */
    public Packaging packaging() {
        if (isLike("arch")) {
            return Packaging.PACMAN;
        }
        if (isLike("debian") || isLike("ubuntu")) {
            return Packaging.APT;
        }
        if (isLike("fedora") || isLike("rhel") || isLike("centos")) {
            return Packaging.DNF;
        }
        return lineage.stream().anyMatch(id -> id.contains("suse")) ? Packaging.ZYPPER : Packaging.UNKNOWN;
    }

    /** Reads an {@code os-release} file: shell-style {@code NAME="value"} lines. */
    static Map<String, String> parseRelease(String text) {
        Map<String, String> values = new LinkedHashMap<>();
        text.lines().map(String::strip).filter(line -> !line.startsWith("#")).forEach(line -> {
            int equals = line.indexOf('=');
            if (equals < 1) {
                return;
            }
            String value = line.substring(equals + 1).strip();
            if (value.length() >= 2 && (value.startsWith("\"") && value.endsWith("\"")
                    || value.startsWith("'") && value.endsWith("'"))) {
                value = value.substring(1, value.length() - 1);
            }
            values.put(line.substring(0, equals), value.replaceAll("\\\\([\\\\\"$`'])", "$1"));
        });
        return values;
    }
}
