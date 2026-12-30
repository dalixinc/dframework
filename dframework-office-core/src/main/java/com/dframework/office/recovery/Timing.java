package com.dframework.office.recovery;

import java.time.Duration;

/**
 * When work is copied.
 *
 * @param pause  how long after the last change
 * @param steady how long it can be since the first one that isn't copied yet, while there are still more
 * @param most   the longest there can be from one copy to the next, unless making it takes longer than this
 * @param times  large work waits this many times as long as its last copy took
 */
public record Timing(Duration pause, Duration steady, Duration most, int times) {

    public static final Timing USUAL = new Timing(Duration.ofSeconds(2), Duration.ofSeconds(10), Duration.ofSeconds(60), 10);

    /**
     * When to make the next copy. All of these are in nanoseconds, on one clock.
     *
     * @param first when the first change was that isn't in a copy
     * @param last  when the latest was
     * @param ended when the last copy was done
     * @param took  how long that took, or -1 if there hasn't been one
     */
    long next(long first, long last, long ended, long took) {
        long due = Math.min(last + pause.toNanos(), first + steady.toNanos());
        if (took < 0) {
            return due;
        }
        // The most is from the end of one to the end of the next, so what the next is likely to take comes off it.
        long rest = Math.min(took * times, Math.max(0, most.toNanos() - took));
        return Math.max(due, ended + rest);
    }
}
