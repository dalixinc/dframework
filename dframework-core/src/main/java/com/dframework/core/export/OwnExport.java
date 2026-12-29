package com.dframework.core.export;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;

import com.dframework.core.applet.AppletConfig;
import com.dframework.core.applet.AppletDraft;
import com.dframework.core.applet.StandaloneDeck;
import com.dframework.core.plugin.Plugin;

/**
 * Exports an App Deck that's a program of its own ({@link OwnProgram}), from that program or from one that has its jars
 * beside its own, such as Master Studio: which kinds it can make here, and
 * why not, what to call the zip, and the export itself, by {@link AppDeckExporter}. The Swing and JavaFX windows and a web
 * version's server use it, so they say the same.
 */
public final class OwnExport {

    /** The kinds, in the order they're offered. */
    public static final List<ExportKind> KINDS = List.of(ExportKind.WEB, ExportKind.NATIVE, ExportKind.DESKTOP);

    /** The icon for an export. */
    public static final String ICON = "export";

    /** Why a web version on a cloud host doesn't offer it. Whoever set that up has the program already. */
    public static final String NOT_HOSTED = "Exporting isn't offered here. Export it from a copy on your own computer.";

    private final OwnProgram program;
    private final Optional<Toolkit> toolkit;
    private final AppletDraft deck;
    private final List<? extends Plugin> installed;
    private final WebBuild site;
    private final Optional<Beside> beside;

    /** The class paths of a program that isn't this one: its desktop version's and its server's, or empty without them. */
    private record Beside(String desktop, String server) {
    }

    private OwnExport(OwnProgram program, Optional<Toolkit> toolkit, AppletDraft deck, List<? extends Plugin> installed,
            WebBuild site, Optional<Beside> beside) {
        this.program = Objects.requireNonNull(program);
        this.toolkit = toolkit;
        this.deck = deck;
        this.installed = List.copyOf(installed);
        this.site = site;
        this.beside = beside;
    }

    /**
     * From the desktop program.
     *
     * @param deck      the App Deck it's showing
     * @param installed the Cartridges it has
     * @param site      where its web page is, from {@link OwnSite#find}
     */
    public static OwnExport onDesktop(OwnProgram program, Toolkit toolkit, AppletConfig deck, List<? extends Plugin> installed,
            WebBuild site) {
        return new OwnExport(program, Optional.of(toolkit), AppletDraft.of(deck), installed, site,
                Optional.empty());
    }

    /** From its web version's server, which can make only the web kind. */
    public static OwnExport onServer(OwnProgram program, WebBuild site) {
        return new OwnExport(program, Optional.empty(), AppletDraft.create(program.name()), List.of(), site,
                Optional.empty());
    }

    /**
     * From another program that has its jars beside its own, as {@link StandaloneDeck} finds them. It needn't have been
     * opened: everything comes from those jars, and nothing from what it has saved.
     *
     * @param toolkit the desktop version to export
     * @param starter a class of the program that's running
     */
    public static OwnExport beside(OwnProgram program, Toolkit toolkit, Class<?> starter) {
        String desktop = program.deck(toolkit).classPath(starter).orElse("");
        String server = program.web().isEmpty() ? "" : program.webDeck().classPath(starter).orElse("");
        WebBuild site = program.web().flatMap(web -> RuntimeJars.withClass(server, web.main()))
                .map(jar -> OwnSite.find(program, List.of(jar))).orElseGet(() -> WebBuild.notThere(""));
        return new OwnExport(program, Optional.of(toolkit), AppletDraft.create(program.name()), List.of(), site,
                Optional.of(new Beside(desktop, server)));
    }

    /** What the menu, the Outlook bar and the window call it. */
    public String title() {
        return "Export " + program.name();
    }

    /** What's said at the top. */
    public String intro() {
        return "Make " + program.name() + " into one zip that someone else can run. They don't need Master Studio. "
                + "None of your own files or settings go in it.";
    }

    /** What a kind is, in a sentence or two. */
    public String sentence(ExportKind kind) {
        return switch (kind) {
            case WEB -> program.name() + " in the browser. Needs Java 21 or newer.";
            case NATIVE -> "With Java 21 included, so there's nothing else to install. For " + NativeTools.systemLabel() + " only.";
            case DESKTOP -> "Uses the Java already on the computer, 21 or newer."
                    + (toolkit.equals(Optional.of(Toolkit.JAVAFX)) ? " For " + NativeTools.systemLabel() + " only." : "");
        };
    }

