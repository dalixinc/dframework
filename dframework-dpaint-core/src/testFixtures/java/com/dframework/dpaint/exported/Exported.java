package com.dframework.dpaint.exported;

import com.dframework.core.export.ExportException;
import com.dframework.core.export.ExportKind;
import com.dframework.core.export.OwnExport;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.jar.Attributes;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;
import java.util.stream.Stream;

/** For tests: exports DPaint, or another App Deck that's a program of its own, unzips it outside the repository, and starts it as someone would. */
public final class Exported {

    public static final boolean WINDOWS = System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("win");
    public static final boolean LINUX = System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("linux");
    private static final int MOST_SECONDS = 60;

    /** What a program printed, and its exit code. */
    public record Run(int exit, String output) {
    }

    private Exported() {
    }

    /** Exports it, unzips it in {@code temp}, and returns the one folder in the zip. */
    public static Path unzipped(OwnExport export, ExportKind kind, Path temp) throws ExportException, IOException {
        Path zip = temp.resolve(export.fileName(kind));
        export.export(kind, zip, false, line -> { });
        Path to = temp.resolve("unzipped " + kind);   // with a space, as many folders have
        try (FileSystem files = FileSystems.newFileSystem(URI.create("jar:" + zip.toUri()), Map.of("enablePosixFileAttributes", "true"));
                Stream<Path> walk = Files.walk(files.getPath("/"))) {
            for (Path entry : walk.toList()) {
                Path out = to.resolve(files.getPath("/").relativize(entry).toString());
                if (Files.isDirectory(entry)) {
                    Files.createDirectories(out);
                    continue;
                }
                Files.createDirectories(out.getParent());
                Files.copy(entry, out);
                if (!WINDOWS) {
                    Files.setPosixFilePermissions(out, Files.getPosixFilePermissions(entry));
                }
            }
        }
        List<Path> tops = in(to);
        if (tops.size() != 1) {
            throw new IOException("One folder was expected in the zip: " + tops);
        }
        return tops.get(0);
    }

    /** What's in a folder, sorted. */
    public static List<Path> in(Path folder) throws IOException {
        try (Stream<Path> files = Files.list(folder)) {
            return files.sorted().toList();
        }
    }

    public static List<String> namesIn(Path folder) throws IOException {
        return in(folder).stream().map(file -> file.getFileName().toString()).toList();
    }

    /** The command that starts the copy in {@code folder}: its run.bat or run.sh, whichever this system uses. */
    public static List<String> script(Path folder, String... more) {
        List<String> command = new ArrayList<>(WINDOWS ? List.of("cmd.exe", "/c", folder.resolve("run.bat").toString())
                : List.of(folder.resolve("run.sh").toString()));
        command.addAll(List.of(more));
        return command;
    }

    /** Starts it with this Java, from another folder. Nothing it's started from is in its class path. */
    public static Process start(List<String> command, Path folder, Map<String, String> more, Path output) throws IOException {
        ProcessBuilder builder = new ProcessBuilder(command).directory(folder.getParent().toFile()).redirectErrorStream(true)
                .redirectOutput(output.toFile()).redirectInput(ProcessBuilder.Redirect.from(Files.writeString(
                        output.resolveSibling(output.getFileName() + ".in"), "").toFile()));
        builder.environment().remove("CLASSPATH");
        builder.environment().put("JAVA_HOME", System.getProperty("java.home"));
        builder.environment().putAll(more);
        return builder.start();
    }

    public static Run run(List<String> command, Path folder, Map<String, String> more) throws IOException, InterruptedException {
        Path output = Files.createTempFile(folder.getParent(), "output", ".txt");
        Process process = start(command, folder, more, output);
        if (!process.waitFor(MOST_SECONDS, TimeUnit.SECONDS)) {
            process.descendants().forEach(ProcessHandle::destroyForcibly);
            process.destroyForcibly().waitFor();
            return new Run(-1, "It didn't finish. It said:\n" + lenient(output));
        }
        return new Run(process.exitValue(), lenient(output));
    }

    /** A script's own words may be in Windows' encoding, which mustn't stop the rest from being read. */
    private static String lenient(Path output) throws IOException {
        return new String(Files.readAllBytes(output), StandardCharsets.UTF_8);
    }

    /**
     * A jar with a probe, and what it needs of this package. Java runs it before a program it's named to with
     * {@code -javaagent}, so a test can use a copy that run.sh or run.bat started.
     */
    public static Path agent(Path folder, Class<?> probe) throws IOException {
        Manifest manifest = new Manifest();
        manifest.getMainAttributes().put(Attributes.Name.MANIFEST_VERSION, "1.0");
        manifest.getMainAttributes().putValue("Premain-Class", ProbeAgent.class.getName());
        Path jar = folder.resolve("probe.jar");
        try (JarOutputStream out = new JarOutputStream(Files.newOutputStream(jar), manifest)) {
            for (Class<?> type : List.of(probe, ProbeAgent.class, MemoryPreferences.class, MemoryPreferences.Node.class)) {
                String name = type.getName().replace('.', '/') + ".class";
                out.putNextEntry(new JarEntry(name));
                try (InputStream in = type.getClassLoader().getResourceAsStream(name)) {
                    in.transferTo(out);
                }
                out.closeEntry();
            }
        }
        return jar;
    }

    /** What starts a copy that has its own Java. */
    public static Path launcher(Path folder, String name) {
        return folder.resolve(WINDOWS ? name + "/" + name + ".exe" : LINUX ? name + "/bin/" + name : name + ".app/Contents/MacOS/" + name);
    }

    /**
     * Has the copy's own launcher start the probe, whose {@code main} starts the program. Its Java can't use an agent.
     *
     * @param with    what the probe needs to know, for {@code probe.with}
     * @param options more options for its Java
     */
    public static void useNative(Path folder, String name, String main, Class<?> probe, String with, List<String> options, Path temp)
            throws IOException {
        Path app = folder.resolve(WINDOWS ? name + "/app" : LINUX ? name + "/lib/app" : name + ".app/Contents/app");
        Files.copy(agent(temp, probe), app.resolve("probe.jar"));
        Path settings = app.resolve(name + ".cfg");
        String was = Files.readString(settings);
        if (!was.contains("app.mainclass=" + main)) {
            throw new IOException("It should start " + main + ":\n" + was);
        }
        StringBuilder java = new StringBuilder("[JavaOptions]\njava-options=-Dprobe.with=").append(with);
        options.forEach(option -> java.append("\njava-options=").append(option));
        Files.writeString(settings, was.replace("app.mainclass=" + main,
                "app.mainclass=" + probe.getName() + "\napp.classpath=$APPDIR" + File.separator + "probe.jar").replace("[JavaOptions]", java));
    }

    /** The lines a probe prints about what it saw, without the rest. */
    public static List<String> saw(Run run) {
        return run.output().lines().filter(line -> line.startsWith("saw ")).map(line -> line.substring(4)).toList();
    }

    /** The text of one of its files. */
    public static String text(Path file) throws IOException {
        return Files.readString(file, StandardCharsets.UTF_8);
    }
}
