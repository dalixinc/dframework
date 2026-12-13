package com.dframework.ports;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads the sockets out of what {@code ss} (Linux) and Port Watch's
 * PowerShell script (Windows) print. Lines it can't read are skipped, so a
 * new column or a warning never stops the rest being shown.
 */
public final class SocketParsers {

    /** The first program in ss's process column: {@code users:(("firefox",pid=1234,fd=56),…)}. */
    private static final Pattern SS_PROCESS = Pattern.compile("\\(\"((?:[^\"\\\\]|\\\\.)*)\",pid=(\\d+)");

    /** Windows' TCP states, as {@code ss} names the same ones, so both read alike. */
    private static final Map<String, String> WINDOWS_STATES = Map.ofEntries(
            Map.entry("listen", "LISTEN"),
            Map.entry("established", "ESTAB"),
            Map.entry("synsent", "SYN-SENT"),
            Map.entry("synreceived", "SYN-RECV"),
            Map.entry("finwait1", "FIN-WAIT-1"),
            Map.entry("finwait2", "FIN-WAIT-2"),
            Map.entry("closewait", "CLOSE-WAIT"),
            Map.entry("closing", "CLOSING"),
            Map.entry("lastack", "LAST-ACK"),
            Map.entry("timewait", "TIME-WAIT"),
            Map.entry("closed", "CLOSED"),
            Map.entry("deletetcb", "CLOSED"));

    private SocketParsers() {
    }

    /** Every socket in {@code ss -tunapH} output. */
    public static List<PortSocket> ss(List<String> lines) {
        List<PortSocket> sockets = new ArrayList<>();
        for (String line : lines) {
            ssLine(line).ifPresent(sockets::add);
        }
        return sockets;
    }

    /**
     * One line of {@code ss -tunapH}: netid, state, receive and send queues,
     * local and peer address, then the process column if ss could see it.
     */
    static Optional<PortSocket> ssLine(String line) {
        String[] f = line.strip().split("\\s+", 7);
        if (f.length < 6 || !(f[0].equals("tcp") || f[0].equals("udp"))) {
            return Optional.empty();
        }
        Optional<HostPort> local = hostPort(f[4]);
        Optional<HostPort> peer = hostPort(f[5]);
        if (local.isEmpty() || peer.isEmpty()) {
            return Optional.empty();
        }
        String program = "";
        long pid = 0;
        if (f.length == 7) {
            Matcher m = SS_PROCESS.matcher(f[6]);
            if (m.find()) {
                program = m.group(1).replace("\\\"", "\"");
                pid = Long.parseLong(m.group(2));
            }
        }
        return Optional.of(new PortSocket(f[0], f[1], local.get().host(), local.get().port(), peer.get().host(),
                peer.get().port(), program, pid));
    }

    /**
     * Every socket in the Windows script's output: one tab-separated line
     * each, of protocol, state, local address and port, remote address and
     * port, owning process id and its name.
     */
    public static List<PortSocket> windows(List<String> lines) {
        List<PortSocket> sockets = new ArrayList<>();
        for (String raw : lines) {
            String line = raw.startsWith("\uFEFF") ? raw.substring(1) : raw;
            String[] f = line.replace("\r", "").split("\t", -1);
            if (f.length < 8 || !(f[0].equals("tcp") || f[0].equals("udp"))) {
                continue;
            }
            String state = f[0].equals("udp") ? "UNCONN"
                    : WINDOWS_STATES.get(f[1].strip().toLowerCase(Locale.ROOT));
            if (state == null) {
                continue;   // Bound: reserved, but not listening or connected yet
            }
            try {
                sockets.add(new PortSocket(f[0], state, f[2].strip(), Integer.parseInt(f[3].strip()),
                        f[4].isBlank() ? "*" : f[4].strip(), f[5].isBlank() ? 0 : Integer.parseInt(f[5].strip()),
                        f[7].strip(), Long.parseLong(f[6].strip())));
            } catch (NumberFormatException skip) {
                // a line the script didn't write
            }
        }
        return sockets;
    }

    record HostPort(String host, int port) {
    }

    /**
     * {@code 127.0.0.1:631}, {@code [::1]:631}, {@code *:5353},
     * {@code 127.0.0.53%lo:53} or {@code 0.0.0.0:*}: the interface after a
     * {@code %} is dropped, and a port of {@code *} is 0.
     */
    static Optional<HostPort> hostPort(String text) {
        int colon = text.lastIndexOf(':');
        if (colon <= 0) {
            return Optional.empty();
        }
        String host = text.substring(0, colon);
        String port = text.substring(colon + 1);
        if (host.startsWith("[") && host.endsWith("]")) {
            host = host.substring(1, host.length() - 1);
        }
        int scope = host.indexOf('%');
        if (scope > 0) {
            host = host.substring(0, scope);
        }
        try {
            return Optional.of(new HostPort(host, port.equals("*") ? 0 : Integer.parseInt(port)));
        } catch (NumberFormatException e) {
            return Optional.empty();
        }
    }
}