    /** Why a kind can't be made here, if it can't. */
    public Optional<String> cannot(ExportKind kind) {
        if (kind == ExportKind.WEB) {
            if (program.web().isEmpty()) {
                return Optional.of(program.name() + " hasn't got a web version.");
            }
            String server = program.web().get().main();
            if (beside.isPresent() && RuntimeJars.withClass(beside.get().server(), server).isEmpty()) {
                return Optional.of(notBeside(program.webDeck()));
            }
            if (beside.isEmpty() && !AppDeckExporter.isHere(server)) {
                return Optional.of("This copy of " + program.name() + " hasn't got its web server in it.");
            }
            return site.web().isPresent() ? Optional.empty() : Optional.of(site.problem());
        }
        if (toolkit.isEmpty()) {
            return Optional.of("A desktop zip can't be made from the browser. In " + program.name()
                    + " for Swing or JavaFX, choose File › " + title() + ".");
        }
        if (beside.isPresent() && RuntimeJars.withClass(beside.get().desktop(), program.mains().get(toolkit.get())).isEmpty()) {
            return Optional.of(notBeside(program.deck(toolkit.get())));
        }
        return kind == ExportKind.NATIVE ? NativeTools.missing() : Optional.empty();
    }

    private static String notBeside(StandaloneDeck deck) {
        return deck.name() + " isn't installed with this Master Studio: its download has a " + deck.id() + " folder.";
    }

    /** Something to know about a kind that can be made, such as that the page is an old build. */
    public Optional<String> warning(ExportKind kind) {
        return kind == ExportKind.WEB ? site.outOfDate() : Optional.empty();
    }

    /** The first kind that can be made here. */
    public Optional<ExportKind> first() {
        return KINDS.stream().filter(kind -> cannot(kind).isEmpty()).findFirst();
    }

    /** What to call the zip, such as dpaint-web.zip. */
    public String fileName(ExportKind kind) {
        return AppDeckExporter.suggestedName(program.id(), kind, toolkit.orElse(Toolkit.SWING));
    }

    /**
     * The place someone typed, with .zip at the end.
     *
     * @throws ExportException if it can't be a file's place, saying why
     */
    public static Path place(String typed) throws ExportException {
        if (typed.isBlank()) {
            throw new ExportException("Say where to save the zip.");
        }
        Path zip;
        try {
            zip = Path.of(typed.strip());
        } catch (InvalidPathException e) {
            throw new ExportException("That can't be a file's name: " + e.getReason(), e);
        }
        if (Files.isDirectory(zip)) {
            throw new ExportException(zip + " is a folder. Add a name for the zip.");
        }
        if (!zip.isAbsolute()) {
            throw new ExportException("Say which folder to save it in too, or press Browse….");
        }
        return zip.toString().toLowerCase(java.util.Locale.ROOT).endsWith(".zip") ? zip : zip.resolveSibling(zip.getFileName() + ".zip");
    }

    /** What a web version's page shows: the title, the introduction, and each kind, with why it can't be made here if it can't. */
    public Map<String, Object> describe() {
        return Map.of("title", title(), "intro", intro(), "kinds", KINDS.stream().map(kind -> Map.of(
                "id", kind.name(), "label", kind.label(), "sentence", sentence(kind), "cannot", cannot(kind).orElse(""),
                "warning", warning(kind).orElse(""), "file", fileName(kind))).toList());
    }

    /** Sends a finished zip somewhere. */
    @FunctionalInterface
    public interface Sender {
        void send(Path zip) throws IOException;
    }

    /**
     * Makes a zip for a web version's page to download, and deletes it once it's sent. One at a time, as each is put together
     * on the disk.
     *
     * @param query the address's query, such as kind=WEB
     */
    public synchronized void send(String query, Sender sender) throws ExportException, IOException {
        ExportKind kind = KINDS.stream().filter(each -> ("kind=" + each.name()).equals(query)).findFirst()
                .orElseThrow(() -> new ExportException("Say which kind of export."));
        Path folder = Files.createTempDirectory(program.id() + "-export-");
        Path zip = folder.resolve(fileName(kind));
        try {
            export(kind, zip, false, step -> { });
            sender.send(zip);
        } finally {
            Files.deleteIfExists(zip);
            Files.delete(folder);
        }
    }

    /**
     * Makes the zip.
     *
     * @param replace  whether a file already there may be replaced: ask first
     * @param progress told each step, from the thread this runs on, which shouldn't be the screen's
     */
    public AppDeckExporter.Result export(ExportKind kind, Path zip, boolean replace, Consumer<String> progress) throws ExportException {
        Optional<String> why = cannot(kind);
        if (why.isPresent()) {
            throw new ExportException(why.get());
        }
        return AppDeckExporter.export(new ExportRequest(deck, installed, kind, toolkit.orElse(Toolkit.SWING), false,
                EnumSet.noneOf(AdminItem.class), site.web(), zip, replace, Optional.of(program),
                beside.map(jars -> kind == ExportKind.WEB ? jars.server() : jars.desktop())), progress);
    }
}
