package com.dframework.office.recovery;

import static com.dframework.office.recovery.Crash.QUICK;
import static com.dframework.office.recovery.Crash.copies;
import static com.dframework.office.recovery.Crash.leave;
import static com.dframework.office.recovery.Crash.until;
import static org.assertj.core.api.Assertions.assertThat;

import com.dframework.core.applet.Recent;
import com.dframework.office.Recovering;
import com.dframework.office.answers.Answers;
import com.dframework.office.numeri.Area;
import com.dframework.office.numeri.BookDesk;
import com.dframework.office.numeri.BookPages;
import com.dframework.office.numeri.Csv;
import com.dframework.office.verba.Desk;
import com.dframework.office.verba.Doc;
import com.dframework.office.verba.Editor;
import com.dframework.office.verba.PageSetup;
import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Documents and workbooks that a crash left: what comes back, what happens to the original, and when the copy goes. */
class RecoverWorkTest {

    private static final Charset WINDOWS = Charset.forName("windows-1252");

    @TempDir
    Path home;
    private final Answers answers = new Answers();
    private final BookAnswers bookAnswers = new BookAnswers(answers);
    private Recovery recovery;
    private Desk desk;
    private BookDesk books;

    /** Answers DNumeri, with the same choices and files. */
    private record BookAnswers(Answers all, Deque<BookPages.Setup> setups) implements BookDesk.Asks {

        BookAnswers(Answers all) {
            this(all, new ArrayDeque<>());
        }

        @Override
        public Path open() {
            return all.open();
        }

        @Override
        public Csv.Form csv(String name, byte[] file, Csv.Form guess) {
            return new Csv.Form(Csv.Separator.SEMICOLON, StandardCharsets.UTF_8, false, "\r\n", com.dframework.office.numeri.Marks.COMMA, true, null);
        }

        @Override
        public Path saveAs(String name, com.dframework.office.numeri.BookFile.Kind kind, Path folder) {
            all.said.add("save as " + name);
            return all.files.poll();
        }

        @Override
        public Path saveAsPdf(String name, Path folder) {
            return all.saveAsPdf(name, folder);
        }

        @Override
        public int choose(String title, String words, String... choices) {
            return all.choose(title, words, choices);
        }

        @Override
        public BookDesk.Sorting sort(Area area, List<String> headings) {
            return null;
        }

        @Override
        public String sheetName(String now) {
            return null;
        }

        @Override
        public BookPages.Setup pageSetup(BookPages.Setup now) {
            return setups.poll();
        }

        @Override
        public void problem(String title, String words) {
            all.problem(title, words);
        }

        @Override
        public void note(String words) {
            all.note(words);
        }
    }

    private Path folder() {
        return home.resolve("recovery");
    }

    @BeforeEach
    void start() {
        recovery = new Recovery("Office", folder(), Recovery.MOST, QUICK);
        desk = new Desk(answers, new Recent(null), recovery);
        books = new BookDesk(bookAnswers, new Recent(null), recovery);
    }

    @AfterEach
    void stop() {
        recovery.mayGo();
        recovery.close();
    }

    /** Everything open is lost, but for the copies, and Office is started again. */
    private void crash(int copies) throws IOException {
        until(copies + " copies", () -> copies(folder()).size() == copies);
        try {
            Thread.sleep(QUICK.most().toMillis() + 200);   // so that they have the last change in them
        } catch (InterruptedException e) {
            throw new AssertionError(e);
        }
        leave(folder());
        stop();
        start();
    }

    private Editor editor() {
        return desk.shown().editor();
    }

    private Found only() {
        assertThat(recovery.found()).hasSize(1);
        return recovery.found().getFirst();
    }

