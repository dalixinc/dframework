package com.dframework.office.verba;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dframework.office.verba.ParaFormat.Count;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import org.junit.jupiter.api.Test;

/** Rich text: our own files, others' files, and files that mean harm. */
class RichTextTest {

    private static Opened read(String rtf) throws DocException {
        return RtfReader.read(rtf.getBytes(StandardCharsets.ISO_8859_1));
    }

    private static String text(String body) throws DocException {
        return read("{\\rtf1\\ansi " + body + "}").doc().text();
    }

    private static byte[] write(Doc doc) throws DocException {
        return DocFile.write(doc, DocFile.Kind.RICH, TextForm.USUAL);
    }

    @Test
    void everythingComesBackAsItWas() throws DocException {
        Doc doc = Samples.everything();
        byte[] file = write(doc);
        Opened back = RtfReader.read(file);
        assertEquals(List.of(), back.lost());
        for (int i = 0; i < doc.paragraphs().size(); i++) {
            assertEquals(doc.paragraphs().get(i), back.doc().paragraphs().get(i));
        }
        assertEquals(doc, back.doc());
        assertEquals(new String(file, StandardCharsets.US_ASCII), new String(write(back.doc()), StandardCharsets.US_ASCII), "saving it again changes nothing");
    }

    @Test
    void aFileIsOnlyAscii() throws DocException {
        for (byte each : write(Samples.everything())) {
            assertTrue(each == '\n' || each >= ' ' && each < 0x7F);
        }
    }

    @Test
    void listsAreNumberedAsTheyComeAndStayApart() throws DocException {
        Doc doc = Doc.of("a\nb\n\nc\nd").listed(0, 3, ParaFormat.Mark.NUMBER).listed(5, 8, ParaFormat.Mark.NUMBER);
        assertEquals(List.of("1.", "2.", "", "1.", "2."), doc.marks());
        assertEquals(doc.marks(), RtfReader.read(write(doc)).doc().marks());
    }

    @Test
    void otherCodePages() throws DocException {
        assertEquals("Привет", text("{\\fonttbl{\\f0\\fcharset204 Arial;}{\\f1\\fcharset161 Arial;}}\\f0 \\'cf\\'f0\\'e8\\'e2\\'e5\\'f2"));
        assertEquals("αβ", text("{\\fonttbl{\\f1\\fcharset161 Arial;}}{\\f1 \\'e1\\'e2}"));
        String japanese = HexFormat.of().withPrefix("\\'").formatHex("日本語".getBytes(Charset.forName("windows-31j")));
        assertEquals("日本語", text("{\\fonttbl{\\f1\\fcharset128 MS Mincho;}}{\\f1 " + japanese + "}"));
        assertEquals("Привет", text("\\ansicpg1251 \\'cf\\'f0\\'e8\\'e2\\'e5\\'f2"));
    }

    @Test
    void unicodeSkipsWhatItStandsInFor() throws DocException {
        assertEquals("aΩb", text("a\\u937?b"));
        assertEquals("aΩb", text("a\\uc2\\u937\\'3f?b"));
        assertEquals("aΩb", text("a\\uc0\\u937 b"));
        assertEquals("x\uD83D\uDE00y", text("x\\u-10179?\\u-8704?y"));
        assertEquals("aΩb", text("{\\upr{a?}{\\*\\ud{a\\u937 ?}}}b"));
    }

