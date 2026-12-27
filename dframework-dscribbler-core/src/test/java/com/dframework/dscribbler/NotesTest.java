package com.dframework.dscribbler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.dframework.core.applet.AppletConfig;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;
import java.util.prefs.Preferences;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class NotesTest {

    @TempDir
    Path folder;

    private final Preferences settings = Preferences.userRoot().node("com/dframework/test/dscribbler-" + UUID.randomUUID());
    private Notes notes;

    @BeforeEach
    void open() throws IOException {
        notes = Notes.open(folder);
    }

    @AfterEach
    void forget() throws Exception {
        notes.close();
        settings.removeNode();
    }

    private void reopen() throws IOException {
        notes.close();
        notes = Notes.open(folder);
    }

    private NotesDesk desk() {
        return new NotesDesk(notes, settings);
    }

    @Test
    void aNewInstallationHasOneNotebookOneSectionAndOneBlankPage() throws IOException {
        for (int i = 0; i < 2; i++) {
            assertThat(notes.notebooks()).hasSize(1);
            assertThat(notes.notebooks().getFirst().sections()).hasSize(1);
            assertThat(notes.notebooks().getFirst().sections().getFirst().pages()).singleElement()
                    .satisfies(p -> assertThat(p.name() + p.body()).isEmpty());
            reopen();
        }
    }

    @Test
    void whatIsTypedIsThereNextTimeExactly() throws IOException {
        NotesDesk desk = desk();
        String text = "\n\n  First line\ttab\n\nÜnïcode 日本 \u201cquotes\u201d\nlast, with no end";
        desk.type("Shopping", text);
        assertThat(desk.unsaved()).isTrue();
        desk.save();
        assertThat(desk.unsaved()).isFalse();
        assertThat(Files.readString(desk.page().path())).isEqualTo("Shopping\n\n" + text);
        reopen();
        assertThat(desk().title()).isEqualTo("Shopping");
        assertThat(desk().body()).isEqualTo(text);
    }

    @Test
    void movingOnSavesThePageAndTheLastPageOpenComesBack() throws IOException {
        NotesDesk desk = desk();
        Page first = desk.page();
        desk.type("One", "first");
        desk.addPage();
        desk.type("Two", "second");
        desk.addSection("Ideas");
        desk.type("Three", "third");
        desk.choose(first);
        assertThat(desk.body()).isEqualTo("first");
        assertThat(desk.section().name()).isEqualTo("Notes");
        assertThat(desk.pages()).extracting(Entry::label).containsExactly("One", "Two");
        desk.choose(desk.pages().get(1));
        reopen();
        assertThat(desk().title()).isEqualTo("Two");
        assertThat(desk().sections()).extracting(Entry::label).containsExactly("Notes", "Ideas");
    }

    @Test
    void newItemsStayInTheOrderTheyWereMade() throws IOException {
        Section section = notes.notebooks().getFirst().sections().getFirst();
        for (int i = 0; i < 20; i++) {
            notes.save(notes.addPage(section), "Page " + i, "");
        }
        List<String> made = section.pages().stream().map(Entry::name).toList();
        reopen();
        assertThat(notes.notebooks().getFirst().sections().getFirst().pages()).extracting(Entry::name)
                .containsExactlyElementsOf(made);
    }

    @Test
    void everythingCanBeRenamed() throws IOException {
        NotesDesk desk = desk();
        desk.type("Old", "kept");
        desk.rename(desk.notebook(), "Work ");
        desk.rename(desk.section(), "Meetings/2026: <b>");
        desk.rename(desk.page(), "New");
        assertThat(desk.title()).isEqualTo("New");
        desk.rename(desk.section(), "   ");   // no name isn't a name
        reopen();
        assertThat(desk().notebook().name()).isEqualTo("Work");
        assertThat(desk().section().name()).isEqualTo("Meetings/2026: <b>");
        assertThat(desk().title() + desk().body()).isEqualTo("Newkept");
    }

    @Test
    void deletingTakesWhatIsInsideAndShowsWhatIsLeft() throws IOException {
        NotesDesk desk = desk();
        Page first = desk.page();
        desk.addPage();
        assertThat(NotesDesk.deleteQuestion(desk.section()))
                .isEqualTo("Delete the section \u201cNotes\u201d and its 2 pages? This can't be undone.");
        assertThat(NotesDesk.deleteQuestion(desk.notebook())).contains("its 1 section, with 2 pages");
        desk.delete(desk.page());
        assertThat(desk.page()).isSameAs(first);
        desk.delete(first);
        assertThat(desk.page()).isNull();
        desk.type("nowhere", "to go");
        desk.addSection("Ideas");
        desk.delete(desk.section());
        assertThat(desk.section().name()).isEqualTo("Notes");
        desk.delete(desk.notebook());
        assertThat(desk.notebook()).isNull();
        try (Stream<Path> left = Files.list(notes.folder())) {
            assertThat(left).isEmpty();
        }
        reopen();
        assertThat(notes.notebooks()).isEmpty();
        desk().addNotebook("Again");
        assertThat(notes.notebooks()).hasSize(1);
    }

    @Test
    void deletingLeavesFilesDScribblerDidNotMake() throws IOException {
        Section section = notes.notebooks().getFirst().sections().getFirst();
        Path mine = Files.writeString(section.path().resolve("holiday.jpg"), "a picture");
        notes.delete(notes.notebooks().getFirst());
        assertThat(mine).exists();
        reopen();
        assertThat(notes.notebooks()).isEmpty();
    }

    private static byte[] png() throws IOException {
        return Pictures.png(2, 1, new int[] {0xFFFF0000, 0xFF00FF00});
    }

    private static final byte[] GIF = "GIF89a, as it was".getBytes(java.nio.charset.StandardCharsets.US_ASCII);

    private static List<String> files(Path folder) throws IOException {
        try (Stream<Path> list = Files.list(folder)) {
            return list.map(p -> p.getFileName().toString()).sorted().toList();
        }
    }

    @Test
    void aPictureIsAFileBesideThePageAndAMarkerInItsText() throws IOException {
        NotesDesk desk = desk();
        String gif = desk.addPicture(GIF);
        String png = desk.addPicture(png());
        desk.type("Trip", "before " + gif + " after\n" + png);
        desk.save();
        String stem = desk.page().path().getFileName().toString().replace(".txt", "");
        assertThat(files(desk.section().path())).containsExactly(stem + "-picture-1.gif", stem + "-picture-2.png",
                stem + ".txt", "name.txt");
        assertThat(Files.readString(desk.page().path())).isEqualTo("Trip\n\nbefore [picture: " + stem
                + "-picture-1.gif] after\n[picture: " + stem + "-picture-2.png]");
        desk.close();
        reopen();
        assertThat(desk().pieces(desk().body())).extracting(Pictures.Piece::text)
                .containsExactly("before ", null, " after\n", null);
        assertThat(Files.readAllBytes(desk().picture(stem + "-picture-1.gif"))).isEqualTo(GIF);
        assertThat(desk().search("picture")).isEmpty();   // the marker isn't words on the page
        assertThat(desk().search("after").getFirst().extract()).isEqualTo("before after");
        assertThat(NotesDesk.deleteQuestion(desk().page())).contains("and its 2 pictures?");
    }

    @Test
    void textThatOnlyLooksLikeAMarkerStaysText() throws IOException {
        NotesDesk desk = desk();
        String text = "[picture: x.png] [picture: holiday-picture-1.png] [picture: ../../a-picture-1.png] \uFFFC";
        desk.type("Plain", text);
        desk.save();
        assertThat(desk.pieces(text)).containsExactly(new Pictures.Piece(text, null));
        assertThatThrownBy(() -> desk.picture("../name.txt")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void aPictureTakenOffCanComeBackUntilDScribblerCloses() throws IOException {
        NotesDesk desk = desk();
        String one = desk.addPicture(png());
        String two = desk.addPicture(png());
        desk.type("", one + two);
        desk.save();
        desk.type("", two);
        desk.save();
        assertThat(files(desk.section().path())).hasSize(4);
        desk.type("", one + two);   // undo
        desk.close();
        assertThat(files(desk.section().path())).hasSize(4);
        desk.type("", two);
        Path mine = Files.writeString(desk.section().path().resolve("mine-picture-1.png"), "not DScribbler's");
        desk.close();
        assertThat(files(desk.section().path())).hasSize(4).anyMatch(n -> n.endsWith("picture-2.png"))
                .contains("mine-picture-1.png");
        assertThat(mine).exists();
    }

    @Test
    void aPictureCutFromOnePageCanGoOnAnother() throws IOException {
        NotesDesk desk = desk();
        String marker = desk.addPicture(GIF);
        assertThat(desk.adopt("same " + marker)).isEqualTo("same " + marker);
        desk.type("", marker);
        desk.save();
        desk.type("", "");
        desk.addPage();
        String here = desk.adopt("moved " + marker + " [picture: gone-picture-9.png]");
        assertThat(here).startsWith("moved [picture: ").isNotEqualTo("moved " + marker + " ");
        desk.type("", here);
        desk.close();
        assertThat(desk.page().pictures()).singleElement()
                .satisfies(p -> assertThat(Files.readAllBytes(desk.picture(p))).isEqualTo(GIF));
        assertThat(files(desk.section().path())).hasSize(4);
    }

    @Test
    void deletingTakesThePicturesInsideAndNothingElse() throws IOException {
        NotesDesk desk = desk();
        Page first = desk.page();
        desk.type("", desk.addPicture(png()));
        desk.addPage();
        desk.type("", desk.addPicture(GIF));
        desk.save();
        Path mine = Files.write(desk.section().path().resolve("holiday.png"), png());
        desk.delete(first);
        assertThat(files(desk.section().path())).hasSize(4);
        desk.delete(desk.notebook());
        assertThat(files(mine.getParent())).containsExactly("holiday.png");
    }

    @Test
    void onlyPngGifAndJpegFilesCanBePasted() throws IOException {
        NotesDesk desk = desk();
        Path gif = Files.write(folder.resolve("A.GIF"), GIF);
        Path jpg = Files.write(folder.resolve("b.JPEG"), photo(1));
        Path other = Files.write(folder.resolve("b.bmp"), png());
        Path not = Files.writeString(folder.resolve("c.png"), "words");
        assertThat(desk.addPictures(List.of(other, jpg, gif))).contains("-picture-1.jpg]\n[").contains("-picture-2.gif]");
        assertThat(Files.readAllBytes(desk.picture(Pictures.stem(desk.page()) + "-picture-1.jpg"))).isEqualTo(photo(1));
        assertThatThrownBy(() -> desk.addPictures(List.of(other))).hasMessageContaining("Only PNG, GIF and JPEG");
        assertThatThrownBy(() -> desk.addPictures(List.of(not))).hasMessageContaining("Only PNG, GIF and JPEG");
    }

    /** A 32 by 16 JPEG, red on the left and blue on the right, with an EXIF note of how to turn it. */
    private static byte[] photo(int orientation) throws IOException {
        var image = new java.awt.image.BufferedImage(32, 16, java.awt.image.BufferedImage.TYPE_INT_RGB);
        for (int x = 0; x < 32; x++) {
            for (int y = 0; y < 16; y++) {
                image.setRGB(x, y, x < 16 ? 0xFF0000 : 0x0000FF);
            }
        }
        var jpeg = new java.io.ByteArrayOutputStream();
        javax.imageio.ImageIO.write(image, "jpg", jpeg);
        byte[] plain = jpeg.toByteArray();
        var out = new java.io.ByteArrayOutputStream();
        out.write(plain, 0, 2);
        out.write(java.util.HexFormat.of().parseHex("ffe10022457869660000" + "4d4d002a00000008" + "0001"
                + "01120003000000010" + "00" + orientation + "0000" + "00000000"));
        out.write(plain, 2, plain.length - 2);
        return out.toByteArray();
    }

    @Test
    void aPhotoStoredSidewaysIsShownTheRightWayUp() throws IOException {
        assertThat(Pictures.upright(photo(1))).isNull();
        assertThat(Pictures.upright(GIF)).isNull();
        assertThat(Pictures.upright(java.util.Arrays.copyOf(photo(6), 24))).isNull();   // cut short
        var turned = Pictures.upright(photo(6));   // a quarter turn clockwise: the left goes to the top
        assertThat(turned.getWidth()).isEqualTo(16);
        assertThat(turned.getHeight()).isEqualTo(32);
        assertThat(turned.getRGB(8, 4) & 0xFF).isLessThan(60);
        assertThat(turned.getRGB(8, 28) & 0xFF).isGreaterThan(200);
        assertThat(Pictures.upright(photo(8)).getRGB(8, 4) & 0xFF).isGreaterThan(200);
        assertThat(Pictures.upright(photo(3)).getRGB(4, 8) & 0xFF).isGreaterThan(200);
    }

    @Test
    void whatThePasteMeansWhenTheClipboardHasBoth() {
        assertThat(Pictures.pasteText("a\tb", true)).isTrue();                          // cells
        assertThat(Pictures.pasteText("https://example.com/cat.png", true)).isFalse();   // a browser's picture
        assertThat(Pictures.pasteText("https://example.com/cat.png", false)).isTrue();
        assertThat(Pictures.pasteText(null, true)).isFalse();
    }

    @Test
    void aScreenshotWithNoOpacityIsNotSavedInvisible() throws IOException {
        var image = javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(
                Pictures.png(1, 1, new int[] {0x00123456})));
        assertThat(image.getRGB(0, 0)).isEqualTo(0xFF123456);
    }

    @Test
    void searchLooksInTitlesAndTextAndSaysWhere() throws IOException {
        NotesDesk desk = desk();
        desk.type("Groceries", "Milk, bread and " + "x ".repeat(80) + "a small Lemon tart");
        assertThat(desk.search("lemon MILK")).singleElement().satisfies(hit -> {
            assertThat(hit.page().name()).isEqualTo("Groceries");
            assertThat(hit.where()).isEqualTo("My notebook \u203a Notes");
        });
        assertThat(desk.search("lemon").getFirst().extract()).contains("small Lemon tart").startsWith("\u2026");
        assertThat(desk.search("grocer")).hasSize(1);
        assertThat(desk.search("lemon cheese")).isEmpty();
        assertThat(desk.search("  ")).isEmpty();
        desk.addSection("Elsewhere");
        desk.choose(desk.search("bread").getFirst().page());
        assertThat(desk.section().name()).isEqualTo("Notes");
        assertThat(NotesDesk.found(desk.search("bread"))).isEqualTo("1 page found");
    }

    @Test
    void whenAPageCannotBeSavedTheTextStaysOnTheDesk() throws IOException {
        NotesDesk desk = desk();
        Page page = desk.page();
        Page other = notes.addPage(desk.section());
        Files.delete(page.path());
        Files.createDirectory(page.path());   // now nothing can be written there
        Files.writeString(page.path().resolve("in the way"), "");
        desk.type("Precious", "words");
        assertThatThrownBy(() -> desk.choose(other)).isInstanceOf(IOException.class);
        assertThat(desk.page()).isSameAs(page);
        assertThat(desk.body()).isEqualTo("words");
        assertThat(desk.unsaved()).isTrue();
    }

    @Test
    void onlyOneDScribblerAtATimeHasTheNotes() {
        assertThatThrownBy(() -> Notes.open(folder)).isInstanceOf(IOException.class)
                .hasMessageContaining("already open");
    }

    @Test
    void theAppDeckHoldsTheNotesCartridgeAndAboutSaysWhoBuiltIt() throws Exception {
        AppletConfig deck = DScribblerInfo.deck(null);
        assertThat(deck.name()).isEqualTo("DScribbler");
        assertThat(deck.bar().getFirst().items()).extracting(AppletConfig.Item::plugin)
                .containsExactly(DScribblerInfo.NOTES_ID);
        assertThat(DScribblerInfo.about()).contains("Built by Image 7 Synthetics");
        assertThat(DScribblerInfo.class.getResource(DScribblerInfo.LOGO)).isNotNull();
        assertThat(DScribblerInfo.deckArgument(List.of("--applet", "more.json"))).isEqualTo(Path.of("more.json"));
        assertThat(DScribblerInfo.deckArgument(List.of("--applet"))).isNull();
    }
}
