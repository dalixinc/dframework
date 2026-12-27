package com.dframework.demo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermission;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;

import com.dframework.builder.BuilderInfo;
import com.dframework.builder.DesignStore;
import com.dframework.builder.Examples;
import com.dframework.core.export.AppDeckFile;
import org.junit.jupiter.api.io.TempDir;

import com.dframework.core.applet.AppletDraft;
import com.dframework.core.applet.AppletReader;
import com.dframework.core.export.AdminItem;
import com.dframework.core.export.AppDeckExporter;
import com.dframework.core.export.ExportException;
import com.dframework.core.export.ExportKind;
import com.dframework.core.export.ExportRequest;
import com.dframework.core.export.Toolkit;
import com.dframework.swing.plugin.DPlugin;
import com.dframework.swing.plugin.DPluginHost;

/**
 * Export App Deck, for real: Disk Doctor made into a Condensed Desktop Zip from this module's test class path (the
 * demo's jars), opened to check what went in, unpacked, and started with only its own jars.
 */
class AppDeckExportTest {

    @TempDir
    Path temp;

    private static AppletDraft diskDoctor() throws Exception {
        return AppletDraft.of(AppletReader.read(Path.of("..", "applets", "disk-doctor.json")));
    }

    /** An App Deck file holding {@code plugins}, one group of them, written where the test can read it. */
    private AppletDraft deck(String id, String name, List<String> plugins) throws Exception {
        StringBuilder items = new StringBuilder();
        for (String plugin : plugins) {
            items.append(items.isEmpty() ? "" : ", ").append("{\"plugin\": \"").append(plugin).append("\"}");
        }
        Path file = Files.writeString(Files.createDirectories(temp.resolve("decks")).resolve(id + ".json"),
                "{\"format\": 1, \"name\": \"" + name + "\", \"bar\": [{\"group\": \"Cartridges\", \"items\": [" + items + "]}]}");
        return AppletDraft.of(AppletReader.read(file));
    }

    /** Every Cartridge this demo has, by id. */
    private static List<String> everyCartridge() {
        return DPluginHost.discover().stream().map(DPlugin::id).distinct().sorted().toList();
    }

    private static List<String> jarsIn(Path lib) throws IOException {
        try (Stream<Path> files = Files.list(lib)) {
            return files.map(jar -> jar.getFileName().toString()).toList();
        }
    }

    private ExportRequest desktop(AppletDraft draft, Path zip, boolean assistant) {
        List<DPlugin> installed = DPluginHost.discover();
        return new ExportRequest(draft, installed, ExportKind.DESKTOP, Toolkit.SWING, assistant, AdminItem.usual(),
                Optional.empty(), zip, false);
    }

