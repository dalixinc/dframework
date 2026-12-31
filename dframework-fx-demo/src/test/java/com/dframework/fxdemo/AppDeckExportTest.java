package com.dframework.fxdemo;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.dframework.core.applet.AppletDraft;
import com.dframework.core.applet.AppletReader;
import com.dframework.core.export.AdminItem;
import com.dframework.core.export.AppDeckExporter;
import com.dframework.core.export.ExportKind;
import com.dframework.core.export.ExportRequest;
import com.dframework.core.export.Toolkit;
import com.dframework.fx.plugin.FxPluginHost;

/**
 * Export App Deck from the JavaFX demo's jars: a JavaFX zip, started on the module path with only its own jars, and
 * a Swing zip (the usual choice), whose Cartridges this demo isn't running.
 */
class AppDeckExportTest {

    @TempDir
    Path temp;

    private ExportRequest request(Toolkit toolkit, Path zip) throws Exception {
        AppletDraft draft = AppletDraft.of(AppletReader.read(Path.of("..", "applets", "disk-doctor.json")));
        return new ExportRequest(draft, FxPluginHost.discover(), ExportKind.DESKTOP, toolkit, false, AdminItem.usual(),
                Optional.empty(), zip, false);
    }

    @Test
    void makesAJavaFxZipThatStartsOnTheModulePath() throws Exception {
        Path zip = temp.resolve("fx.zip");
        AppDeckExporter.export(request(Toolkit.JAVAFX, zip), line -> { });

        Path unpacked = unzip(zip, temp.resolve("fx"));
        Path folder;
        try (Stream<Path> tops = Files.list(unpacked)) {
            folder = tops.findFirst().orElseThrow();
        }
        assertThat(folder.getFileName().toString()).startsWith("disk-doctor-javafx-");
        List<String> jars = names(folder.resolve("lib"));
        assertThat(jars).anyMatch(jar -> jar.startsWith("dframework-fx-")).anyMatch(jar -> jar.startsWith("atlantafx-base-"))
                .anyMatch(jar -> jar.startsWith("javafx-graphics-")).anyMatch(jar -> jar.startsWith("dframework-os-fx-"))
                .anyMatch(jar -> jar.startsWith("dframework-apps-fx-")).anyMatch(jar -> jar.startsWith("dframework-os-core-"));
        assertThat(jars).noneMatch(jar -> jar.startsWith("dframework-swing") || jar.startsWith("flatlaf")
                || jar.startsWith("dframework-dig") || jar.startsWith("dframework-fx-demo") || jar.startsWith("dframework-serve"));
        assertThat(Files.readString(folder.resolve("README.txt"))).contains("Java 21");
        assertThat(Files.readString(folder.resolve("run.sh"))).contains("--module-path", "ALL-MODULE-PATH");

        String output = run(folder, "--module-path", folder.resolve("lib").toString(), "--add-modules=ALL-MODULE-PATH",
                "--module", Toolkit.JAVAFX.runnerModule() + "/" + Toolkit.JAVAFX.runner(), "--check",
                folder.resolve("applets/disk-doctor.json").toString());
        assertThat(output).contains("Every Cartridge it uses is here.");
    }

    @Test
    void makesASwingZipHereToo() throws Exception {
        Path zip = temp.resolve("swing.zip");
        AppDeckExporter.export(request(Toolkit.SWING, zip), line -> { });

        Path folder = unzip(zip, temp.resolve("swing")).resolve("disk-doctor-swing");
        List<String> jars = names(folder.resolve("lib"));
        assertThat(jars).anyMatch(jar -> jar.startsWith("dframework-swing-")).anyMatch(jar -> jar.startsWith("dframework-os-"))
                .noneMatch(jar -> jar.startsWith("javafx") || jar.startsWith("dframework-fx") || jar.startsWith("atlantafx"));

        String output = run(folder, "-cp", folder.resolve("lib") + "/*", Toolkit.SWING.runner(), "--check",
                folder.resolve("applets/disk-doctor.json").toString());
        assertThat(output).contains("Every Cartridge it uses is here.");
    }

