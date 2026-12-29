package com.dframework.demo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.dframework.core.export.ExportKind;
import com.dframework.core.export.NativeTools;
import com.dframework.core.export.OwnExport;
import com.dframework.core.export.OwnProgram;
import com.dframework.core.export.OwnPrograms;
import com.dframework.core.export.Toolkit;
import com.dframework.dpaint.exported.Exported;
import java.io.File;
import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/**
 * The App Decks' Export… button: exports each one from its own jars, as Master Studio for Swing does, unzips it elsewhere,
 * and uses the copy. Master Studio for JavaFX has the same test, but for the web copies, which are the same from both.
 */
class DeckExportTest {

    /** In everything the person who exports has saved. */
    private static final String PRIVATE = "PRIVATE-TO-THE-EXPORTER";

    @TempDir
    Path temp;

    private final String realHome = System.getProperty("user.home");
    /** The other person's, with nothing in it. */
    private Path home;

    static List<OwnProgram> programs() {
        return OwnPrograms.all();
    }

    @BeforeEach
    void someoneHasUsedThem() throws Exception {
        home = Files.createDirectories(temp.resolve("home"));
        Path mine = temp.resolve("exporter");
        aLetter(home);
        for (String file : List.of("tracker-three/tracker-three.db", "dscribbler/notebooks/1/1/1.txt", "graphs.dvis", "picture.png",
                "settings.xml")) {
            Path path = mine.resolve(".dframework").resolve(file);
            Files.createDirectories(path.getParent());
            Files.writeString(path, PRIVATE);
        }
        System.setProperty("user.home", mine.toString());
        for (OwnProgram program : programs()) {
            System.setProperty(program.deck(Toolkit.SWING).property(), jars(program.id()));
        }
    }

    @AfterEach
    void forget() {
        System.setProperty("user.home", realHome);
        for (OwnProgram program : programs()) {
            System.clearProperty(program.deck(Toolkit.SWING).property());
            System.clearProperty(program.webDeck().property());
        }
    }

    private static String jars(String deck) {
        return System.getProperty("test.deck." + deck);
    }

    private static OwnExport export(OwnProgram program) {
        return new DeckScreen(program).export();
    }

    /** The jars are the App Deck's own, all of them and nothing else, and nothing that was saved is anywhere. */
    private static void hasOnlyTheProgram(Path folder, Path lib, String classPath) throws Exception {
        assertThat(Exported.namesIn(lib).stream().filter(name -> name.endsWith(".jar"))).containsExactlyInAnyOrderElementsOf(
                Stream.of(classPath.split(File.pathSeparator)).map(jar -> Path.of(jar).getFileName().toString()).toList());
        for (String jar : classPath.split(File.pathSeparator)) {
            assertThat(Files.mismatch(Path.of(jar), lib.resolve(Path.of(jar).getFileName()))).as(jar).isEqualTo(-1);
        }
        try (Stream<Path> files = Files.walk(folder)) {
            for (Path file : files.filter(Files::isRegularFile).toList()) {
                assertThat(file.getFileName().toString()).doesNotEndWith(".db").doesNotEndWith(".dvis").doesNotEndWith(".lock")
                        .doesNotEndWith("prefs.xml");
                if (!file.startsWith(lib)) {
                    assertThat(new String(Files.readAllBytes(file), StandardCharsets.ISO_8859_1)).as(file.toString()).doesNotContain(PRIVATE);
                }
            }
        }
    }

    private static String howTo(Path folder, OwnProgram program) throws Exception {
        String readme = Exported.text(folder.resolve("README.txt"));
        assertThat(readme).contains("How to use it", program.data(), "Where your data is kept", "To stop it", "If it doesn't start");
        return readme;
    }

