package com.dframework.core.export;

import com.dframework.core.DFramework;
import com.dframework.core.json.Json;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Stream;

/**
 * The Condensed Web Zip: a copy of the built DFramework Web (web/dist) with the App Deck beside index.html, as
 * app-deck.json, and the export's choices in export.json. DFramework Web opens straight into the App Deck when it
 * finds app-deck.json. Nothing runs Node or npm: the build is copied as it is.
 *
 * <pre>
 * disk-doctor-web/
 *   index.html, assets/, icons/   DFramework Web, as built
 *   app-deck.json                 the App Deck
 *   export.json                   which Admin screens it has
 *   README.txt                    how to put it on a web server
 * </pre>
 */
final class Web {

    private Web() {
    }

    static List<String> make(ExportRequest request, AppDeckExporter.Checked deck, Path work, Path zip,
            Consumer<String> progress) throws ExportException, IOException {
        Path web = request.web().orElseThrow(() -> new ExportException(
                "DFramework Web's build wasn't found. In a terminal, in the web folder, run npm ci and then npm run build."));
        Path dist = web.resolve("dist");
        if (!Files.isRegularFile(dist.resolve("index.html"))) {
            throw new ExportException("DFramework Web hasn't been built yet. In a terminal, in " + web
                    + ", run npm ci and then npm run build (see its README.md).");
        }
        String id = deck.config().id();
        Path folder = work.resolve("stage").resolve(id + "-web");
        progress.accept("Copying DFramework Web's build from " + dist);
        List<Path> files;
        try (Stream<Path> walk = Files.walk(dist)) {
            files = walk.filter(Files::isRegularFile).sorted().toList();
        }
        for (Path file : files) {
            Path to = folder.resolve(ExportZip.entryName(dist.relativize(file)));
            Files.createDirectories(to.getParent());
            Files.copy(file, to);
        }
        AppDeckExporter.write(folder.resolve("app-deck.json"), deck.json());

        List<String> admin = new ArrayList<>();
        for (AdminItem item : AdminItem.values()) {
            if (item.always() || request.admin().contains(item)) {
                admin.add(item.id());
            }
        }
        Map<String, Object> settings = new LinkedHashMap<>();
        settings.put("format", 1L);
        settings.put("admin", admin);
        settings.put("madeWith", DFramework.version());
        settings.put("exported", LocalDate.now().toString());
        AppDeckExporter.write(folder.resolve("export.json"), Json.write(settings) + "\n");
        AppDeckExporter.write(folder.resolve("README.txt"), readme(deck.config().name(), id));

        List<String> contents = new ArrayList<>();
        contents.add("App Deck: " + deck.config().name() + " (app-deck.json)");
        contents.add("DFramework Web, as built in " + dist + ": " + files.size() + " files");
        contents.add("Admin group: " + String.join(", ", admin.stream().map(Web::label).toList()));
        contents.add("Made with DFramework " + DFramework.version() + " on " + LocalDate.now() + ".");
        progress.accept("Zipping it…");
        ExportZip.zip(work.resolve("stage"), zip, path -> false);
        return contents;
    }

    private static String label(String id) {
        for (AdminItem item : AdminItem.values()) {
            if (item.id().equals(id)) {
                return item.label();
            }
        }
        return id;
    }

    static String readme(String name, String id) {
        return """
                %s
                %s

                This is an App Deck as a small website: DFramework Web, which opens straight into the App Deck in
                app-deck.json. It needs no Node, no Java and nothing on the server but files.

                To put it online, copy everything in this folder onto any web server: Nginx, Apache, GitHub Pages,
                DFramework's D Server, or, to try it on this computer, in this folder:

                    python3 -m http.server 8000      then open http://localhost:8000/

                It works at the top of a site or in a folder of its own. Opening index.html straight from the disk
                (a file: address) doesn't work, because browsers don't let a page read the files beside it then.

                DNS Dig works live here, with Online dig. The other Cartridges are previews, with their settings and
                sample data: they need a desktop, which can look at the computer it runs on. Settings stay in each
                visitor's browser; nothing is sent anywhere, except DNS Dig's own questions to the service chosen.

                Made with DFramework %s. Icons by Erin.
                """.formatted(name, "=".repeat(Math.max(3, name.length())), DFramework.version());
    }
}