    @Test
    void makesASwingZipWithOnlyTheJarsDiskDoctorUses() throws Exception {
        Path zip = temp.resolve("disk-doctor-swing.zip");
        List<String> said = new ArrayList<>();

        AppDeckExporter.Result result = AppDeckExporter.export(desktop(diskDoctor(), zip, false), said::add);

        assertThat(result.zip()).isEqualTo(zip).isRegularFile();
        assertThat(said).last().isEqualTo("Done.");
        // Its own temporary folder is gone. (Others' may be there: the JavaFX demo's tests can be exporting too.)
        assertThat(said.get(0)).startsWith(AppDeckExporter.WORKING_IN);
        assertThat(Path.of(said.get(0).substring(AppDeckExporter.WORKING_IN.length()))).as("the temporary folder is gone").doesNotExist();
        try (FileSystem files = FileSystems.newFileSystem(URI.create("jar:" + zip.toUri()), Map.of("enablePosixFileAttributes", "true"))) {
            Path top = files.getPath("/disk-doctor-swing");
            assertThat(top.resolve("applets/disk-doctor.json")).isRegularFile();
            assertThat(top.resolve("README.txt")).content().contains("Java 21", "run.bat", "./run.sh");
            assertThat(Files.getPosixFilePermissions(top.resolve("run.sh"))).contains(PosixFilePermission.OWNER_EXECUTE);
            assertThat(Files.getPosixFilePermissions(top.resolve("README.txt"))).doesNotContain(PosixFilePermission.OWNER_EXECUTE);
            assertThat(Files.readString(top.resolve("run.bat"))).contains("\r\n").doesNotContainPattern("[^\r]\n");
            assertThat(Files.readString(top.resolve("run.sh"))).doesNotContain("\r").contains("DAppletRunner");

            List<String> jars;
            try (Stream<Path> lib = Files.list(top.resolve("lib"))) {
                jars = lib.map(jar -> jar.getFileName().toString()).toList();
            }
            assertThat(jars).anyMatch(jar -> jar.startsWith("dframework-core-"))
                    .anyMatch(jar -> jar.startsWith("dframework-swing-"))
                    .anyMatch(jar -> jar.startsWith("flatlaf-"))
                    .anyMatch(jar -> jar.startsWith("kunststoff"))   // for its Theme menu
                    .anyMatch(jar -> jar.startsWith("dframework-os-core-"))
                    .anyMatch(jar -> jar.startsWith("dframework-os-") && !jar.contains("core"))
                    .anyMatch(jar -> jar.startsWith("dframework-apps-core-"))
                    .anyMatch(jar -> jar.startsWith("dframework-apps-") && !jar.contains("core"));
            assertThat(jars).as("only what Disk Doctor uses").noneMatch(jar -> jar.startsWith("dframework-dig")
                    || jar.startsWith("dframework-git") || jar.startsWith("dframework-time") || jar.startsWith("dframework-serve")
                    || jar.startsWith("dframework-web-api") || jar.startsWith("dframework-demo") || jar.startsWith("dframework-ai")
                    || jar.startsWith("anthropic") || jar.startsWith("junit")
                    || jar.startsWith("javafx") || jar.startsWith("joda"));
            assertThat(Files.readString(top.resolve("CONTENTS.txt"))).contains("Disk Doctor", "com.dframework.os",
                    "com.dframework.apps", "Assistant behind Explain: not included", "java.desktop");
        }

        Path unpacked = unzip(zip, temp.resolve("unpacked"));
        Path folder = unpacked.resolve("disk-doctor-swing");
        Run check = run(folder, Map.of(), "-cp", folder.resolve("lib") + "/*", Toolkit.SWING.runner(), "--check",
                folder.resolve("applets/disk-doctor.json").toString());
        assertThat(check.output()).contains("Every Cartridge it uses is here.");
        assertThat(check.exit()).isZero();
    }

