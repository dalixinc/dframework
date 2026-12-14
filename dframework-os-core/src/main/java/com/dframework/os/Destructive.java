package com.dframework.os;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Spots commands that are known to delete or change things, so a user's own
 * operation can't call itself read-only and run {@code rm}.
 *
 * <p>It's a list, so it catches honest mistakes and the obvious cases, and no
 * more: {@code python3 -c "…"} can delete files too, and no list would know.
 * That's why {@link Commander} also asks before the first run of anything home-made.
 * Where it isn't sure, it says yes: a wrong refusal costs less than a wrong run.
 */
final class Destructive {

    /** Programs that always change something. */
    private static final Set<String> ALWAYS = Set.of(
            // files
            "rm", "rmdir", "unlink", "shred", "truncate", "dd", "mv", "cp", "ln", "install", "rsync", "tee", "touch", "mkdir",
            "chmod", "chown", "chgrp", "chattr", "setfacl", "patch", "trash", "trash-put", "gio",
            // disks
            "mkswap", "wipefs", "diskpart", "format", "mount", "umount", "swapon", "swapoff", "fstrim", "fsck",
            // programs and the computer
            "kill", "pkill", "killall", "skill", "reboot", "shutdown", "poweroff", "halt", "modprobe", "rmmod",
            // accounts
            "useradd", "userdel", "usermod", "groupadd", "groupdel", "groupmod", "adduser", "deluser", "passwd", "chpasswd",
            // Windows
            "del", "erase", "rd", "move", "copy", "xcopy", "robocopy", "ren", "md", "taskkill", "bcdedit", "takeown", "icacls",
            "attrib", "cipher", "setx", "msiexec");

    /** Programs that only look, unless one of their words is one of these. */
    private static final Map<String, Pattern> WITH = Map.ofEntries(
            with("find", "-delete|-fprint.*|-fls"),
            with("sed", "-[nErsuz]*i.*|--in-place.*"),
            with("perl", "-[a-zA-Z]*i.*"),
            with("sort", "-o.*|--output.*"),
            with("tar", "-?[a-zA-Z]*[xcru][a-zA-Z]*|--(extract|get|create|append|update|delete|remove-files).*"),
            with("curl", "-[a-zA-Z]*[oOTXd].*|--(output|remote-name|upload-file|request|data).*"),
            with("systemctl", "start|stop|restart|reload.*|try-.*|enable|disable|reenable|mask|unmask|kill|clean|set-.*|edit|revert"
                    + "|preset.*|isolate|reset-failed|daemon-.*|reboot|poweroff|halt|suspend|hibernate|rescue|emergency"),
            with("service", "start|stop|restart|reload|force-reload"),
            with("journalctl", "--(vacuum|rotate|flush|sync|relinquish).*"),
            with("dmesg", "-[a-zA-Z]*[cCDEn].*|--(clear|read-clear|console-).*"),
            with("crontab", "-[a-z]*[re].*"),
            with("sysctl", "-[a-z]*[wp].*|--(write|load|system).*|.+=.*"),
            with("ip", "add|del|delete|set|flush|change|replace|append"),
            with("nmcli", "up|down|add|delete|modify|connect|disconnect|on|off|reload|edit"),
            with("apt", packages()), with("apt-get", packages()), with("dnf", packages()), with("yum", packages()),
            with("snap", packages()), with("flatpak", packages()), with("brew", packages()), with("winget", packages()),
            with("pip", packages()), with("pip3", packages()), with("npm", packages()),
            with("apt-mark", "auto|manual|hold|unhold|install|remove|purge"),
            with("dpkg", "-[irP].*|--(install|remove|purge|unpack|configure|clear).*"),
            with("pacman", "-S(?!.*[silgp]).*|-[RUD].*|--(sync|remove|upgrade|database)"),
            with("git", "add|am|apply|checkout|cherry-pick|clean|clone|commit|fetch|gc|init|merge|mv|prune|pull|push|rebase"
                    + "|reset|restore|revert|rm|stash|switch|-D|--delete"),
            with("docker", containers()), with("podman", containers()),
            with("launchctl", "load|unload|bootstrap|bootout|start|stop|kill|kickstart|enable|disable|remove|reboot"),
            with("diskutil", "(?i)(erase|partition|reformat|unmount|mount|eject|repair|rename|zero|secureErase|apfs).*"),
            with("reg", "(?i)add|delete|import|restore|load|unload|copy"),
            with("sc", "(?i)start|stop|pause|continue|delete|create|config|failure"),
            with("net", "(?i)start|stop|pause|continue|/add|/delete|/del|/active.*"),
            with("netsh", "(?i)add|delete|set|reset"),
            with("wmic", "(?i)call|create|delete|set"),
            with("schtasks", "(?i)/(create|delete|change|run|end)"),
            with("vssadmin", "(?i)delete|create|resize"),
            with("wevtutil", "(?i)cl|clear-log|sl|set-log|im|um"),
            with("chkdsk", "(?i)/[frxb].*|/spotfix|/offline.*"),
            with("fsutil", "(?i)set.*|delete.*|create.*"));