    private void used(OwnProgram program, Exported.Run run, Path home) throws Exception {
        assertThat(run.exit()).as(run.output()).isZero();
        List<String> saw = Exported.saw(run);
        assertThat(saw).as(run.output()).contains("icons true", "help F1, button, menu, bar", "export window from the menu and the Admin group").anyMatch(line -> line.startsWith("window ") && line.contains(program.name()))
                .anyMatch(line -> line.startsWith("about ") && line.contains(program.name()) && line.contains("Image 7 Synthetics"));
        if (program == OwnPrograms.TRACKER_THREE) {
            assertThat(saw).contains("login, icons true", "login help F1, button", "bar Logging, Reports, Admin, Help").anyMatch(line -> line.startsWith("did Logged call"))
                    .anyMatch(line -> line.startsWith("report "));
            assertThat(home.resolve(".dframework/tracker-three/tracker-three.db")).isRegularFile();
        } else if (program == OwnPrograms.DSCRIBBLER) {
            try (Stream<Path> notes = Files.walk(home.resolve(".dframework/dscribbler"))) {
                assertThat(notes.filter(file -> file.toString().endsWith(".txt")).map(file -> {
                    try {
                        return Files.readString(file);
                    } catch (java.io.IOException e) {
                        throw new java.io.UncheckedIOException(e);
                    }
                })).anyMatch(text -> text.contains("Written in the exported copy")).noneMatch(text -> text.contains(PRIVATE));
            }
        } else if (program == OwnPrograms.OFFICE) {
            assertThat(saw).contains("did save", "still open true").anyMatch(line -> line.startsWith("asked "));
            assertThat(Files.readString(home.resolve("letter.rtf"), StandardCharsets.ISO_8859_1)).contains("Written in the exported copy. ", "Dear")
                    .doesNotContain("Not saved.");
        } else if (program == OwnPrograms.DVISUALISER || program == OwnPrograms.DPAINT) {
            assertThat(saw).contains("did draw true", "still open true").anyMatch(line -> line.startsWith("asked "));
        }
    }

    /** What Office's user has already, and had open lately. */
    private static void aLetter(Path home) throws Exception {
        Path letter = Files.writeString(home.resolve("letter.rtf"), "{\\rtf1\\ansi Dear reader,\\par}");
        Path recent = home.resolve(".dframework/office/recent.txt");
        Files.createDirectories(recent.getParent());
        Files.writeString(recent, letter.toAbsolutePath().normalize() + "\n");
    }

    private static void needsADisplay() {
        assumeTrue(!java.awt.GraphicsEnvironment.isHeadless(), "needs a display");
    }

    @ParameterizedTest
    @MethodSource("programs")
    void theDesktopZipIsTheProgramItself(OwnProgram program) throws Exception {
        Path folder = Exported.unzipped(export(program), ExportKind.DESKTOP, temp);
        assertThat(folder.getFileName().toString()).startsWith(program.id() + "-swing");
        assertThat(Exported.namesIn(folder)).containsExactlyInAnyOrder("CONTENTS.txt", "README.txt", "lib", "run.bat", "run.sh");
        hasOnlyTheProgram(folder, folder.resolve("lib"), jars(program.id()));
        String readme = howTo(folder, program);
        assertThat(readme).startsWith(program.name() + "\n").contains("1. Install Java 21 or newer")
                .doesNotContain("--network");
        if (program == OwnPrograms.TRACKER_THREE) {
            assertThat(readme).contains("Logging in the first time", "Type alex", "tracker-three.db");
        } else if (program == OwnPrograms.DSCRIBBLER) {
            assertThat(readme).contains(".dframework/dscribbler", "Close one\nbefore you open another");
        }
        assertThat(Exported.text(folder.resolve("CONTENTS.txt"))).startsWith("App Deck: " + program.name() + "\n").contains("Cartridges:\n  ");

        needsADisplay();
        Path agent = Exported.agent(temp, DeckProbe.class);
        Path again = temp.resolve("again.zip");
        used(program, Exported.run(Exported.script(folder), folder, Map.of("JAVA_TOOL_OPTIONS", "-Duser.home=" + home + " -Dprobe.export="
                + again + " -javaagent:" + agent + "=" + DeckProbe.class.getName() + "," + program.id())), home);

        // The copy's own Export button made that one. It works by itself too, for someone else, without what was done in the first.
        Path second = Exported.unzipped(again, temp.resolve("unzipped again"));
        assertThat(Exported.namesIn(second)).contains("applets", "lib", "README.txt", "run.sh");
        assertThat(Exported.namesIn(second.resolve("lib"))).as("the server has no page to go with it").noneMatch(jar -> jar.contains(
                program.webDeck().mainClass().contains(".tracker.") ? "tracker-web" : program.id() + "-web"));
        Path someoneElse = Files.createDirectories(temp.resolve("someone-else"));
        aLetter(someoneElse);
        used(program, Exported.run(Exported.script(second), second, Map.of("JAVA_TOOL_OPTIONS", "-Duser.home=" + someoneElse + " -javaagent:"
                + agent + "=" + DeckProbe.class.getName() + "," + program.id())), someoneElse);
        if (program.login().shared()) {
            login(program, second, agent, someoneElse);
        }
    }

