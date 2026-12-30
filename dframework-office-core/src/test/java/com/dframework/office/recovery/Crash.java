package com.dframework.office.recovery;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import java.util.function.BooleanSupplier;
import java.util.stream.Stream;

/** What the tests of recovery share. */
public final class Crash {

    /** Quick, so that the tests are. */
    public static final Timing QUICK = new Timing(Duration.ofMillis(20), Duration.ofMillis(100), Duration.ofMillis(400), 1);

    private Crash() {
    }

    public static void until(String what, BooleanSupplier so) {
        long end = System.nanoTime() + Duration.ofSeconds(20).toNanos();
        while (!so.getAsBoolean()) {
            if (System.nanoTime() > end) {
                throw new AssertionError("It never came to: " + what);
            }
            try {
                Thread.sleep(5);
            } catch (InterruptedException e) {
                throw new AssertionError(e);
            }
        }
    }

    public static List<Path> copies(Path folder) {
        try (Stream<Path> all = Files.walk(folder)) {
            return all.filter(each -> each.toString().endsWith(".recovery")).toList();
        } catch (IOException | java.io.UncheckedIOException e) {
            return List.of();   // it's changing, or isn't there
        }
    }

    /** Leaves what a program that stopped now would: the same copies, in a folder that nobody holds. */
    public static void leave(Path folder) throws IOException {
        Path dead = Files.createDirectory(folder.resolve(UUID.randomUUID().toString()));
        for (Path each : copies(folder)) {
            Files.copy(each, dead.resolve(UUID.randomUUID() + ".recovery"));
        }
    }
}