    /** Programs that run whatever follows them, so each word after them might be a program. */
    private static final Set<String> RUNNERS = Set.of("nohup", "nice", "ionice", "timeout", "gtimeout", "time", "setsid", "stdbuf",
            "busybox", "toybox", "watch", "strace", "ltrace", "chroot", "unshare", "flock", "parallel", "systemd-run",
            "flatpak-spawn", "command", "start");

    private static final Set<String> FIND_RUNS = Set.of("-exec", "-execdir", "-ok", "-okdir");

    // ---- PowerShell ---------------------------------------------------------------------------------

    /** What a cmdlet does to things is its first word. */
    private static final Pattern CMDLET = Pattern.compile("(?i)(?<![\\w-])(Remove|Set|Stop|Start|Restart|Suspend|Resume|Clear"
            + "|New|Move|Copy|Rename|Disable|Enable|Install|Uninstall|Add|Initialize|Reset|Invoke|Dismount|Mount|Optimize|Repair"
            + "|Resize|Register|Unregister|Update|Export|Expand|Compress|Save|Send|Undo|Restore|Checkpoint|Publish)-(\\w+)");
    /** Those that begin that way but only touch what's in memory. */
    private static final Set<String> HARMLESS = Set.of("start-sleep", "new-object", "new-timespan", "set-strictmode", "set-variable",
            "new-variable", "clear-variable", "remove-variable", "set-location", "add-member");
    private static final Pattern OTHER_CMDLET = Pattern.compile("(?i)(?<![\\w-])(Format-Volume|Out-File|Tee-Object)\\b");
    /** Calls into .NET that do the same. */
    private static final Pattern CALL = Pattern.compile("(?i)(::|\\.)(Delete|Kill|WriteAll\\w*|AppendAll\\w*|Move|MoveTo|CopyTo"
            + "|CreateDirectory|SetValue|DeleteValue|DeleteSubKey\\w*)\\s*\\(|::(Start|Copy|Create)\\s*\\(");
    /** Writing to a file, rather than to nowhere or with the rest of the output. */
    private static final Pattern REDIRECT = Pattern.compile(">(?!\\s*(\\$null|&1))");
    /** The short names for those cmdlets, and what would start a shell or run text as a command. */
    private static final Set<String> SHORT_NAMES = Set.of("ri", "mi", "ci", "cpi", "rni", "ni", "si", "sp", "rp", "ac", "clc", "spps",
            "saps", "sasv", "spsv", "iex", "icm", "iwmi", "ii", "sc", "cmd", "powershell", "pwsh", "wsl", "bash", "sh");

    private Destructive() {
    }

    private static Map.Entry<String, Pattern> with(String program, String words) {
        return Map.entry(program, Pattern.compile(words));
    }

    private static String packages() {
        return "install|reinstall|remove|uninstall|purge|autoremove|upgrade|full-upgrade|dist-upgrade|update|refresh|clean"
                + "|autoclean|cleanup|downgrade|revert|enable|disable|link|unlink|import|ci|publish";
    }

    private static String containers() {
        return "run|exec|start|stop|restart|kill|rm|rmi|prune|create|delete|pull|push|build|commit|cp|load|import|pause|unpause"
                + "|rename|update|up|down";
    }

