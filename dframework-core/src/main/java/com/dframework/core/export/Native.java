package com.dframework.core.export;

import com.dframework.core.DFramework;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.Charset;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.Consumer;

/**
 * The Self-Contained Native Zip: the same jars as the Condensed Desktop Zip, with a trimmed Java 21 made by jlink,
 * made into an app image by jpackage, for this system only. The other computer needs no Java.
 *
 * <ol>
 *   <li>jlink makes the runtime from the JDK modules the jars use ({@link RuntimeJars.Needs#jdkModules}), and a few
 *       that are only ever found as services (see {@link #modules}).</li>
 *   <li>jpackage makes the app image with that runtime. Swing starts on the class path, with the runner's jar as the
 *       main jar; JavaFX starts on the module path, with {@code --add-modules=ALL-MODULE-PATH} so ServiceLoader finds
 *       its Cartridges. JavaFX's own jars go on the module path as jars, not into the runtime.</li>
 *   <li>The App Deck's file goes in the app's own folder, and the launcher tells the runner where:
 *       {@code -Ddframework.appdeck=$APPDIR/<id>.json}.</li>
 * </ol>
 *
 * <p>Both tools are started with an argument list, never through a shell, and everything they print is passed on.
 * The image isn't signed, so Windows SmartScreen and macOS Gatekeeper may warn about it; the README says so.
 */
final class Native {

    /** How much of a tool's output to keep for the message if it fails. */
    private static final int KEEP = 40;

    /** Beside American English, which is always there: programs of their own write dates in British English. */
    private static final String LOCALES = "en-GB";

    private Native() {
    }

    static List<String> make(ExportRequest request, AppDeckExporter.Checked deck, RuntimeJars others, Path work, Path zip,
            Consumer<String> progress, List<String> warnings) throws ExportException, IOException {
        if (NativeTools.missing().isPresent()) {
            throw new ExportException(NativeTools.missing().get());
        }
        AppDeckExporter.Chosen chosen = AppDeckExporter.choose(
                others == null ? AppDeckExporter.jars(request, progress) : others, request, deck, progress);
        Toolkit toolkit = request.toolkit();
        String id = request.id(deck);
        String appName = appName(request.name(deck), id);
        String main = request.main();

        Path lib = Files.createDirectories(work.resolve("input").resolve("lib"));
        Path runnerJar = null;
        String runnerPackage = main.substring(0, main.lastIndexOf('.'));
        for (RuntimeJars.Unit unit : chosen.needs().units()) {
            progress.accept((unit.isFolder() ? "Making " : "Adding ") + unit.name());
            Path jar = RuntimeJars.writeJar(unit, lib);
            if (unit.packages().contains(runnerPackage)) {
                runnerJar = jar;
            }
        }
        if (runnerJar == null) {
            throw new ExportException("What starts it, " + main + ", isn't in any of the jars.");
        }
        // The App Deck's file goes in through --input, beside the jars on the class path, on its own for the module path.
        Path deckFolder = !request.onModulePath() ? lib : Files.createDirectories(work.resolve("input").resolve("deck"));
        boolean ownFile = request.classPath().isEmpty();
        if (ownFile) {
            AppDeckExporter.write(deckFolder.resolve(id + ".json"), deck.json());
        }
        Map<String, String> madeFrom = AppDeckExporter.copySources(request, deck, deckFolder, progress);

        Set<String> modules = modules(chosen.needs());
        if (request.program().isPresent()) {
            modules.add("jdk.localedata");
        }
        Path runtime = work.resolve("runtime");
        progress.accept("Making a trimmed Java with jlink: " + String.join(", ", modules));
        List<String> jlink = new ArrayList<>(List.of(NativeTools.tool("jlink").toString(), "--add-modules", String.join(",", modules),
                "--strip-debug", "--no-header-files", "--no-man-pages", "--output", runtime.toString()));
        if (request.program().isPresent()) {
            jlink.add("--include-locales=" + LOCALES);
        }
        run(jlink, work, progress);

        String top = AppDeckExporter.suggestedName(id, ExportKind.NATIVE, toolkit).replaceAll("\\.zip$", "");
        Path folder = Files.createDirectories(work.resolve("stage").resolve(top));
        List<String> jpackage = new ArrayList<>(List.of(NativeTools.tool("jpackage").toString(),
                "--type", "app-image", "--name", appName, "--dest", folder.toString(), "--runtime-image", runtime.toString(),
                "--app-version", appVersion(), "--vendor", "DFramework",
                "--description", (request.program().isPresent() ? "" : "The App Deck ") + request.name(deck) + ", made with DFramework " + DFramework.version(),
                "--input", deckFolder.toString()));
        if (!request.onModulePath()) {
            jpackage.addAll(List.of("--main-jar", runnerJar.getFileName().toString(), "--main-class", main));
        } else {
            jpackage.addAll(List.of("--module-path", lib.toString(), "--module", toolkit.runnerModule() + "/" + toolkit.runner(),
                    "--java-options", "--add-modules=ALL-MODULE-PATH"));
        }
        if (ownFile) {
            jpackage.addAll(List.of("--java-options", "-D" + AppDeckFile.PROPERTY + "=$APPDIR/" + id + ".json"));
        }
        if (request.program().isPresent()) {
            jpackage.addAll(List.of("--icon", AppIcon.write(request.program().get().iconId(),
                    NativeTools.systemName().split("-", 2)[0], work).toString()));
        }
        progress.accept("Making the app image with jpackage…");
        run(jpackage, work, progress);

        String madeFor = NativeTools.systemLabel();
        AppDeckExporter.write(folder.resolve("README.txt"), request.program()
                .map(program -> OwnReadme.included(program, appName, madeFor)).orElseGet(() -> readme(deck.config().name(), appName, madeFor)));
        List<String> contents = new ArrayList<>(AppDeckExporter.contents(id, deck, chosen, toolkit, lib, madeFor + ", with its own Java", madeFrom, ownFile));
        contents.add("Java modules in its own Java: " + String.join(", ", modules));
        AppDeckExporter.write(folder.resolve("CONTENTS.txt"), String.join("\n", contents) + "\n");
        warnings.add("It's for " + madeFor + " only: jpackage makes an app for the system it runs on.");
        warnings.add("It isn't signed, so Windows SmartScreen or macOS Gatekeeper may warn before it first opens.");
        progress.accept("Zipping it…");
        ExportZip.zip(work.resolve("stage"), zip, path -> false);
        return contents;
    }

