package com.dframework.os;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** A Mac's facts. Written from documented output and not yet tried on a real Mac. */
final class MacFacts extends Facts {

    MacFacts(Probe probe, OperatingSystem os) {
        super(probe, os);
    }

    @Override
    void gather() throws InterruptedException {
        Map<String, String> version = colons(run("sw_vers").orElse(List.of()));
        fact("Operating system", "system-info", version.isEmpty() ? os.name()
                : version.getOrDefault("ProductName", "macOS") + " " + version.getOrDefault("ProductVersion", "")
                        + " (" + os.arch() + ")", "sw_vers");
        factOr("Build", "system-info", version.getOrDefault("BuildVersion", ""), "sw_vers didn't say", "sw_vers");
        fact("Kernel", "system-info", "Darwin" + run("uname", "-r").map(l -> l.isEmpty() ? "" : " " + l.get(0)).orElse(""),
                "uname -r");
        factOr("Computer name", "network", run("hostname").map(l -> String.join("", l)).orElse(""),
                "hostname didn't say", "hostname");
        fact("User", "user", probe.property("user.name"), "whoami");

        Map<String, String> sys = colons(run("sysctl", "machdep.cpu.brand_string", "hw.physicalcpu", "hw.logicalcpu",
                "hw.memsize", "hw.model", "kern.boottime").orElse(List.of()));
        factOr("Model", "system-info", sys.getOrDefault("hw.model", ""), "sysctl didn't say", "sysctl hw.model");
        String cpu = sys.getOrDefault("machdep.cpu.brand_string", "");
        factOr("Processor", "cpu", cpu.isEmpty() ? "" : cpu + ", " + cores(number(sys.getOrDefault("hw.physicalcpu", "")),
                number(sys.getOrDefault("hw.logicalcpu", ""))), "sysctl didn't say", "sysctl machdep.cpu.brand_string");
        long memory = number(sys.getOrDefault("hw.memsize", ""));
        factOr("Memory", "memory", memory == 0 ? "" : SystemInfo.size(memory), "sysctl didn't say", "sysctl hw.memsize");
        disks();
        boolean found = false;
        for (String line : run("system_profiler", "SPDisplaysDataType").orElse(List.of())) {
            if (line.strip().startsWith("Chipset Model:")) {
                fact("Graphics", "graphics-card", line.strip().substring("Chipset Model:".length()),
                        "system_profiler SPDisplaysDataType");
                found = true;
            }
        }
        if (!found) {
            missing("Graphics", "graphics-card", "system_profiler didn't say", "system_profiler SPDisplaysDataType");
        }
        fact("Terminal", "terminal", "Terminal", "open -a Terminal");
        factOr("Shell", "terminal", probe.env("SHELL"), "SHELL isn't set", "echo $SHELL");

        // "{ sec = 1765600000, usec = 0 } Sat Dec 13 ..."
        long booted = number(sys.getOrDefault("kern.boottime", "").replaceFirst("^\\{ *sec = (\\d+).*", "$1"));
        factOr("Running for", "history", booted == 0 ? ""
                : SystemInfo.duration(System.currentTimeMillis() / 1000 - booted), "sysctl didn't say",
                "sysctl kern.boottime");
    }

    private void disks() throws InterruptedException {
        boolean found = false;
        for (String line : run("df", "-Pk").orElse(List.of())) {
            String[] fields = line.strip().split("\\s+", 6);
            // The other volumes (Preboot, VM and so on) are macOS's own and share the same space.
            if (fields.length == 6 && (fields[5].equals("/") || fields[5].startsWith("/Volumes/"))) {
                long available = number(fields[3]) * 1024;
                long total = number(fields[1]) * 1024;
                fact("Disk " + fields[5], "disk", usage(total - available, total, available), "df -h");
                found = true;
            }
        }
        if (!found) {
            missing("Disks", "disk", "df listed none", "df -h");
        }
    }

    private static Map<String, String> colons(List<String> lines) {
        Map<String, String> values = new HashMap<>();
        for (String line : lines) {
            int colon = line.indexOf(':');
            if (colon > 0) {
                values.put(line.substring(0, colon).strip(), line.substring(colon + 1).strip());
            }
        }
        return values;
    }
}
