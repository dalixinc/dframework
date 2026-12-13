package com.dframework.ports;

import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What Port Watch says, in words, and what it records: shared by the Swing
 * and JavaFX views so the two read and audit alike.
 */
public final class PortsReport {

    /** What the table says before the first look. */
    public static final String EMPTY = "No ports yet. Press Refresh.";

    /** How often Keep watching looks again, in seconds. */
    public static final int WATCH_SECONDS = 5;

    /** Ports people meet often, and what usually listens on them. */
    private static final Map<Integer, String> WELL_KNOWN = Map.ofEntries(
            Map.entry(20, "FTP data"),
            Map.entry(21, "FTP"),
            Map.entry(22, "SSH"),
            Map.entry(23, "Telnet"),
            Map.entry(25, "SMTP (mail)"),
            Map.entry(53, "DNS"),
            Map.entry(67, "DHCP server"),
            Map.entry(68, "DHCP client"),
            Map.entry(80, "HTTP (web)"),
            Map.entry(110, "POP3 (mail)"),
            Map.entry(123, "NTP (time)"),
            Map.entry(135, "Windows RPC"),
            Map.entry(137, "NetBIOS names"),
            Map.entry(138, "NetBIOS datagrams"),
            Map.entry(139, "NetBIOS sessions"),
            Map.entry(143, "IMAP (mail)"),
            Map.entry(443, "HTTPS (web)"),
            Map.entry(445, "SMB (file sharing)"),
            Map.entry(465, "SMTPS (mail)"),
            Map.entry(587, "SMTP submission (mail)"),
            Map.entry(631, "IPP (printing)"),
            Map.entry(993, "IMAPS (mail)"),
            Map.entry(995, "POP3S (mail)"),
            Map.entry(1900, "SSDP (device discovery)"),
            Map.entry(3000, "Development web server"),
            Map.entry(3306, "MySQL"),
            Map.entry(3389, "Remote Desktop"),
            Map.entry(5353, "mDNS (local discovery)"),
            Map.entry(5355, "LLMNR (local names)"),
            Map.entry(5432, "PostgreSQL"),
            Map.entry(5900, "VNC (screen sharing)"),
            Map.entry(6379, "Redis"),
            Map.entry(8000, "Development web server"),
            Map.entry(8080, "Web (alternative)"),
            Map.entry(8443, "HTTPS (alternative)"),
            Map.entry(9090, "Web console"),
            Map.entry(27017, "MongoDB"));

    private PortsReport() {
    }

    /** What usually uses this port, or {@code ""}. */
    public static String service(int port) {
        return WELL_KNOWN.getOrDefault(port, "");
    }

    /**
     * What usually uses the socket's port: its own port when it's listening,
     * the other end's when it's a connection (its own is then a throwaway one).
     */
    public static String usualUse(PortSocket s) {
        return service(s.isListening() ? s.localPort() : s.remotePort());
    }

    /** Who can reach a listening port, in words. */
    public static String reach(PortSocket s) {
        if (s.isLoopback()) {
            return "This computer only";
        }
        if (s.isEverywhere()) {
            return "Your network";
        }
        return "Via " + s.localAddress();
    }

    /** The socket's state in words. */
    public static String state(PortSocket s) {
        if (s.isListening()) {
            return "Listening";
        }
        return switch (s.state()) {
            case "ESTAB" -> "Connected";
            case "SYN-SENT" -> "Connecting";
            case "SYN-RECV" -> "Being connected to";
            case "TIME-WAIT" -> "Closed (waiting)";
            case "CLOSE-WAIT" -> "Closing (other end left)";
            case "FIN-WAIT-1", "FIN-WAIT-2", "CLOSING", "LAST-ACK" -> "Closing";
            case "CLOSED", "UNCONN" -> "Closed";
            default -> s.state();
        };
    }

    /** The owning program, or a word saying the system didn't say. */
    public static String program(PortSocket s) {
        if (!s.program().isEmpty()) {
            return s.program();
        }
        return s.hasOwner() ? "process " + s.pid() : "(not shown)";
    }

    /** Explains a blank owner, for a tooltip or the status line. */
    public static final String NO_OWNER = "The system names only your own programs. This one belongs to "
            + "another user or the system; run as an administrator to see whose.";

