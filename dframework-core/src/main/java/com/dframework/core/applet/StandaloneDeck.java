package com.dframework.core.applet;

import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * An App Deck that runs as its own application, such as Tracker Three, started from another one, such as a demo,
 * in its own process. Closing it never closes the one that started it, and its Cartridges stay out of the other's
 * bar.
 *
 * <p>Its jars are found from the system property {@code dframework.deck.<id>.path}, a class path, which the demos'
 * {@code run} tasks set. Without it, they're looked for in a folder named {@code id} beside the starting
 * application's {@code lib} folder, where the demos' downloads put them.
 *
 * @param id       such as "tracker-three": the property's name and the folder's
 * @param name     such as "Tracker Three"
 * @param mainClass the class to start, such as {@code com.dframework.tracker.swing.TrackerThreeApp}
 */
public record StandaloneDeck(String id, String name, String mainClass) {

    public StandaloneDeck {
        Objects.requireNonNull(id);
        Objects.requireNonNull(name);
        Objects.requireNonNull(mainClass);
    }

    /** The system property that names its class path. */
    public String property() {
        return "dframework.deck." + id + ".path";
    }

    /**
     * Its class path, if its jars can be found.
     *
     * @param starter a class of the application that starts it, to find the folder it was installed in
     */
    public Optional<String> classPath(Class<?> starter) {
        String given = System.getProperty(property());
        if (given != null && !given.isBlank()) {
            return Optional.of(given);
        }
        return installedFolder(starter).flatMap(StandaloneDeck::jarsIn);
    }

    /** The command that starts it, with this Java, as it would be typed. */
    public List<String> command(String classPath) {
        return command(classPath, List.of());
    }

    /** The command that starts it with these arguments, such as Tracker Three for the web's {@code --open}. */
    public List<String> command(String classPath, List<String> args) {
        Path java = Path.of(System.getProperty("java.home"), "bin", "java");
        List<String> command = new ArrayList<>(List.of(java.toString(), "-cp", classPath, mainClass));
        command.addAll(args);
        return List.copyOf(command);
    }

    /** Starts it in its own process, which carries on if this one ends. */
    public Process start(Class<?> starter) throws IOException {
        return start(starter, List.of());
    }

    /** Starts it in its own process with these arguments. */
    public Process start(Class<?> starter, List<String> args) throws IOException {
        String classPath = classPath(starter).orElseThrow(() -> new IOException(
                name + " isn't installed with this application: its jars aren't in a '" + id + "' folder, and "
                        + property() + " isn't set."));
        return new ProcessBuilder(command(classPath, args)).redirectErrorStream(true)
                .redirectOutput(ProcessBuilder.Redirect.DISCARD).start();
    }

    /** {@code <home>/<id>}, where {@code <home>/lib} holds the starter's jar. */
    private Optional<Path> installedFolder(Class<?> starter) {
        try {
            var source = starter.getProtectionDomain().getCodeSource();
            if (source == null) {
                return Optional.empty();
            }
            Path jar = Path.of(source.getLocation().toURI());
            Path lib = jar.getParent();
            Path folder = lib == null || lib.getParent() == null ? null : lib.getParent().resolve(id);
            return folder != null && Files.isDirectory(folder) ? Optional.of(folder) : Optional.empty();
        } catch (URISyntaxException | IllegalArgumentException | SecurityException e) {
            return Optional.empty();
        }
    }

    private static Optional<String> jarsIn(Path folder) {
        try (Stream<Path> files = Files.list(folder)) {
            List<String> jars = new ArrayList<>();
            files.filter(file -> file.getFileName().toString().endsWith(".jar")).sorted()
                    .forEach(file -> jars.add(file.toString()));
            return jars.isEmpty() ? Optional.empty() : Optional.of(String.join(File.pathSeparator, jars));
        } catch (IOException e) {
            return Optional.empty();
        }
    }
}
