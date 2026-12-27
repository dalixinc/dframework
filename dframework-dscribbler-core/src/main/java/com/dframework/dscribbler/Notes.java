package com.dframework.dscribbler;

import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.channels.OverlappingFileLockException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/**
 * Every note, kept as plain text files in one folder:
 *
 * <pre>
 * ~/.dframework/dscribbler/notebooks/
 *   20261227-101500-000/            a notebook
 *     name.txt                      its name
 *     20261227-101500-001/          a section
 *       name.txt
 *       20261227-101500-002.txt     a page: its title, an empty line, then its text
 * </pre>
 *
 * <p>Folders and files are named by when they were made, which is their order. A file is written beside the old one
 * and then takes its place, so a crash while saving leaves one or the other whole. One DScribbler at a time has the
 * notes open, held by a lock, so two can't overwrite each other's pages.
 */
public final class Notes implements AutoCloseable {

    /** The longest name or title kept. */
    public static final int MAX_NAME = 200;

    private static final String NAME_FILE = "name.txt";
    private static final String TEXT = ".txt";
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("uuuuMMdd-HHmmss-SSS", Locale.ROOT);

    private static Notes shared;

    private final Path root;
    private final FileChannel lock;
    private final List<Notebook> notebooks = new ArrayList<>();

    private Notes(Path root, FileChannel lock) {
        this.root = root;
        this.lock = lock;
    }

    /** Where DScribbler keeps its notes: {@code .dframework/dscribbler} in the user's home folder. */
    public static Path defaultFolder() {
        return Path.of(System.getProperty("user.home"), ".dframework", "dscribbler");
    }

    /** This user's notes, opened the first time they're asked for and shared by DScribbler's Cartridges. */
    public static synchronized Notes get() throws IOException {
        if (shared == null) {
            shared = open(defaultFolder());
        }
        return shared;
    }

    /**
     * Opens the notes in this folder. The first time, it makes one notebook with one section and one blank page.
     *
     * @throws IOException if they can't be read, or another DScribbler has them open; the message says which
     */
    public static Notes open(Path folder) throws IOException {
        Files.createDirectories(folder);
        FileChannel lock = FileChannel.open(folder.resolve("in-use.lock"), StandardOpenOption.CREATE,
                StandardOpenOption.WRITE);
        try {
            boolean ours;
            try {
                ours = lock.tryLock() != null;
            } catch (OverlappingFileLockException e) {
                ours = false;
            }
            if (!ours) {
                throw new IOException("DScribbler is already open. Close the other window first.");
            }
            Path root = folder.resolve("notebooks");
            boolean first = !Files.exists(root);
            Files.createDirectories(root);
            Notes notes = new Notes(root, lock);
            if (first) {
                notes.addPage(notes.addSection(notes.addNotebook("My notebook"), "Notes"));
            } else {
                notes.load();
            }
            return notes;
        } catch (IOException | RuntimeException e) {
            lock.close();
            throw e;
        }
    }

    private void load() throws IOException {
        for (Path folder : children(root)) {
            if (!Files.isRegularFile(folder.resolve(NAME_FILE))) {
                continue;   // not one of ours
            }
            Notebook notebook = new Notebook(folder, cleanName(read(folder.resolve(NAME_FILE)), "Notebook"));
            notebooks.add(notebook);
            for (Path inner : children(folder)) {
                if (!Files.isRegularFile(inner.resolve(NAME_FILE))) {
                    continue;
                }
                Section section = new Section(notebook, inner, cleanName(read(inner.resolve(NAME_FILE)), "Section"));
                notebook.sections.add(section);
                for (Path file : children(inner)) {
                    String name = file.getFileName().toString();
                    if (name.endsWith(TEXT) && !name.equals(NAME_FILE) && Files.isRegularFile(file)) {
                        section.pages.add(readPage(section, file));
                    }
                }
            }
        }
    }

    private static Page readPage(Section section, Path file) throws IOException {
        String text = read(file);
        int end = text.indexOf('\n');
        String title = end < 0 ? text : text.substring(0, end);
        String body = end < 0 ? "" : text.substring(end + 1);
        return new Page(section, file, cleanTitle(title), body.startsWith("\n") ? body.substring(1) : body);
    }

    private static List<Path> children(Path folder) throws IOException {
        try (Stream<Path> list = Files.list(folder)) {
            return list.sorted().toList();
        }
    }

    private static String read(Path file) throws IOException {
        return new String(Files.readAllBytes(file), StandardCharsets.UTF_8).replace("\r\n", "\n");
    }