    /** They opened with no login. Turned on, it's asked for, until the owner turns it off. An export carries none of it. */
    private void login(OwnProgram program, Path folder, Path agent, Path theirs) throws Exception {
        assertThat(theirs.resolve(".dframework").resolve(program.id()).resolve("login.json")).doesNotExist();
        Path zip = temp.resolve("with-a-login.zip");
        for (String job : List.of("on", "off", "still off")) {
            Exported.Run run = Exported.run(Exported.script(folder), folder, Map.of("JAVA_TOOL_OPTIONS", "-Duser.home=" + theirs
                    + " -Dprobe.login=\"" + job + "\"" + (job.equals("on") ? " -Dprobe.export=" + zip : "") + " -javaagent:" + agent + "="
                    + DeckProbe.class.getName() + "," + program.id()));
            assertThat(run.exit()).as(run.output()).isZero();
            assertThat(Exported.saw(run)).as(run.output()).contains("login " + job);
        }
        String kept = Files.readString(theirs.resolve(".dframework").resolve(program.id()).resolve("login.json"));
        assertThat(kept).contains("Dana").doesNotContain("correct horse");
        try (Stream<Path> files = Files.walk(Exported.unzipped(zip, temp.resolve("unzipped with a login")))) {
            for (Path file : files.filter(Files::isRegularFile).toList()) {
                assertThat(file.getFileName().toString()).doesNotStartWith("login.");
                assertThat(new String(Files.readAllBytes(file), StandardCharsets.ISO_8859_1)).as(file.toString()).doesNotContain("Dana");
            }
        }
    }

    @ParameterizedTest
    @MethodSource("programs")
    void theZipWithJavaIncludedStartsByItself(OwnProgram program) throws Exception {
        assumeTrue(NativeTools.missing().isEmpty(), "needs a full JDK");
        Path folder = Exported.unzipped(export(program), ExportKind.NATIVE, temp);
        String name = program.name();
        Path app = folder.resolve(Exported.WINDOWS ? name + "/app" : Exported.LINUX ? name + "/lib/app" : name + ".app/Contents/app");
        hasOnlyTheProgram(folder, app, jars(program.id()));
        assertThat(howTo(folder, program)).contains("you don't need to install Java").doesNotContain("adoptium");

        needsADisplay();
        String main = program.mains().get(Toolkit.SWING);
        Exported.useNative(folder, name, main, DeckProbe.class, program.id(), List.of("-Dprobe.main=" + main, "-Duser.home=" + home), temp);
        used(program, Exported.run(List.of(Exported.launcher(folder, name).toString()), folder, Map.of("JAVA_HOME", "")), home);
    }

