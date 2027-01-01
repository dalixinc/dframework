package com.dframework.core.export;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * Where DFramework Web's build is, for the Condensed Web Zip, as the demos' WebLauncher finds it. The demos pass it
 * in, so the Meta Creator needs nothing of the D Server.
 *
 * @param web       the web folder, whose dist folder is built; empty if it isn't found or isn't built
 * @param problem   if it's empty, why, with what to do, as the Web screen says it
 * @param outOfDate if the build is older than what it's made from, the Web screen's words for that
 */
public record WebBuild(Optional<Path> web, String problem, Optional<String> outOfDate) {

    public static WebBuild built(Path web, Optional<String> outOfDate) {
        return new WebBuild(Optional.of(web), "", outOfDate);
    }

    public static WebBuild notThere(String problem) {
        return new WebBuild(Optional.empty(), problem, Optional.empty());
    }

    /**
     * What the build is made from, in {@code web}: the pages and what they share, the version beside it, and the tutorials'
     * files, which the build reads from the desktop's engines: Special Relativity's and Escape Velocity's
     * backgrounds, Spring and Spring Boot's tour and background, and Orbits', General Relativity's and How a
     * Processor Works' backgrounds, and the Learning System's lessons: the words they share, and each one's words, exercises and
     * background.
     */
    private static final List<String> SOURCES = List.of(
            "src", "scripts", "index.html", "tracker", "dscribbler", "dvisualiser", "dpaint", "office", "package.json", "package-lock.json", "vite.config.ts", "tsconfig.json",
            "../gradle.properties",
            "../dframework-relativity-core/src/main/resources/com/dframework/relativity/background.txt",
            "../dframework-escape-core/src/main/resources/com/dframework/escape/background.txt",
            "../dframework-spring-core/src/main/resources/com/dframework/spring/tour.txt",
            "../dframework-spring-core/src/main/resources/com/dframework/spring/background.txt",
            "../dframework-orbits-core/src/main/resources/com/dframework/orbits/background.txt",
            "../dframework-gravity-core/src/main/resources/com/dframework/gravity/background.txt",
            "../dframework-processor-core/src/main/resources/com/dframework/processor/background.txt",
            "../dframework-learning-core/src/main/resources/com/dframework/learning/common.txt",
            "../dframework-learning-core/src/main/resources/com/dframework/learning/ideas.txt",
            "../dframework-sets-core/src/main/resources/com/dframework/sets/lesson.txt",
            "../dframework-sets-core/src/main/resources/com/dframework/sets/background.txt",
            "../dframework-towers-core/src/main/resources/com/dframework/towers/lesson.txt",
            "../dframework-towers-core/src/main/resources/com/dframework/towers/background.txt");

    /**
     * A source of the build in {@code web} that changed after {@code web/dist/index.html} was written, or empty.
     * A {@code git pull} that brings new web code gives the files it changes the time of the pull, so they're
     * newer than an earlier build. Unreadable files are passed over: this is a hint, not a check.
     */
    public static Optional<Path> changedSinceBuilt(Path web) {
        try {
            FileTime built = Files.getLastModifiedTime(web.resolve("dist").resolve("index.html"));
            for (String name : SOURCES) {
                Path source = web.resolve(name).normalize();
                if (!Files.exists(source)) {
                    continue;
                }
                try (Stream<Path> files = Files.walk(source)) {
                    Optional<Path> newer = files.filter(Files::isRegularFile)
                            .filter(file -> modified(file).compareTo(built) > 0)
                            .findFirst();
                    if (newer.isPresent()) {
                        return newer;
                    }
                }
            }
        } catch (IOException | UncheckedIOException unreadable) {
            // Then say nothing about it.
        }
        return Optional.empty();
    }

    private static FileTime modified(Path file) {
        try {
            return Files.getLastModifiedTime(file);
        } catch (IOException e) {
            return FileTime.fromMillis(0);
        }
    }
}
