package com.dframework.core.export;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import com.dframework.core.DFramework;

/**
 * The Condensed Web Zip of an App Deck with a page and a server of its own ({@link OwnProgram}). The other computer needs
 * Java 21 or newer.
 *
 * <pre>
 * dpaint-web/
 *   lib/                       the server and the jars it uses
 *   site/                      the page, its scripts and its icons
 *   run.sh, run.bat            start it, and open the browser
 *   README.txt, CONTENTS.txt   how, and what went in
 * </pre>
 */
final class OwnWeb {

    private OwnWeb() {
    }

    static List<String> make(ExportRequest request, OwnProgram program, RuntimeJars others, Path work, Path zip,
            Consumer<String> progress) throws ExportException, IOException {
        OwnProgram.Server server = program.web().orElseThrow(
                () -> new ExportException(program.name() + " hasn't got a web version."));
        Path site = request.web().filter(folder -> OwnSite.hasPage(folder, server)).orElseThrow(
                () -> new ExportException("The browser version of " + program.name() + " wasn't found, or hasn't been built."));
        RuntimeJars jars = others == null ? AppDeckExporter.jars(request, progress) : others;
        RuntimeJars.Unit start = jars.withClass(server.main()).orElseThrow(
                () -> new ExportException("This copy of " + program.name() + " hasn't got its web server in it."));
        List<RuntimeJars.Unit> starts = new ArrayList<>(List.of(start));
        starts.addAll(jars.jdkProviders());
        RuntimeJars.Needs needs = others == null ? jars.needs(starts, AppDeckExporter.leftOut(jars))
                : jars.needs(jars.units(), List.of());   // exactly what it runs with

        Path stage = work.resolve("stage");
        Path folder = stage.resolve(program.webName());
        Path lib = Files.createDirectories(folder.resolve("lib"));
        for (RuntimeJars.Unit unit : needs.units()) {
            progress.accept((unit.isFolder() ? "Making " : "Adding ") + unit.name());
            RuntimeJars.writeJar(unit, lib);
        }
        progress.accept("Copying the page from " + site);
        int files = OwnSite.copy(site, server, folder.resolve(OwnSite.FOLDER));
        String what = program.name() + " in your browser";
        AppDeckExporter.write(folder.resolve("run.sh"),
                Desktop.runSh(what, program.name(), "-cp \"$here/lib/*\" " + server.main() + " --open \"$@\""));
        AppDeckExporter.writeWindows(folder.resolve("run.bat"),
                Desktop.runBat(what, program.name(), "-cp \"%HERE%\\lib\\*\" " + server.main() + " --open %*"));
        AppDeckExporter.write(folder.resolve("README.txt"), OwnReadme.web(program, server));

        List<String> contents = new ArrayList<>();
        contents.add(program.name() + " for the web: its page, and the small server that " + server.work());
        contents.add("For Windows, Linux and macOS, with Java 21 or newer");
        contents.add("Made with DFramework " + DFramework.version() + " on " + LocalDate.now() + ".");
        contents.add("");
        contents.add("The page in site/: " + files + " files");
        contents.add("");
        contents.addAll(AppDeckExporter.jarLines(lib));
        contents.add("");
        contents.add("Java modules it uses: " + String.join(", ", needs.jdkModules()));
        AppDeckExporter.write(folder.resolve("CONTENTS.txt"), String.join("\n", contents) + "\n");
        progress.accept("Zipping it…");
        ExportZip.zip(stage, zip, path -> path.getFileName().toString().equals("run.sh"));
        return contents;
    }
}
