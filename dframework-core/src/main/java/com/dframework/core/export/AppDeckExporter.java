package com.dframework.core.export;

import com.dframework.core.DFramework;
import com.dframework.core.applet.AppletCheck;
import com.dframework.core.applet.AppletConfig;
import com.dframework.core.applet.AppletException;
import com.dframework.core.applet.AppletReader;
import com.dframework.core.applet.AppletWriter;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import com.dframework.core.plugin.Plugin;

/**
 * Export App Deck: an App Deck made into a zip that runs without the demos and without Gradle. Both Meta Creators
 * (Swing and JavaFX) call it, and so do the tests. It has no screen of its own: it says how it's getting on through
 * a {@code Consumer<String>}, from the thread it runs on, which shouldn't be the screen's.
 *
 * <p>Every kind of export is made the same way. The App Deck is checked first, as Save checks it, and is refused if
 * it has errors or uses a Cartridge that isn't installed here. The export is put together in a temporary folder and
 * zipped there; only a finished zip is moved to the place chosen, and the temporary folder is deleted afterwards,
 * whatever happened.
 *
 * <p>The three kinds are in {@link ExportKind}. How the jars are chosen is in {@link RuntimeJars}.
 */
public final class AppDeckExporter {

    /** A finished export: the zip, what went in it (as in its CONTENTS.txt), and anything worth knowing. */
    public record Result(Path zip, List<String> contents, List<String> warnings) {

        public Result {
            contents = List.copyOf(contents);
            warnings = List.copyOf(warnings);
        }
    }

    /** The first line of every export's progress, followed by its temporary folder, which is deleted at the end. */
    public static final String WORKING_IN = "Putting it together in ";

    /** Leaves the demos out of every export: the runner never opens them. */
    private static final List<String> DEMO_PACKAGES = List.of("com.dframework.demo", "com.dframework.fxdemo");

    /** The service the assistant behind Explain provides. */
    private static final String ASSISTANT = "com.dframework.core.ai.AiAssistant";

    /** Kunststoff, a look and feel the Theme menu offers when it's there. Its name is only text, so nothing leads to it. */
    private static final String KUNSTSTOFF = "com.incors.plaf.kunststoff";

    private AppDeckExporter() {
    }

    /**
     * Makes the export {@code request} asks for.
     *
     * @param progress told each step, and what jlink and jpackage print, as it happens
     * @throws ExportException if it couldn't be made, saying why; nothing is left at the chosen place
     */
    public static Result export(ExportRequest request, Consumer<String> progress) throws ExportException {
        // A web version with its own page and server doesn't use the App Deck's file.
        boolean ownWeb = request.program().isPresent() && request.kind() == ExportKind.WEB;
        RuntimeJars others = request.classPath().isPresent() ? jars(request, progress) : null;
        Checked deck = ownWeb ? null : others == null ? check(request) : inJars(others, request);
        if (Files.exists(request.zip()) && !request.replace()) {
            throw new ExportException("There's already a file called " + request.zip().getFileName() + ".");
        }
        Path work;
        try {
            work = Files.createTempDirectory("dframework-export-");
        } catch (IOException e) {
            throw new ExportException("There's nowhere to put the export together: " + e.getMessage(), e);
        }
        try {
            progress.accept(WORKING_IN + work);
            List<String> warnings = new ArrayList<>();
            if (request.kind() == ExportKind.WEB && !ownWeb) {
                warnings.addAll(madeFromFilesOnTheWeb(request, deck));
            }
            Path zip = work.resolve("export.zip");
            List<String> contents = switch (request.kind()) {
                case DESKTOP -> Desktop.make(request, deck, others, work, zip, progress, warnings);
                case NATIVE -> Native.make(request, deck, others, work, zip, progress, warnings);
                case WEB -> ownWeb ? OwnWeb.make(request, request.program().get(), others, work, zip, progress)
                        : Web.make(request, deck, work, zip, progress);
            };
            progress.accept("Moving it to " + request.zip());
            Files.createDirectories(request.zip().toAbsolutePath().getParent());
            Files.move(zip, request.zip(), StandardCopyOption.REPLACE_EXISTING);
            progress.accept("Done.");
            return new Result(request.zip(), contents, warnings);
        } catch (IOException | UncheckedIOException e) {
            throw new ExportException("The export couldn't be made: " + e.getMessage(), e);
        } finally {
            deleteAll(work);
        }
    }

    /** The App Deck, checked: its file's text and what that file says. */
    record Checked(String json, AppletConfig config) {
    }

