package com.dframework.dpaint;

import com.dframework.core.login.LoginNow;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * The latest files that were opened or saved, the newest first. They're kept as a list of paths in a small file, which the
 * Swing and JavaFX versions share. If that can't be read or written, DPaint goes on without it.
 */
public final class Recent {

    /** The most files it has. */
    public static final int MOST = 10;

    /** Where the list is kept, or null if it isn't. */
    private final Path list;
    private List<Path> files = List.of();

    /** Keeps the list in this file, or only while DPaint runs if it's {@code null}. */
    public Recent(Path list) {
        this.list = list;
    }

    /** The list for whoever is using DPaint: each person who logs in has their own. */
    public static Recent ofThisPerson() {
        return new Recent(LoginNow.folder(Document.deckFolder()).resolve("recent.txt"));
    }

    /** The files, the newest first. Another DPaint can have added to them. */
    public List<Path> files() {
        if (list != null && Files.isRegularFile(list)) {
            try {
                List<Path> read = new ArrayList<>();
                for (String line : Files.readAllLines(list, StandardCharsets.UTF_8)) {
                    if (!line.isBlank() && read.size() < MOST) {
                        read.add(Path.of(line));
                    }
                }
                files = List.copyOf(read);
            } catch (IOException | InvalidPathException e) {
                // the ones it had will do
            }
        }
        return files;
    }

    /** This one is the newest now. */
    public void add(Path file) {
        Path whole = file.toAbsolutePath().normalize();
        List<Path> now = new ArrayList<>(files());
        now.remove(whole);
        now.addFirst(whole);
        keep(now.subList(0, Math.min(MOST, now.size())));
    }

    /** Leaves this one out. The file itself stays. */
    public void remove(Path file) {
        List<Path> now = new ArrayList<>(files());
        if (now.remove(file.toAbsolutePath().normalize())) {
            keep(now);
        }
    }

    /** Empties the list. The files themselves stay. */
    public void clear() {
        keep(List.of());
    }

    private void keep(List<Path> now) {
        files = List.copyOf(now);
        if (list == null) {
            return;
        }
        try {
            Files.createDirectories(list.toAbsolutePath().getParent());
            Files.write(list, now.stream().map(Path::toString).toList(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            // it's only a list
        }
    }

    /** What to call it in a menu: its name, and its folder. */
    public static String label(Path file) {
        String home = System.getProperty("user.home", "");
        Path folder = file.getParent();
        String in = folder == null ? "" : folder.toString();
        if (!home.isEmpty() && folder != null && folder.startsWith(home)) {
            in = Path.of("~").resolve(Path.of(home).relativize(folder)).toString();
        }
        return file.getFileName() + "  (" + in + ")";
    }
}
