package com.dframework.office.verba;

import java.io.ByteArrayOutputStream;
import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.ByteBuffer;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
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

    /**
     * The largest file, to open or to save. Pictures take twice their size in rich text, so it has room for about 120 MB of
     * them: some thirty photos as a phone takes them.
     */
    public static final int MOST_BYTES = 256 << 20;
    /** What a picture takes in rich text for each of its bytes: two digits, and the ends of the lines. */
    private static final double IN_RICH_TEXT = 2 + 1 / 64.0;
    /** How every PDF starts. */
    private static final String PDF = "%PDF-";
    /** Left for the words, when it's asked whether another picture has room. */
    private static final int FOR_WORDS = 8 << 20;

    private DocFile() {
    }

    /** The name that a file of this kind is given, if someone wrote only part of it: letter becomes letter.rtf. */
    public static String named(String name, Kind kind) {
        String low = name.toLowerCase(Locale.ROOT);
        boolean whole = low.endsWith(Kind.RICH.ending) || low.endsWith(Kind.TEXT.ending) || kind == Kind.TEXT && low.matches(".+\\.[a-z0-9]{1,8}");
        return whole ? name : name + kind.ending;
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
        } catch (OutOfMemoryError e) {   // what was read is let go of, so the open work can go on
            throw new DocException("There isn't enough memory to open " + file.getFileName() + ".");
        }
    }

    /** A document from a file's contents, such as a browser sends. */
    public static Opened read(byte[] file, String name) throws DocException {
        if (file.length > MOST_BYTES) {
            throw new DocException("That file is too large. The most is " + megabytes() + ".");
        }
        if (startsAsPdf(file)) {
            throw new DocException("That's a PDF, and DVerba can't read PDFs yet.");
        }
        if (Kind.of(name) == Kind.RICH || RtfReader.looksLike(file)) {
            return RtfReader.read(file);
        }
        TextForm.Read read = TextForm.read(file);
        fits(read.text().length(), 1 + read.text().chars().filter(c -> c == '\n').count());
        return new Opened(Doc.of(read.text()), Kind.TEXT, read.form(), List.of());
    }

    /** A small one can have nothing in it that text can't, and mustn't be opened as text and saved over. */
    private static boolean startsAsPdf(byte[] file) {
        return new String(file, 0, Math.min(file.length, PDF.length()), StandardCharsets.ISO_8859_1).equals(PDF);
    }

    private static String megabytes() {
        return (MOST_BYTES >> 20) + " MB";
    }

    static void fits(long characters, long paragraphs) throws DocException {
        if (characters > Doc.MOST_TEXT || paragraphs > Doc.MOST_PARAGRAPHS) {
            throw new DocException("That document is too long. The most is " + Doc.MOST_TEXT / 1_000_000 + " million characters, in "
                    + Doc.MOST_PARAGRAPHS / 1000 + " thousand paragraphs.");
        }
    }

    /** Says so if a document is more than a file can have, so that nothing is put in one that it couldn't be saved with. */
    public static void check(Doc doc) throws DocException {
        fits(doc.length(), doc.paragraphs().size());
        double pictures = 0;
        for (Paragraph each : doc.paragraphs()) {
            for (Run run : each.runs()) {
                pictures += run instanceof Run.Picture picture ? picture.data().shared().length * IN_RICH_TEXT : 0;
            }
        }
        if (pictures > MOST_BYTES - FOR_WORDS) {
            throw new DocException("There isn't room for that. The pictures would make the file larger than " + megabytes()
                    + ", which is the most DVerba can open, and they take twice their size in rich text. Make some of them smaller first, or take some out.");
        }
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
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            write(doc, kind, form, out);
        } catch (DocException e) {
            throw e;
        } catch (IOException e) {
            throw new UncheckedIOException(e);   // memory never fails to be written to
        }
        return out.toByteArray();
    }

    /** Writes a file that can be opened again, or says why it can't be one. */
    private static void write(Doc doc, Kind kind, TextForm form, OutputStream to) throws IOException {
        OutputStream out = new Limited(to);
        if (kind == Kind.RICH) {
            fits(doc.length(), doc.paragraphs().size());
            RtfWriter.write(RtfWriter.numbered(doc), out);
        } else {
            String text = plain(doc);
            fits(text.length(), 1 + text.chars().filter(c -> c == '\n').count());
            byte[] file = form.write(text);
            if (startsAsPdf(file)) {   // it couldn't be opened again
                throw new DocException("A plain text file that starts with " + PDF + " would be taken for a PDF. Save it as rich text, or change how it starts.");
            }
            out.write(file);
        }
        out.flush();
    }

    /** Stops at the largest file there can be. */
    private static final class Limited extends FilterOutputStream {
        private long left = MOST_BYTES;

        Limited(OutputStream out) {
            super(out);
        }

        private void room(int more) throws DocException {
            left -= more;
            if (left < 0) {
                throw new DocException("This document is too large to save. The file would be larger than " + megabytes()
                        + ", which is the most DVerba can open. Nothing has been changed. Pictures take twice their size in rich text, so make some of them"
                        + " smaller, or take some out. A PDF can still be saved, but it can't be changed later.");
            }
        }

        @Override
        public void write(int one) throws IOException {
            room(1);
            out.write(one);
        }

        @Override
        public void write(byte[] some, int from, int length) throws IOException {
            room(length);
            out.write(some, from, length);
        }
    }

    /** Writes rich text, for a recovery copy. */
    static void rich(Doc doc, OutputStream out) throws IOException {
        write(doc, Kind.RICH, TextForm.USUAL, out);
    }

    private static String plain(Doc doc) {
        List<String> marks = doc.marks();
        StringBuilder text = new StringBuilder(doc.length());
        for (int i = 0; i < doc.paragraphs().size(); i++) {
            text.append(i == 0 ? "" : "\n").append(marks.get(i).isEmpty() ? "" : marks.get(i) + "\t")
                    .append(doc.paragraphs().get(i).text().replace(String.valueOf(Run.PICTURE), ""));
        }
        // A line within a paragraph is only possible with formatting, and here it's a line like any other.
        return doc.plain() ? text.toString() : text.toString().replace(Run.LINE, '\n');
    }

    /** Saves it, or says why it can't be, with the old file as it was. */
    public static void save(Doc doc, Path file, TextForm form) throws IOException {
        save(file, out -> write(doc, Kind.of(file.getFileName().toString()), form, out));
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
