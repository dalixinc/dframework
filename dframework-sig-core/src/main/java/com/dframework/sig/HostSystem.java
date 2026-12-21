package com.dframework.sig;

import java.util.Locale;

/** Which kind of system this is, for the terminal commands Under the hood shows. */
public enum HostSystem {
    LINUX, MACOS, WINDOWS;

    /** This computer's. */
    public static HostSystem current() {
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        return os.startsWith("windows") ? WINDOWS : os.contains("mac") || os.contains("darwin") ? MACOS : LINUX;
    }
}
