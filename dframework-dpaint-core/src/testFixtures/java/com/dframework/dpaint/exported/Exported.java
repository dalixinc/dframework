package com.dframework.dpaint.exported;

import com.dframework.core.export.ExportException;
import com.dframework.core.export.ExportKind;
import com.dframework.core.export.OwnExport;
import com.dframework.kb.DeckHelp;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.jar.Attributes;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.JarOutputStream;
import java.util.jar.Manifest;
import java.util.stream.Stream;

/** For tests: exports DPaint, or another App Deck that's a program of its own, unzips it outside the repository, and starts it as someone would. */
public final class Exported {

    public static final boolean WINDOWS = System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("win");
    public static final boolean LINUX = System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("linux");
    private static final int MOST_SECONDS = 120;

    /** What a program printed, and its exit code. */
    public record Run(int exit, String output) {
    }

    private Exported() {
    }

    /** Exports it, unzips it in {@code temp}, and returns the one folder in the zip. */
    public static Path unzipped(OwnExport export, ExportKind kind, Path temp) throws ExportException, IOException {
        Path zip = temp.resolve(export.fileName(kind));
        export.export(kind, zip, false, line -> { });
        return unzipped(zip, temp.resolve("unzipped " + kind));   // with a space, as many folders have
    }

    /** Unzips an export in {@code to}, and returns the one folder in it. */
    public static Path unzipped(Path zip, Path to) throws IOException {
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
                .redirectOutput(output.toFile()).redirectInput(ProcessBuilder.Redirect.from(Files.writeString(given(output), "").toFile()));
        builder.environment().remove("CLASSPATH");
        builder.environment().put("JAVA_HOME", System.getProperty("java.home"));
        builder.environment().putAll(more);
        return builder.start();
    }

    public static Run run(List<String> command, Path folder, Map<String, String> more) throws IOException, InterruptedException {
        Path output = Files.createTempFile(folder.getParent(), "output", ".txt");
        Process process = start(command, folder, more, output);
        if (!process.waitFor(MOST_SECONDS, TimeUnit.SECONDS)) {
            stop(process);
            return new Run(-1, "It didn't finish. It said:\n" + lenient(output));
        }
        return new Run(process.exitValue(), lenient(output));
    }

    /**
     * Stops a program, and waits for it to have ended. A script may have started Java as another process, and until that ends
     * Windows won't let its files be deleted.
     */
    public static void stop(Process process) {
        Stream.concat(process.descendants(), Stream.of(process.toHandle())).toList().stream()
                .map(each -> {
                    each.destroyForcibly();
                    return each.onExit();
                }).toList().forEach(ended -> ended.orTimeout(MOST_SECONDS, TimeUnit.SECONDS).join());
    }

    /**
     * Stops a program that {@link #start} started, then deletes what it said and what it was given to read. On Windows something
     * can go on holding those two for a moment after the program has ended, so this tries for a while. If they're still held,
     * it says what has started since, as one of those has them. The program's jars can be held in the same way, so it waits for
     * those too, but leaves them where they are.
     */
    public static void stop(Process process, Path output) throws IOException, InterruptedException {
        Instant started = process.info().startInstant().orElse(Instant.now()).minusSeconds(1);
        stop(process);
        long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(MOST_SECONDS);
        List<Path> jars;
        try (Stream<Path> all = Files.walk(output.toAbsolutePath().getParent())) {
            jars = all.filter(each -> each.toString().endsWith(".jar")).toList();
        }
        for (Path file : Stream.concat(Stream.of(output, given(output)), jars.stream()).toList()) {
            Path aside = file.resolveSibling(file.getFileName() + ".aside");
            while (true) {
                try {
                    if (jars.contains(file)) {   // what can be renamed can be deleted
                        if (Files.exists(file)) {
                            Files.move(file, aside);
                        }
                        Files.move(aside, file);
                    } else {
                        Files.deleteIfExists(file);
                    }
                    break;
                } catch (IOException held) {
                    if (System.nanoTime() > end) {
                        throw new IOException(file + " is still held. Started since: " + ProcessHandle.allProcesses()
                                .filter(each -> each.info().startInstant().filter(started::isBefore).isPresent())
                                .map(each -> each.pid() + " " + each.info()).toList(), held);
                    }
                    Thread.sleep(200);
                }
            }
        }
    }

    /** The empty file a program is given to read, so that it never waits for a key. */
    private static Path given(Path output) {
        return output.resolveSibling(output.getFileName() + ".in");
    }

    /**
     * What's wrong with the online help of one version of an App Deck, or empty.
     *
     * @param name      the App Deck's
     * @param classPath the version's jars. One has its help.md, with the User Guide's chapter beside it
     * @param window    the class that shows it, or null for a web version, whose page does
     */
    public static List<String> helpProblems(String name, String classPath, String window) throws IOException {
        List<String> problems = new ArrayList<>();
        boolean shown = window == null;
        boolean found = false;
        for (String path : classPath.split(File.pathSeparator)) {
            try (JarFile jar = new JarFile(path)) {
                shown |= window != null && jar.getEntry(window.replace('.', '/') + ".class") != null;
                for (JarEntry entry : jar.stream().filter(each -> each.getName().endsWith("/help.md")).toList()) {
                    String folder = entry.getName().substring(0, entry.getName().lastIndexOf('/') + 1);
                    DeckHelp help = new DeckHelp(name, file -> open(jar, folder + file));
                    if (help.topics().title().equals(help.title())) {
                        found = true;
                        if (!help.topics().toString().toLowerCase(java.util.Locale.ROOT).contains("login")) {
                            problems.add(name + "'s help says nothing about its login");
                        }
                        if (jar.getEntry(folder + "guide.md") == null) {
                            problems.add(name + " has no chapter of the User Guide");
                        } else {
                            help.problems().forEach(problem -> problems.add(name + "'s help: " + problem));
                        }
                    }
                }
            }
        }
        if (!found) {
            problems.add(name + " has no help text");
        }
        if (!shown) {
            problems.add(name + " has no window for its help");
        }
        return problems;
    }

    private static InputStream open(JarFile jar, String file) {
        try {
            JarEntry entry = jar.getJarEntry(file);
            return entry == null ? null : jar.getInputStream(entry);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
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
