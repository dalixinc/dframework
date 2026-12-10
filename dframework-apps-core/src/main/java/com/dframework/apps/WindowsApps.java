package com.dframework.apps;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * App Manager on Windows: the commands it runs, and how it reads what they
 * print. One PowerShell listing gives the session's processes, the Store
 * apps on the Start menu and the services; this class turns that into the
 * same {@link App}s and {@link Service}s as on Linux.
 *
 * <ul>
 *   <li>A <b>Store app</b> (MSIX) owns the processes running from its
 *       package's folder, as Settings › Apps › Terminate sees it. Windows
 *       itself can reset one ({@code Reset-AppxPackage}).</li>
 *   <li>A <b>desktop program</b> is any other program with a window, with
 *       every process running the same executable.</li>
 *   <li>The shell's own helpers (Explorer, the clipboard panel's host…) are
 *       listed with the services: restarting one is the usual fix when the
 *       taskbar, Win+V or Win+Shift+S stops working.</li>
 * </ul>
 *
 * <p>The scripts use no double quotes: Java's Windows process launcher
 * doesn't escape them inside an argument reliably.
 */
final class WindowsApps {

    static final String POWERSHELL = "powershell.exe";

    /**
     * One of the shell's own programs.
     *
     * @param exe         its file name, which is the service-like "unit"
     * @param description what it does, in words
     * @param start       how to start it if Windows doesn't on its own; empty when Windows does
     */
    record Helper(String exe, String description, String start) {
    }

    static final List<Helper> HELPERS = List.of(
            new Helper("explorer.exe", "Windows Explorer: the taskbar, desktop and file windows", "explorer.exe"),
            new Helper("TextInputHost.exe", "Clipboard history, emoji and touch keyboard panels (Win+V, Win+.)", ""),
            new Helper("ScreenClippingHost.exe", "The screen snipping overlay (Win+Shift+S)", ""),
            new Helper("StartMenuExperienceHost.exe", "The Start menu", ""),
            new Helper("SearchHost.exe", "Windows Search", ""),
            new Helper("ShellExperienceHost.exe", "Notifications, quick settings and the calendar", ""),
            new Helper("ctfmon.exe", "Text input: keyboard layouts and input methods", "ctfmon.exe"));

    private static final List<String> HEADER = List.of(
            "[Console]::OutputEncoding = New-Object System.Text.UTF8Encoding $false",
            "$t = [char]9",
            "function c($v) { if ($null -eq $v) { '' } else { ([string]$v) -replace '[\\t\\r\\n]', ' ' } }");

    private static final List<String> PROCESSES = List.of(
            "$s = (Get-Process -Id $PID).SessionId",
            "$now = Get-Date",
            "$gp = @{}",
            "foreach ($p in Get-Process) { if ($p.SessionId -eq $s) { $gp[$p.Id] = $p } }",
            "foreach ($w in Get-CimInstance Win32_Process -Filter ('SessionId=' + $s)) {"
                    + " $p = $gp[[int]$w.ProcessId];"
                    + " $up = 0; if ($w.CreationDate) { $up = [long]($now - $w.CreationDate).TotalSeconds };"
                    + " $st = 'R'; $win = $false; $title = ''; $desc = ''; $cpu = 0;"
                    + " if ($p) {"
                    + " if ($p.MainWindowHandle -ne 0) { $win = $true; $title = $p.MainWindowTitle;"
                    + " $desc = $p.Description; if (-not $p.Responding) { $st = 'H' } };"
                    + " if ($up -gt 0 -and $p.CPU) { $cpu = [math]::Round($p.CPU / $up * 100, 1) } };"
                    + " if ($win) { $st = $st + 'W' };"
                    + " ('P', $w.ProcessId, $w.ParentProcessId, $st, [long]($w.WorkingSetSize / 1KB), $cpu, $up,"
                    + " (c $w.ExecutablePath), (c $title), (c $desc), (c $w.CommandLine)) -join $t }");

    private static final List<String> APPS_AND_SERVICES = List.of(
            "$pk = @{}",
            "try { foreach ($k in Get-AppxPackage) { if (-not $k.IsFramework) { $pk[$k.PackageFamilyName] = $k } } }"
                    + " catch { }",
            "try { foreach ($a in Get-StartApps) { $k = $pk[($a.AppID -split '!')[0]];"
                    + " if ($a.AppID -like '*!*' -and $k) {"
                    + " ('A', (c $a.AppID), (c $a.Name), (c $k.InstallLocation)) -join $t } } } catch { }",
            "try { foreach ($v in Get-Service -ErrorAction SilentlyContinue) {"
                    + " ('S', $v.Name, $v.Status, (c $v.DisplayName)) -join $t } } catch { }");

