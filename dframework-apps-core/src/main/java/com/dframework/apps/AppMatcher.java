package com.dframework.apps;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

/**
 * Works out which running processes belong to which installed app.
 *
 * <p>A desktop file only says how an app <i>starts</i>, and what runs can
 * differ, so a process belongs to an app when:
 * <ul>
 * <li><b>Flatpak:</b> it's in the app's sandbox, as {@code flatpak ps} says,
 *     or descends from it;</li>
 * <li><b>Snap:</b> its program is under {@code /snap/<name>/};</li>
 * <li><b>otherwise,</b> its program is the one the {@code Exec} line runs,
 *     by path (symbolic links followed) or by name, or that name with a
 *     launcher's usual suffix ({@code gnome-terminal} runs
 *     {@code gnome-terminal-server}), or it's in the same folder under
 *     {@code /opt} or similar ({@code google-chrome} is a script that runs
 *     {@code chrome} beside it), or its name is the window class.
 *     Interpreters ({@code python3}, {@code java}…) only match when the
 *     script or jar matches too, or every Python program would be one app.</li>
 * </ul>
 * Each process belongs to one app at most: the one it matches best. On
 * equal matches, an app named after the program beats a hidden helper
 * ({@code NoDisplay}) or a shortcut with extra arguments, so a browser's
 * windows belong to the browser, not to its URL-handler entry.
 */
public final class AppMatcher {

    private static final Set<String> INTERPRETERS = Set.of("sh", "bash", "dash", "zsh", "python", "python3",
            "perl", "ruby", "node", "java", "electron", "mono", "wine", "env", "gjs", "lua");
    private static final Set<String> LAUNCHER_SUFFIXES = Set.of("-server", "-bin", ".bin", "-wrapped", "-real",
            "_bin", "-service");
    /** Folders shared by many programs: being in the same one says nothing. */
    private static final Set<String> SHARED_FOLDERS = Set.of("/usr/bin", "/bin", "/usr/sbin", "/sbin",
            "/usr/local/bin", "/usr/libexec", "/usr/lib", "/usr/games", "/snap/bin", "/app/bin", "/usr/lib64");

    private final Function<String, Optional<Path>> resolve;

    /** @param resolve turns a program in an {@code Exec} line into a real path (see {@link #onPath}) */
    public AppMatcher(Function<String, Optional<Path>> resolve) {
        this.resolve = resolve;
    }

    /** Finds programs as a shell would, on {@code PATH}, and follows symbolic links. */
    public static Function<String, Optional<Path>> onPath(String path) {
        return program -> {
            if (program.isEmpty()) {
                return Optional.empty();
            }
            List<Path> candidates = new ArrayList<>();
            if (program.contains("/")) {
                candidates.add(Path.of(program));
            } else {
                for (String dir : path.split(":")) {
                    if (!dir.isBlank()) {
                        candidates.add(Path.of(dir, program));
                    }
                }
            }
            for (Path candidate : candidates) {
                if (Files.isExecutable(candidate)) {
                    try {
                        return Optional.of(candidate.toRealPath());
                    } catch (java.io.IOException gone) {
                        return Optional.of(candidate);
                    }
                }
            }
            return Optional.empty();
        };
    }

    /**
     * Matches processes to apps.
     *
     * @param entries  the installed apps
     * @param procs    the user's processes
     * @param flatpaks Flatpak sandboxes' process ids, by app id
     * @return every app, running or not, in the entries' order
     */
    public List<App> match(List<DesktopEntry> entries, List<Proc> procs, Map<Long, String> flatpaks) {
        Map<Long, Proc> byPid = new HashMap<>();
        Map<Long, List<Proc>> children = new HashMap<>();
        for (Proc p : procs) {
            byPid.put(p.pid(), p);
            children.computeIfAbsent(p.ppid(), k -> new ArrayList<>()).add(p);
        }

        // Each process goes to the app that matches it best; on a tie, the first found.
        List<Matcher> matchers = entries.stream().map(e -> matcherFor(e, flatpaks, byPid)).toList();
        Map<Long, DesktopEntry> owner = new HashMap<>();
        for (Proc p : procs) {
            int best = 0;
            for (int i = 0; i < entries.size(); i++) {
                int strength = matchers.get(i).strength(p);
                if (strength > 0) {
                    int score = strength * 10 + preference(entries.get(i), p);
                    if (score > best) {
                        best = score;
                        owner.put(p.pid(), entries.get(i));
                    }
                }
            }
        }

        Map<String, List<Proc>> ownById = new LinkedHashMap<>();
        for (Proc p : procs) {
            DesktopEntry e = owner.get(p.pid());
            if (e != null) {
                ownById.computeIfAbsent(e.id(), k -> new ArrayList<>()).add(p);
            }
        }

        List<App> apps = new ArrayList<>();
        for (DesktopEntry entry : entries) {
            List<Proc> own = ownById.getOrDefault(entry.id(), List.of());
            if (own.isEmpty()) {
                apps.add(App.notRunning(entry));
                continue;
            }
            List<Long> roots = new ArrayList<>();
            List<Proc> ordered = new ArrayList<>();
            for (Proc p : own) {
                if (owner.get(p.ppid()) != entry) {
                    roots.add(p.pid());
                    ordered.add(p);
                }
            }
            for (Proc p : own) {
                if (!roots.contains(p.pid())) {
                    ordered.add(p);
                }
            }
            apps.add(new App(entry, ordered, roots, started(own, owner, children), below(own, children)));
        }
        return List.copyOf(apps);
    }