    /**
     * Checks the App Deck as Save does, and refuses Cartridges that aren't installed here, which Save only warns of.
     * Then reads the file it would write, so it's the file as the runner will read it.
     */
    static Checked check(ExportRequest request) throws ExportException {
        List<AppletCheck.Problem> problems = AppletCheck.check(request.draft(), request.installed());
        if (AppletCheck.hasErrors(problems)) {
            throw new ExportException("It wasn't exported, because of the problems on the Problems tab.", problems);
        }
        Set<String> installed = new LinkedHashSet<>();
        request.installed().forEach(plugin -> installed.add(plugin.id()));
        for (var item : request.draft().items()) {
            if (!installed.contains(item.plugin())) {
                throw new ExportException("The Cartridge " + item.plugin() + " isn't installed here, so it can't go in "
                        + "the export. Remove it from the bar, or install it, and try again.", problems);
            }
        }
        String json = AppletWriter.write(request.draft());
        try {
            return new Checked(json, AppletReader.read("the App Deck", json));
        } catch (AppletException e) {
            throw new ExportException(e.getMessage(), e);
        }
    }

    /** The App Deck that a program which isn't this one has in its jars. */
    private static Checked inJars(RuntimeJars jars, ExportRequest request) throws ExportException {
        String file = request.program().orElseThrow().id() + ".json";
        try {
            String json = jars.text(file).orElseThrow(() -> new ExportException("Its App Deck, " + file + ", isn't in its jars."));
            return new Checked(json, AppletReader.read(file, json));
        } catch (IOException | AppletException e) {
            throw new ExportException("Its App Deck, " + file + ", couldn't be read: " + e.getMessage(), e);
        }
    }

    /** The name to suggest for the zip, from the App Deck's id: disk-doctor-swing.zip, disk-doctor-web.zip. */
    public static String suggestedName(String id, ExportKind kind, Toolkit toolkit) {
        return switch (kind) {
            case DESKTOP -> id + "-" + toolkit.suffix() + (toolkit == Toolkit.JAVAFX ? "-" + javafxPlatform() : "") + ".zip";
            case NATIVE -> id + "-" + toolkit.suffix() + "-" + NativeTools.systemName() + ".zip";
            case WEB -> id + "-web.zip";
        };
    }

    /** The id an App Deck's file will have: its own, or one made from its name, as the reader makes it. */
    public static String idOf(com.dframework.core.applet.AppletDraft draft) {
        try {
            return AppletReader.read("the App Deck", AppletWriter.write(draft)).id();
        } catch (AppletException notYet) {
            String made = draft.name().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
            return made.isEmpty() ? "app-deck" : made;
        }
    }

    /**
     * Why this program can't export for {@code toolkit}, if it can't: it needs that toolkit's library and runner.
     * The Swing demo hasn't got JavaFX's jars, which are made for one system each.
     */
    public static Optional<String> cannotExport(Toolkit toolkit) {
        return isHere(toolkit.runner()) ? Optional.empty() : Optional.of("This program hasn't got DFramework for "
                + toolkit.label() + ", so it can't export for " + toolkit.label() + "."
                + (toolkit == Toolkit.JAVAFX ? " Export it from Master Studio for JavaFX." : ""));
    }

    // ---- What the desktop kinds share

    /** The jars for {@code toolkit}: the base, the runner, and the Cartridges on the bar, with all they need. */
    record Chosen(RuntimeJars.Needs needs, Map<String, Cartridges.Found> cartridges, Optional<RuntimeJars.Unit> assistant) {
    }

    /** The jars to choose from: this program's, or those of the one that's exported. */
    static RuntimeJars jars(ExportRequest request, Consumer<String> progress) throws ExportException {
        String whose = request.classPath().isPresent() ? request.program().orElseThrow().name() : "this program";
        try {
            progress.accept("Looking at the jars " + whose + " has…");
            return request.classPath().isPresent()
                    ? RuntimeJars.of(RuntimeJars.entries(request.classPath().get()), DFramework.version())
                    : RuntimeJars.ofThisProgram(DFramework.version());
        } catch (IOException e) {
            throw new ExportException("The jars " + whose + " has couldn't be read: " + e.getMessage(), e);
        }
    }

    /** What no export has: the demos, which the runner never opens, and a Gradle module's own tests. */
    static List<RuntimeJars.Unit> leftOut(RuntimeJars jars) {
        return jars.units().stream().filter(unit -> unit.isTests()
                || unit.packages().stream().anyMatch(pkg -> DEMO_PACKAGES.stream().anyMatch(pkg::startsWith))).toList();
    }

    /** Whether this program has a class, without starting it. */
    static boolean isHere(String type) {
        try {
            Class.forName(type, false, AppDeckExporter.class.getClassLoader());
            return true;
        } catch (ClassNotFoundException | LinkageError missing) {
            return false;
        }
    }