    /**
     * What in {@code operation} is known to change things, whichever way its
     * switches and lists are set, or empty if nothing is.
     */
    static Optional<String> in(Operation operation) {
        List<String> all = new ArrayList<>();
        for (String word : operation.command()) {
            Matcher whole = Operation.PLACEHOLDER.matcher(word);
            all.addAll(whole.matches() ? everyWay(operation, whole.group(1), word) : List.of(word));
        }
        if (!operation.script()) {
            return inCommand(all);
        }
        // A script can have a switch part-way through a line.
        operation.options().forEach(option -> {
            all.addAll(option.on());
            all.addAll(option.off());
        });
        return inScript(String.join("\n", all));
    }

    private static List<String> everyWay(Operation operation, String name, String otherwise) {
        List<String> words = new ArrayList<>();
        operation.options().stream().filter(option -> option.id().equals(name)).forEach(option -> {
            words.addAll(option.on());
            words.addAll(option.off());
        });
        operation.inputs().stream().filter(input -> input.id().equals(name)).forEach(input -> {
            if (input.rule() instanceof InputRule.Choice choice) {
                words.addAll(choice.choices());
            } else {
                words.add(otherwise);
            }
        });
        return words;
    }

    /** The same for a command about to run: a program and its arguments. */
    static Optional<String> inCommand(List<String> words) {
        if (words.isEmpty()) {
            return Optional.empty();
        }
        String program = name(words.get(0));
        if (ALWAYS.contains(program) || program.startsWith("mkfs")) {
            return Optional.of(program);
        }
        List<String> rest = words.subList(1, words.size());
        Pattern changes = WITH.get(program);
        if (changes != null && !onlyLists(program, rest)) {
            Optional<String> found = rest.stream().filter(word -> changes.matcher(word).matches()).findFirst();
            if (found.isPresent()) {
                return Optional.of(program + " " + found.get());
            }
        }
        boolean runs = RUNNERS.contains(program);
        for (int i = 0; i < rest.size(); i++) {
            if (runs || (program.equals("find") && i > 0 && FIND_RUNS.contains(rest.get(i - 1)))) {
                Optional<String> found = inCommand(rest.subList(i, rest.size()));
                if (found.isPresent()) {
                    return found;
                }
            }
        }
        return Optional.empty();
    }

    /** Two that list what could be updated with the same word that updates it. */
    private static boolean onlyLists(String program, List<String> rest) {
        return switch (program) {
            case "snap" -> rest.contains("--list");
            // With anything else after it, winget would update that.
            case "winget" -> !rest.isEmpty() && rest.get(0).equals("upgrade")
                    && Set.of("--disable-interactivity", "--include-unknown").containsAll(rest.subList(1, rest.size()));
            default -> false;
        };
    }

    private static Optional<String> inScript(String text) {
        String script = text.replace("`", "");   // it can be put inside a name without changing what it means
        Matcher cmdlets = CMDLET.matcher(script);
        while (cmdlets.find()) {
            if (!HARMLESS.contains(cmdlets.group().toLowerCase(Locale.ROOT))) {
                return Optional.of(cmdlets.group());
            }
        }
        for (Pattern pattern : List.of(OTHER_CMDLET, CALL)) {
            Matcher found = pattern.matcher(script);
            if (found.find()) {
                return Optional.of(found.group().replaceAll("^(::|\\.)|\\s*\\($", ""));
            }
        }
        if (Pattern.compile("(^|[;|({=\\s])[&.]\\s*(\\$|\\(|\\{\\{)", Pattern.MULTILINE).matcher(script).find()) {
            return Optional.of("&, which runs whatever comes after it");
        }
        // Quotes around a program's name don't stop it running, but a > inside them is only a character.
        if (REDIRECT.matcher(script.replaceAll("'[^']*'", "''")).find()) {
            return Optional.of(">, which writes to a file");
        }
        for (String part : script.split("&&|[;|&\\n(){}=]")) {
            List<String> words = List.of(part.strip().replace("'", "").split("\\s+"));
            if (SHORT_NAMES.contains(name(words.get(0)))) {
                return Optional.of(words.get(0));
            }
            Optional<String> found = inCommand(words);
            if (found.isPresent()) {
                return found;
            }
        }
        return Optional.empty();
    }

    /** A program's name without its folder or ending: {@code /bin/rm} is {@code rm}. */
    private static String name(String program) {
        return program.replaceFirst(".*[/\\\\]", "").toLowerCase(Locale.ROOT).replaceFirst("\\.(exe|com|cmd|bat)$", "");
    }
}