    @Test
    void whatWordWritesIsRead() throws DocException {
        // As Word sets it out: a heading by style, smart tags it alone knows, a list, and a picture twice for older programs.
        String png = HexFormat.of().formatHex(Samples.file("png", 40, 20));
        Opened word = read("""
                {\\rtf1\\adeflang1025\\ansi\\ansicpg1252\\uc1\\adeff0\\deff0{\\fonttbl{\\f0\\fbidi \\froman\\fcharset0\\fprq2{\\*\\panose 02020603050405020304}Times New Roman;}\
                {\\f3\\fbidi \\froman\\fcharset2\\fprq2{\\*\\panose 05050102010706020507}Symbol;}{\\f31506\\fbidi \\fswiss\\fcharset0\\fprq2 Calibri{\\*\\falt Arial};}}\
                {\\colortbl;\\red0\\green0\\blue0;\\red46\\green116\\blue181;\\red255\\green255\\blue0;}{\\*\\defchp \\f31506\\fs22 }\
                {\\stylesheet{\\ql \\li0\\ri0\\sa160\\sl259\\slmult1\\f31506\\fs22 \\snext0 \\sqformat Normal;}{\\s1\\ql\\sb240\\keepn\\f31506\\fs32\\cf2 \\sbasedon0 \\snext0 \\sqformat heading 1;}\
                {\\*\\cs10 \\additive Default Paragraph Font;}}\
                {\\*\\listtable{\\list\\listtemplateid1\\listhybrid{\\listlevel\\levelnfc23\\levelnfcn23\\levelstartat1{\\leveltext\\leveltemplateid67698689\\'01\\u-3913 ?;}{\\levelnumbers;}\\f3\\fi-360\\li720\\lin720 }{\\listname ;}\\listid77}\
                {\\list\\listtemplateid2{\\listlevel\\levelnfc0\\levelnfcn0\\levelstartat1{\\leveltext\\'02\\'00.;}{\\levelnumbers\\'01;}\\fi-360\\li720 }{\\listname ;}\\listid78}}\
                {\\*\\listoverridetable{\\listoverride\\listid77\\listoverridecount0\\ls1}{\\listoverride\\listid78\\listoverridecount0\\ls2}}\
                {\\*\\rsidtbl \\rsid1}{\\info{\\title Secret title}{\\author Someone}}\\paperw11906\\paperh16838\\margl1440\\margr1440\\margt1440\\margb1440\
                \\pard\\plain \\s1\\sb240\\f31506\\fs32\\cf2 {\\rtlch\\fcs1 \\af0 \\ltrch\\fcs0 \\insrsid1 Title\\par }\
                \\pard\\plain \\ql\\sa160\\sl259\\slmult1\\f31506\\fs22 {plain }{\\b bold}{\\highlight3 yellow}\\par \
                {\\listtext\\pard\\plain\\f3\\fs22 \\'b7\\tab}\\pard\\plain \\ql\\fi-360\\li720\\ls1\\f31506\\fs22 {one\\par }\
                {\\listtext\\pard\\plain 1.\\tab}\\pard\\plain \\ql\\fi-360\\li720\\ls2\\f31506\\fs22 {two\\par }\
                \\pard\\plain \\f31506\\fs22 {\\*\\shppict{\\pict{\\*\\picprop\\shplid1025{\\sp{\\sn shapeType}{\\sv 75}}}\\picscalex50\\picscaley50\\piccropl0\\picw40\\pich20\\picwgoal1200\\pichgoal600\\pngblip\\bliptag1{\\*\\blipuid 00ff}
                """.strip() + png + "}}{\\nonshppict{\\pict\\wmetafile8 0102}}\\par {\\*\\themedata 504b0304}{\\*\\datastore 0105}}");
        Doc doc = word.doc();
        assertEquals(List.of(), word.lost());
        assertEquals("Title\nplain boldyellow\none\ntwo\n\uFFFC", doc.text());
        assertEquals(Style.HEADING_1, doc.paragraphs().getFirst().style());
        assertEquals(CharFormat.PLAIN, doc.paragraphs().getFirst().runs().getFirst().format(), "it's how the heading looks here");
        assertEquals(0x2E74B5, doc.styles().look(Style.HEADING_1).colour());
        assertEquals("Calibri", doc.styles().look(Style.NORMAL).font());
        assertEquals(0xFFFF00, doc.paragraphs().get(1).runs().getLast().format().highlight());
        assertEquals(List.of("", "", "•", "1.", ""), doc.marks());
        Run.Picture picture = (Run.Picture) doc.paragraphs().getLast().runs().getFirst();
        assertEquals(30, picture.width());
        assertEquals(15, picture.height());
        assertEquals(595.3, doc.page().width());
    }

    /** LibreOffice 26.8 made it, from a web page. */
    @Test
    void whatLibreOfficeWritesIsRead() throws IOException {
        Opened opened;
        try (InputStream in = RichTextTest.class.getResourceAsStream("libreoffice-web-page.rtf")) {
            opened = DocFile.read(in.readAllBytes(), "page.rtf");
        }
        Doc doc = opened.doc();
        assertEquals("Kop één\nText with bold, it, sup and link, Ελλ Рус.\none\ntwo\ndeep\nfirst\nsecond\na\tb\t\nend", doc.text());
        assertEquals(List.of(Lost.TABLES, Lost.EFFECTS), opened.lost().stream().sorted().toList());
        assertEquals(List.of("", "", "•", "•", "◦", "1.", "2.", "", ""), doc.marks());
        assertEquals(Style.HEADING_1, doc.paragraphs().getFirst().style());
        List<Run> runs = doc.paragraphs().get(1).runs();
        assertEquals(new Run.Text("bold", CharFormat.PLAIN.withBold(true)), runs.get(1));
        assertEquals(new Run.Text("it", CharFormat.PLAIN.withItalic(true)), runs.get(3));
        assertEquals("https://example.com/x", runs.stream().map(run -> run.format().link()).filter(Objects::nonNull).findFirst().orElseThrow());
        assertEquals(ParaFormat.Align.JUSTIFIED, doc.paragraphs().getLast().format().align());
        assertEquals(doc, RtfReader.read(write(doc)).doc());
    }

