package com.dframework.core.export;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/** The built page of an App Deck that has its own ({@link OwnProgram.Server}): where it is, and what an export takes of it. */
public final class OwnSite {

    /** The folder beside the server's jars that has the page. */
    static final String FOLDER = "site";

    private OwnSite() {
    }

    /** The folder {@code main} came from, and the folder this program was started in. */
    public static List<Path> usualStarts(Class<?> main) {
        List<Path> starts = new ArrayList<>();
        Cartridges.fileOf(main).map(Path::toAbsolutePath).ifPresent(starts::add);
        starts.add(Path.of(System.getProperty("user.dir")).toAbsolutePath());
        return starts;
    }

    /**
     * The site that has {@code program}'s page: a {@value #FOLDER} folder in or beside the jars' folder, as an export has;
     * the same in the web version's own folder beside that one, as a Master Studio download has; or {@code web/dist} in or
     * above any of {@code starts}, as the repository has.
     *
     * @return the site's folder, or why there isn't one
     */
    public static WebBuild find(OwnProgram program, List<Path> starts) {
        OwnProgram.Server server = program.web().orElseThrow();
        Path notBuilt = null;
        for (Path start : starts) {
            Path folder = Files.isDirectory(start) ? start : start.getParent();
            for (Path near : folder.getParent() == null ? List.of(folder) : List.of(folder, folder.getParent())) {
                for (Path site : List.of(near.resolve(FOLDER), near.resolve(program.webName()).resolve(FOLDER))) {
                    if (hasPage(site, server)) {
                        return WebBuild.built(site, Optional.empty());
                    }
                }
            }
            for (Path above = folder; above != null; above = above.getParent()) {
                Path web = above.resolve("web");
                if (hasPage(web.resolve("dist"), server)) {
                    return WebBuild.built(web.resolve("dist"), WebBuild.changedSinceBuilt(web).map(file ->
                            "The browser version was built before the latest changes (" + file.getFileName() + " is newer), so "
                                    + "it's the old one. To update it, run npm run build in " + web + "."));
                }
                if (notBuilt == null && Files.isRegularFile(web.resolve("package.json"))) {
                    notBuilt = web;
                }
            }
        }
        return WebBuild.notThere(notBuilt == null
                ? "This copy of " + program.name() + " hasn't got the browser version in it."
                : "The browser version hasn't been built. In a terminal, in " + notBuilt
                        + ", run npm ci and then npm run build. Then open this again.");
    }

    static boolean hasPage(Path site, OwnProgram.Server server) {
        return Files.isRegularFile(site.resolve(server.page()).resolve("index.html"));
    }

    /**
     * Copies what one page needs of a site: its own folder, the scripts and styles in {@code assets} that it names, or that
     * those name, and the icons.
     *
     * @return how many files
     */
    static int copy(Path site, OwnProgram.Server server, Path to) throws IOException {
        List<Path> assets = filesIn(site.resolve("assets"));
        List<Path> taken = new ArrayList<>();
        Deque<Path> toRead = new ArrayDeque<>(filesIn(site.resolve(server.page())));
        while (!toRead.isEmpty()) {
            Path file = toRead.removeFirst();
            taken.add(file);
            String text = Files.readString(file, StandardCharsets.ISO_8859_1);   // every byte is a letter in it
            for (Path asset : assets) {
                if (!taken.contains(asset) && !toRead.contains(asset) && text.contains(asset.getFileName().toString())) {
                    toRead.addLast(asset);
                }
            }
        }
        taken.addAll(filesIn(site.resolve("icons")));
        for (Path file : taken) {
            Path copy = to.resolve(ExportZip.entryName(site.relativize(file)));
            Files.createDirectories(copy.getParent());
            Files.copy(file, copy);
        }
        return taken.size();
    }

    private static List<Path> filesIn(Path folder) throws IOException {
        if (!Files.isDirectory(folder)) {
            return List.of();
        }
        try (Stream<Path> walk = Files.walk(folder)) {
            return walk.filter(Files::isRegularFile).sorted().toList();
        }
    }
}
