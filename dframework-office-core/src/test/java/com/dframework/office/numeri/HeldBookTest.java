package com.dframework.office.numeri;

import static org.assertj.core.api.Assertions.assertThat;

import com.dframework.office.numeri.BookFile.Kind;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** A workbook whose file the browser has. */
class HeldBookTest {

    private final List<HeldBook.Asked> asked = new ArrayList<>();

    private static HeldBook csv(String text, Csv.Form form) throws Exception {
        return HeldBook.of(BookFile.readCsv(text.getBytes(form.encoding()), form, "in.csv"), "in.csv", Made.BRITISH);
    }

    private void put(HeldBook held, String place, String text) {
        held.editor().goTo(place);
        assertThat(held.type(text, asked)).isTrue();
    }

    private static String shown(HeldBook held, String place) {
        BookEditor editor = held.editor();
        editor.goTo(place);
        return editor.book().shown(editor.sheet(), editor.row(), editor.column(), editor.marks());
    }

    private static List<String> ids(List<Question> all) {
        return all.stream().map(Question::id).toList();
    }

    @Test
    void whatsTypedGoesWhereItWasStarted() {
        HeldBook held = HeldBook.blank("Untitled", Made.BRITISH);
        held.editor().addSheet();
        held.editor().showSheet(0);
        held.editor().goTo("C3");
        held.begin();
        held.editor().showSheet(1);
        held.editor().goTo("F9");
        assertThat(held.type("7", asked)).isTrue();
        assertThat(held.home()).isNull();
        assertThat(held.editor().sheet()).isZero();
        assertThat(held.editor().area()).isEqualTo(Made.at("C3"));
        assertThat(shown(held, "C3")).isEqualTo("7");
    }

    @Test
    void whatCantBeTypedIsStillBeingTyped() {
        HeldBook held = HeldBook.blank("Untitled", Made.BRITISH);
        assertThat(held.type("=1+", asked)).isFalse();
        assertThat(held.home()).isEqualTo(new HeldBook.Home(0, 0, 0));
        assertThat(held.problem()).isNotEmpty();
        assertThat(held.problem()).as("said once").isEmpty();
        held.cancel();
        assertThat(held.home()).isNull();
        assertThat(held.editor().book().changed()).isFalse();
    }

    @Test
    void anAnswerAboutADateIsUsedInItsOwnCell() {
        HeldBook held = HeldBook.blank("Untitled", Entry.UNSAID);
        put(held, "B2", "3/4/2026");
        held.editor().goTo("D9");
        HeldBook.Asked was = asked.remove(0);
        assertThat(was).isEqualTo(new HeldBook.Asked(Entry.Ask.DATE_ORDER, "3/4/2026", 0, 1, 1));
        assertThat(Question.meant(was.ask(), was.text()).choices()).containsExactly("Day First", "Month First", "Leave It as Text");
        assertThat(Question.known(held.editor().entry(), was.ask(), 2)).as("left as text").isNull();
        held.editor().entry(Question.known(held.editor().entry(), was.ask(), 1));
        held.again(was, asked);
        assertThat(asked).isEmpty();
        put(held, "A1", "=MONTH(B2)");
        assertThat(shown(held, "A1")).isEqualTo("3");
    }

    @Test
    void savingSaysWhenItIsSaved() throws Exception {
        HeldBook held = HeldBook.blank("Untitled", Made.BRITISH);
        put(held, "A1", "=0.1+0.2");
        assertThat(held.questions(Kind.ODS, false)).isEmpty();
        byte[] file = held.file(Kind.ODS, null);
        assertThat(held.editor().book().changed()).as("the browser hasn't saved it yet").isTrue();
        put(held, "A2", "typed meanwhile");
        held.saved("sums.ods");
        assertThat(held.name()).isEqualTo("sums.ods");
        assertThat(held.named()).isTrue();
        assertThat(held.editor().book().changed()).as("the newer cell isn't in the file").isTrue();
        held.editor().undo();
        assertThat(held.editor().book().changed()).isFalse();
        HeldBook again = HeldBook.of(BookFile.read(file), "sums.ods", Made.BRITISH);
        assertThat(shown(again, "A1")).isEqualTo("0.3");
    }

    @Test
    void csvAsksOnceForTheSameFile() throws Exception {
        HeldBook held = HeldBook.blank("Untitled", Made.BRITISH);
        put(held, "A1", "'+go");
        put(held, "A2", "=1+1");
        assertThat(ids(held.questions(Kind.CSV, false))).containsExactly("values", "risky");
        assertThat(new String(held.file(Kind.CSV, Csv.Guard.QUOTE), StandardCharsets.UTF_8)).contains("'+go").contains("2");
        held.saved("a.csv");
        assertThat(held.questions(Kind.CSV, true)).as("asked already").isEmpty();
        assertThat(new String(held.file(Kind.CSV, null), StandardCharsets.UTF_8)).as("as was chosen").contains("'+go");
        put(held, "A3", "'@home");
        assertThat(ids(held.questions(Kind.CSV, true))).containsExactly("risky");
        assertThat(ids(held.questions(Kind.CSV, false))).as("another file").containsExactly("values", "risky");
    }

    @Test
    void lettersAnEncodingDoesntHaveAreAskedAbout() throws Exception {
        HeldBook held = csv("caf\u00e9\n", Csv.Form.USUAL.with(Charset.forName("windows-1252")));
        assertThat(held.questions(Kind.CSV, true)).noneMatch(each -> each.id().equals("unicode"));
        put(held, "A2", "\u65e5\u672c");
        assertThat(ids(held.questions(Kind.CSV, true))).contains("unicode");
        assertThat(new String(held.file(Kind.CSV, null), StandardCharsets.UTF_8)).contains("caf\u00e9").contains("\u65e5\u672c");
    }

    @Test
    void whatAFileLosesIsAskedAboutOnlyWhenSavingOverIt() throws Exception {
        Opened chart = new Opened(Book.blank(), Kind.ODS, Csv.Form.USUAL, List.of(NotKept.values()[0]), List.of());
        HeldBook held = HeldBook.of(chart, "chart.ods", Made.BRITISH);
        assertThat(ids(held.questions(Kind.ODS, true))).containsExactly("lost");
        assertThat(held.questions(Kind.ODS, false)).isEmpty();
        held.file(Kind.ODS, null);
        held.saved("chart.ods");
        assertThat(held.questions(Kind.ODS, true)).isEmpty();
    }

    @Test
    void everyQuestionCanBeLeft() {
        assertThat(List.of(Question.changed("a"), Question.whichSheets("a"), Question.deleteSheet("a"), Question.over("a", List.of(NotKept.values()[0])),
                Question.onlyValues("a"), Question.risky(List.of(Made.at("A1"))), Question.unicode("a")))
                .allSatisfy(each -> assertThat(each.choices().getLast()).isEqualTo("Cancel"));
    }
}
