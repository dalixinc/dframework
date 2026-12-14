package com.dframework.os;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A Linux computer's facts. Most come straight from files the kernel keeps
 * ({@code /proc}, {@code /sys}), which are the same on every distribution;
 * only the processor and the graphics card need a command.
 */
final class LinuxFacts extends Facts {

    /** File systems that aren't disks: kept in memory, or a picture of something else. */
    private static final Set<String> NOT_DISKS = Set.of("autofs", "bpf", "binfmt_misc", "cgroup", "cgroup2", "configfs",
            "debugfs", "devpts", "devtmpfs", "efivarfs", "fuse.gvfsd-fuse", "fuse.portal", "fuse.snapfuse", "fusectl",
            "hugetlbfs", "iso9660", "mqueue", "nsfs", "overlay", "proc", "pstore", "ramfs", "rpc_pipefs", "securityfs",
            "squashfs", "sysfs", "tmpfs", "tracefs", "udf");

    /** Network drives. Measuring one whose server has gone away can hang for minutes, so they're only named. */
    private static final Set<String> NETWORK = Set.of("nfs", "nfs4", "cifs", "smb3", "smbfs", "fuse.sshfs",
            "fuse.rclone", "fuse.davfs2", "davfs", "davfs2", "ceph", "glusterfs", "fuse.glusterfs");

    private static final Map<String, String> GRAPHICS_MAKERS = Map.of("0x10de", "NVIDIA", "0x1002", "AMD",
            "0x8086", "Intel", "0x15ad", "VMware", "0x80ee", "VirtualBox", "0x1234", "QEMU", "0x1af4", "Virtio",
            "0x1a03", "ASPEED");

    /** Terminals to look for when nothing says which is the default, and their names. */
    private static final List<String> TERMINALS = List.of("gnome-terminal", "kgx", "ptyxis", "konsole", "xfce4-terminal",
            "alacritty", "kitty", "foot", "ghostty", "wezterm", "terminator", "tilix", "xterm");

    private static final Pattern QUOTED = Pattern.compile("\"([^\"]*)\"");

    LinuxFacts(Probe probe, OperatingSystem os) {
        super(probe, os);
    }

    @Override
    void gather() throws InterruptedException {
        fact("Operating system", "system-info", os.name() + " (" + os.arch() + ")", "cat /etc/os-release");
        fact("Kernel", "system-info", "Linux " + probe.property("os.version"), "uname -r");
        computer();
        processor();
        memory();
        disks();
        graphics();
        desktop();
        factOr("Terminal", "terminal", terminal(), "nothing says which terminal is the default",
                "readlink -f /etc/alternatives/x-terminal-emulator");
        factOr("Shell", "terminal", probe.env("SHELL"), "SHELL isn't set", "echo $SHELL");
        packages();
        uptime();
    }

    private void computer() {
        factOr("Computer name", "network", probe.read("/proc/sys/kernel/hostname").orElse("").strip(),
                "the system didn't say", "cat /proc/sys/kernel/hostname");
        fact("User", "user", probe.property("user.name"), "whoami");
        String maker = probe.read("/sys/class/dmi/id/sys_vendor").orElse("").strip();
        String model = probe.read("/sys/class/dmi/id/product_name").orElse("").strip();
        factOr("Model", "system-info", (model.startsWith(maker) ? model : maker + " " + model).strip(),
                "the computer's firmware doesn't say", "cat /sys/class/dmi/id/product_name");
    }

    private void processor() throws InterruptedException {
        Map<String, String> cpu = new HashMap<>();
        run("lscpu").orElse(List.of()).forEach(line -> {
            int colon = line.indexOf(':');
            if (colon > 0) {
                cpu.putIfAbsent(line.substring(0, colon).strip(), line.substring(colon + 1).strip());
            }
        });
        String model = cpu.getOrDefault("Model name", "");
        long threads = number(cpu.getOrDefault("CPU(s)", ""));
        // Some ARM boards count clusters instead of sockets, so a missing count is one.
        long cores = number(cpu.getOrDefault("Core(s) per socket", cpu.getOrDefault("Core(s) per cluster", "")))
                * Math.max(1, number(cpu.getOrDefault("Socket(s)", cpu.getOrDefault("Cluster(s)", ""))));
        if (model.isEmpty() || threads == 0) {
            missing("Processor", "cpu", "lscpu didn't say", "lscpu");
        } else {
            fact("Processor", "cpu", model + ", " + (cores > 0 ? cores(cores, threads) : threads + " threads"), "lscpu");
        }
    }

