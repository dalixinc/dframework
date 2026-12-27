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
