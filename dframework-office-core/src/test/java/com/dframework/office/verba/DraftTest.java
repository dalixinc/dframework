package com.dframework.office.verba;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.dframework.office.verba.ParaFormat.Mark;
import java.util.List;
import java.util.Random;
import org.junit.jupiter.api.Test;

/** Writing: changes, undo, finding and counting. */
class DraftTest {

    private static final CharFormat BOLD = CharFormat.PLAIN.withBold(true);

    private static void type(Draft draft, String words) {
        words.chars().forEach(c -> draft.type(Character.toString(c)));
    }

    @Test
    void aWordIsUndoneAtOnce() {
        Draft draft = new Draft(Doc.empty());
        type(draft, "one two");
        assertEquals("one two", draft.doc().text());
        assertTrue(draft.changed());
        draft.undo();
        assertEquals("one ", draft.doc().text());
        draft.undo();
        assertEquals("one", draft.doc().text());
        draft.undo();
        assertFalse(draft.changed(), "it's as it was");
        assertFalse(draft.canUndo());
        draft.redo();
        draft.redo();
        draft.redo();
        assertEquals("one two", draft.doc().text());
        assertFalse(draft.canRedo());
        draft.undo();
        draft.type("X");
        assertFalse(draft.canRedo(), "what's typed now is what comes next");
    }

    @Test
    void savedIsWhereItWasSaved() {
        Draft draft = new Draft(Doc.of("a"));
        draft.select(1, 1);
        draft.type("b");
        draft.saved();
        draft.type("c");
        assertTrue(draft.changed());
        draft.undo();
        assertFalse(draft.changed());
        draft.undo();
        assertTrue(draft.changed(), "the file has the b");
    }

    @Test
    void enterEndsAHeadingAndAList() {
        Draft draft = new Draft(Doc.of("Title").styled(0, 0, Style.HEADING_1));
        draft.select(5, 5);
        draft.enter();
        draft.type("x");
        assertEquals(List.of(Style.HEADING_1, Style.NORMAL), draft.doc().paragraphs().stream().map(Paragraph::style).toList());
        draft.change(draft.doc().listed(6, 7, Mark.NUMBER), 7, 7);
        draft.enter();
        assertEquals(List.of("", "1.", "2."), draft.doc().marks());
        draft.enter();
        assertEquals(List.of("", "1.", ""), draft.doc().marks());
        assertEquals("Title\nx\n", draft.doc().text());
    }

    @Test
    void typingFollowsWhatsBeforeItButALinkEnds() {
        Doc doc = Doc.of("see here now").format(4, 8, format -> format.withLink("https://example.com/").withBold(true));
        assertNull(doc.formatAt(8).link());
        assertTrue(doc.formatAt(8).bold());
        assertEquals("https://example.com/", doc.formatAt(6).link());
        assertEquals(CharFormat.PLAIN, doc.formatAt(4));
    }

    @Test
    void deletingTakesAWholeCharacterAndJoinsParagraphs() {
        Draft draft = new Draft(Doc.of("a😀\nb"));
        draft.select(4, 4);
        draft.delete(false);
        assertEquals("a😀b", draft.doc().text());
        draft.delete(false);
        assertEquals("ab", draft.doc().text());
        draft.delete(true);
        draft.delete(true);
        assertEquals("a", draft.doc().text());
        draft.select(0, 0);
        draft.delete(false);
        assertEquals("a", draft.doc().text());
    }

    @Test
    void formattingOnlyChangesWhatsChosen() {
        Doc doc = Doc.of("one two\nthree").format(4, 10, format -> format.withBold(true));
        assertEquals(List.of(new Run.Text("one ", CharFormat.PLAIN), new Run.Text("two", BOLD)), doc.paragraphs().getFirst().runs());
        assertEquals(List.of(new Run.Text("th", BOLD), new Run.Text("ree", CharFormat.PLAIN)), doc.paragraphs().getLast().runs());
        assertEquals(Doc.of("one two\nthree"), doc.format(0, doc.length(), format -> format.withBold(null)), "and back again is as it was");
        Doc other = Doc.of("a\nb\nc");
        assertSame(other.paragraphs().getFirst(), other.format(2, 3, format -> format.withBold(true)).paragraphs().getFirst());
    }

    @Test
    void aPartPutBackIsTheSame() {
        Doc doc = Samples.everything();
        Random random = new Random(3);
        for (int i = 0; i < 300; i++) {
            int from = random.nextInt(doc.length());
            int to = random.nextInt(from, doc.length() + 1);
            Doc part = doc.part(from, to);
            assertEquals(doc.text().substring(from, to), part.text());
            assertEquals(part.text(), doc.text(from, to));
            Doc back = doc.replace(from, to, part);
            assertEquals(doc.text(), back.text());
            Doc gone = doc.replace(from, to, "", CharFormat.PLAIN);
            assertEquals(doc.length() - (to - from), gone.length());
        }
        assertThrows(IndexOutOfBoundsException.class, () -> doc.part(0, doc.length() + 1));
    }

    @Test
    void whatsPastedLooksAsItDid() {
        Styles large = new Styles(java.util.Map.of(Style.NORMAL, new Styles.StyleLook("Georgia", 14, false, false, 0, 0, 0)));
        Doc from = new Doc(PageSetup.A4, large, List.of(Paragraph.of("big")));
        Doc doc = Doc.of("ab").replace(1, 1, from);
        assertEquals("abigb", doc.text());
        CharFormat format = doc.paragraphs().getFirst().runs().get(1).format();
        assertEquals("Georgia", format.font());
        assertEquals(14, format.size());
        Doc lists = Doc.of("x").listed(0, 0, Mark.NUMBER);
        Doc both = lists.replace(1, 1, "\n\n", CharFormat.PLAIN).listed(2, 2, null).replace(3, 3, lists);
        assertEquals(List.of("1.", "", "1."), both.marks(), "a list that's pasted doesn't carry on another");
    }