    @Test
    void includesTheAssistantOnlyWhenAsked() throws Exception {
        Path zip = temp.resolve("with-explain.zip");
        AppDeckExporter.export(desktop(diskDoctor(), zip, true), line -> { });

        Path folder = unzip(zip, temp.resolve("with")).resolve("disk-doctor-swing");
        try (Stream<Path> lib = Files.list(folder.resolve("lib"))) {
            assertThat(lib.map(jar -> jar.getFileName().toString()))
                    .anyMatch(jar -> jar.startsWith("dframework-ai-")).anyMatch(jar -> jar.startsWith("anthropic-java-core-"));
        }
        // The assistant is found as the demo finds it, and can say what it needs, from only these jars.
        Path probe = Path.of(AssistantProbe.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        Run check = run(folder, Map.of("ANTHROPIC_API_KEY", "not-a-key", "ANTHROPIC_BASE_URL", "http://127.0.0.1:9"),
                "-cp", folder.resolve("lib") + "/*" + File.pathSeparator + probe, "com.dframework.demo.AssistantProbe");
        assertThat(check.output()).contains("Found Claude", "Couldn't connect, as expected");
        assertThat(check.exit()).isZero();
    }

    @Test
    void makesAWebZipFromTheBuildWithTheAppDeckBesideIndexHtml() throws Exception {
        Path web = temp.resolve("web");
        Files.createDirectories(web.resolve("dist/assets"));
        Files.writeString(web.resolve("dist/index.html"), "<!doctype html><title>DFramework Web</title>");
        Files.writeString(web.resolve("dist/assets/app.js"), "console.log('hello')");
        Path zip = temp.resolve("disk-doctor-web.zip");
        ExportRequest request = new ExportRequest(diskDoctor(), DPluginHost.discover(), ExportKind.WEB, Toolkit.SWING, false,
                Set.of(AdminItem.SETTINGS), Optional.of(web), zip, false);

        AppDeckExporter.Result result = AppDeckExporter.export(request, line -> { });

        try (FileSystem files = FileSystems.newFileSystem(URI.create("jar:" + zip.toUri()), Map.of())) {
            Path top = files.getPath("/disk-doctor-web");
            assertThat(top.resolve("index.html")).content().contains("DFramework Web");
            assertThat(top.resolve("assets/app.js")).exists();
            assertThat(AppletReader.read("app-deck.json", Files.readString(top.resolve("app-deck.json"))).name())
                    .isEqualTo("Disk Doctor");
            // Backups was left out; the other three are always there.
            assertThat(Files.readString(top.resolve("export.json"))).contains("\"settings\"", "\"about\"", "\"plugins\"")
                    .doesNotContain("backups");
            assertThat(top.resolve("README.txt")).content().contains("python3 -m http.server");
        }
        assertThat(result.contents()).anyMatch(line -> line.startsWith("Admin group: Settings, About DFramework, Plugin Manager"));
    }

    @Test
    void refusesAWebZipWithoutABuild() throws Exception {
        Path web = Files.createDirectories(temp.resolve("unbuilt"));
        ExportRequest request = new ExportRequest(diskDoctor(), DPluginHost.discover(), ExportKind.WEB, Toolkit.SWING, false,
                AdminItem.usual(), Optional.of(web), temp.resolve("web.zip"), false);

        assertThatThrownBy(() -> AppDeckExporter.export(request, line -> { }))
                .isInstanceOf(ExportException.class).hasMessageContaining("npm run build");
        assertThat(temp.resolve("web.zip")).doesNotExist();
    }

    /**
     * A real app image, where this Java has jlink and jpackage (a full JDK, as Gradle's toolchain is), so CI makes one
     * on Linux, Windows and macOS. Its own Java checks the App Deck; on Linux and macOS its launcher does too.
     */
    @Test
    void makesASelfContainedAppImageThatStartsWithItsOwnJava() throws Exception {
        org.junit.jupiter.api.Assumptions.assumeTrue(com.dframework.core.export.NativeTools.missing().isEmpty(), "needs jlink and jpackage");
        Path zip = temp.resolve("native.zip");
        List<String> said = new ArrayList<>();
        ExportRequest request = new ExportRequest(diskDoctor(), DPluginHost.discover(), ExportKind.NATIVE, Toolkit.SWING, false,
                Set.of(), Optional.empty(), zip, false);

        AppDeckExporter.Result result = AppDeckExporter.export(request, said::add);

        assertThat(said).anyMatch(line -> line.startsWith("$ ") && line.contains("jlink"))
                .anyMatch(line -> line.startsWith("$ ") && line.contains("jpackage"));
        assertThat(result.warnings()).anyMatch(w -> w.contains("isn't signed"));
        Path top = unzip(zip, temp.resolve("native"));
        Path folder;
        try (Stream<Path> tops = Files.list(top)) {
            folder = tops.findFirst().orElseThrow();
        }
        assertThat(folder.getFileName().toString()).startsWith("disk-doctor-swing-");
        assertThat(folder.resolve("README.txt")).content().contains("its own Java", "isn't signed");
        assertThat(folder.resolve("CONTENTS.txt")).content().contains("java.desktop", "jdk.crypto.ec");

        String os = System.getProperty("os.name").toLowerCase(java.util.Locale.ROOT);
        Path java;
        Path app;
        Path launcher;
        if (os.contains("win")) {
            java = folder.resolve("Disk Doctor/runtime/bin/java.exe");
            app = folder.resolve("Disk Doctor/app");
            launcher = null;   // a Windows launcher has no console to print to
        } else if (os.contains("mac")) {
            java = folder.resolve("Disk Doctor.app/Contents/runtime/Contents/Home/bin/java");
            app = folder.resolve("Disk Doctor.app/Contents/app");
            launcher = folder.resolve("Disk Doctor.app/Contents/MacOS/Disk Doctor");
        } else {
            java = folder.resolve("Disk Doctor/lib/runtime/bin/java");
            app = folder.resolve("Disk Doctor/lib/app");
            launcher = folder.resolve("Disk Doctor/bin/Disk Doctor");
        }
        assertThat(app.resolve("disk-doctor.json")).isRegularFile();
        Run own = runWith(java, folder, Map.of(), "-Djava.awt.headless=true", "-cp", app + File.separator + "*",
                Toolkit.SWING.runner(), "--check", app.resolve("disk-doctor.json").toString());
        assertThat(own.output()).contains("Every Cartridge it uses is here.");
        if (launcher != null) {
            // No file given: the launcher tells the runner where it is, with -Ddframework.appdeck=$APPDIR/...
            Process process = new ProcessBuilder(launcher.toString(), "--check").redirectErrorStream(true).start();
            assertThat(process.waitFor(60, TimeUnit.SECONDS)).isTrue();
            assertThat(new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8))
                    .contains("App Deck: Disk Doctor", "Every Cartridge it uses is here.");
        }
    }