    private WindowsApps() {
    }

    private static List<String> powershell(String script) {
        return List.of(POWERSHELL, "-NoProfile", "-NonInteractive", "-Command", script);
    }

    private static List<String> script(List<List<String>> parts) {
        List<String> statements = new ArrayList<>();
        parts.forEach(statements::addAll);
        statements.add("exit 0");   // what it printed counts, even if one of the lists failed
        return powershell(String.join("; ", statements));
    }

    /** Lists the session's processes, the Start menu's Store apps, and the services. */
    static List<String> listCommand() {
        return script(List.of(HEADER, PROCESSES, APPS_AND_SERVICES));
    }

    /** Lists the session's processes only: to check an app is still running. */
    static List<String> processCommand() {
        return script(List.of(HEADER, PROCESSES));
    }

    /** Asks processes to close, as closing their windows would ({@code taskkill} without {@code /F}). */
    static List<String> close(List<Long> pids) {
        List<String> command = new ArrayList<>(List.of("taskkill"));
        pids.forEach(pid -> command.addAll(List.of("/PID", Long.toString(pid))));
        return List.copyOf(command);
    }

    /** Ends processes and everything they started, at once: what Settings' Terminate does. */
    static List<String> forceKill(List<Long> pids) {
        List<String> command = new ArrayList<>(List.of("taskkill", "/F", "/T"));
        pids.forEach(pid -> command.addAll(List.of("/PID", Long.toString(pid))));
        return List.copyOf(command);
    }

    /** Ends every process running a program, by its file name. */
    static List<String> forceKillByName(String exe) {
        return List.of("taskkill", "/F", "/IM", exe);
    }

    /** Starts an app: a Store app by its AUMID, a desktop program by its path. */
    static List<String> launch(DesktopEntry entry) {
        return start(entry.exec());
    }

    /** {@code Start-Process 'target'}: a program, a path, or a {@code shell:} location. */
    static List<String> start(String target) {
        return powershell("Start-Process -FilePath " + quote(target));
    }

    /** Resets a Store app, as Settings › Apps › Reset does: its data is cleared. Exits 2 if it isn't installed. */
    static List<String> resetPackage(String packageName) {
        return powershell("$k = Get-AppxPackage -Name " + quote(packageName) + "; if (-not $k) { exit 2 };"
                + " $k | Reset-AppxPackage -ErrorAction Stop");
    }

    /** {@code Restart-Service}, {@code Stop-Service} or {@code Start-Service}. */
    static List<String> serviceCommand(AppManager.ServiceAction action, String name) {
        String verb = switch (action) {
            case RESTART -> "Restart-Service";
            case STOP -> "Stop-Service";
            case START -> "Start-Service";
        };
        return powershell(verb + " -Name " + quote(name) + (action == AppManager.ServiceAction.START ? "" : " -Force")
                + " -ErrorAction Stop");
    }

    /** A PowerShell single-quoted string: only a single quote needs escaping, by doubling it. */
    static String quote(String text) {
        return "'" + text.replace("'", "''") + "'";
    }