    @Test
    void aPlainTextFileComesBackWithItsFormattingAndHowItWasWritten() throws IOException {
        Path file = Files.write(home.resolve("a.txt"), "caf\u00e9\r\none\ntwo".getBytes(WINDOWS));
        desk.open(file);
        editor().selectAll();
        editor().toggle(Editor.Effect.BOLD);
        editor().move(Editor.Move.END, false, 100);
        editor().type("!");
        Doc was = editor().doc();
        String kind = desk.shown().kind();
        crash(1);
        assertThat(only().original()).isEqualTo(file);
        assertThat(desk.recover(only())).isTrue();
        assertThat(desk.sheets()).hasSize(1);
        assertThat(editor().doc()).isEqualTo(was);
        assertThat(desk.shown().title()).isEqualTo("\u2022 a.txt (recovered)");
        assertThat(desk.shown().kind()).isEqualTo(kind);
        assertThat(file).hasBinaryContent("caf\u00e9\r\none\ntwo".getBytes(WINDOWS));
        answers.choices.add(1);   // as plain text
        assertThat(desk.save()).isTrue();
        assertThat(file).hasBinaryContent("caf\u00e9\r\none\ntwo!".getBytes(WINDOWS));
        assertThat(desk.shown().title()).isEqualTo("a.txt");
        until("no copy", () -> copies(folder()).isEmpty());
    }

    @Test
    void oneNeverSavedIsKeptUntilItIsSavedOrLetGo() throws IOException {
        editor().type("only here");
        crash(1);
        assertThat(only().original()).isNull();
        assertThat(only().name()).isEqualTo("Untitled");
        assertThat(desk.recover(only())).isTrue();
        assertThat(recovery.found()).isEmpty();
        // A second crash, before anything else is typed.
        crash(1);
        assertThat(desk.recover(only())).isTrue();
        assertThat(editor().doc().text()).isEqualTo("only here");
        assertThat(editor().unsaved()).isTrue();
        assertThat(desk.save()).as("cancelled").isFalse();
        answers.files.add(Files.createDirectory(home.resolve("folder.rtf")));
        assertThat(desk.save()).as("failed").isFalse();
        crash(1);
        assertThat(desk.recover(only())).isTrue();
        answers.choices.add(2);
        assertThat(desk.close(desk.shown())).as("cancelled").isFalse();
        assertThat(copies(folder())).hasSize(1);
        answers.choices.add(1);   // Don't Save
        assertThat(desk.close(desk.shown())).isTrue();
        until("no copy", () -> copies(folder()).isEmpty());
    }

    @Test
    void undoingBackToWhatIsSavedNeedsNoCopyButUndoingARecoveredOneDoes() throws IOException {
        editor().type("a");
        until("a copy", () -> copies(folder()).size() == 1);
        editor().undo();
        until("no copy", () -> copies(folder()).isEmpty());
        editor().type("b");
        crash(1);
        desk.recover(only());
        editor().type("c");
        editor().undo();
        assertThat(editor().unsaved()).isTrue();
        assertThat(copies(folder())).hasSize(1);
    }

    @Test
    void dontSaveCanStillBeTakenBack() throws IOException {
        editor().type("one");
        desk.startNew();
        editor().type("two");
        until("both", () -> copies(folder()).size() == 2);
        answers.choices.addAll(List.of(1, 2));   // Don't Save for the first, then Cancel
        assertThat(desk.mayLeave()).isFalse();
        crash(2);
        assertThat(recovery.found()).hasSize(2);
    }

    @Test
    void anOriginalThatHasChangedIsNotSavedOverWithoutAsking() throws IOException {
        Path file = Files.writeString(home.resolve("a.txt"), "old");
        desk.open(file);
        editor().type("mine ");
        crash(1);
        Files.writeString(file, "theirs");
        Files.setLastModifiedTime(file, FileTime.from(Instant.now().plusSeconds(60)));
        desk.recover(only());
        assertThat(answers.said.getLast()).contains("About the Original of a.txt").contains("has changed").contains("Save As");
        desk.open(file);   // to look at it
        assertThat(desk.sheets()).hasSize(2);
        assertThat(editor().doc().text()).isEqualTo("theirs");
        desk.show(desk.sheets().getFirst());
        answers.choices.add(1);
        assertThat(desk.save()).as("it's open in the other tab").isFalse();
        desk.close(desk.sheets().get(1));
        answers.choices.add(2);
        assertThat(desk.save()).isFalse();
        answers.choices.add(0);   // Save As
        answers.files.add(home.resolve("both.txt"));
        assertThat(desk.save()).isTrue();
        assertThat(file).hasContent("theirs");
        assertThat(home.resolve("both.txt")).hasContent("mine old");
    }