    @Test
    void finding() {
        Doc doc = Doc.of("Cat cat concat cat's\nCAT été Été a.b axb");
        assertEquals(5, new Finder("cat", false, false).all(doc).size());
        assertEquals(3, new Finder("cat", true, false).all(doc).size());
        assertEquals(4, new Finder("cat", false, true).all(doc).size());
        assertEquals(2, new Finder("ÉTÉ", false, true).all(doc).size());
        assertEquals(1, new Finder("a.b", false, false).all(doc).size(), "it's words, not a pattern");
        assertEquals(0, new Finder("", false, false).all(doc).size());
        Finder finder = new Finder("cat", false, true);
        assertEquals(4, finder.next(doc, 1).orElseThrow().from());
        assertEquals(0, finder.next(doc, doc.length()).orElseThrow().from(), "it goes round to the start");
        assertEquals(21, finder.previous(doc, 0).orElseThrow().from());
        assertTrue(new Finder("dog", false, false).next(doc, 0).isEmpty());
    }

    @Test
    void replacingKeepsTheFormatting() {
        Doc doc = Doc.of("a cat, a cat\nno\ncat").format(2, 5, format -> format.withBold(true));
        Doc now = new Finder("cat", false, true).replaceAll(doc, "$1 dog");
        assertEquals("a $1 dog, a $1 dog\nno\n$1 dog", now.text());
        assertEquals(new Run.Text("$1 dog", BOLD), now.paragraphs().getFirst().runs().get(1));
        assertSame(doc.paragraphs().get(1), now.paragraphs().get(1));
        assertEquals("a , a \nno\n", new Finder("cat", false, false).replaceAll(doc, "").text());
    }

    @Test
    void counting() {
        assertEquals(new Counts(0, 0, 0, 0), Counts.of(Doc.empty()));
        assertEquals(new Counts(5, 25, 21, 2), Counts.of(Doc.of("It's well-known — so\n\nже да")));
    }

    @Test
    void listsCountAtEachLevel() {
        Doc doc = Doc.of("a\nb\nc\nd\ne").listed(0, 9, Mark.NUMBER).indented(2, 4, 1);
        assertEquals(List.of("1.", "1.", "2.", "2.", "3."), doc.marks());
        assertEquals(doc.paragraphs().getFirst(), doc.indented(0, 0, -1).paragraphs().getFirst(), "it can't go further out");
        assertEquals(Doc.of("a\nb\nc\nd\ne"), doc.listed(0, 9, null));
    }

    @Test
    void undoGoesBackAThousandSteps() {
        Draft draft = new Draft(Doc.empty());
        for (int i = 0; i < Draft.MOST_STEPS + 50; i++) {
            draft.type(" ");
        }
        int steps = 0;
        while (draft.canUndo()) {
            draft.undo();
            steps++;
        }
        assertEquals(Draft.MOST_STEPS, steps);
    }

    @Test
    void whenMemoryRunsOutOnlyTheOldestStepsGo() {
        Draft draft = new Draft(Doc.of("x".repeat(1000)), 20_000);
        for (int i = 0; i < 100; i++) {
            draft.select(0, 0);
            draft.type(String.valueOf((char) ('A' + i % 26)));
        }
        String all = draft.doc().text();
        assertEquals(1100, all.length(), "nothing's lost from the document");
        int steps = 0;
        while (draft.canUndo()) {
            draft.undo();
            steps++;
            assertEquals(all.substring(steps), draft.doc().text(), "each step back is the one before it");
        }
        assertTrue(steps > 2 && steps < 20, steps + " steps");
        while (draft.canRedo()) {
            draft.redo();
        }
        assertEquals(all, draft.doc().text());

        Draft tiny = new Draft(Doc.of("x".repeat(1000)), 1);
        tiny.type("a");
        tiny.select(0, 0);
        tiny.type("b");
        assertEquals("ba" + "x".repeat(1000), tiny.doc().text());
        tiny.undo();
        assertEquals("a" + "x".repeat(1000), tiny.doc().text(), "the newest change can always be undone");
        assertFalse(tiny.canUndo());
    }

    @Test
    void aPictureThatsStillThereIsntCountedAgain() {
        PictureData data = Samples.picture("png");
        Paragraph with = Paragraph.EMPTY.withRuns(List.of(new Run.Picture(data, 60, 30, CharFormat.PLAIN)));
        Draft draft = new Draft(new Doc(PageSetup.A4, Styles.USUAL, List.of(with)), data.bytes().length + 4000L);
        for (int i = 0; i < 6; i++) {
            draft.type(" ");
        }
        int steps = 0;
        while (draft.canUndo()) {
            draft.undo();
            steps++;
        }
        assertEquals(6, steps);
    }

    @Test
    void picturesAreCheckedBeforeTheyreDrawn() throws DocException {
        assertEquals(PictureData.Kind.PNG, Samples.picture("gif").kind());
        assertEquals(PictureData.Kind.JPEG, Samples.picture("jpg").kind());
        assertThrows(DocException.class, () -> PictureData.of("<svg/>".getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        byte[] huge = Samples.file("png", 10, 10);
        huge[16] = 0x7F;   // it says it's two thousand million wide
        assertTrue(assertThrows(DocException.class, () -> PictureData.of(huge)).getMessage().contains("too large"));
        Run.Picture picture = Run.Picture.fitted(Samples.picture("png"), 400);
        assertEquals(60, picture.width());
        assertEquals(30, picture.height());
        assertEquals(100, picture.wide(200).height());
        assertEquals(50, Run.Picture.fitted(Samples.picture("png"), 50).width());
    }
}
