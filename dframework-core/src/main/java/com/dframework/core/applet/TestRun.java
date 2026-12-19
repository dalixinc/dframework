package com.dframework.core.applet;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Starts a saved applet as a program of its own, as the Meta Creator's <em>Test run</em> does: the same Java and the
 * same jars as the demo that's running, given {@code --applet} and the file.
 *
 * <p>It's a separate program, not a window inside this one, so the applet's theme and icons don't change the demo's,
 * and closing it (which ends an applet) leaves the demo open. What it prints is thrown away: if it can't start, it
 * says so in a window of its own.
 */
public final class TestRun {

    /** Passed on, if they're set, so a demo started with its own settings folder starts its test runs with it too. */
    private static final List<String> PASSED_ON = List.of("user.home", "java.util.prefs.userRoot", "prism.order");

    private TestRun() {
    }

    /**
     * The command that runs {@code file} with {@code main}, a demo's main class. A demo started as a module (the
     * JavaFX one) is started that way again, with every module it was given.
     */
    public static List<String> command(Path file, Class<?> main) {
        List<String> command = new ArrayList<>();
        command.add(Path.of(System.getProperty("java.home"), "bin", "java").toString());
        for (String property : PASSED_ON) {
            String value = System.getProperty(property);
            if (value != null) {
                command.add("-D" + property + "=" + value);
            }
        }
        String modulePath = System.getProperty("jdk.module.path");
        if (main.getModule().isNamed() && modulePath != null) {
            command.addAll(List.of("--module-path", modulePath, "--add-modules=ALL-MODULE-PATH",
                    "--module", main.getModule().getName() + "/" + main.getName()));
        } else {
            command.addAll(List.of("-cp", System.getProperty("java.class.path"), main.getName()));
        }
        command.addAll(List.of("--applet", file.toAbsolutePath().toString()));
        return command;
    }

    /** Starts it, and returns at once. */
    public static Process start(Path file, Class<?> main) throws IOException {
        return new ProcessBuilder(command(file, main)).redirectErrorStream(true)
                .redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
    }
}
