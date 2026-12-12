package com.dframework.serve;

import java.util.Objects;

/**
 * What to serve, and how.
 *
 * @param folder  the folder as typed; {@code ~} stands for the home folder
 *                ({@link ServeInput#resolve})
 * @param port    the port, 1 to 65535; 0 asks the system for any free port
 * @param network {@code true} to serve to the whole network, {@code false}
 *                (the default) for this computer only
 */
public record ServeOptions(String folder, int port, boolean network) {

    /** The port suggested at first, as for {@code jwebserver} and Python's {@code http.server}. */
    public static final int DEFAULT_PORT = 8000;

    public ServeOptions {
        Objects.requireNonNull(folder, "folder");
        if (port < 0 || port > 65_535) {
            throw new IllegalArgumentException("port must be 0 to 65535: " + port);
        }
    }

    /** The address to listen on: the loopback address alone, or every network interface. */
    public String bindAddress() {
        return network ? "0.0.0.0" : "127.0.0.1";
    }
}