    static Chosen choose(RuntimeJars jars, ExportRequest request, Checked deck, Consumer<String> progress)
            throws ExportException {
        Toolkit toolkit = request.toolkit();
        String runnerPackage = toolkit.runner().substring(0, toolkit.runner().lastIndexOf('.'));
        RuntimeJars.Unit base = jars.holding(runnerPackage).orElseThrow(() -> new ExportException(
                "This program hasn't got DFramework for " + toolkit.label() + ", so it can't export for "
                        + toolkit.label() + "." + (toolkit == Toolkit.JAVAFX ? " Export it from Master Studio for JavaFX." : "")));

        Map<String, Cartridges.Found> all = Cartridges.find(jars, toolkit, request.installed());
        Map<String, Cartridges.Found> used = new LinkedHashMap<>();
        for (AppletConfig.Item item : deck.config().items()) {
            Cartridges.Found found = all.get(item.plugin());
            if (found == null) {
                String name = request.installed().stream().filter(p -> p.id().equals(item.plugin()))
                        .map(Plugin::name).findFirst().orElse(item.plugin());
                throw new ExportException("The Cartridge " + name + " hasn't got a " + toolkit.label()
                        + " version here, so it can't go in a " + toolkit.label() + " export.");
            }
            used.putIfAbsent(item.plugin(), found);
        }
        if (request.classPath().isPresent()) {
            // They're exactly what it runs with, and it may find some of them only by name.
            return new Chosen(jars.needs(jars.units(), List.of()), used, Optional.empty());
        }

        List<RuntimeJars.Unit> start = new ArrayList<>();
        start.add(base);
        if (request.program().isPresent()) {
            String main = request.main();
            start.add(jars.withClass(main).orElseThrow(() -> new ExportException("This program hasn't got " + main + ".")));
            start.addAll(jars.jdkProviders());
        }
        if (toolkit == Toolkit.SWING) {
            jars.holding(KUNSTSTOFF).ifPresent(start::add);
        }
        used.values().forEach(found -> start.add(found.unit()));
        Optional<RuntimeJars.Unit> assistant = Optional.empty();
        if (request.assistant()) {
            for (RuntimeJars.Unit unit : jars.units()) {
                try {
                    if (!RuntimeJars.providers(unit, ASSISTANT).isEmpty()) {
                        assistant = Optional.of(unit);
                        break;
                    }
                } catch (IOException e) {
                    throw new ExportException(unit.name() + " couldn't be read: " + e.getMessage(), e);
                }
            }
            start.add(assistant.orElseThrow(() -> new ExportException(
                    "This program hasn't got the assistant behind Explain (dframework-ai), so it can't be included.")));
        }
        progress.accept("Following what " + toolkit.label() + " and " + used.size()
                + (used.size() == 1 ? " Cartridge use…" : " Cartridges use…"));
        return new Chosen(jars.needs(start, leftOut(jars)), used, assistant);
    }

    /** JavaFX's jars are made for one system: linux, linux-aarch64, win, mac or mac-aarch64, from their names. */
    static String javafxPlatform() {
        String path = System.getProperty("jdk.module.path", "") + java.io.File.pathSeparator
                + System.getProperty("java.class.path", "");
        Matcher graphics = Pattern.compile("javafx-graphics-[0-9.]+-([a-z0-9-]+)\\.jar").matcher(path);
        if (graphics.find()) {
            return graphics.group(1);
        }
        String os = System.getProperty("os.name").toLowerCase(Locale.ROOT);
        boolean arm = System.getProperty("os.arch").equals("aarch64");
        return os.contains("win") ? "win" : os.contains("mac") ? (arm ? "mac-aarch64" : "mac") : (arm ? "linux-aarch64" : "linux");
    }

    /**
     * Copies the file each Cartridge on the bar is made from ({@link Plugin#source()}), such as a built Cartridge's
     * design, into the {@value AppDeckFile#CARTRIDGES} folder beside the App Deck's file, where its runner reads them.
     *
     * @param deckFolder the folder the App Deck's file is in
     * @return each such Cartridge's id, and where its file went, from the App Deck's folder
     * @throws ExportException if a file isn't there, or two would have the same name
     */
    static Map<String, String> copySources(ExportRequest request, Checked deck, Path deckFolder, Consumer<String> progress)
            throws ExportException, IOException {
        Map<String, String> copied = new LinkedHashMap<>();
        Map<String, String> byName = new LinkedHashMap<>();
        for (AppletConfig.Item item : deck.config().items()) {
            if (copied.containsKey(item.plugin())) {
                continue;
            }
            Optional<? extends Plugin> plugin = request.installed().stream().filter(p -> p.id().equals(item.plugin())).findFirst();
            Optional<Path> source = plugin.flatMap(Plugin::source);
            if (source.isEmpty()) {
                continue;
            }
            Path from = source.get();
            String name = from.getFileName().toString();
            if (!Files.isRegularFile(from)) {
                throw new ExportException("The Cartridge " + plugin.get().name() + " is made from " + from
                        + ", which isn't there any more, so it can't go in the export.");
            }
            String other = byName.putIfAbsent(name, plugin.get().name());
            if (other != null) {
                throw new ExportException("The Cartridges " + other + " and " + plugin.get().name()
                        + " are made from files with the same name, " + name + ", so they can't both go in.");
            }
            progress.accept("Adding " + plugin.get().name() + "'s file, " + name);
            Path to = deckFolder.resolve(AppDeckFile.CARTRIDGES).resolve(name);
            Files.createDirectories(to.getParent());
            Files.copy(from, to);
            copied.put(item.plugin(), AppDeckFile.CARTRIDGES + "/" + name);
        }
        return copied;
    }