    /**
     * Time in Java's engine requires org.joda.time, an automatic module: Joda-Time has no module-info, only a name in
     * its manifest. The export once looked for module names in module-infos alone, and stopped, saying it wasn't here.
     */
    @Test
    void exportsTimeInJavaWithJodaTime() throws Exception {
        Path zip = temp.resolve("time-in-java-swing.zip");
        AppDeckExporter.export(desktop(deck("time-in-java", "Time in Java", List.of("com.dframework.time")), zip, false),
                line -> { });

        Path folder = unzip(zip, temp.resolve("time")).resolve("time-in-java-swing");
        assertThat(jarsIn(folder.resolve("lib"))).anyMatch(jar -> jar.startsWith("dframework-time-core-"))
                .anyMatch(jar -> jar.startsWith("dframework-time-") && !jar.contains("core"))
                .anyMatch(jar -> jar.startsWith("joda-time-"));
        Run check = run(folder, Map.of(), "-cp", folder.resolve("lib") + "/*", Toolkit.SWING.runner(), "--check",
                folder.resolve("applets/time-in-java.json").toString());
        assertThat(check.output()).contains("Every Cartridge it uses is here.");
        assertThat(check.exit()).isZero();
    }

    /** The JDBC drivers Connectors Demo uses, and what they bring: each must be in its exports. */
    static final List<String> DRIVER_JARS = List.of("sqlite-jdbc-", "postgresql-", "mysql-connector-j-",
            "checker-qual-", "protobuf-java-");

    /** Connectors Demo takes its three JDBC drivers along, and Java finds them with only the export's own jars. */
    @Test
    void exportsConnectorsDemoWithItsDrivers() throws Exception {
        Path zip = temp.resolve("connectors-swing.zip");
        AppDeckExporter.export(desktop(deck("connectors", "Connectors", List.of("com.dframework.connectors")), zip,
                false), line -> { });

        Path folder = unzip(zip, temp.resolve("connectors")).resolve("connectors-swing");
        List<String> jars = jarsIn(folder.resolve("lib"));
        for (String driver : DRIVER_JARS) {
            assertThat(jars).as(driver).anyMatch(jar -> jar.startsWith(driver));
        }
        assertThat(jars).anyMatch(jar -> jar.startsWith("dframework-connectors-core-"))
                .noneMatch(jar -> jar.startsWith("joda-time-") || jar.startsWith("anthropic-"));
        Run drivers = run(folder, Map.of(), "-cp", folder.resolve("lib") + File.separator + "*",
                "com.dframework.connectors.DriverCheck");
        assertThat(drivers.output()).contains("SQLite driver", "PostgreSQL driver", "MySQL driver",
                "Every driver Connectors Demo uses is here.");
        assertThat(drivers.exit()).isZero();
        Run check = run(folder, Map.of(), "-cp", folder.resolve("lib") + File.separator + "*", Toolkit.SWING.runner(),
                "--check", folder.resolve("applets/connectors.json").toString());
        assertThat(check.output()).contains("Every Cartridge it uses is here.");
        assertThat(check.exit()).isZero();
    }