    /** The one for trying in Microsoft Word is what DVerba writes now. */
    @Test
    void theSampleForWordIsUpToDate() throws IOException {
        Doc now = Samples.forWord();
        Path made = Files.createDirectories(Path.of("build")).resolve("dverba-sample.rtf");
        DocFile.save(now, made, TextForm.USUAL);
        Path kept = Path.of("..", "docs", "office", "dverba-sample.rtf");
        Opened opened = DocFile.open(kept);
        assertEquals(List.of(), opened.lost());
        // A picture's file can differ from one system to another, though it looks the same.
        assertEquals(samePictures(now), samePictures(opened.doc()), "Copy " + made + " over " + kept);
    }

    private static Doc samePictures(Doc doc) {
        PictureData any = Samples.picture("png");
        return new Doc(doc.page(), doc.styles(), doc.paragraphs().stream().map(each -> each.withRuns(each.runs().stream()
                .map(run -> run instanceof Run.Picture picture ? new Run.Picture(any, picture.width(), picture.height(), picture.format()) : run).toList())).toList());
    }

    @Test
    void oldListsAreRead() throws DocException {
        Doc doc = read("{\\rtf1 \\pard{\\pntext a)\\tab}{\\*\\pn\\pnlvlbody\\pnlcltr\\pnstart1{\\pntxta )}}\\fi-360\\li720 one\\par{\\pntext b)\\tab}two\\par\\pard end\\par}").doc();
        assertEquals("one\ntwo\nend", doc.text());
        assertEquals(List.of("a)", "b)", ""), doc.marks());
        assertEquals(Count.LOWER_LETTER, doc.paragraphs().getFirst().format().list().mark().count());
    }

    @Test
    void whatCantBeKeptIsSaid() throws DocException {
        assertEquals(List.of(Lost.TABLES), read("{\\rtf1 \\trowd\\cellx100 a\\cell b\\cell\\row}").lost());
        assertEquals("a\tb\t", text("\\trowd\\cellx100 a\\cell b\\cell\\row"));
        assertEquals(List.of(Lost.HEADERS), read("{\\rtf1{\\header Page}{\\footer }x}").lost());
        assertEquals(List.of(), read("{\\rtf1{\\header \\par}x}").lost(), "there was nothing in it");
        assertEquals(List.of(Lost.NOTES), read("{\\rtf1 x{\\footnote note}}").lost());
        assertEquals(List.of(Lost.COMMENTS), read("{\\rtf1 x{\\*\\atnid A}{\\*\\annotation hmm}}").lost());
        assertEquals(List.of(Lost.FIELDS), read("{\\rtf1{\\field{\\*\\fldinst PAGE}{\\fldrslt 7}}}").lost());
        assertEquals("7", text("{\\field{\\*\\fldinst PAGE}{\\fldrslt 7}}"));
        assertEquals(List.of(Lost.EFFECTS), read("{\\rtf1 x{\\super 2}}").lost());
        assertEquals(List.of(Lost.HIDDEN), read("{\\rtf1 x{\\v secret}}").lost());
        assertEquals(List.of(Lost.CHANGES), read("{\\rtf1 x{\\deleted old}{\\revised new}}").lost());
        assertEquals("xnew", text("x{\\deleted old}{\\revised new}"));
        assertEquals(List.of(Lost.PICTURES), read("{\\rtf1 x{\\pict\\wmetafile8 010203}}").lost());
        assertEquals(List.of(Lost.TABS), read("{\\rtf1 \\tx500 x}").lost());
        assertEquals(List.of(), read("{\\rtf1{\\*\\listtable{\\list{\\listlevel\\levelnfc23{\\leveltext\\'01\\'95;}}\\listid5}}{\\*\\listoverridetable{\\listoverride\\listid5\\ls1}}"
                + "\\pard\\ls1\\tx709\\fi-283\\li709 x\\par}").lost(), "it's only how the list is set out");
        assertTrue(Lost.message(List.of(Lost.TABLES)).contains("tables"));
        assertEquals("", Lost.message(List.of()));
    }

