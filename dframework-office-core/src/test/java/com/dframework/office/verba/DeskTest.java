package com.dframework.office.verba;

import static org.assertj.core.api.Assertions.assertThat;

import com.dframework.core.applet.Recent;
import com.dframework.office.verba.DocFile.Kind;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Opening, saving and closing, and what's asked before anything would be lost. */
class DeskTest {

    @TempDir
    Path folder;
    private final Answers answers = new Answers();
    private Desk desk;

    /** Answers in place of a person. */
    private static final class Answers implements Desk.Asks {
        final Deque<Path> files = new ArrayDeque<>();
        final Deque<Integer> choices = new ArrayDeque<>();
        final List<String> said = new ArrayList<>();

        @Override
        public Path open() {
            return files.poll();
        }

        @Override
        public Path picture() {
            return files.poll();
        }

        @Override
        public Path saveAs(String name, Kind kind, Path in) {
            said.add("save as " + name);
            return files.poll();
        }

        @Override
        public Path saveAsPdf(String name, Path in) {
            said.add("save as " + name);
            return files.poll();
        }

        @Override
        public int choose(String title, String words, String... choices) {
            said.add(title);
            assertThat(this.choices).as(title).isNotEmpty();
            return this.choices.poll();
        }

        @Override
        public void problem(String title, String words) {
            said.add(title + ": " + words);
        }

        @Override
        public void note(String words) {
            if (!words.isEmpty()) {
                said.add(words);
            }
        }
    }

    @BeforeEach
    void open() {
        desk = new Desk(answers, new Recent(null));
    }

    private Path file(String name, String contents) throws IOException {
        return Files.writeString(folder.resolve(name), contents, StandardCharsets.UTF_8);
    }

    private Editor editor() {
        return desk.shown().editor();
    }

    @Test
    void opensInTabsAndOnlyOnce() throws IOException {
        Path a = file("a.txt", "one");
        desk.open(a);
        assertThat(desk.sheets()).hasSize(1);   // in place of the blank one
        desk.open(file("b.txt", "two"));
        desk.open(a);
        assertThat(desk.sheets()).hasSize(2);
        assertThat(desk.shown().name()).isEqualTo("a.txt");
        assertThat(desk.recent().files()).hasSize(2);
        desk.open(folder.resolve("gone.txt"));
        assertThat(answers.said.getLast()).contains("Can't Open gone.txt").contains("isn't there");
        assertThat(desk.sheets()).hasSize(2);
    }

    @Test
    void savesAndRemembersIt() throws IOException {
        editor().type("hello");
        answers.files.add(folder.resolve("new.rtf"));
        assertThat(desk.save()).isTrue();
        assertThat(editor().unsaved()).isFalse();
        editor().type("!");
        assertThat(desk.save()).isTrue();
        assertThat(DocFile.open(folder.resolve("new.rtf")).doc().text()).isEqualTo("hello!");
    }

    @Test
    void asksBeforeFormattingIsLost() throws IOException {
        Path file = file("a.txt", "words");
        desk.open(file);
        editor().selectAll();
        editor().toggle(Editor.Effect.BOLD);
        answers.choices.add(2);
        assertThat(desk.save()).isFalse();
        assertThat(editor().unsaved()).isTrue();
        answers.choices.add(0);
        answers.files.add(folder.resolve("a.rtf"));
        assertThat(desk.save()).isTrue();
        assertThat(desk.shown().name()).isEqualTo("a.rtf");
        assertThat(file).hasContent("words");
    }

    @Test
    void onceAgreedItDoesNotAskAgain() throws IOException {
        desk.open(file("a.txt", "words"));
        editor().selectAll();
        editor().toggle(Editor.Effect.BOLD);
        answers.choices.add(1);
        assertThat(desk.save()).isTrue();
        editor().type("x");
        editor().toggle(Editor.Effect.BOLD);
        editor().type("y");
        assertThat(desk.save()).isTrue();
        assertThat(folder.resolve("a.txt")).hasContent("xy");
    }

    @Test
    void asksBeforeSavingOverWhatItCouldNotKeep() throws IOException {
        String table = "{\\rtf1 before\\par\\trowd\\cellx3000\\intbl cell\\cell\\row after}";
        Path file = file("t.rtf", table);
        desk.open(file);
        assertThat(answers.said.getLast()).contains("Can't Be Kept").contains("table");
        editor().type("x");
        answers.choices.add(2);
        assertThat(desk.save()).isFalse();
        assertThat(file).hasContent(table);
        answers.choices.add(0);
        answers.files.add(folder.resolve("t copy.rtf"));
        assertThat(desk.save()).isTrue();
        assertThat(answers.said).contains("save as t copy.rtf");
        assertThat(file).hasContent(table);
        assertThat(desk.save()).isTrue();   // the copy lost nothing
    }

    @Test
    void asksBeforeAnotherEncoding() throws IOException {
        Path file = Files.write(folder.resolve("old.txt"), "caf\u00e9".getBytes(StandardCharsets.ISO_8859_1));
        desk.open(file);
        editor().move(Editor.Move.END, false, 0);
        editor().type(" \u03b1");
        answers.choices.add(1);
        assertThat(desk.save()).isFalse();
        answers.choices.add(0);
        assertThat(desk.save()).isTrue();
        assertThat(Files.readString(file)).isEqualTo("caf\u00e9 \u03b1");
    }

    @Test
    void asksBeforeUndoingAnotherProgramsWork() throws IOException {
        Path file = file("a.txt", "one");
        desk.open(file);
        editor().type("x");
        Files.writeString(file, "theirs");
        Files.setLastModifiedTime(file, FileTime.fromMillis(System.currentTimeMillis() + 60_000));
        answers.choices.add(1);
        assertThat(desk.save()).isFalse();
        assertThat(file).hasContent("theirs");
    }

    @Test
    void willNotSaveOverAnotherTab() throws IOException {
        Path a = file("a.txt", "one");
        desk.open(a);
        desk.startNew();
        editor().type("x");
        answers.files.add(a);
        assertThat(desk.save()).isFalse();
        assertThat(a).hasContent("one");
    }

    @Test
    void asksBeforeClosing() throws IOException {
        editor().type("x");
        answers.choices.add(2);
        assertThat(desk.close(desk.shown())).isFalse();
        answers.choices.add(0);   // and then no file is chosen
        assertThat(desk.close(desk.shown())).isFalse();
        answers.choices.add(1);
        assertThat(desk.close(desk.shown())).isTrue();
        assertThat(desk.sheets()).hasSize(1);
        assertThat(editor().doc().length()).isZero();
        assertThat(desk.mayLeave()).isTrue();
    }

    @Test
    void picturesThatAreDroppedGoIn() throws IOException {
        Path picture = Files.write(folder.resolve("p.png"), Samples.file("png", 120, 80));
        desk.dropped(List.of(picture, file("a.txt", "one")));
        assertThat(desk.sheets()).hasSize(2);
        assertThat(desk.sheets().getFirst().editor().doc().text()).isEqualTo("\uFFFC");
        desk.dropped(List.of(file("bad.png", "not a picture")));
        assertThat(answers.said.getLast()).startsWith("Can't Insert bad.png");
    }

    @Test
    void savesAPdf() throws IOException {
        editor().type("hello");
        answers.files.add(folder.resolve("a.pdf"));
        desk.savePdf();
        assertThat(answers.said).anyMatch(each -> each.startsWith("Saved a.pdf, 1 page."));
        assertThat(editor().unsaved()).isTrue();   // the document itself isn't
    }
}