    /**
     * The JDK modules for jlink: those the jars use, and some no class names, because they're found as services or
     * by name: the elliptic-curve ciphers TLS needs (jdk.crypto.ec, as any jar might use javax.net.ssl, which is in
     * java.base), the compiler wherever javax.tools is used (jdk.compiler), the zip file system (jdk.zipfs), and what
     * PDFBox lets go of a file with (jdk.unsupported).
     */
    static Set<String> modules(RuntimeJars.Needs needs) {
        Set<String> modules = new TreeSet<>(needs.jdkModules());
        modules.add("java.base");
        modules.add("jdk.crypto.ec");
        modules.add("jdk.unsupported");
        modules.add("jdk.zipfs");
        if (modules.contains("java.compiler")) {
            modules.add("jdk.compiler");
        }
        return modules;
    }

    /** jpackage's name for the app, which its launcher and folder are called: the App Deck's name, plainly. */
    static String appName(String name, String id) {
        String plain = name.replaceAll("[^A-Za-z0-9 ._-]", "").strip();
        return plain.isEmpty() ? id : plain;
    }

    /** jpackage wants numbers, such as 4.3.0. A development build has none. */
    static String appVersion() {
        String version = DFramework.version();
        return version.matches("\\d+(\\.\\d+){0,2}") ? version : "1.0";
    }

    /** Runs a tool, passing on each line it prints, and keeping the last lines for the message if it fails. */
    static void run(List<String> command, Path folder, Consumer<String> progress) throws ExportException, IOException {
        String tool = Path.of(command.get(0)).getFileName().toString();
        progress.accept("$ " + String.join(" ", command));
        Process process = new ProcessBuilder(command).directory(folder.toFile()).redirectErrorStream(true).start();
        Deque<String> last = new ArrayDeque<>();
        try (BufferedReader out = new BufferedReader(new InputStreamReader(process.getInputStream(), Charset.defaultCharset()))) {
            for (String line = out.readLine(); line != null; line = out.readLine()) {
                progress.accept("  " + line);
                last.addLast(line);
                if (last.size() > KEEP) {
                    last.removeFirst();
                }
            }
        }
        int exit;
        try {
            exit = process.waitFor();
        } catch (InterruptedException e) {
            process.destroyForcibly();
            Thread.currentThread().interrupt();
            throw new ExportException(tool + " was stopped.", e);
        }
        if (exit != 0) {
            throw new ExportException(tool + " failed (exit " + exit + ")" + (last.isEmpty() ? "." : ":\n" + String.join("\n", last)));
        }
    }

    static String readme(String name, String appName, String madeFor) {
        return """
                %s
                %s

                This is an App Deck: an application made of DFramework Cartridges. It comes with its own Java, so
                this computer needs nothing else. It's for %s only.

                To start it:
                  Windows:  in the "%s" folder, double-click %s.exe
                  macOS:    double-click %s.app
                  Linux:    run "%s/bin/%s"

                It isn't signed. The first time, Windows SmartScreen may say it doesn't know it (choose "More info",
                then "Run anyway"), and macOS may say it can't check it (Control-click it, then choose Open).

                CONTENTS.txt lists every Cartridge and jar in it, and the Java modules in its own Java.

                Made with DFramework %s. Icons by Erin.
                """.formatted(name, "=".repeat(Math.max(3, name.length())), madeFor, appName, appName, appName, appName,
                appName, DFramework.version());
    }
}