    @Test
    void theLastParagraphNeedntSayItEnds() throws DocException {
        assertEquals(ParaFormat.Align.CENTRE, read("{\\rtf1 one\\par\\qc two}").doc().paragraphs().getLast().format().align());
        assertEquals("one\ntwo", text("one\\par\\qc two"));
        assertEquals("one", text("one\\par"));
    }

    @Test
    void embeddedObjectsAreNeverKept() throws DocException {
        Opened opened = read("{\\rtf1 a{\\object\\objemb{\\*\\objclass Package}{\\*\\objdata 4d5a9000}{\\result b}}c}");
        assertEquals("abc", opened.doc().text());
        assertEquals(List.of(Lost.OBJECTS), opened.lost());
        assertFalse(new String(write(opened.doc()), StandardCharsets.US_ASCII).contains("4d5a"));
    }

    @Test
    void onlyOrdinaryLinksAreKept() throws DocException {
        for (String bad : List.of("javascript:alert(1)", "file:///etc/passwd", "\\\\\\\\server\\\\share", "ms-word:ofe|u|x", "https:", "http://a b", "data:text/html,x")) {
            Opened opened = read("{\\rtf1{\\field{\\*\\fldinst HYPERLINK \"" + bad + "\"}{\\fldrslt here}}}");
            assertEquals("here", opened.doc().text());
            assertNull(opened.doc().paragraphs().getFirst().runs().getFirst().format().link(), bad);
            assertEquals(List.of(Lost.LINKS), opened.lost(), bad);
        }
        Opened inside = read("{\\rtf1{\\field{\\*\\fldinst HYPERLINK \\\\l \"place\"}{\\fldrslt here}}}");
        assertEquals(List.of(Lost.LINKS), inside.lost());
        assertEquals("https://example.com/x", read("{\\rtf1{\\field{\\*\\fldinst{HYPERLINK https://example.com/x }}{\\fldrslt here}}}").doc().paragraphs().getFirst()
                .runs().getFirst().format().link());
    }

    @Test
    void damagedFilesAreRefused() {
        for (String bad : List.of("{\\rtf1 never ends", "{\\rtf1 x\\", "{\\rtf1{\\pict\\pngblip\\bin99999999 x}}", "{\\rtf1{\\pict\\bin-5 x}}", "hello", "")) {
            assertThrows(DocException.class, () -> read(bad), bad);
        }
        assertThrows(DocException.class, () -> read("{\\rtf1" + "{".repeat(100_000)));
    }

    @Test
    void aBadPictureDoesntLoseTheRest() throws DocException {
        Opened opened = read("{\\rtf1 before {\\pict\\pngblip 89504e470d0a1a0a00}after}");
        assertEquals("before after", opened.doc().text());
        assertEquals(List.of(Lost.PICTURES), opened.lost());
    }

    @Test
    void aFewNumbersCantAskForMuch() throws DocException {
        Doc doc = read("{\\rtf1\\paperw999999999\\paperh-5\\margl99999999 \\li2147483647\\fi-2147483647\\fs2147483647\\sl-2147483648\\sb99999999 x\\par}").doc();
        assertTrue(doc.page().textWidth() > 0 && doc.page().textHeight() > 0);
        assertEquals("x", doc.text());
        assertEquals(doc, RtfReader.read(write(doc)).doc());
    }

    /** Whatever's done to a file, it's opened or refused in words, and quickly. */
    @Test
    void anythingElseIsRefusedNotBrokenBy() throws DocException {
        byte[] good = write(Samples.everything());
        Random random = new Random(7);
        assertTimeoutPreemptively(Duration.ofSeconds(60), () -> {
            for (int i = 0; i < 1500; i++) {
                byte[] bad = good.clone();
                for (int j = 0; j <= random.nextInt(12); j++) {
                    int at = random.nextInt(6, bad.length);
                    bad[at] = random.nextBoolean() ? (byte) random.nextInt(256) : (byte) "{}\\0123456789;'*".charAt(random.nextInt(16));
                }
                try {
                    Doc doc = RtfReader.read(bad).doc();
                    if (i % 10 == 0) {
                        RtfReader.read(write(doc));
                    }
                } catch (DocException refused) {
                    assertFalse(refused.getMessage().isBlank());
                }
            }
        });
    }
}