    /** An App Deck file holding {@code plugins}, one group of them. */
    private AppletDraft deck(String id, String name, List<String> plugins) throws Exception {
        StringBuilder items = new StringBuilder();
        for (String plugin : plugins) {
            items.append(items.isEmpty() ? "" : ", ").append("{\"plugin\": \"").append(plugin).append("\"}");
        }
        Path file = Files.writeString(Files.createDirectories(temp.resolve("decks")).resolve(id + ".json"),
                "{\"format\": 1, \"name\": \"" + name + "\", \"bar\": [{\"group\": \"Cartridges\", \"items\": [" + items + "]}]}");
        return AppletDraft.of(AppletReader.read(file));
    }

    private static Path only(Path folder) throws Exception {
        try (Stream<Path> tops = Files.list(folder)) {
            return tops.findFirst().orElseThrow();
        }
    }

    /** Time in Java needs Joda-Time, an automatic module: in a JavaFX zip, started on the module path. */
    @Test
    void exportsTimeInJavaAsAJavaFxZip() throws Exception {
        Path zip = temp.resolve("time-fx.zip");
        AppDeckExporter.export(new ExportRequest(deck("time-in-java", "Time in Java", List.of("com.dframework.time")),
                FxPluginHost.discover(), ExportKind.DESKTOP, Toolkit.JAVAFX, false, AdminItem.usual(), Optional.empty(), zip,
                false), line -> { });

        Path folder = only(unzip(zip, temp.resolve("time-fx")));
        assertThat(names(folder.resolve("lib"))).anyMatch(jar -> jar.startsWith("dframework-time-fx-"))
                .anyMatch(jar -> jar.startsWith("dframework-time-core-")).anyMatch(jar -> jar.startsWith("joda-time-"));
        String output = run(folder, "--module-path", folder.resolve("lib").toString(), "--add-modules=ALL-MODULE-PATH",
                "--module", Toolkit.JAVAFX.runnerModule() + "/" + Toolkit.JAVAFX.runner(), "--check",
                folder.resolve("applets/time-in-java.json").toString());
        assertThat(output).contains("Every Cartridge it uses is here.");
    }

    /** And as a Swing zip, made here from the Swing Cartridges this demo carries but isn't running. */
    @Test
    void exportsTimeInJavaAsASwingZipHere() throws Exception {
        Path zip = temp.resolve("time-swing.zip");
        AppDeckExporter.export(new ExportRequest(deck("time-in-java", "Time in Java", List.of("com.dframework.time")),
                FxPluginHost.discover(), ExportKind.DESKTOP, Toolkit.SWING, false, AdminItem.usual(), Optional.empty(), zip,
                false), line -> { });

        Path folder = unzip(zip, temp.resolve("time-swing")).resolve("time-in-java-swing");
        assertThat(names(folder.resolve("lib"))).anyMatch(jar -> jar.startsWith("joda-time-"))
                .anyMatch(jar -> jar.startsWith("dframework-time-core-"))
                .noneMatch(jar -> jar.startsWith("javafx") || jar.startsWith("dframework-fx"));
        String output = run(folder, "-cp", folder.resolve("lib") + "/*", Toolkit.SWING.runner(), "--check",
                folder.resolve("applets/time-in-java.json").toString());
        assertThat(output).contains("Every Cartridge it uses is here.");
    }

    /** A Cartridge built in Cartridge Builder goes in a JavaFX zip with its design, and its runner finds it there. */
    @Test
    void exportsABuiltCartridgeAsAJavaFxZip() throws Exception {
        String bookFinder = com.dframework.builder.BuilderInfo.builtId("book-finder");
        Path store = temp.resolve("built-cartridges");
        new com.dframework.builder.DesignStore(store).save(com.dframework.builder.Examples.bookFinder());
        String property = com.dframework.core.export.AppDeckFile.CARTRIDGES_PROPERTY;
        String was = System.getProperty(property);
        List<com.dframework.fx.plugin.FxPlugin> installed;
        try {
            System.setProperty(property, store.toString());
            installed = FxPluginHost.discover();
        } finally {
            System.setProperty(property, was);
        }
        assertThat(installed).extracting(p -> p.id()).contains(bookFinder);
        Path zip = temp.resolve("built-fx.zip");
        List<String> said = new ArrayList<>();
        AppDeckExporter.export(new ExportRequest(deck("built", "Built", List.of(bookFinder)), installed,
                ExportKind.DESKTOP, Toolkit.JAVAFX, false, AdminItem.usual(), Optional.empty(), zip, false), said::add);
        assertThat(said).contains("Adding Book Finder's file, book-finder.json");

        Path folder = only(unzip(zip, temp.resolve("built-fx")));
        assertThat(folder.resolve("applets/cartridges/book-finder.json")).hasSameTextualContentAs(
                store.resolve("book-finder.json"));
        assertThat(names(folder.resolve("lib"))).anyMatch(jar -> jar.startsWith("dframework-builder-fx-"))
                .anyMatch(jar -> jar.startsWith("dframework-builder-core-"));
        String output = run(folder, "--module-path", folder.resolve("lib").toString(), "--add-modules=ALL-MODULE-PATH",
                "--module", Toolkit.JAVAFX.runnerModule() + "/" + Toolkit.JAVAFX.runner(), "--check",
                folder.resolve("applets/built.json").toString());
        assertThat(output).contains("found:   " + bookFinder, "Every Cartridge it uses is here.");
    }

