package com.dframework.apps;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Which processes are Flatpak apps, from {@code flatpak ps}. A Flatpak app
 * runs inside a sandbox ({@code bwrap}), so its processes' command lines
 * don't name it; Flatpak's own list does.
 */
public final class FlatpakInstances {

    private FlatpakInstances() {
    }

    /** The command whose output {@link #parse} reads. */
    public static List<String> listCommand() {
        return List.of("flatpak", "ps", "--columns=pid,child-pid,application");
    }

    /**
     * Reads {@code flatpak ps --columns=pid,child-pid,application}: tab or
     * space separated, one sandbox per line.
     *
     * @return each sandbox's process ids (the {@code bwrap} and its first
     *         child), mapped to the application id
     */
    public static Map<Long, String> parse(List<String> lines) {
        Map<Long, String> byPid = new HashMap<>();
        for (String line : lines) {
            String[] f = line.strip().split("\\s+");
            if (f.length < 3) {
                continue;
            }
            try {
                byPid.put(Long.parseLong(f[0]), f[2]);
                byPid.put(Long.parseLong(f[1]), f[2]);
            } catch (NumberFormatException header) {
                // a header line, if a version prints one
            }
        }
        return Map.copyOf(byPid);
    }
}