    /** What to say when a web export has Cartridges made from files, which DFramework Web can't run. */
    static List<String> madeFromFilesOnTheWeb(ExportRequest request, Checked deck) {
        List<String> said = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        for (AppletConfig.Item item : deck.config().items()) {
            request.installed().stream().filter(p -> p.id().equals(item.plugin()) && p.source().isPresent())
                    .findFirst().filter(p -> seen.add(p.id()))
                    .ifPresent(p -> said.add(p.name() + " was built in Cartridge Builder, and DFramework Web can't run "
                            + "built Cartridges yet, so its place on the bar says so."));
        }
        return said;
    }

    /** Lines for CONTENTS.txt: the App Deck, its Cartridges, and every jar, with its size. */
    static List<String> contents(String id, Checked deck, Chosen chosen, Toolkit toolkit, Path lib, String madeFor) throws IOException {
        return contents(id, deck, chosen, toolkit, lib, madeFor, Map.of(), true);
    }

    /**
     * The same, saying which file each Cartridge in {@code madeFrom} is made from.
     *
     * @param ownFile whether the App Deck has a file in the export, rather than in its jars
     */
    static List<String> contents(String id, Checked deck, Chosen chosen, Toolkit toolkit, Path lib, String madeFor,
            Map<String, String> madeFrom, boolean ownFile) throws IOException {
        List<String> lines = new ArrayList<>();
        lines.add("App Deck: " + deck.config().name() + (ownFile ? " (applets/" + id + ".json)" : ""));
        lines.add("Toolkit: " + toolkit.label() + ", for " + madeFor);
        lines.add("Made with DFramework " + DFramework.version() + " on " + LocalDate.now() + ".");
        lines.add("");
        lines.add("Cartridges:");
        for (Cartridges.Found found : chosen.cartridges().values()) {
            lines.add("  " + found.name() + " (" + found.id() + "), in " + found.unit().name()
                    + (madeFrom.containsKey(found.id()) ? ", made from " + madeFrom.get(found.id()) : ""));
        }
        lines.add("Assistant behind Explain: " + chosen.assistant().map(unit -> "included, in " + unit.name()
                + " (it answers if ANTHROPIC_API_KEY is set)").orElse("not included"));
        lines.add("");
        lines.addAll(jarLines(lib));
        lines.add("");
        lines.add("Java modules it uses: " + String.join(", ", chosen.needs().jdkModules()));
        return lines;
    }

    /** Every jar, with its size. */
    static List<String> jarLines(Path lib) throws IOException {
        List<String> lines = new ArrayList<>(List.of("Jars in lib/:"));
        List<Path> jars;
        try (Stream<Path> files = Files.list(lib)) {
            jars = files.filter(file -> file.getFileName().toString().endsWith(".jar"))
                    .sorted(Comparator.comparing(Path::toString)).toList();
        }
        for (Path jar : jars) {
            lines.add(String.format(Locale.ROOT, "  %-48s %,10d bytes", jar.getFileName(), Files.size(jar)));
        }
        return lines;
    }

    static void write(Path file, String text) throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, text, StandardCharsets.UTF_8);
    }

    /** Writes Windows text: each line ends with CR LF, as cmd.exe wants for a .bat file. */
    static void writeWindows(Path file, String text) throws IOException {
        write(file, text.replace("\r\n", "\n").replace("\n", "\r\n"));
    }

    static void deleteAll(Path folder) {
        if (!Files.exists(folder)) {
            return;
        }
        try (Stream<Path> walk = Files.walk(folder)) {
            for (Path path : walk.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(path);
            }
        } catch (IOException e) {
            System.getLogger(AppDeckExporter.class.getName())
                    .log(System.Logger.Level.WARNING, "Couldn't delete all of " + folder, e);
        }
    }
}
