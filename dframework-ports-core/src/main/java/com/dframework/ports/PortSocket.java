package com.dframework.ports;

import java.util.Locale;

/**
 * One socket: a port a program is listening on, or a connection it has.
 *
 * @param protocol      {@code "tcp"} or {@code "udp"}
 * @param state         as the system names it, in capitals: {@code LISTEN}, {@code ESTAB}, {@code UNCONN}…
 * @param localAddress  the address it's bound to, without brackets: {@code 127.0.0.1}, {@code ::}, {@code *}
 * @param localPort     its port on this computer
 * @param remoteAddress the other end's address, or {@code "*"} when there's none
 * @param remotePort    the other end's port, or 0 when there's none
 * @param program       the owning program's name, or {@code ""} when the system wouldn't say
 *                      (another user's or the system's, without administrator rights)
 * @param pid           the owning process id, or 0 when unknown
 */
public record PortSocket(String protocol, String state, String localAddress, int localPort, String remoteAddress,
        int remotePort, String program, long pid) {

    public PortSocket {
        protocol = protocol.toLowerCase(Locale.ROOT);
        state = state.toUpperCase(Locale.ROOT);
    }

    /**
     * Whether it's waiting for others to connect: a TCP port in {@code LISTEN},
     * or a UDP port with no fixed other end (it will take packets from anyone).
     */
    public boolean isListening() {
        return "LISTEN".equals(state) || ("udp".equals(protocol) && remotePort == 0);
    }

    /** Whether only this computer can reach it: it's bound to a loopback address. */
    public boolean isLoopback() {
        String a = localAddress;
        return a.startsWith("127.") || a.equals("::1") || a.equals("localhost") || a.startsWith("::ffff:127.");
    }

    /** Whether it's bound to every address: other computers can reach it, firewall allowing. */
    public boolean isEverywhere() {
        return localAddress.equals("*") || localAddress.equals("0.0.0.0") || localAddress.equals("::");
    }

    /** Whether the owning process is known, so App Manager could be asked about it. */
    public boolean hasOwner() {
        return pid > 0;
    }

    /** {@code 127.0.0.1:8080}, or {@code [::1]:8080} for IPv6. */
    public String local() {
        return join(localAddress, localPort);
    }

    /** The other end, or {@code ""} when there's none. */
    public String remote() {
        return remotePort == 0 && (remoteAddress.equals("*") || remoteAddress.isEmpty()
                || remoteAddress.equals("0.0.0.0") || remoteAddress.equals("::"))
                ? "" : join(remoteAddress, remotePort);
    }

    static String join(String address, int port) {
        String a = address.contains(":") ? "[" + address + "]" : address;
        return a + ":" + (port == 0 ? "*" : String.valueOf(port));
    }
}