    static Helper helper(String exe) {
        return HELPERS.stream().filter(h -> h.exe().equalsIgnoreCase(exe)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Not a shell helper: " + exe));
    }

    // ---- reading the listing --------------------------------------------------------------------

    /** A process as the listing describes it: what {@link Proc} holds, plus its path and window. */
    record WinProc(Proc proc, String path, String title, String description) {
    }

    /** What the listing found. */
    record Listing(List<App> apps, List<Service> services) {
    }

    /** Reads the process lines ({@code P}) of a listing. */
    static List<WinProc> processes(List<String> lines) {
        List<WinProc> procs = new ArrayList<>();
        for (String raw : lines) {
            String[] f = clean(raw).split("\t", -1);
            if (f.length < 11 || !f[0].equals("P")) {
                continue;
            }
            try {
                String args = f[10].isEmpty() ? f[7] : f[10];
                Proc proc = new Proc(Long.parseLong(f[1]), Long.parseLong(f[2]), f[3], Long.parseLong(f[4]),
                        Double.parseDouble(f[5].replace(',', '.')), Long.parseLong(f[6]), args);
                procs.add(new WinProc(proc, f[7], f[8], f[9]));
            } catch (NumberFormatException notAProcessLine) {
                // skipped
            }
        }
        return List.copyOf(procs);
    }

    /** Reads a whole listing; {@code systemRoot} is Windows' own folder, whose windows aren't apps. */
    static Listing parse(List<String> lines, String systemRoot) {
        List<WinProc> procs = processes(lines);
        Map<Long, List<Proc>> children = new HashMap<>();
        procs.forEach(w -> children.computeIfAbsent(w.proc().ppid(), k -> new ArrayList<>()).add(w.proc()));
        Set<Long> claimed = new HashSet<>();
        List<App> apps = new ArrayList<>();

        // Store apps: the processes running from their package's folder.
        Set<String> locations = new HashSet<>();
        for (String raw : lines) {
            String[] f = clean(raw).split("\t", -1);
            if (f.length < 4 || !f[0].equals("A") || f[3].isEmpty()) {
                continue;
            }
            DesktopEntry entry = DesktopEntry.windowsPackage(f[1], f[2], f[3]);
            String folder = lower(f[3]).replaceAll("\\\\+$", "") + "\\";
            List<Proc> own = new ArrayList<>();
            if (locations.add(folder)) {   // a package with several apps: its processes go to the first
                for (WinProc w : procs) {
                    if (lower(w.path()).startsWith(folder) && claimed.add(w.proc().pid())) {
                        own.add(w.proc());
                    }
                }
            }
            apps.add(app(entry, own, children));
        }

        // Desktop programs: any other program with a window, outside Windows' own folder.
        String windows = lower(systemRoot).replaceAll("\\\\+$", "") + "\\";
        Map<String, List<WinProc>> byPath = new LinkedHashMap<>();
        for (WinProc w : procs) {
            if (!w.path().isEmpty() && !claimed.contains(w.proc().pid()) && !lower(w.path()).startsWith(windows)
                    && !isHelper(w.proc().programName())) {
                byPath.computeIfAbsent(lower(w.path()), k -> new ArrayList<>()).add(w);
            }
        }
        for (List<WinProc> group : byPath.values()) {
            List<WinProc> windowed = group.stream().filter(w -> w.proc().hasWindow()).toList();
            if (windowed.isEmpty()) {
                continue;
            }
            WinProc main = windowed.get(0);
            String name = !main.description().isBlank() ? main.description().strip()
                    : !main.title().isBlank() ? main.title().strip() : withoutExe(main.proc().programName());
            DesktopEntry entry = DesktopEntry.windowsProgram(main.path(), name, main.title().strip());
            apps.add(app(entry, group.stream().map(WinProc::proc).toList(), children));
        }

        // The shell's helpers first, then the services.
        List<Service> services = new ArrayList<>();
        for (Helper h : HELPERS) {
            boolean running = procs.stream().anyMatch(w -> w.proc().programName().equalsIgnoreCase(h.exe()));
            services.add(new Service(h.exe(), "loaded", running ? "active" : "inactive", running ? "running" : "dead",
                    h.description()));
        }
        for (String raw : lines) {
            String[] f = clean(raw).split("\t", -1);
            if (f.length < 4 || !f[0].equals("S")) {
                continue;
            }
            String[] state = switch (f[2]) {
                case "Running" -> new String[] {"active", "running"};
                case "Stopped" -> new String[] {"inactive", "dead"};
                case "StartPending", "ContinuePending" -> new String[] {"activating", "start"};
                case "StopPending", "PausePending" -> new String[] {"deactivating", "stop"};
                default -> new String[] {"inactive", f[2].toLowerCase(Locale.ROOT)};
            };
            services.add(new Service(f[1], "loaded", state[0], state[1], f[3]));
        }
        return new Listing(List.copyOf(apps), List.copyOf(services));
    }

    private static App app(DesktopEntry entry, List<Proc> own, Map<Long, List<Proc>> children) {
        if (own.isEmpty()) {
            return App.notRunning(entry);
        }
        Set<Long> pids = new HashSet<>();
        own.forEach(p -> pids.add(p.pid()));
        List<Long> roots = own.stream().filter(p -> !pids.contains(p.ppid())).map(Proc::pid).toList();
        Set<Long> below = new HashSet<>();
        Deque<Proc> queue = new ArrayDeque<>(own);
        while (!queue.isEmpty()) {
            for (Proc child : children.getOrDefault(queue.pop().pid(), List.of())) {
                if (!pids.contains(child.pid()) && below.add(child.pid())) {
                    queue.add(child);
                }
            }
        }
        return new App(entry, own, roots, List.of(), below);
    }

    static boolean isHelper(String exe) {
        return HELPERS.stream().anyMatch(h -> h.exe().equalsIgnoreCase(exe));
    }

    /** Drops a byte-order mark and a line ending, should PowerShell send either. */
    private static String clean(String line) {
        String s = line.startsWith("﻿") ? line.substring(1) : line;
        return s.endsWith("\r") ? s.substring(0, s.length() - 1) : s;
    }

    private static String lower(String text) {
        return text.toLowerCase(Locale.ROOT);
    }

    private static String withoutExe(String name) {
        return lower(name).endsWith(".exe") ? name.substring(0, name.length() - 4) : name;
    }
}