    /** Saves Book Finder where built Cartridges are read from while {@code work} runs, as Cartridge Builder's Save does. */
    private <T> T withBookFinderBuilt(java.util.concurrent.Callable<T> work) throws Exception {
        Path store = temp.resolve("built-cartridges");
        new DesignStore(store).save(Examples.bookFinder());
        String was = System.getProperty(AppDeckFile.CARTRIDGES_PROPERTY);
        try {
            System.setProperty(AppDeckFile.CARTRIDGES_PROPERTY, store.toString());
            return work.call();
        } finally {
            System.setProperty(AppDeckFile.CARTRIDGES_PROPERTY, was);
        }
    }

    /** A Cartridge built in Cartridge Builder goes in with its design, and the export's own runner finds it there. */
    @Test
    void exportsABuiltCartridgeWithItsDesign() throws Exception {
        String bookFinder = BuilderInfo.builtId("book-finder");
        List<DPlugin> installed = withBookFinderBuilt(DPluginHost::discover);
        assertThat(installed).extracting(DPlugin::id).contains(bookFinder);
        Path zip = temp.resolve("built-swing.zip");
        List<String> said = new ArrayList<>();
        AppDeckExporter.export(new ExportRequest(deck("built", "Built", List.of(bookFinder, "com.dframework.connectors")),
                installed, ExportKind.DESKTOP, Toolkit.SWING, false, AdminItem.usual(), Optional.empty(), zip, false),
                said::add);
        assertThat(said).contains("Adding Book Finder's file, book-finder.json");

        Path folder = unzip(zip, temp.resolve("built")).resolve("built-swing");
        assertThat(folder.resolve("applets/cartridges/book-finder.json"))
                .hasSameTextualContentAs(temp.resolve("built-cartridges/book-finder.json"));
        assertThat(folder.resolve("CONTENTS.txt")).content().contains("Book Finder (" + bookFinder + "), in dframework-builder-",
                ", made from cartridges/book-finder.json");
        assertThat(jarsIn(folder.resolve("lib"))).anyMatch(jar -> jar.startsWith("dframework-builder-core-"))
                .anyMatch(jar -> jar.startsWith("dframework-builder-") && !jar.contains("core"));

        // Its own runner, in a Java whose home has no Cartridges of its own, finds Book Finder beside the App Deck.
        Run check = run(folder, Map.of(), "-cp", folder.resolve("lib") + File.separator + "*", Toolkit.SWING.runner(),
                "--check", folder.resolve("applets/built.json").toString());
        assertThat(check.output()).contains("found:   " + bookFinder, "Every Cartridge it uses is here.");
        assertThat(check.exit()).isZero();

        try (Stream<Path> files = Files.walk(folder.resolve("applets/cartridges"))) {
            for (Path file : files.sorted(java.util.Comparator.reverseOrder()).toList()) {
                Files.delete(file);
            }
        }
        Run without = run(folder, Map.of(), "-cp", folder.resolve("lib") + File.separator + "*", Toolkit.SWING.runner(),
                "--check", folder.resolve("applets/built.json").toString());
        assertThat(without.output()).as("only from beside the App Deck").contains("MISSING: " + bookFinder);
        assertThat(without.exit()).isEqualTo(1);
    }

    @Test
    void refusesABuiltCartridgeWhoseFileHasGone() throws Exception {
        String bookFinder = BuilderInfo.builtId("book-finder");
        List<DPlugin> installed = withBookFinderBuilt(DPluginHost::discover);
        Files.delete(temp.resolve("built-cartridges/book-finder.json"));
        Path zip = temp.resolve("gone-swing.zip");
        assertThatThrownBy(() -> AppDeckExporter.export(new ExportRequest(deck("gone", "Gone", List.of(bookFinder)),
                installed, ExportKind.DESKTOP, Toolkit.SWING, false, AdminItem.usual(), Optional.empty(), zip, false),
                line -> { })).isInstanceOf(ExportException.class).hasMessageContaining("isn't there any more");
        assertThat(zip).doesNotExist();
    }