    private void memory() {
        Map<String, Long> memory = new HashMap<>();
        probe.read("/proc/meminfo").orElse("").lines().forEach(line -> {
            String[] parts = line.split("[:\\s]+");
            if (parts.length >= 2) {
                memory.put(parts[0], number(parts[1]) * 1024);
            }
        });
        long total = memory.getOrDefault("MemTotal", 0L);
        // "Available" counts what Linux has borrowed for caching and would give back; "free" looks alarming.
        long available = memory.getOrDefault("MemAvailable", memory.getOrDefault("MemFree", 0L));
        factOr("Memory", "memory", total == 0 ? "" : usage(total - available, total, available),
                "/proc/meminfo couldn't be read", "free -h");
        long swap = memory.getOrDefault("SwapTotal", 0L);
        long swapFree = memory.getOrDefault("SwapFree", 0L);
        fact("Swap", "memory", swap == 0 ? "None" : usage(swap - swapFree, swap, swapFree), "swapon --show");
    }

    private void disks() {
        Set<String> seen = new HashSet<>();
        int found = 0;
        for (String line : probe.read("/proc/self/mounts").orElse("").lines().toList()) {
            String[] mount = line.split(" ");
            if (mount.length < 3 || NOT_DISKS.contains(mount[2])) {
                continue;
            }
            String device = unescape(mount[0]);
            String folder = unescape(mount[1]);
            // Btrfs mounts one disk in several places, and a bind mount repeats one: show each disk once.
            if (!mount[2].equals("zfs") && !seen.add(device)) {
                continue;
            }
            String check = "df -h " + com.dframework.core.exec.CommandLines.quote(folder);
            if (NETWORK.contains(mount[2])) {
                fact("Disk " + folder, "network", device + ", a network drive (" + mount[2] + "), not measured", check);
                found++;
                continue;
            }
            Probe.Space space = probe.space(folder);
            if (space.total() > 0) {
                fact("Disk " + folder, "disk", usage(space.total() - space.free(), space.total(), space.usable())
                        + ", " + mount[2], check);
                found++;
            }
        }
        if (found == 0) {
            missing("Disks", "disk", "/proc/self/mounts listed none", "df -h");
        }
    }

    /** The mounts file writes a space in a name as {@code \040}, and so on. */
    static String unescape(String text) {
        return Pattern.compile("\\\\([0-7]{3})").matcher(text).replaceAll(match ->
                Matcher.quoteReplacement(String.valueOf((char) Integer.parseInt(match.group(1), 8))));
    }

    private void graphics() throws InterruptedException {
        String check = "lspci";
        List<String> cards = new ArrayList<>();
        if (probe.has("lspci")) {
            for (String line : run("lspci", "-mm").orElse(List.of())) {
                List<String> fields = QUOTED.matcher(line).results().map(m -> m.group(1)).toList();
                if (fields.size() >= 3 && fields.get(0).matches("(?i)(VGA|3D|Display).*")) {
                    cards.add(fields.get(1) + " " + fields.get(2));
                }
            }
        }
        if (cards.isEmpty()) {
            // Arch doesn't install lspci unless asked: the kernel knows the maker, if not the model.
            for (String device : probe.list("/sys/bus/pci/devices")) {
                String folder = "/sys/bus/pci/devices/" + device + "/";
                if (probe.read(folder + "class").orElse("").startsWith("0x03")) {
                    String vendor = probe.read(folder + "vendor").orElse("").strip();
                    String model = probe.read(folder + "device").orElse("").strip();
                    cards.add(GRAPHICS_MAKERS.getOrDefault(vendor, "Maker " + vendor) + " (model " + model + ")"
                            + (probe.has("lspci") ? "" : advice("pciutils")));
                }
            }
        }
        if (cards.isEmpty()) {
            missing("Graphics", "graphics-card", "no graphics card found", check);
        }
        for (String card : cards) {
            fact("Graphics", "graphics-card", card, check);
        }
    }

