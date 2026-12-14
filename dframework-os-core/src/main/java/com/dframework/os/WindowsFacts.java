package com.dframework.os;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import com.dframework.core.exec.PowerShell;

/**
 * A Windows computer's facts. Starting PowerShell is the slow part, so one
 * script asks for everything and prints a tab-separated line for each answer.
 * Each question is on its own, so one that fails costs only its own fact.
 */
final class WindowsFacts extends Facts {

    /** What Under the hood calls the script: the parts that matter, without the plumbing. */
    static final String DISPLAY = "Get-CimInstance Win32_OperatingSystem, Win32_ComputerSystem, Win32_Processor, "
            + "Win32_LogicalDisk, Win32_VideoController  (PowerShell)";

    static final List<String> SCRIPT = List.of(
            "$t = [char]9",
            "function c($v) { if ($null -eq $v) { '' } else { ([string]$v) -replace '[\\t\\r\\n]', ' ' } }",
            "try { $o = Get-CimInstance Win32_OperatingSystem -ErrorAction Stop;"
                    + " ('OS', (c $o.Caption), $o.BuildNumber,"
                    + " [long]((Get-Date) - $o.LastBootUpTime).TotalSeconds,"
                    + " $o.TotalVisibleMemorySize, $o.FreePhysicalMemory) -join $t } catch { }",
            "try { $v = Get-ItemProperty 'HKLM:\\SOFTWARE\\Microsoft\\Windows NT\\CurrentVersion' -ErrorAction Stop;"
                    + " ('RELEASE', (c $v.DisplayVersion), (c $v.UBR)) -join $t } catch { }",
            "try { $m = Get-CimInstance Win32_ComputerSystem -ErrorAction Stop;"
                    + " ('MODEL', (c $m.Manufacturer), (c $m.Model)) -join $t } catch { }",
            "try { foreach ($p in Get-CimInstance Win32_Processor -ErrorAction Stop) {"
                    + " ('CPU', (c $p.Name), $p.NumberOfCores, $p.NumberOfLogicalProcessors) -join $t } } catch { }",
            // 2 is removable and 3 is fixed. Network drives (4) can hang if the server is away.
            "try { foreach ($d in Get-CimInstance Win32_LogicalDisk -Filter 'DriveType=2 or DriveType=3'"
                    + " -ErrorAction Stop) { if ($d.Size) {"
                    + " ('DISK', $d.DeviceID, (c $d.VolumeName), $d.Size, $d.FreeSpace, (c $d.FileSystem))"
                    + " -join $t } } } catch { }",
            "try { foreach ($g in Get-CimInstance Win32_VideoController -ErrorAction Stop) {"
                    + " ('GPU', (c $g.Name)) -join $t } } catch { }",
            "try { if (Get-Command wt.exe -ErrorAction SilentlyContinue) { 'WT' } } catch { }",
            "try { $k = Get-ItemProperty 'HKCU:\\Console\\%%Startup' -ErrorAction Stop;"
                    + " ('TERMINAL', (c $k.DelegationTerminal)) -join $t } catch { }",
            "('PS', $PSVersionTable.PSVersion.ToString()) -join $t",
            "exit 0");

    private static final String WINDOWS_TERMINAL = "{E12CFF52-A866-4C77-9A90-F570A7AA2C6B}";
    private static final String CONSOLE_HOST = "{B23D10C0-E52E-411E-9D5B-C09FDF709C7D}";

    private final Map<String, List<String[]>> answers = new HashMap<>();

    WindowsFacts(Probe probe, OperatingSystem os) {
        super(probe, os);
    }