    /** Every Cartridge in one App Deck, so a Cartridge whose libraries the export can't follow is caught here. */
    @Test
    void exportsAnAppDeckHoldingEveryCartridge() throws Exception {
        List<String> all = everyCartridge();
        assertThat(all).contains("com.dframework.time", "com.dframework.sig", "com.dframework.certs", "com.dframework.serve",
                "com.dframework.connectors");
        Path zip = temp.resolve("everything-swing.zip");
        AppDeckExporter.export(desktop(deck("everything", "Everything", all), zip, false), line -> { });

        Path folder = unzip(zip, temp.resolve("everything")).resolve("everything-swing");
        List<String> jars = jarsIn(folder.resolve("lib"));
        assertThat(jars).anyMatch(jar -> jar.startsWith("joda-time-"));
        assertThat(jars).as("nothing twice").doesNotHaveDuplicates();
        assertThat(jars.stream().map(jar -> jar.replaceAll("-[0-9][^-]*\\.jar$", ""))).as("no library in two versions")
                .doesNotHaveDuplicates();
        Run check = run(folder, Map.of(), "-cp", folder.resolve("lib") + "/*", Toolkit.SWING.runner(), "--check",
                folder.resolve("applets/everything.json").toString());
        assertThat(check.output()).contains("Every Cartridge it uses is here.");
        assertThat(check.exit()).isZero();
    }

    /** Every Cartridge, Time in Java and its Joda-Time included, made into an app image with its own Java. */
    @Test
    void makesASelfContainedAppImageHoldingEveryCartridge() throws Exception {
        org.junit.jupiter.api.Assumptions.assumeTrue(com.dframework.core.export.NativeTools.missing().isEmpty(), "needs jlink and jpackage");
        Path zip = temp.resolve("everything-native.zip");
        // A built Cartridge too, so its design goes in beside the App Deck in the app's own folder.
        List<DPlugin> installed = withBookFinderBuilt(DPluginHost::discover);
        List<String> every = installed.stream().map(DPlugin::id).distinct().sorted().toList();
        assertThat(every).contains(BuilderInfo.builtId("book-finder"));
        ExportRequest request = new ExportRequest(deck("everything", "Everything", every), installed,
                ExportKind.NATIVE, Toolkit.SWING, false, Set.of(), Optional.empty(), zip, false);
        AppDeckExporter.export(request, line -> { });

        Path folder;
        try (Stream<Path> tops = Files.list(unzip(zip, temp.resolve("everything-native")))) {
            folder = tops.findFirst().orElseThrow();
        }
        Path[] image = nativeImage(folder, "Everything");
        assertThat(image[1].resolve("cartridges/book-finder.json")).isRegularFile();
        assertThat(jarsIn(image[1])).anyMatch(jar -> jar.startsWith("joda-time-"));
        for (String driver : DRIVER_JARS) {
            assertThat(jarsIn(image[1])).as(driver).anyMatch(jar -> jar.startsWith(driver));
        }
        Run drivers = runWith(image[0], folder, Map.of(), "-cp", image[1] + File.separator + "*",
                "com.dframework.connectors.DriverCheck");
        assertThat(drivers.output()).contains("Every driver Connectors Demo uses is here.");
        Run modules = runWith(image[0], folder, Map.of(), "--list-modules");
        assertThat(modules.output()).contains("java.sql@", "java.net.http@", "jdk.httpserver@");
        Run own = runWith(image[0], folder, Map.of(), "-Djava.awt.headless=true", "-cp", image[1] + File.separator + "*",
                Toolkit.SWING.runner(), "--check", image[1].resolve("everything.json").toString());
        assertThat(own.output()).contains("Every Cartridge it uses is here.");
        assertThat(own.exit()).isZero();
    }

    /** An app image's own java, and its app folder, on this system. */
    private static Path[] nativeImage(Path folder, String app) {
        String os = System.getProperty("os.name").toLowerCase(java.util.Locale.ROOT);
        if (os.contains("win")) {
            return new Path[] {folder.resolve(app + "/runtime/bin/java.exe"), folder.resolve(app + "/app")};
        } else if (os.contains("mac")) {
            return new Path[] {folder.resolve(app + ".app/Contents/runtime/Contents/Home/bin/java"),
                    folder.resolve(app + ".app/Contents/app")};
        }
        return new Path[] {folder.resolve(app + "/lib/runtime/bin/java"), folder.resolve(app + "/lib/app")};
    }

