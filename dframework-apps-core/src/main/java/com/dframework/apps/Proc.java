package com.dframework.apps;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * One running process, as {@code ps} reports it.
 *
 * @param pid        its process id
 * @param ppid       its parent's process id
 * @param state      {@code ps}'s STAT column, such as {@code Sl} or {@code T}
 * @param rssKb      resident memory, in KiB
 * @param cpuPercent CPU use over its lifetime, as {@code ps} computes it
 * @param elapsedSec how long it has run, in seconds
 * @param args       its command line, as one string (the kernel's copy, which
 *                   doesn't keep the original quoting)
 */
public record Proc(long pid, long ppid, String state, long rssKb, double cpuPercent, long elapsedSec, String args) {

    /** The command that lists the user's own processes, with the columns {@link #parse} reads. */
    public static List<String> listCommand(long uid) {
        return List.of("ps", "-U", Long.toString(uid), "-o", "pid=,ppid=,stat=,rss=,pcpu=,etimes=,args=");
    }

    /**
     * The first word of the command line: usually the program's path. A
     * quoted first word (Windows' {@code "C:\\Program Files\\…"}) is
     * taken whole, without its quotes.
     */
    public String program() {
        if (args.startsWith("\"")) {
            int close = args.indexOf('"', 1);
            return close < 0 ? args.substring(1) : args.substring(1, close);
        }
        int space = args.indexOf(' ');
        return space < 0 ? args : args.substring(0, space);
    }

    /** The second word, or empty: the script, when the program is an interpreter. */
    public String secondWord() {
        String[] words = args.split(" ", 3);
        return words.length > 1 ? words[1] : "";
    }

    /** The program's file name, without its folder (either kind of slash). */
    public String programName() {
        String program = program();
        return program.substring(Math.max(program.lastIndexOf('/'), program.lastIndexOf('\\')) + 1);
    }

    /** On Windows: not responding to its window messages ({@code H}, for hung), as Task Manager says. */
    public boolean isNotResponding() {
        return !state.isEmpty() && state.charAt(0) == 'H';
    }

    /** On Windows: it has a window of its own ({@code W} in its state). */
    public boolean hasWindow() {
        return state.indexOf('W') > 0;
    }

    /** Stopped by a signal ({@code T}) or by a debugger ({@code t}): it won't respond until resumed. */
    public boolean isStopped() {
        return !state.isEmpty() && (state.charAt(0) == 'T' || state.charAt(0) == 't');
    }

    /** Ended, but not yet collected by its parent: it can't be killed, only its parent can let it go. */
    public boolean isZombie() {
        return !state.isEmpty() && state.charAt(0) == 'Z';
    }

    /** Waiting on the disk or a driver ({@code D}): signals wait until it returns. */
    public boolean isUninterruptible() {
        return !state.isEmpty() && state.charAt(0) == 'D';
    }

    /**
     * Reads {@code ps -o pid=,ppid=,stat=,rss=,pcpu=,etimes=,args=}. The
     * command line is last because it can contain spaces; lines that don't
     * fit (kernel threads aren't the user's, so there shouldn't be any) are
     * skipped.
     */
    public static List<Proc> parse(List<String> lines) {
        List<Proc> procs = new ArrayList<>();
        for (String line : lines) {
            parseLine(line).ifPresent(procs::add);
        }
        return List.copyOf(procs);
    }

    static Optional<Proc> parseLine(String line) {
        String[] f = line.strip().split("\\s+", 7);
        if (f.length < 7) {
            return Optional.empty();
        }
        try {
            return Optional.of(new Proc(Long.parseLong(f[0]), Long.parseLong(f[1]), f[2], Long.parseLong(f[3]),
                    Double.parseDouble(f[4].replace(',', '.')), Long.parseLong(f[5]), f[6]));
        } catch (NumberFormatException notAProcessLine) {
            return Optional.empty();
        }
    }
}