    @Override
    void gather() throws InterruptedException {
        run(PowerShell.script(SCRIPT), DISPLAY).orElse(List.of()).forEach(line -> {
            // Windows may start the output with a byte order mark.
            String[] fields = line.replace("﻿", "").split("\t", -1);
            answers.computeIfAbsent(fields[0].strip(), key -> new ArrayList<>()).add(fields);
        });
        String[] system = first("OS");
        String[] release = first("RELEASE");
        String reason = "PowerShell couldn't read it";

        String build = field(system, 2) + (field(release, 2).isEmpty() ? "" : "." + field(release, 2));
        String name = field(system, 1).replaceFirst("^Microsoft ", "");
        fact("Operating system", "system-info", (name.isEmpty() ? os.name() : name)
                + (field(release, 1).isEmpty() ? "" : " " + field(release, 1)) + " (" + os.arch() + ")", "winver");
        factOr("Build", "system-info", field(system, 2).isEmpty() ? "" : build, reason, "winver");
        factOr("Computer name", "network", probe.env("COMPUTERNAME"), "COMPUTERNAME isn't set", "hostname");
        fact("User", "user", probe.property("user.name"), "whoami");
        String[] model = first("MODEL");
        factOr("Model", "system-info", (field(model, 1) + " " + field(model, 2)).strip(), reason,
                "Get-CimInstance Win32_ComputerSystem");
        for (String[] cpu : all("CPU", "Processor", "cpu", "Get-CimInstance Win32_Processor")) {
            fact("Processor", "cpu", field(cpu, 1).strip() + ", " + cores(number(field(cpu, 2)), number(field(cpu, 3))),
                    "Get-CimInstance Win32_Processor");
        }
        long total = number(field(system, 4)) * 1024;
        long free = number(field(system, 5)) * 1024;
        factOr("Memory", "memory", total == 0 ? "" : usage(total - free, total, free), reason,
                "Get-CimInstance Win32_OperatingSystem | Select-Object *Memory*");
        for (String[] disk : all("DISK", "Disks", "disk", "Get-Volume")) {
            long size = number(field(disk, 3));
            long left = number(field(disk, 4));
            fact("Disk " + field(disk, 1) + (field(disk, 2).isEmpty() ? "" : " " + field(disk, 2)), "disk",
                    usage(size - left, size, left) + (field(disk, 5).isEmpty() ? "" : ", " + field(disk, 5)), "Get-Volume");
        }
        for (String[] card : all("GPU", "Graphics", "graphics-card", "Get-CimInstance Win32_VideoController")) {
            fact("Graphics", "graphics-card", field(card, 1), "Get-CimInstance Win32_VideoController");
        }
        terminal();
        factOr("Shell", "terminal", field(first("PS"), 1).isEmpty() ? "" : "Windows PowerShell " + field(first("PS"), 1)
                + (probe.has("pwsh") ? ", and PowerShell 7 or later" : "")
                + (probe.env("ComSpec").isEmpty() ? "" : "; command prompt " + probe.env("ComSpec")), reason,
                "$PSVersionTable");
        factOr("Running for", "history", system.length == 0 ? "" : SystemInfo.duration(number(field(system, 3)))
                + ". With Fast Startup on, Shut down doesn't reset this; Restart does", reason,
                "(Get-CimInstance Win32_OperatingSystem).LastBootUpTime");
    }

    private void terminal() {
        boolean installed = answers.containsKey("WT");
        String chosen = field(first("TERMINAL"), 1);
        String value;
        if (chosen.equalsIgnoreCase(CONSOLE_HOST)) {
            value = "Windows Console Host" + (installed ? ". Windows Terminal is installed too" : "");
        } else if (chosen.equalsIgnoreCase(WINDOWS_TERMINAL)) {
            value = "Windows Terminal";
        } else {
            value = installed ? "Windows Terminal is installed; Windows decides when to use it"
                    : "Windows Console Host. Windows Terminal isn't installed";
        }
        factOr("Terminal", "terminal", answers.isEmpty() ? "" : value, "PowerShell couldn't read it", "Get-Command wt.exe");
    }

    private String[] first(String key) {
        List<String[]> lines = answers.get(key);
        return lines == null ? new String[0] : lines.get(0);
    }

    /** Every answer to {@code key}; if there are none, says so and gives nothing. */
    private List<String[]> all(String key, String name, String iconId, String check) {
        List<String[]> lines = answers.getOrDefault(key, List.of());
        if (lines.isEmpty()) {
            missing(name, iconId, "PowerShell couldn't read it", check);
        }
        return lines;
    }

    private static String field(String[] fields, int index) {
        return index < fields.length ? fields[index] : "";
    }
}