    private String advice(String packageName) {
        String install = os.packaging().install(packageName);
        return install.isEmpty() ? "" : ". For its name: " + install;
    }

    private void desktop() {
        String desktop = probe.env("XDG_CURRENT_DESKTOP").replace(":", ", ");
        String session = switch (probe.env("XDG_SESSION_TYPE").toLowerCase(Locale.ROOT)) {
            case "wayland" -> "Wayland";
            case "x11" -> "X11";
            case "tty" -> "text only";
            default -> "";
        };
        String value = desktop.isEmpty() ? session : session.isEmpty() ? desktop : desktop + " on " + session;
        factOr("Desktop", "window", value, "there's no desktop session",
                "echo $XDG_CURRENT_DESKTOP $XDG_SESSION_TYPE");
    }

    /**
     * The default terminal. No one setting is followed everywhere, so ask in
     * turn: the new cross-desktop list, KDE's own setting, Debian's
     * alternatives, then the {@code TERMINAL} variable. Zorin and Ubuntu have
     * both the first and the third, and they can disagree: then it says so.
     */
    private String terminal() {
        String config = probe.env("XDG_CONFIG_HOME").isEmpty() ? probe.property("user.home") + "/.config"
                : probe.env("XDG_CONFIG_HOME");
        Optional<String> listed = probe.read(config + "/xdg-terminals.list").stream().flatMap(String::lines)
                .map(String::strip).filter(line -> line.matches("[^#/+-].*\\.desktop.*")).findFirst();
        Optional<String> alternative = probe.realPath("/etc/alternatives/x-terminal-emulator")
                .map(path -> path.replaceFirst(".*/", "").replaceFirst("\\.wrapper$", ""));
        if (listed.isPresent()) {
            String name = listed.get().replaceFirst("\\.desktop.*", "");
            // org.gnome.Terminal and gnome-terminal are the same program.
            String plain = name.toLowerCase(Locale.ROOT).replaceAll("^(org|com|net)\\.|[^a-z]", "");
            boolean same = alternative.isEmpty() || plain.equals(alternative.get().replaceAll("[^a-z]", ""));
            return same ? name : name + " for the desktop; " + alternative.get() + " as x-terminal-emulator";
        }
        boolean kde = probe.env("XDG_CURRENT_DESKTOP").toUpperCase(Locale.ROOT).contains("KDE");
        if (kde) {
            Optional<String> chosen = probe.read(config + "/kdeglobals").stream().flatMap(String::lines)
                    .filter(line -> line.startsWith("TerminalApplication=")).findFirst();
            if (chosen.isPresent()) {
                return chosen.get().substring("TerminalApplication=".length());
            }
            if (probe.has("konsole")) {
                return "konsole";
            }
        }
        if (alternative.isPresent()) {
            return alternative.get();
        }
        if (!probe.env("TERMINAL").isEmpty()) {
            return probe.env("TERMINAL");
        }
        List<String> installed = TERMINALS.stream().filter(probe::has).toList();
        return installed.isEmpty() ? "" : String.join(", ", installed) + " installed; no default is set";
    }

    private void packages() {
        String program = os.packaging().program();
        List<String> found = new ArrayList<>();
        if (!program.isEmpty() && probe.has(program)) {
            found.add(program);
        }
        for (String extra : List.of("flatpak", "snap", "yay", "paru")) {
            if (probe.has(extra)) {
                found.add(extra);
            }
        }
        factOr("Packages", "packages", String.join(", ", found), "no package manager we know was found",
                program.isEmpty() ? "" : program + " --version");
        fact("Services", "services", probe.realPath("/run/systemd/system").isPresent() ? "systemd"
                : "Not systemd", "ps -p 1 -o comm=");
    }

    /** Since the computer started. (Java's own uptime is only how long Java has been running.) */
    private void uptime() {
        String seconds = probe.read("/proc/uptime").orElse("").strip().replaceFirst("[. ].*", "");
        factOr("Running for", "history", seconds.isEmpty() ? "" : SystemInfo.duration(number(seconds)),
                "/proc/uptime couldn't be read", "uptime -p");
    }
}
