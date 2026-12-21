package com.dframework.core.export;

import java.io.IOException;
import java.net.URI;
import java.nio.file.FileSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFileAttributeView;
import java.nio.file.attribute.PosixFilePermission;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * Zips a folder for an export. Every name in it is relative, with forward slashes, and never has {@code ..} or a
 * drive letter in it. Programs keep their executable flag, so {@code run.sh} and a native launcher start after
 * unzipping on Linux and macOS: Java's own zip file system stores it when asked to
 * ({@code enablePosixFileAttributes}), which {@code ZipOutputStream} can't.
 */
public final class ExportZip {

    private static final Set<PosixFilePermission> PROGRAM = PosixFilePermissions.fromString("rwxr-xr-x");
    private static final Set<PosixFilePermission> FILE = PosixFilePermissions.fromString("rw-r--r--");

    private ExportZip() {
    }

    /**
     * Zips everything in {@code folder} into a new zip, {@code zip}, which mustn't exist yet.
     *
     * @param executable which files, relative to {@code folder}, are programs; on Linux and macOS files already
     *                   executable here are too
     */
    public static void zip(Path folder, Path zip, Predicate<Path> executable) throws IOException {
        if (Files.exists(zip)) {
            throw new IOException(zip + " is already there");
        }
        List<Path> files;
        try (Stream<Path> walk = Files.walk(folder)) {
            files = walk.filter(path -> !path.equals(folder)).sorted().toList();
        }
        URI uri = URI.create("jar:" + zip.toUri());
        try (FileSystem out = FileSystems.newFileSystem(uri, Map.of("create", "true", "enablePosixFileAttributes", "true"))) {
            for (Path file : files) {
                Path relative = folder.relativize(file);
                Path to = out.getPath("/" + entryName(relative));
                if (Files.isDirectory(file)) {
                    Files.createDirectories(to);
                    continue;
                }
                Files.createDirectories(to.getParent());
                Files.copy(file, to);   // a link is followed: its file goes in
                boolean program = executable.test(relative) || isExecutableHere(file);
                Files.getFileAttributeView(to, PosixFileAttributeView.class).setPermissions(program ? PROGRAM : FILE);
            }
        }
    }

    /**
     * A path as a zip entry's name: its parts joined with forward slashes.
     *
     * @throws IllegalArgumentException if it's absolute, or has {@code ..}, a drive letter or a backslash in it
     */
    public static String entryName(Path relative) {
        if (relative.isAbsolute() || relative.getRoot() != null) {
            throw new IllegalArgumentException("A zip entry can't be absolute: " + relative);
        }
        StringBuilder name = new StringBuilder();
        for (Path part : relative) {
            String text = part.toString();
            if (text.isEmpty() || text.equals(".") || text.equals("..") || text.contains(":") || text.contains("\\")
                    || text.contains("/")) {
                throw new IllegalArgumentException("Not a safe zip entry: " + relative);
            }
            if (!name.isEmpty()) {
                name.append('/');
            }
            name.append(text);
        }
        if (name.isEmpty()) {
            throw new IllegalArgumentException("A zip entry needs a name");
        }
        return name.toString();
    }

    private static boolean isExecutableHere(Path file) throws IOException {
        // Windows has no such flag; there only the files named are programs.
        return Files.getFileAttributeView(file, PosixFileAttributeView.class) != null
                && Files.getPosixFilePermissions(file).contains(PosixFilePermission.OWNER_EXECUTE);
    }
}
