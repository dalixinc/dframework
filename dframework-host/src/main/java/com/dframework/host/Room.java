package com.dframework.host;

/** Whether the memory is nearly used up. */
final class Room {

    /** Past this much of it, nothing new is begun, which leaves enough for people to save what they have. */
    private static final double FULL = 0.7;
    /** Finding out properly takes a moment, so not more often than this. */
    private static final long BETWEEN = 5_000_000_000L;

    private final long most;
    private long looked = System.nanoTime() - BETWEEN;
    private boolean full;

    /** @param mostMb the most to use, or 0 for whatever Java was given */
    Room(int mostMb) {
        long given = Runtime.getRuntime().maxMemory();
        this.most = mostMb == 0 ? given : Math.min(given, (long) mostMb << 20);
    }

    synchronized boolean full() {
        if (used() < most * FULL) {
            full = false;
        } else if (System.nanoTime() - looked >= BETWEEN) {
            System.gc();   // much of what's counted as used may be left over from requests that are done
            full = used() >= most * FULL;
            looked = System.nanoTime();
        }
        return full;
    }

    private static long used() {
        return Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory();
    }
}