    /** Every descendant of the app's processes, whoever owns them. */
    private static java.util.Set<Long> below(List<Proc> own, Map<Long, List<Proc>> children) {
        java.util.Set<Long> below = new java.util.HashSet<>();
        Deque<Proc> queue = new ArrayDeque<>(own);
        while (!queue.isEmpty()) {
            for (Proc child : children.getOrDefault(queue.pop().pid(), List.of())) {
                if (below.add(child.pid())) {
                    queue.add(child);
                }
            }
        }
        return below;
    }

    /** Descendants of the app's processes that no app owns: what it started. */
    private static List<Proc> started(List<Proc> own, Map<Long, DesktopEntry> owner, Map<Long, List<Proc>> children) {
        List<Proc> started = new ArrayList<>();
        Deque<Proc> queue = new ArrayDeque<>(own);
        while (!queue.isEmpty()) {
            for (Proc child : children.getOrDefault(queue.pop().pid(), List.of())) {
                if (!owner.containsKey(child.pid()) && !started.contains(child)) {
                    started.add(child);
                    queue.add(child);
                }
            }
        }
        return started;
    }

    /** How well a process matches an app: 0 not at all, up to 7 for Flatpak's and Snap's certainty. */
    private interface Matcher {
        int strength(Proc p);
    }

    /**
     * Breaks ties between apps that match a process equally: an entry
     * named after the program wins, and hidden helpers or shortcuts with
     * extra arguments ({@code gnome-software --details=…}) lose. Always
     * between -3 and 2, so it never outweighs a stronger match.
     */
    private static int preference(DesktopEntry entry, Proc p) {
        int score = 0;
        String id = entry.id().toLowerCase(Locale.ROOT);
        String program = p.programName().toLowerCase(Locale.ROOT);
        if (id.contains(program) || entry.name().toLowerCase(Locale.ROOT).equals(program)) {
            score += 2;
        }
        if (entry.noDisplay()) {
            score -= 2;
        }
        List<String> args = entry.arguments();
        int at = args.indexOf(DesktopExec.program(args));
        if (at >= 0 && args.size() > at + 1) {
            score -= 1;
        }
        return score;
    }

    private Matcher matcherFor(DesktopEntry entry, Map<Long, String> flatpaks, Map<Long, Proc> byPid) {
        return switch (entry.kind()) {
            case FLATPAK -> flatpakMatcher(entry.flatpakId(), flatpaks, byPid);
            case SNAP -> p -> p.program().startsWith("/snap/" + entry.snapName() + "/") ? 7 : 0;
            case NATIVE -> nativeMatcher(entry);
            case PACKAGED, PROGRAM -> p -> 0;   // Windows': WindowsApps matches those
        };
    }

    /** In the sandbox: a sandbox process itself, or anything descending from one. */
    private static Matcher flatpakMatcher(String appId, Map<Long, String> flatpaks, Map<Long, Proc> byPid) {
        return p -> {
            Proc at = p;
            for (int depth = 0; at != null && depth < 64; depth++) {
                if (appId.equals(flatpaks.get(at.pid()))) {
                    return 7;
                }
                at = byPid.get(at.ppid());
            }
            return 0;
        };
    }

    private Matcher nativeMatcher(DesktopEntry entry) {
        List<String> args = entry.arguments();
        String program = DesktopExec.program(args);
        String name = fileName(program);
        if (program.isEmpty() || name.equals("flatpak") || name.equals("snap")) {
            return p -> 0;   // a Flatpak or Snap launcher without the marker: nothing to go on
        }
        Optional<Path> real = resolve.apply(program);
        String realName = real.map(r -> fileName(r.toString())).orElse(name);
        String realDir = real.map(r -> r.getParent() == null ? "" : r.getParent().toString()).orElse("");
        String wmClass = entry.startupWmClass().toLowerCase(Locale.ROOT);

        if (INTERPRETERS.contains(name) || INTERPRETERS.contains(realName)) {
            // Match the script or jar it runs, not the interpreter.
            String script = scriptArgument(args, program);
            if (script.isEmpty()) {
                return p -> 0;
            }
            String scriptName = fileName(script);
            return p -> (INTERPRETERS.contains(p.programName()) || p.programName().startsWith("python"))
                    && p.args().contains(scriptName) ? 5 : 0;
        }
        return p -> {
            String pName = p.programName();
            String pProgram = p.program();
            if (pProgram.equals(program) || real.map(r -> r.toString().equals(pProgram)).orElse(false)) {
                return 6;
            }
            if (pName.equals(name) || pName.equals(realName)) {
                return 5;
            }
            // An interpreter running this program as a script ("python3 /usr/bin/foo").
            if (INTERPRETERS.contains(pName) && fileName(p.secondWord()).equals(name)) {
                return 5;
            }
            for (String suffix : LAUNCHER_SUFFIXES) {
                if (pName.equals(name + suffix) || pName.equals(realName + suffix)) {
                    return 4;
                }
            }
            if (!realDir.isEmpty() && !SHARED_FOLDERS.contains(realDir) && pProgram.startsWith(realDir + "/")) {
                return 3;
            }
            return !wmClass.isEmpty() && pName.toLowerCase(Locale.ROOT).equals(wmClass) ? 3 : 0;
        };
    }

    /** After an interpreter, the first argument that isn't an option: the script or jar. */
    private static String scriptArgument(List<String> args, String program) {
        int at = args.indexOf(program);
        for (int i = at + 1; i < args.size(); i++) {
            String a = args.get(i);
            if (a.equals("-jar") || a.equals("-m")) {
                continue;
            }
            if (!a.startsWith("-")) {
                return a;
            }
        }
        return "";
    }

    static String fileName(String program) {
        return program.substring(program.lastIndexOf('/') + 1);
    }
}
