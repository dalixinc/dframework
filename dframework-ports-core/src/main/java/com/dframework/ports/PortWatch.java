package com.dframework.ports;

import java.io.IOException;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import com.dframework.core.exec.CommandLines;
import com.dframework.core.exec.CommandRunner;

/**
 * Port Watch's engine: lists every TCP and UDP socket on this computer, with
 * the program that owns it where the system will say. On Linux it runs
 * {@code ss -tunapH}; on Windows, a PowerShell script reading
 * {@code Get-NetTCPConnection} and {@code Get-NetUDPEndpoint}.
 *
 * <p>It only reads: nothing it runs changes the system. Without
 * administrator rights the system names only the user's own programs, so
 * other users' and the system's sockets come back without an owner.
 *
 * <p>{@link #scan()} blocks: call it off the user-interface thread, one at
 * a time.
 */
public final class PortWatch {

    /** Runs a command; a seam, so tests can answer with canned output. */
    @FunctionalInterface
    public interface Runner {
        CommandRunner.Outcome run(List<String> command, Map<String, String> environment)
                throws IOException, InterruptedException;
    }

    /**
     * One look at the sockets.
     *
     * @param sockets every socket found, in the order the system listed them
     * @param command the command that ran, as it would be typed in a terminal
     * @param outcome how it ended
     */
    public record Scan(List<PortSocket> sockets, Instant taken, String command, CommandRunner.Outcome outcome) {

        public boolean succeeded() {
            return outcome.exitCode() == 0 && !outcome.cancelled();
        }

        /** How many sockets the system wouldn't name an owner for. */
        public long withoutOwner() {
            return sockets.stream().filter(s -> !s.hasOwner()).count();
        }
    }

    static final String POWERSHELL = "powershell.exe";

    /**
     * The Windows script: one tab-separated line per socket. No double quotes,
     * which Java's Windows process launcher doesn't escape reliably.
     */
    static final String WINDOWS_SCRIPT = String.join("; ",
            "[Console]::OutputEncoding = New-Object System.Text.UTF8Encoding $false",
            "$t = [char]9",
            "$n = @{}",
            "foreach ($p in Get-Process) { $n[$p.Id] = $p.ProcessName }",
            "foreach ($c in Get-NetTCPConnection -ErrorAction SilentlyContinue) {"
                    + " ('tcp', $c.State, $c.LocalAddress, $c.LocalPort, $c.RemoteAddress, $c.RemotePort,"
                    + " $c.OwningProcess, $n[[int]$c.OwningProcess]) -join $t }",
            "foreach ($u in Get-NetUDPEndpoint -ErrorAction SilentlyContinue) {"
                    + " ('udp', '', $u.LocalAddress, $u.LocalPort, '*', 0,"
                    + " $u.OwningProcess, $n[[int]$u.OwningProcess]) -join $t }",
            "exit 0");

    /** Numbers and messages in English, so the parser can read them. */
    private static final Map<String, String> C_LOCALE = Map.of("LC_ALL", "C");

    private final boolean windows;
    private final Runner runner;
    private final Clock clock;
    private volatile CommandRunner current;

    /** The engine for this computer. */
    public PortWatch() {
        this(isWindows(), null, Clock.systemUTC());
    }

    /**
     * For tests: an engine for either system, answering with {@code runner}.
     *
     * @param runner what runs the command; {@code null} for a real {@link CommandRunner}
     */
    public PortWatch(boolean windows, Runner runner, Clock clock) {
        this.windows = windows;
        this.runner = runner;
        this.clock = clock;
    }

    public static boolean isWindows() {
        return System.getProperty("os.name", "").startsWith("Windows");
    }

    /** Whether Port Watch works here: Windows, or Linux with {@code ss}. */
    public static boolean isSupported() {
        return isWindows() || CommandRunner.locate("ss").isPresent();
    }

    /** What {@link #scan()} runs. */
    public List<String> command() {
        return windows
                ? List.of(POWERSHELL, "-NoProfile", "-NonInteractive", "-Command", WINDOWS_SCRIPT)
                : List.of("ss", "-tunapH");
    }

    /** The command as it would be typed in a terminal. */
    public String display() {
        return windows ? "Get-NetTCPConnection; Get-NetUDPEndpoint  (PowerShell)" : CommandLines.display(command());
    }

    /** Lists the sockets now. Blocks until the command ends. */
    public Scan scan() throws IOException, InterruptedException {
        List<String> command = command();
        CommandRunner.Outcome outcome;
        long start = System.nanoTime();
        try {
            outcome = runner != null ? runner.run(command, windows ? Map.of() : C_LOCALE) : runReal(command);
        } catch (IOException e) {
            // Usually: the program isn't installed.
            outcome = new CommandRunner.Outcome(127, TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start),
                    false, false, List.of(e.getMessage() == null ? e.toString() : e.getMessage()));
        }
        List<PortSocket> sockets = outcome.exitCode() != 0 ? List.of()
                : windows ? SocketParsers.windows(outcome.lines()) : SocketParsers.ss(outcome.lines());
        return new Scan(List.copyOf(sockets), clock.instant(), display(), outcome);
    }

    private CommandRunner.Outcome runReal(List<String> command) throws IOException, InterruptedException {
        CommandRunner r = new CommandRunner();
        current = r;
        try {
            return r.run(command, windows ? Map.of() : C_LOCALE, line -> { });
        } finally {
            current = null;
        }
    }

    /** Stops a scan that's running, if there is one. */
    public void cancel() {
        CommandRunner r = current;
        if (r != null) {
            r.cancel();
        }
    }
}