    /** Every JavaFX Cartridge in one App Deck, so one whose libraries the export can't follow is caught here. */
    @Test
    void exportsAnAppDeckHoldingEveryCartridge() throws Exception {
        List<String> all = FxPluginHost.discover().stream().map(p -> p.id()).distinct().sorted().toList();
        assertThat(all).contains("com.dframework.time", "com.dframework.sig", "com.dframework.certs",
                "com.dframework.connectors", "com.dframework.kb.controlm", "com.dframework.kb.java", "com.dframework.kb.security");
        Path zip = temp.resolve("everything-fx.zip");
        AppDeckExporter.export(new ExportRequest(deck("everything", "Everything", all), FxPluginHost.discover(),
                ExportKind.DESKTOP, Toolkit.JAVAFX, false, AdminItem.usual(), Optional.empty(), zip, false), line -> { });

        Path folder = only(unzip(zip, temp.resolve("everything-fx")));
        List<String> jars = names(folder.resolve("lib"));
        assertThat(jars).anyMatch(jar -> jar.startsWith("joda-time-")).doesNotHaveDuplicates();
        String output = run(folder, "--module-path", folder.resolve("lib").toString(), "--add-modules=ALL-MODULE-PATH",
                "--module", Toolkit.JAVAFX.runnerModule() + "/" + Toolkit.JAVAFX.runner(), "--check",
                folder.resolve("applets/everything.json").toString());
        assertThat(output).contains("Every Cartridge it uses is here.");

        // Being there isn't enough: each one's screen has to open, as modules, where one module can't read another's files.
        Path tests = Path.of(OpenEveryCartridge.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        String opened = run(folder, "--module-path", folder.resolve("lib").toString(), "--add-modules=ALL-MODULE-PATH",
                "-cp", tests.toString(), OpenEveryCartridge.class.getName());
        assertThat(opened).contains("Every Cartridge opened.").contains(all.stream().map(id -> "opened " + id).toList());
    }

    /** Every Cartridge this demo has, in a Swing export made here: each needs its Swing jar in this demo. */
    @Test
    void exportsAnAppDeckHoldingEveryCartridgeAsASwingZipHere() throws Exception {
        List<String> all = FxPluginHost.discover().stream().map(p -> p.id()).distinct().sorted().toList();
        assertThat(all).contains("com.dframework.sig", "com.dframework.connectors", "com.dframework.kb.java");
        Path zip = temp.resolve("everything-swing.zip");
        AppDeckExporter.export(new ExportRequest(deck("everything", "Everything", all), FxPluginHost.discover(),
                ExportKind.DESKTOP, Toolkit.SWING, false, AdminItem.usual(), Optional.empty(), zip, false), line -> { });

        Path folder = only(unzip(zip, temp.resolve("everything-swing")));
        List<String> jars = names(folder.resolve("lib"));
        assertThat(jars).anyMatch(jar -> jar.startsWith("dframework-sig-4")).doesNotHaveDuplicates()
                .noneMatch(jar -> jar.startsWith("javafx") || jar.startsWith("dframework-fx"));
        String output = run(folder, "-cp", folder.resolve("lib") + "/*", Toolkit.SWING.runner(), "--check",
                folder.resolve("applets/everything.json").toString());
        assertThat(output).contains("Every Cartridge it uses is here.");
    }

    /** The JDBC drivers Connectors Demo uses, and what they bring: each must be in its exports. */
    private static final List<String> DRIVER_JARS = List.of("sqlite-jdbc-", "postgresql-", "mysql-connector-j-",
            "checker-qual-", "protobuf-java-");

    private static void hasEveryDriver(List<String> jars) {
        for (String driver : DRIVER_JARS) {
            assertThat(jars).as(driver).anyMatch(jar -> jar.startsWith(driver));
        }
    }

    /**
     * Connectors Demo as a JavaFX zip: its drivers come along, and Java finds them on the module path, where
     * MySQL's driver, which has no module name, is an automatic module.
     */
    @Test
    void exportsConnectorsDemoAsAJavaFxZipWithItsDrivers() throws Exception {
        Path zip = temp.resolve("connectors-fx.zip");
        AppDeckExporter.export(new ExportRequest(deck("connectors", "Connectors", List.of("com.dframework.connectors")),
                FxPluginHost.discover(), ExportKind.DESKTOP, Toolkit.JAVAFX, false, AdminItem.usual(), Optional.empty(),
                zip, false), line -> { });

        Path folder = only(unzip(zip, temp.resolve("connectors-fx")));
        List<String> jars = names(folder.resolve("lib"));
        hasEveryDriver(jars);
        assertThat(jars).anyMatch(jar -> jar.startsWith("dframework-connectors-fx-"))
                .noneMatch(jar -> jar.startsWith("joda-time-"));
        String drivers = run(folder, "--module-path", folder.resolve("lib").toString(), "--add-modules=ALL-MODULE-PATH",
                "--module", "com.dframework.connectors/com.dframework.connectors.DriverCheck");
        assertThat(drivers).contains("Every driver Connectors Demo uses is here.");
        String output = run(folder, "--module-path", folder.resolve("lib").toString(), "--add-modules=ALL-MODULE-PATH",
                "--module", Toolkit.JAVAFX.runnerModule() + "/" + Toolkit.JAVAFX.runner(), "--check",
                folder.resolve("applets/connectors.json").toString());
        assertThat(output).contains("Every Cartridge it uses is here.");
    }

    /** And as a Swing zip, made here from the Swing Connectors Demo this demo carries for exports. */
    @Test
    void exportsConnectorsDemoAsASwingZipHere() throws Exception {
        Path zip = temp.resolve("connectors-swing.zip");
        AppDeckExporter.export(new ExportRequest(deck("connectors", "Connectors", List.of("com.dframework.connectors")),
                FxPluginHost.discover(), ExportKind.DESKTOP, Toolkit.SWING, false, AdminItem.usual(), Optional.empty(),
                zip, false), line -> { });

        Path folder = unzip(zip, temp.resolve("connectors-swing")).resolve("connectors-swing");
        List<String> jars = names(folder.resolve("lib"));
        hasEveryDriver(jars);
        assertThat(jars).anyMatch(jar -> jar.startsWith("dframework-connectors-") && !jar.contains("-fx-")
                && !jar.contains("-core-")).noneMatch(jar -> jar.startsWith("javafx-"));
        String drivers = run(folder, "-cp", folder.resolve("lib") + java.io.File.separator + "*",
                "com.dframework.connectors.DriverCheck");
        assertThat(drivers).contains("Every driver Connectors Demo uses is here.");
    }

    /** Connectors Demo as a JavaFX app image: its drivers, and the JDK modules the engine needs, are in it. */
    @Test
    void makesASelfContainedJavaFxAppImageOfConnectorsDemo() throws Exception {
        org.junit.jupiter.api.Assumptions.assumeTrue(com.dframework.core.export.NativeTools.missing().isEmpty(), "needs jlink and jpackage");
        Path zip = temp.resolve("connectors-fx-native.zip");
        AppDeckExporter.export(new ExportRequest(deck("connectors", "Connectors", List.of("com.dframework.connectors")),
                FxPluginHost.discover(), ExportKind.NATIVE, Toolkit.JAVAFX, false, AdminItem.usual(), Optional.empty(),
                zip, false), line -> { });

        Path folder;
        try (Stream<Path> tops = Files.list(unzip(zip, temp.resolve("connectors-fx-native")))) {
            folder = tops.findFirst().orElseThrow();
        }
        List<String> everything;
        try (Stream<Path> walk = Files.walk(folder)) {
            everything = walk.map(f -> f.getFileName().toString()).toList();
        }
        hasEveryDriver(everything);
        String os = System.getProperty("os.name").toLowerCase(java.util.Locale.ROOT);
        if (os.contains("win")) {
            assertThat(folder.resolve("Connectors/Connectors.exe")).isRegularFile();
            return;   // a Windows launcher has no console to print to
        }
        Path launcher = os.contains("mac") ? folder.resolve("Connectors.app/Contents/MacOS/Connectors")
                : folder.resolve("Connectors/bin/Connectors");
        Process process = new ProcessBuilder(launcher.toString(), "--check").redirectErrorStream(true).start();
        assertThat(process.waitFor(60, TimeUnit.SECONDS)).isTrue();
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        assertThat(output).contains("App Deck: Connectors", "Every Cartridge it uses is here.");
        Path java = os.contains("mac") ? folder.resolve("Connectors.app/Contents/runtime/Contents/Home/bin/java")
                : folder.resolve("Connectors/lib/runtime/bin/java");
        Process modules = new ProcessBuilder(java.toString(), "--list-modules").redirectErrorStream(true).start();
        assertThat(modules.waitFor(60, TimeUnit.SECONDS)).isTrue();
        assertThat(new String(modules.getInputStream().readAllBytes(), StandardCharsets.UTF_8))
                .contains("java.sql@", "java.net.http@", "jdk.httpserver@");
    }

    /** A JavaFX app image, where this Java has jlink and jpackage: modular, with JavaFX's jars on its module path. */
    @Test
    void makesASelfContainedJavaFxAppImage() throws Exception {
        org.junit.jupiter.api.Assumptions.assumeTrue(com.dframework.core.export.NativeTools.missing().isEmpty(), "needs jlink and jpackage");
        Path zip = temp.resolve("fx-native.zip");
        ExportRequest request = new ExportRequest(AppletDraft.of(AppletReader.read(Path.of("..", "applets", "disk-doctor.json"))),
                FxPluginHost.discover(), ExportKind.NATIVE, Toolkit.JAVAFX, false, AdminItem.usual(), Optional.empty(), zip, false);
        AppDeckExporter.export(request, line -> { });

        Path folder;
        try (Stream<Path> tops = Files.list(unzip(zip, temp.resolve("fx-native")))) {
            folder = tops.findFirst().orElseThrow();
        }
        String os = System.getProperty("os.name").toLowerCase(java.util.Locale.ROOT);
        Path launcher = os.contains("mac") ? folder.resolve("Disk Doctor.app/Contents/MacOS/Disk Doctor")
                : folder.resolve("Disk Doctor/bin/Disk Doctor");
        if (os.contains("win")) {
            assertThat(folder.resolve("Disk Doctor/Disk Doctor.exe")).isRegularFile();
            return;   // a Windows launcher has no console to print to
        }
        Process process = new ProcessBuilder(launcher.toString(), "--check").redirectErrorStream(true).start();
        assertThat(process.waitFor(60, TimeUnit.SECONDS)).isTrue();
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        assertThat(output).contains("App Deck: Disk Doctor", "Every Cartridge it uses is here.");
    }

    private static List<String> names(Path folder) throws Exception {
        try (Stream<Path> files = Files.list(folder)) {
            return files.map(file -> file.getFileName().toString()).toList();
        }
    }

    private static Path unzip(Path zip, Path to) throws Exception {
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

    /** Starts this Java with {@code args} and a throwaway home, and returns what it printed. */
    private static String run(Path folder, String... args) throws Exception {
        List<String> command = new ArrayList<>();
        command.add(Path.of(System.getProperty("java.home"), "bin", "java").toString());
        command.add("-Duser.home=" + folder.resolve("home"));
        command.add("-Djava.util.prefs.userRoot=" + folder.resolve("prefs"));
        command.addAll(List.of(args));
        Process process = new ProcessBuilder(command).directory(folder.toFile()).redirectErrorStream(true).start();
        assertThat(process.waitFor(60, TimeUnit.SECONDS)).as("it finished").isTrue();
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        assertThat(process.exitValue()).as(output).isZero();
        return output;
    }
}