    private static void write(Path file, String text) throws IOException {
        Path fresh = file.resolveSibling(file.getFileName() + ".new");
        Files.writeString(fresh, text, StandardCharsets.UTF_8);
        try {
            Files.move(fresh, file, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException e) {
            Files.move(fresh, file, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    /** A free name in this folder, later than every name already there, so a new item is always last. */
    private static Path fresh(Path folder, String ending) throws IOException {
        String latest = children(folder).stream().map(p -> p.getFileName().toString())
                .filter(n -> n.matches("\\d{8}-\\d{6}-\\d{3}.*")).map(n -> n.substring(0, 19))
                .reduce("", (a, b) -> a.compareTo(b) > 0 ? a : b);
        LocalDateTime now = LocalDateTime.now();
        String stamp = STAMP.format(now);
        if (stamp.compareTo(latest) <= 0) {
            stamp = STAMP.format(LocalDateTime.parse(latest, STAMP).plusNanos(1_000_000));
        }
        return folder.resolve(stamp + ending);
    }

    /** One line, trimmed and not too long. */
    static String cleanTitle(String text) {
        String line = text.replaceAll("\\R", " ").strip();
        return line.length() <= MAX_NAME ? line : line.substring(0, MAX_NAME);
    }

    private static String cleanName(String text, String instead) {
        String name = cleanTitle(text);
        return name.isEmpty() ? instead : name;
    }

    public List<Notebook> notebooks() {
        return List.copyOf(notebooks);
    }

    /** The folder the notebooks are in. */
    public Path folder() {
        return root;
    }

    public Notebook addNotebook(String name) throws IOException {
        Path folder = Files.createDirectory(fresh(root, ""));
        Notebook notebook = new Notebook(folder, cleanName(name, "Notebook"));
        write(folder.resolve(NAME_FILE), notebook.name() + "\n");
        notebooks.add(notebook);
        return notebook;
    }

    public Section addSection(Notebook notebook, String name) throws IOException {
        Path folder = Files.createDirectory(fresh(notebook.path(), ""));
        Section section = new Section(notebook, folder, cleanName(name, "Section"));
        write(folder.resolve(NAME_FILE), section.name() + "\n");
        notebook.sections.add(section);
        return section;
    }

    /** Adds a blank page. */
    public Page addPage(Section section) throws IOException {
        Page page = new Page(section, fresh(section.path(), TEXT), "", "");
        write(page.path(), "\n\n");
        section.pages.add(page);
        return page;
    }

    /** Renames a notebook, a section or a page; a notebook or section given an empty name keeps its old one. */
    public void rename(Entry entry, String name) throws IOException {
        if (entry instanceof Page page) {
            save(page, name, page.body());
            return;
        }
        String clean = cleanName(name, entry.name());
        write(entry.path().resolve(NAME_FILE), clean + "\n");
        entry.setName(clean);
    }

    /** Writes a page. */
    public void save(Page page, String title, String body) throws IOException {
        String clean = cleanTitle(title);
        String text = body.replace("\r\n", "\n");
        write(page.path(), clean + "\n\n" + text);
        page.setName(clean);
        page.setBody(text);
    }

    /**
     * Deletes a notebook, a section or a page, with everything DScribbler put in it. Any other file someone kept in
     * its folder is left alone.
     */
    public void delete(Entry entry) throws IOException {
        switch (entry) {
            case Page page -> {
                Files.deleteIfExists(page.path());
                page.section().pages.remove(page);
            }
            case Section section -> {
                for (Page page : List.copyOf(section.pages)) {
                    delete(page);
                }
                deleteFolder(section.path());
                section.notebook().sections.remove(section);
            }
            case Notebook notebook -> {
                for (Section section : List.copyOf(notebook.sections)) {
                    delete(section);
                }
                deleteFolder(notebook.path());
                notebooks.remove(notebook);
            }
        }
    }

    private static void deleteFolder(Path folder) throws IOException {
        Files.deleteIfExists(folder.resolve(NAME_FILE));
        if (children(folder).isEmpty()) {
            Files.delete(folder);
        }
    }

    /** The pages whose title or text has every one of these words, or parts of words, in any case. */
    public List<Hit> search(String query) {
        List<String> words = Stream.of(query.strip().toLowerCase(Locale.ROOT).split("\\s+"))
                .filter(w -> !w.isEmpty()).toList();
        List<Hit> hits = new ArrayList<>();
        if (words.isEmpty()) {
            return hits;
        }
        for (Notebook notebook : notebooks) {
            for (Section section : notebook.sections) {
                for (Page page : section.pages) {
                    String all = (page.name() + "\n" + page.body()).toLowerCase(Locale.ROOT);
                    if (words.stream().allMatch(all::contains)) {
                        hits.add(new Hit(page, notebook.name() + " \u203a " + section.name(),
                                extract(page.body(), words)));
                    }
                }
            }
        }
        return hits;
    }

    private static String extract(String body, List<String> words) {
        String flat = body.replaceAll("\\s+", " ").strip();
        String lower = flat.toLowerCase(Locale.ROOT);
        int at = words.stream().mapToInt(lower::indexOf).filter(i -> i >= 0).min().orElse(0);
        int start = Math.min(Math.max(0, at - 20), flat.length());
        int end = Math.min(flat.length(), start + 80);
        return (start > 0 ? "\u2026" : "") + flat.substring(start, end) + (end < flat.length() ? "\u2026" : "");
    }

    /** Lets another DScribbler open the notes. */
    @Override
    public void close() throws IOException {
        lock.close();
    }
}
