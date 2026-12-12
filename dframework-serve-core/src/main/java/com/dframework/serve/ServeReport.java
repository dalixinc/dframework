package com.dframework.serve;

import java.net.BindException;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.prefs.Preferences;

/**
 * Everything the D Server says apart from drawing it: status lines and their
 * tone, warnings, the audit records and the form's remembered settings. Both
 * the Swing and the JavaFX view use it, so they say the same things in the
 * same words.
 */
public final class ServeReport {

    /** How a status line should look. Each toolkit picks its own colours. */
    public enum Tone {
        NEUTRAL,
        GOOD,
        WARNING,
        BAD
    }

    /** A line for the status bar, with its tone. */
    public record Status(Tone tone, String text) {
    }

    /** The most requests the views keep in their table; older ones drop off. */
    public static final int MAX_ROWS = 2_000;

    /** Before serving starts. */
    public static final Status IDLE = new Status(Tone.NEUTRAL, "Choose a folder and press Start. Only this computer can see it.");

    private ServeReport() {
    }

    /** The command as the form stands, for "Under the hood". "FOLDER" stands in until a folder is typed. */
    public static String preview(String folder, String port, boolean network) {
        int p;
        try {
            p = Integer.parseInt(port.strip());
        } catch (NumberFormatException e) {
            p = ServeOptions.DEFAULT_PORT;
        }
        p = Math.max(0, Math.min(65_535, p));
        String f = folder.isBlank() ? "FOLDER" : folder;
        try {
            return ServeCommand.display(ServeCommand.arguments(new ServeOptions(f, p, network)));
        } catch (java.nio.file.InvalidPathException e) {
            return ServeCommand.display(java.util.List.of(ServeCommand.EXECUTABLE, "-b",
                    new ServeOptions("x", p, network).bindAddress(), "-p", String.valueOf(p), "-d", f));
        }
    }

    /** The status line while serving. */
    public static Status serving(DServer server) {
        String where = server.options().network()
                ? lanAddress().map(ip -> "http://" + ip + ":" + server.port() + "/ on your network, and ")
                        .orElse("your network, and ")
                : "";
        return new Status(Tone.GOOD, "Serving " + server.folder() + " at " + where + server.url());
    }

    /** The status line after stopping. */
    public static Status stopped(DServer server) {
        return new Status(Tone.NEUTRAL, "Stopped after " + duration(Duration.between(server.started(),
                java.time.Instant.now())) + ", " + count(server.requestCount(), "request") + ".");
    }

    /** Why serving couldn't start, in plain words. */
    public static String couldNotStart(ServeOptions options, Throwable error) {
        if (error instanceof BindException) {
            if (options.port() < ServeInput.FIRST_UNPRIVILEGED_PORT) {
                return "Port " + options.port() + " needs administrator rights. Try " + ServeOptions.DEFAULT_PORT
                        + " or another port above 1023.";
            }
            return "Port " + options.port() + " is already in use, perhaps by another server. Try another port.";
        }
        return "Could not start serving: " + (error.getMessage() != null ? error.getMessage() : error);
    }

    /**
     * A warning to show before serving {@code folder}, or empty. Serving the
     * home folder or the whole disk shares far more than most people mean to.
     */
    public static Optional<String> folderWarning(Path folder) {
        Path home = Path.of(System.getProperty("user.home")).toAbsolutePath().normalize();
        Path f = folder.toAbsolutePath().normalize();
        if (f.getParent() == null) {
            return Optional.of("This shares your whole disk (" + f + "). Choose the folder you mean to share.");
        }
        if (f.equals(home)) {
            return Optional.of("This shares your whole home folder, documents and all. Hidden files such as "
                    + ".ssh stay private, but everything else can be read. Choose a smaller folder if you can.");
        }
        return Optional.empty();
    }

    /** What to ask before serving to the network. */
    public static String networkQuestion(Path folder) {
        return "Anyone on your network will be able to read every file in " + folder
                + " (except hidden ones) while it's being served.\n\nShare it on your network?";
    }

    /**
     * This computer's address on the local network, such as 192.168.1.20, for
     * telling other devices where to look. Empty if there's none.
     */
    public static Optional<String> lanAddress() {
        try {
            for (NetworkInterface nic : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!nic.isUp() || nic.isLoopback() || nic.isVirtual()) {
                    continue;
                }
                for (InetAddress address : Collections.list(nic.getInetAddresses())) {
                    if (address instanceof Inet4Address && address.isSiteLocalAddress()) {
                        return Optional.of(address.getHostAddress());
                    }
                }
            }
        } catch (SocketException e) {
            // no network information: say nothing
        }
        return Optional.empty();
    }

    /** The audit details for serving that started. */
    public static Map<String, Object> startDetails(String display, DServer server) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("command", display);
        details.put("folder", server.folder().toString());
        details.put("port", server.port());
        details.put("network", server.options().network());
        details.put("outcome", "serving");
        return details;
    }

    /** The audit details for serving that couldn't start. */
    public static Map<String, Object> startFailedDetails(String display, ServeOptions options, Throwable error) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("command", display);
        details.put("folder", options.folder());
        details.put("port", options.port());
        details.put("outcome", "failed");
        details.put("error", couldNotStart(options, error));
        return details;
    }

    /** The audit details for serving that stopped: how long it ran and how many requests it answered. */
    public static Map<String, Object> stopDetails(String display, DServer server) {
        Map<String, Object> details = new LinkedHashMap<>();
        details.put("command", display);
        details.put("outcome", count(server.requestCount(), "request"));
        details.put("durationMs", Duration.between(server.started(), java.time.Instant.now()).toMillis());
        details.put("requests", server.requestCount());
        return details;
    }

    /** The form as last used; at first no folder, port 8000, this computer only. */
    public static ServeOptions restore(Preferences p) {
        int port = p.getInt("port", ServeOptions.DEFAULT_PORT);
        return new ServeOptions(p.get("folder", ""), port >= 1 && port <= 65_535 ? port : ServeOptions.DEFAULT_PORT,
                p.getBoolean("network", false));
    }

    /** Remembers {@code options} for next time. */
    public static void save(Preferences p, ServeOptions options) {
        p.put("folder", options.folder());
        p.putInt("port", options.port());
        p.putBoolean("network", options.network());
    }

    /** "2 minutes", "45 seconds", "1 hour 5 minutes". */
    static String duration(Duration d) {
        long s = d.toSeconds();
        if (s < 60) {
            return count(s, "second");
        }
        if (s < 3600) {
            return count(s / 60, "minute");
        }
        long minutes = (s % 3600) / 60;
        return count(s / 3600, "hour") + (minutes > 0 ? " " + count(minutes, "minute") : "");
    }

    static String count(long n, String noun) {
        return n + " " + noun + (n == 1 ? "" : "s");
    }

    /** The size column: "1.2 KB", "340 B", or blank if unknown. */
    public static String size(long bytes) {
        if (bytes < 0) {
            return "";
        }
        if (bytes < 1024) {
            return bytes + " B";
        }
        double kb = bytes / 1024.0;
        return kb < 1024 ? String.format(java.util.Locale.ROOT, "%.1f KB", kb)
                : String.format(java.util.Locale.ROOT, "%.1f MB", kb / 1024);
    }
}