    @Test
    void anOriginalThatHasGone() throws IOException {
        Path file = Files.writeString(home.resolve("a.txt"), "old");
        desk.open(file);
        editor().type("x");
        crash(1);
        Files.delete(file);
        desk.recover(only());
        assertThat(answers.said.getLast()).contains("isn't where it was");
        assertThat(editor().doc().text()).isEqualTo("xold");
    }

    @Test
    void aCsvFileComesBackWithItsFormulasLooksAndSettings() throws IOException {
        Path file = Files.writeString(home.resolve("a.csv"), "x;1,5\r\ny;2,5\r\n", StandardCharsets.UTF_8);
        books.open(file);
        BookPages.Setup sideways = new BookPages.Setup(new PageSetup(841.9, 595.3, 30, 31, 32, 33), false, true);
        bookAnswers.setups.add(sideways);
        books.pageSetup();
        books.shown().editor().select(2, 1, false);
        books.type("=SUM(B1:B2)");
        books.shown().editor().addSheet();
        books.type("on another sheet");
        var was = books.shown().editor().book().book();
        String kind = books.shown().kind();
        crash(1);
        assertThat(books.recover(only())).isTrue();
        assertThat(books.tabs()).hasSize(1);
        assertThat(books.shown().editor().book().book()).isEqualTo(was);
        assertThat(books.shown().kind()).isEqualTo(kind);
        assertThat(books.shown().unsaved()).isTrue();
        assertThat(books.shown().title()).isEqualTo("\u2022 a.csv (recovered)");
        books.shown().editor().showSheet(0);
        answers.choices.add(1);   // as CSV
        assertThat(books.save()).isTrue();
        assertThat(file).hasContent("x;1,5\r\ny;2,5\r\n;4\r\n");
        assertThat(books.shown().unsaved()).isFalse();
        until("no copy", () -> copies(folder()).isEmpty());
    }

    @Test
    void oneThatCannotBeReadStaysWhereItIs() throws IOException {
        Path in = Files.createDirectories(folder().resolve("dead"));
        Path bad = in.resolve("bad.recovery");
        try (var out = Files.newOutputStream(bad)) {
            RecoveryFile.write(new Copy(Desk.PROGRAM, "bad", null, null, "", () -> java.util.Map.of("kind", "NONE"), to -> to.write("{\\rtf1 a}".getBytes(StandardCharsets.US_ASCII))),
                    Instant.now(), out, Long.MAX_VALUE);
        }
        assertThat(desk.recover(only())).isFalse();
        assertThat(answers.said.getLast()).contains("Can't Recover bad").contains("damaged");
        assertThat(bad).exists();
        assertThat(only().name()).isEqualTo("bad");
    }

    @Test
    void theWindowOpensDeletesAndAsks() throws IOException {
        editor().type("one");
        desk.startNew();
        editor().type("two");
        books.type("3");
        crash(3);
        List<String> opened = new ArrayList<>();
        Recovering window = new Recovering(recovery, new Recovering.Screen() {
            @Override
            public boolean verba(Found found) {
                opened.add(found.program());
                return desk.recover(found);
            }

            @Override
            public boolean numeri(Found found) {
                opened.add(found.program());
                return books.recover(found);
            }

            @Override
            public int choose(String title, String words, String... choices) {
                answers.said.add(words);
                return answers.choose(title, words, choices);
            }

            @Override
            public void problem(String title, String words) {
                answers.problem(title, words);
            }
        });
        assertThat(window.found()).hasSize(3);
        assertThat(window.open(window.found().getFirst())).isTrue();
        assertThat(opened).hasSize(1);
        answers.choices.add(1);
        window.deleteAll();
        assertThat(answers.said).anyMatch(each -> each.contains("deletes 2 recovery copies"));
        assertThat(window.found()).as("cancelled").hasSize(2);
        answers.choices.add(0);   // Keep Them
        window.on(false);
        assertThat(answers.said).anyMatch(each -> each.contains("There are 3 recovery copies already, 1 of them of work that's open here"));
        assertThat(copies(folder())).hasSize(3);
        answers.choices.add(0);
        window.deleteAll();
        assertThat(window.found()).isEmpty();
        assertThat(copies(folder())).as("what's open").hasSize(1);
        assertThat(window.intro()).isEqualTo(Recovering.NONE);
        answers.choices.add(1);   // Delete Them
        window.on(false);
        until("none", () -> copies(folder()).isEmpty());
    }
}
