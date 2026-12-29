package com.dframework.office.verba;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.List;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Plain text, and saving files. */
class PlainTextTest {

    @TempDir
    Path folder;

    private static byte[] marked(Charset charset, String text) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        out.writeBytes(("\uFEFF" + text).getBytes(charset));
        return out.toByteArray();
    }

    private static void same(byte[] file, Charset charset, String text) throws DocException {
        Opened opened = DocFile.read(file, "x.txt");
        assertEquals(charset, opened.text().charset());
        assertEquals(text, opened.doc().text());
        assertArrayEquals(file, DocFile.write(opened.doc(), DocFile.Kind.TEXT, opened.text()));
    }

    @Test
    void theEncodingAndTheEndsOfLinesAreKept() throws DocException {
        String words = Samples.WORDS;
        for (String end : List.of("\n", "\r\n", "\r")) {
            String text = words + end + end + "last\tline" + end;
            String plain = words + "\n\nlast\tline\n";
            same(text.getBytes(StandardCharsets.UTF_8), StandardCharsets.UTF_8, plain);
            same(marked(StandardCharsets.UTF_8, text), StandardCharsets.UTF_8, plain);
            same(marked(StandardCharsets.UTF_16LE, text), StandardCharsets.UTF_16LE, plain);
            same(marked(StandardCharsets.UTF_16BE, text), StandardCharsets.UTF_16BE, plain);
        }
        same("Plain old text".getBytes(StandardCharsets.UTF_16LE), StandardCharsets.UTF_16LE, "Plain old text");
        same("Café – 100 €\r\n".getBytes(Charset.forName("windows-1252")), Charset.forName("windows-1252"), "Café – 100 €\n");
        same(new byte[] {'a', (byte) 0x81, 'b'}, StandardCharsets.ISO_8859_1, "a\u0081b");
        same(new byte[0], StandardCharsets.UTF_8, "");
    }

    @Test
    void linesThatEndDifferentlyStayThatWay() throws DocException {
        byte[] file = "a\r\nb\nc\rd".getBytes(StandardCharsets.UTF_8);
        same(file, StandardCharsets.UTF_8, "a\nb\nc\nd");
        Opened opened = DocFile.read(file, "x.txt");
        Doc typed = opened.doc().replace(0, 1, "A", CharFormat.PLAIN);
        assertEquals("A\r\nb\nc\rd", new String(DocFile.write(typed, DocFile.Kind.TEXT, opened.text()), StandardCharsets.UTF_8));
    }

    @Test
    void whatAnEncodingHasntGotIsSaid() throws DocException {
        TextForm western = DocFile.read("é".getBytes(StandardCharsets.ISO_8859_1), "x.txt").text();
        DocException refused = assertThrows(DocException.class, () -> DocFile.write(Doc.of("é Ω"), DocFile.Kind.TEXT, western));
        assertTrue(refused.getMessage().contains("Ω"), refused.getMessage());
        assertEquals("Ω", western.cannotKeep("é Ω"));
        assertEquals("é Ω", new String(DocFile.write(Doc.of("é Ω"), DocFile.Kind.TEXT, western.unicode()), StandardCharsets.UTF_8));
    }

    @Test
    void whatIsntTextIsRefused() {
        assertThrows(DocException.class, () -> DocFile.read(Samples.file("png", 5, 5), "x.txt"));
        assertThrows(DocException.class, () -> DocFile.read(new byte[DocFile.MOST_BYTES + 1], "x.txt"));
        assertThrows(DocException.class, () -> DocFile.read("\n".repeat(Doc.MOST_PARAGRAPHS).getBytes(StandardCharsets.UTF_8), "x.txt"));
    }

    /** A small one with no zeros in it looks like text, and could have been saved over. */
    @Test
    void aPdfIsRefusedWhateverItsNameIs() throws DocException {
        byte[] pdf = "%PDF-1.4\n1 0 obj\n<< /Type /Catalog >>\nendobj\n%%EOF\n".getBytes(StandardCharsets.US_ASCII);
        for (String name : new String[] {"x.pdf", "x.txt", "x.rtf"}) {
            assertTrue(assertThrows(DocException.class, () -> DocFile.read(pdf, name)).getMessage().contains("can't read PDFs yet"), name);
        }
        assertEquals("A %PDF- further on", DocFile.read("A %PDF- further on".getBytes(StandardCharsets.US_ASCII), "x.txt").doc().text());
        // What's saved can always be opened, so text that starts that way is only saved as rich text.
        Doc doc = Doc.of("%PDF- is how they start");
        assertThrows(DocException.class, () -> DocFile.write(doc, DocFile.Kind.TEXT, TextForm.USUAL));
        assertEquals(doc, DocFile.read(DocFile.write(doc, DocFile.Kind.RICH, TextForm.USUAL), "x.rtf").doc());
    }

    @Test
    void richTextIsKnownWhateverItsNameIs() throws DocException {
        assertEquals(DocFile.Kind.RICH, DocFile.read("{\\rtf1 x}".getBytes(StandardCharsets.US_ASCII), "x.txt").kind());
        assertThrows(DocException.class, () -> DocFile.read("just words".getBytes(StandardCharsets.US_ASCII), "x.rtf"));
    }

    @Test
    void whatPlainTextWouldLoseIsSaid() throws DocException {
        assertTrue(DocFile.loses(Doc.of("a\nb"), DocFile.Kind.TEXT).isEmpty());
        assertTrue(DocFile.loses(Samples.everything(), DocFile.Kind.RICH).isEmpty());
        String loses = DocFile.loses(Samples.everything(), DocFile.Kind.TEXT).orElseThrow();
        assertTrue(loses.contains("pictures") && loses.contains("lists"), loses);
        assertTrue(DocFile.loses(Doc.of("a").format(0, 1, each -> each.withBold(true)), DocFile.Kind.TEXT).isPresent());
        String text = new String(DocFile.write(Samples.everything(), DocFile.Kind.TEXT, TextForm.USUAL), StandardCharsets.UTF_8);
        assertTrue(text.contains("•\tbullet 0\n") && text.contains("4.\tnumber 0\n") && !text.contains("\uFFFC"), text);
    }

    @Test
    void savingPutsAWholeFileInTheOldOnesPlace() throws IOException {
        Path file = folder.resolve("letter.rtf");
        DocFile.save(Samples.everything(), file, TextForm.USUAL);
        assertEquals(Samples.everything(), DocFile.open(file).doc());
        byte[] old = Files.readAllBytes(file);
        assertThrows(IOException.class, () -> DocFile.save(file, out -> {
            out.write(new byte[100]);
            throw new IOException("the disk is full");
        }));
        assertArrayEquals(old, Files.readAllBytes(file), "the old one is still there, whole");
        try (var left = Files.list(folder)) {
            assertEquals(1, left.count(), "and nothing's left beside it");
        }
        assertThrows(NoSuchFileException.class, () -> DocFile.open(folder.resolve("gone.txt")));
        assertThrows(DocException.class, () -> DocFile.open(folder));
        assertThrows(DocException.class, () -> DocFile.save(Doc.empty(), folder, TextForm.USUAL));
    }

    @Test
    void aFileKeepsWhoMayReadItAndALinkStaysOne() throws IOException {
        Assumptions.assumeTrue(Files.getFileStore(folder).supportsFileAttributeView("posix"));
        Path file = Files.writeString(folder.resolve("a.txt"), "old");
        Files.setPosixFilePermissions(file, PosixFilePermissions.fromString("rw-r-----"));
        Path link = Files.createSymbolicLink(folder.resolve("link.txt"), file);
        DocFile.save(Doc.of("new"), link, TextForm.USUAL);
        assertTrue(Files.isSymbolicLink(link));
        assertEquals("new", Files.readString(file));
        assertEquals("rw-r-----", PosixFilePermissions.toString(Files.getPosixFilePermissions(file)));
        Path fresh = folder.resolve("b.txt");
        DocFile.save(Doc.of("x"), fresh, TextForm.USUAL);
        assertEquals(Files.getPosixFilePermissions(Files.createFile(folder.resolve("c.txt"))), Files.getPosixFilePermissions(fresh));
        assertFalse(Files.isExecutable(fresh));
    }
}