    /**
     * The sockets to show: listening ones only, or everything, listening
     * ones first. Each group is sorted by port, then by program.
     */
    public static List<PortSocket> shown(List<PortSocket> sockets, boolean listeningOnly) {
        Comparator<PortSocket> order = Comparator.comparing((PortSocket s) -> !s.isListening())
                .thenComparingInt(s -> s.isListening() ? s.localPort() : 0)
                .thenComparing(s -> s.program().toLowerCase(java.util.Locale.ROOT))
                .thenComparing(PortSocket::remote)
                .thenComparing(PortSocket::protocol);
        return sockets.stream().filter(s -> !listeningOnly || s.isListening()).sorted(order).toList();
    }

    /** What the status line says after a look. */
    public static String summary(PortWatch.Scan scan) {
        if (!scan.succeeded()) {
            return couldNotList(scan);
        }
        long listening = scan.sockets().stream().filter(PortSocket::isListening).count();
        long connections = scan.sockets().size() - listening;
        StringBuilder text = new StringBuilder()
                .append(count(listening, "port", "ports")).append(" listening, ")
                .append(count(connections, "connection", "connections")).append('.');
        long unknown = scan.withoutOwner();
        if (unknown > 0) {
            text.append(' ').append(unknown).append(unknown == 1 ? " belongs" : " belong")
                    .append(" to another user or the system, so the program isn't shown.");
        }
        return text.toString();
    }

    /** The status line when the command failed. */
    public static String couldNotList(PortWatch.Scan scan) {
        List<String> lines = scan.outcome().lines();
        String why = lines.isEmpty() ? "it ended with code " + scan.outcome().exitCode() : lines.get(0).strip();
        return "Couldn't list ports: " + why;
    }

    /**
     * The listening ports in {@code now} that weren't in {@code before}, for
     * Keep watching to point out: something just started serving.
     */
    public static List<PortSocket> newListeners(List<PortSocket> before, List<PortSocket> now) {
        Set<String> seen = new HashSet<>();
        before.stream().filter(PortSocket::isListening).forEach(s -> seen.add(key(s)));
        return now.stream().filter(PortSocket::isListening).filter(s -> !seen.contains(key(s))).toList();
    }

    /** {@code "New: python3 on 8000 (tcp)"}, for the status line. */
    public static String announce(List<PortSocket> fresh) {
        if (fresh.isEmpty()) {
            return "";
        }
        String list = fresh.stream().limit(3)
                .map(s -> program(s) + " on " + s.localPort() + " (" + s.protocol() + ")")
                .reduce((a, b) -> a + ", " + b).orElse("");
        return "New: " + list + (fresh.size() > 3 ? " and " + (fresh.size() - 3) + " more" : "") + ".";
    }

    /** The status line after asking App Manager about a socket's owner. */
    public static String askedAppManager(PortSocket s, boolean understood) {
        return understood ? "Asked App Manager about " + program(s) + " (process " + s.pid() + ")."
                : "App Manager couldn't look for process " + s.pid() + " here.";
    }

    /** What App Manager is asked: {@code pid}, and {@code program} when known. */
    public static Map<String, String> appManagerRequest(PortSocket s) {
        Map<String, String> request = new LinkedHashMap<>();
        request.put(PortsInfo.PID_REQUEST, String.valueOf(s.pid()));
        if (!s.program().isEmpty()) {
            request.put(PortsInfo.PROGRAM_REQUEST, s.program());
        }
        return request;
    }

    /** The details a look is audited with, for Under the hood's history. */
    public static Map<String, Object> scanDetails(PortWatch.Scan scan) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("command", scan.command());
        details.put("outcome", scan.outcome().cancelled() ? "cancelled" : scan.succeeded() ? "ok" : "failed");
        details.put("exitCode", scan.outcome().exitCode());
        details.put("durationMs", scan.outcome().durationMs());
        details.put("sockets", scan.sockets().size());
        details.put("listening", scan.sockets().stream().filter(PortSocket::isListening).count());
        return details;
    }

    /** The caption above Under the hood's command. */
    public static String caption(boolean windows) {
        return windows
                ? "Port Watch asks PowerShell for every TCP connection and UDP endpoint, and the program that owns each:"
                : "Port Watch runs ss for TCP and UDP sockets and their programs. With sudo, it names everyone's:";
    }

    private static String count(long n, String one, String many) {
        return n + " " + (n == 1 ? one : many);
    }

    private static String key(PortSocket s) {
        return s.protocol() + " " + s.local() + " " + s.pid();
    }
}
