package com.dframework.core.export;

import com.dframework.core.DFramework;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * The Condensed Desktop Zip: the App Deck, the runner, and only the jars it uses, with run.sh and run.bat. The other
 * computer needs Java 21 or newer. Swing starts on the class path; JavaFX on the module path, with
 * {@code --add-modules=ALL-MODULE-PATH} so ServiceLoader finds its Cartridges, and its JavaFX jars are this system's.
 *
 * <pre>
 * disk-doctor-swing/
 *   applets/disk-doctor.json   the App Deck
 *   lib/                       the jars
 *   run.sh, run.bat            start it
 *   README.txt, CONTENTS.txt   how, and what went in
 * </pre>
 */
final class Desktop {

    private Desktop() {
    }

    /** @return the lines of CONTENTS.txt */
    static List<String> make(ExportRequest request, AppDeckExporter.Checked deck, Path work, Path zip,
            Consumer<String> progress, List<String> warnings) throws ExportException, IOException {
        AppDeckExporter.Chosen chosen = AppDeckExporter.choose(request, deck, progress);
        Toolkit toolkit = request.toolkit();
        String id = deck.config().id();
        String top = id + "-" + toolkit.suffix() + (toolkit == Toolkit.JAVAFX ? "-" + AppDeckExporter.javafxPlatform() : "");
        Path stage = work.resolve("stage");
        Path folder = stage.resolve(top);
        Path lib = folder.resolve("lib");
        Files.createDirectories(lib);
        for (RuntimeJars.Unit unit : chosen.needs().units()) {
            progress.accept((unit.isFolder() ? "Making " : "Adding ") + unit.name());
            RuntimeJars.writeJar(unit, lib);
        }
        AppDeckExporter.write(folder.resolve("applets").resolve(id + ".json"), deck.json());
        Map<String, String> madeFrom = AppDeckExporter.copySources(request, deck, folder.resolve("applets"), progress);
        AppDeckExporter.write(folder.resolve("run.sh"), runSh(toolkit, deck.config().name(), id));
        AppDeckExporter.writeWindows(folder.resolve("run.bat"), runBat(toolkit, deck.config().name(), id));
        String madeFor = madeFor(toolkit);
        AppDeckExporter.write(folder.resolve("README.txt"), readme(toolkit, deck.config().name(), id, madeFor));
        List<String> contents = AppDeckExporter.contents(deck, chosen, toolkit, lib, madeFor, madeFrom);
        AppDeckExporter.write(folder.resolve("CONTENTS.txt"), String.join("\n", contents) + "\n");
        if (toolkit == Toolkit.JAVAFX) {
            warnings.add("It's for " + madeFor + " only, because JavaFX's own jars are made for one system.");
        }
        progress.accept("Zipping it…");
        ExportZip.zip(stage, zip, path -> path.getFileName().toString().equals("run.sh"));
        return contents;
    }

    /** Which computers it runs on. */
    static String madeFor(Toolkit toolkit) {
        return switch (toolkit) {
            case SWING -> "Windows, Linux and macOS, with Java 21 or newer";
            case JAVAFX -> switch (AppDeckExporter.javafxPlatform()) {
                case "win" -> "Windows (x64)";
                case "mac" -> "macOS (Intel)";
                case "mac-aarch64" -> "macOS (Apple silicon)";
                case "linux-aarch64" -> "Linux (aarch64)";
                default -> "Linux (x64)";
            } + ", with Java 21 or newer";
        };
    }

    /** The java command's arguments after "java", with HERE standing for the folder. */
    private static String javaArguments(Toolkit toolkit, String id, String here, char slash) {
        String lib = here + slash + "lib";
        String file = "\"" + here + slash + "applets" + slash + id + ".json\"";
        return switch (toolkit) {
            case SWING -> "-cp \"" + lib + slash + "*\" " + toolkit.runner() + " " + file;
            case JAVAFX -> "--module-path \"" + lib + "\" --add-modules=ALL-MODULE-PATH --module "
                    + toolkit.runnerModule() + "/" + toolkit.runner() + " " + file;
        };
    }

    static String runSh(Toolkit toolkit, String name, String id) {
        return """
                #!/bin/sh
                # Starts the App Deck "%s" with DFramework for %s. It needs Java 21 or newer:
                # the java on the PATH, or the one in JAVA_HOME if that's set.
                # If this file won't start, run it as: sh run.sh

                here="$(cd "$(dirname "$0")" && pwd)"
                if [ -n "$JAVA_HOME" ] && [ -x "$JAVA_HOME/bin/java" ]; then
                    java="$JAVA_HOME/bin/java"
                else
                    java=java
                fi

                # The Java's version, such as 21 or 25, from what it says about itself.
                spec=$("$java" -XshowSettings:properties -version 2>&1 | sed -n 's/^ *java.specification.version = //p')
                major=${spec%%%%.*}
                if [ -z "$major" ] || [ "$major" -lt 21 ] 2>/dev/null; then
                    echo "This App Deck needs Java 21 or newer, and there isn't one here${spec:+ (this is Java $spec)}." >&2
                    echo "Install one, from https://adoptium.net for example, then run this again." >&2
                    exit 1
                fi

                exec "$java" %s
                """.formatted(name, toolkit.label(), javaArguments(toolkit, id, "$here", '/'));
    }

    static String runBat(Toolkit toolkit, String name, String id) {
        return """
                @echo off
                rem Starts the App Deck "%s" with DFramework for %s. It needs Java 21 or newer:
                rem the java on the PATH, or the one in JAVA_HOME if that's set.
                setlocal
                set "HERE=%%~dp0"
                set "HERE=%%HERE:~0,-1%%"
                set "JAVA=java"
                if defined JAVA_HOME if exist "%%JAVA_HOME%%\\bin\\java.exe" set "JAVA=%%JAVA_HOME%%\\bin\\java.exe"

                rem Java 21 to 29, or 30 and later, says so among its settings.
                "%%JAVA%%" -XshowSettings:properties -version 2>&1 | findstr /r /c:"java\\.specification\\.version = 2[1-9]" /c:"java\\.specification\\.version = [3-9][0-9]" >nul
                if errorlevel 1 (
                    echo This App Deck needs Java 21 or newer, and there isn't one here.
                    echo Install one, from https://adoptium.net for example, then run this again.
                    pause
                    exit /b 1
                )

                "%%JAVA%%" %s
                if errorlevel 1 pause
                """.formatted(name, toolkit.label(), javaArguments(toolkit, id, "%HERE%", '\\'));
    }

    static String readme(Toolkit toolkit, String name, String id, String madeFor) {
        return """
                %s
                %s

                This is an App Deck: an application made of DFramework Cartridges, described by one file,
                applets/%s.json. This folder has everything it needs except Java.

                It runs on %s.
                Get Java from https://adoptium.net if this computer hasn't got it.

                To start it:
                  Windows:          double-click run.bat
                  Linux and macOS:  ./run.sh  (or: sh run.sh)

                Its settings are kept in this computer's user preferences, under its id, %s.
                CONTENTS.txt lists every Cartridge and jar in it.

                Made with DFramework %s. Icons by Erin.
                """.formatted(name, "=".repeat(Math.max(3, name.length())), id, madeFor, id, DFramework.version());
    }
}