    @Test
    void refusesAnAppDeckWithErrors() throws Exception {
        AppletDraft broken = diskDoctor();
        broken.setName("");
        Path zip = temp.resolve("broken.zip");

        assertThatThrownBy(() -> AppDeckExporter.export(desktop(broken, zip, false), line -> { }))
                .isInstanceOf(ExportException.class)
                .hasMessageContaining("Problems tab")
                .satisfies(e -> assertThat(((ExportException) e).problems()).isNotEmpty());
        assertThat(zip).doesNotExist();
    }

    @Test
    void refusesACartridgeThatIsNotInstalledHere() throws Exception {
        AppletDraft draft = diskDoctor();
        draft.groups().get(0).add("com.example.not-here");
        Path zip = temp.resolve("missing.zip");

        assertThatThrownBy(() -> AppDeckExporter.export(desktop(draft, zip, false), line -> { }))
                .isInstanceOf(ExportException.class).hasMessageContaining("com.example.not-here");
        assertThat(zip).doesNotExist();
    }

    @Test
    void neverWritesOverAFileUnlessAsked() throws Exception {
        Path zip = temp.resolve("there.zip");
        Files.writeString(zip, "someone's file");

        assertThatThrownBy(() -> AppDeckExporter.export(desktop(diskDoctor(), zip, false), line -> { }))
                .isInstanceOf(ExportException.class).hasMessageContaining("already a file");
        assertThat(zip).hasContent("someone's file");
    }

    @Test
    void refusesJavaFxFromTheSwingDemo() throws Exception {
        ExportRequest request = new ExportRequest(diskDoctor(), DPluginHost.discover(), ExportKind.DESKTOP, Toolkit.JAVAFX,
                false, Set.of(), Optional.empty(), temp.resolve("fx.zip"), false);

        assertThatThrownBy(() -> AppDeckExporter.export(request, line -> { }))
                .isInstanceOf(ExportException.class).hasMessage("The Cartridge OS Commander hasn't got a JavaFX version here, so it can't go in a JavaFX export.");
    }

    static Path unzip(Path zip, Path to) throws IOException {
        try (FileSystem files = FileSystems.newFileSystem(URI.create("jar:" + zip.toUri()), Map.of("enablePosixFileAttributes", "true"));
                Stream<Path> walk = Files.walk(files.getPath("/"))) {
            for (Path entry : walk.toList()) {
                Path out = to.resolve(files.getPath("/").relativize(entry).toString());
                if (Files.isDirectory(entry)) {
                    Files.createDirectories(out);
                } else {
                    Files.createDirectories(out.getParent());
                    Files.copy(entry, out);
                    if (out.getFileSystem().supportedFileAttributeViews().contains("posix")) {
                        Files.setPosixFilePermissions(out, Files.getPosixFilePermissions(entry));
                    }
                }
            }
        }
        return to;
    }

    record Run(int exit, String output) {
    }

    /** Starts this Java with {@code args}, in {@code folder}, with a throwaway home, and waits for it. */
    static Run run(Path folder, Map<String, String> environment, String... args) throws Exception {
        return runWith(Path.of(System.getProperty("java.home"), "bin", "java"), folder, environment, args);
    }

    /** The same, with another Java: an app image's own. */
    static Run runWith(Path java, Path folder, Map<String, String> environment, String... args) throws Exception {
        List<String> command = new ArrayList<>();
        command.add(java.toString());
        command.add("-Djava.awt.headless=true");
        command.add("-Duser.home=" + folder.resolve("home"));
        command.add("-Djava.util.prefs.userRoot=" + folder.resolve("prefs"));
        command.addAll(List.of(args));
        ProcessBuilder builder = new ProcessBuilder(command).directory(folder.toFile()).redirectErrorStream(true);
        builder.environment().keySet().removeIf(name -> name.startsWith("ANTHROPIC_"));
        builder.environment().putAll(environment);
        Process process = builder.start();
        boolean done = process.waitFor(60, TimeUnit.SECONDS);
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        if (!done) {
            process.destroyForcibly();
        }
        return new Run(done ? process.exitValue() : -1, output);
    }
}