    /** As a download has it: the server's jars, and its page beside them. The page is a small stand-in for web/dist. */
    private String download(OwnProgram program) throws Exception {
        Path folder = Files.createDirectories(temp.resolve("download").resolve(program.webDeck().id()));
        StringBuilder path = new StringBuilder();
        for (String jar : jars(program.webDeck().id()).split(File.pathSeparator)) {
            path.append(path.isEmpty() ? "" : File.pathSeparator).append(Files.copy(Path.of(jar), folder.resolve(Path.of(jar).getFileName())));
        }
        Path page = Files.createDirectories(folder.resolve("site").resolve(program.web().orElseThrow().page()));
        Files.writeString(page.resolve("index.html"), "the page of " + program.name());
        return path.toString();
    }

    private static HttpResponse<String> get(String url) throws Exception {
        return HttpClient.newHttpClient().send(HttpRequest.newBuilder(URI.create(url)).build(), HttpResponse.BodyHandlers.ofString());
    }

    @ParameterizedTest
    @MethodSource("programs")
    void theWebZipServesItsPageToThisComputer(OwnProgram program) throws Exception {
        assertThat(export(program).cannot(ExportKind.WEB)).get().asString().contains(program.webDeck().id() + " folder");
        String classPath = download(program);
        System.setProperty(program.webDeck().property(), classPath);
        Path folder = Exported.unzipped(export(program), ExportKind.WEB, temp);
        assertThat(folder.getFileName()).hasToString(program.webDeck().id());
        assertThat(Exported.namesIn(folder)).containsExactlyInAnyOrder("CONTENTS.txt", "README.txt", "lib", "run.bat", "run.sh", "site");
        hasOnlyTheProgram(folder, folder.resolve("lib"), classPath);
        OwnProgram.Server server = program.web().orElseThrow();
        assertThat(howTo(folder, program)).contains("http://localhost:" + server.port() + "/", server.work());

        int port;
        try (ServerSocket free = new ServerSocket(0)) {
            port = free.getLocalPort();
        }
        Path output = temp.resolve("server.txt");
        Process process = Exported.start(Exported.script(folder, "--no-open", "--port", "" + port), folder,
                Map.of("JAVA_TOOL_OPTIONS", "-Duser.home=" + home + " -Djava.util.prefs.userRoot=" + home), output);
        try {
            String url = "http://localhost:" + port + "/";
            for (int i = 0; i < 450 && process.isAlive() && !Files.readString(output).contains("Open " + url); i++) {
                Thread.sleep(100);
            }
            assertThat(Files.readString(output)).contains("Open " + url).doesNotContain("or this computer's address");
            assertThat(get(url + server.page() + "/").body()).isEqualTo("the page of " + program.name());
            String api = url + server.page() + "-api/";
            // The page's Help asks for this, and Tracker Three's does before anyone has logged in.
            assertThat(get(api + "help").body()).contains("\"title\":\"" + program.name() + " Help\"", "\"guideTitle\":\"User Guide\"",
                    ". " + program.name() + "\"");
            // It opens without a login, unless that's the App Deck's choice, and only Tracker Three's is.
            if (program.login().shared()) {
                assertThat(get(api + "login").body()).contains("\"in\":true");
            }
            // The page's own Export. Tracker Three's is for those who've logged in.
            assertThat(get(api + "export").body()).contains(program.id().equals("tracker-three") ? "Log in first." : "Export " + program.name());
            switch (program.id()) {
                case "tracker-three" -> {
                    assertThat(get(api + "info").body()).contains("\"name\":\"Tracker Three\"");
                    assertThat(home.resolve(".dframework/tracker-three/tracker-three.db")).isRegularFile();
                }
                case "dscribbler" -> assertThat(get(api + "notes").body()).contains("notebooks").doesNotContain(PRIVATE);
                default -> assertThat(get(api + "info").body()).contains(program.name());
            }
        } finally {
            Exported.stop(process, output);
        }
    }
}
