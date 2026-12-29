package com.dframework.office.verba;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.nio.file.attribute.PosixFilePermission;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/** Opens and saves documents. Files are untrusted: one that's damaged, too large or not what it says is refused. */
public final class DocFile {

    /** A kind of file. */
    public enum Kind {
        TEXT("Plain Text", ".txt"), RICH("Rich Text", ".rtf");

        private final String label;
        private final String ending;

        Kind(String label, String ending) {
            this.label = label;
            this.ending = ending;
        }

        public String label() {
            return label;
        }

        public String ending() {
            return ending;
        }

        /** The kind that a file's name says. Any name that isn't rich text's is plain text. */
        public static Kind of(String name) {
            return name.toLowerCase(Locale.ROOT).endsWith(RICH.ending) ? RICH : TEXT;
        }
    }

    /** The largest file. Pictures take twice their size in rich text. */
    public static final int MOST_BYTES = 64 << 20;

    private DocFile() {
    }

    public static Opened open(Path file) throws IOException {
        if (!Files.exists(file)) {
            throw new NoSuchFileException(file.toString(), null, "It isn't there any more.");
        }
        if (!Files.isRegularFile(file)) {
            throw new DocException(file.getFileName() + " isn't a file.");
        }
        try (InputStream in = Files.newInputStream(file)) {
            // Never more than the most, even if it's growing.
            return read(in.readNBytes(MOST_BYTES + 1), file.getFileName().toString());
        }
    }

    /** A document from a file's contents, such as a browser sends. */
    public static Opened read(byte[] file, String name) throws DocException {
        if (file.length > MOST_BYTES) {
            throw new DocException("That file is too large. The most is " + (MOST_BYTES >> 20) + " MB.");
        }
        if (Kind.of(name) == Kind.RICH || RtfReader.looksLike(file)) {
            return RtfReader.read(file);
        }
        TextForm.Read read = TextForm.read(file);
        if (read.text().length() > Doc.MOST_TEXT || read.text().chars().filter(c -> c == '\n').count() >= Doc.MOST_PARAGRAPHS) {
            throw new DocException("That document is too long. The most is " + Doc.MOST_TEXT / 1_000_000 + " million characters, in "
                    + Doc.MOST_PARAGRAPHS / 1000 + " thousand paragraphs.");
        }
        return new Opened(Doc.of(read.text()), Kind.TEXT, read.form(), List.of());
    }

    /**
     * What saving as this kind would lose, to ask about first, or nothing.
     */
    public static Optional<String> loses(Doc doc, Kind kind) {
        if (kind == Kind.RICH || doc.plain()) {
            return Optional.empty();
        }
        boolean pictures = doc.paragraphs().stream().flatMap(each -> each.runs().stream()).anyMatch(Run.Picture.class::isInstance);
        boolean lists = doc.paragraphs().stream().anyMatch(each -> each.format().list() != null);
        return Optional.of("A plain text file has only the words. The formatting" + (pictures ? ", the pictures" : "")
                + (lists ? ", the lists (their marks stay, as text)" : "") + " and the page size won't be in it.");
    }

    /** A file's contents. */
    public static byte[] write(Doc doc, Kind kind, TextForm form) throws DocException {
        if (kind == Kind.RICH) {
            return RtfWriter.write(RtfWriter.numbered(doc));
        }
        List<String> marks = doc.marks();
        StringBuilder text = new StringBuilder(doc.length());
        for (int i = 0; i < doc.paragraphs().size(); i++) {
            text.append(i == 0 ? "" : "\n").append(marks.get(i).isEmpty() ? "" : marks.get(i) + "\t")
                    .append(doc.paragraphs().get(i).text().replace(String.valueOf(Run.PICTURE), ""));
        }
        // A line within a paragraph is only possible with formatting, and here it's a line like any other.
        return form.write(doc.plain() ? text.toString() : text.toString().replace(Run.LINE, '\n'));
    }

    public static void save(Doc doc, Path file, TextForm form) throws IOException {
        byte[] contents = write(doc, Kind.of(file.getFileName().toString()), form);
        save(file, out -> out.write(contents));
    }

    /** What writes a file's contents. */
    public interface Contents {
        void to(OutputStream out) throws IOException;
    }

    /**
     * Writes beside the old file, and then puts it in the old one's place, so a crash leaves one or the other whole. A link
     * to a file still is one, and the file keeps who may read it.
     */
    public static void save(Path file, Contents contents) throws IOException {
        Path real = Files.exists(file) ? file.toRealPath() : file.toAbsolutePath();
        if (Files.isDirectory(real)) {
            throw new DocException(real.getFileName() + " is a folder. Choose another name.");
        }
        if (Files.exists(real) && !Files.isWritable(real)) {
            throw new DocException(real.getFileName() + " can't be changed. Save it under another name.");
        }
        Path beside = Files.createTempFile(real.getParent(), ".dverba", ".saving");
        try {
            try (OutputStream out = Files.newOutputStream(beside)) {
                contents.to(out);
            }
            try (FileChannel written = FileChannel.open(beside, StandardOpenOption.WRITE)) {
                written.force(true);
            }
            if (Files.getFileStore(real.getParent()).supportsFileAttributeView("posix")) {
                Set<PosixFilePermission> may = Files.exists(real) ? Files.getPosixFilePermissions(real) : usual(real.getParent());
                Files.setPosixFilePermissions(beside, may);
            }
            try {
                Files.move(beside, real, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(beside, real, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            Files.deleteIfExists(beside);
        }
    }

    /** What this system gives a new file. A temporary one is given less. */
    private static Set<PosixFilePermission> usual(Path folder) throws IOException {
        Path trial = folder.resolve(".dverba" + System.nanoTime() + ".trial");
        try (FileChannel made = FileChannel.open(trial, StandardOpenOption.CREATE_NEW, StandardOpenOption.WRITE)) {
            made.write(ByteBuffer.allocate(0));
            return Files.getPosixFilePermissions(trial);
        } finally {
            Files.deleteIfExists(trial);
        }
    }
}
