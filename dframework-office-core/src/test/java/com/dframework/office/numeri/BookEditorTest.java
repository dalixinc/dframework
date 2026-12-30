package com.dframework.office.numeri;

import static org.assertj.core.api.Assertions.assertThat;

import com.dframework.office.numeri.BookEditor.Lines;
import com.dframework.office.numeri.BookEditor.Move;
import com.dframework.office.numeri.CellFormat.Edge;
import com.dframework.office.numeri.CellFormat.Weight;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** What the keys and buttons do to a workbook, with no screen. */
class BookEditorTest {

    private final BookEditor editor = new BookEditor(new Workbook(Book.blank()));
    private final List<String> said = new ArrayList<>();

    @BeforeEach
    void listen() {
        editor.whenItCannot(said::add);
    }

    private void put(String place, String text) {
        assertThat(editor.goTo(place)).isTrue();
        assertThat(editor.type(text)).isNotNull();
    }

    private String shown(String place) {
        editor.goTo(place);
        return editor.book().shown(editor.sheet(), editor.row(), editor.column(), editor.marks());
    }

    private String at() {
        return Area.name(editor.row(), editor.column());
    }

    @Test
    void goingToAPlace() {
        assertThat(editor.goTo("$b$3:a9")).isTrue();
        assertThat(editor.area().name()).isEqualTo("A3:B9");
        assertThat(editor.goTo("XFD1048576")).isTrue();
        for (String wrong : List.of("", "XFE1", "A0", "A1048577", "A1:B2:C3", "7", "hello", "A1:")) {
            assertThat(editor.goTo(wrong)).as(wrong).isFalse();
        }
    }

    @Test
    void movingAndSelecting() {
        editor.move(Move.UP, false);
        editor.move(Move.LEFT, false);
        assertThat(at()).isEqualTo("A1");
        editor.move(Move.DOWN, false);
        editor.move(Move.RIGHT, true);
        editor.move(Move.DOWN, true);
        assertThat(editor.area().name()).isEqualTo("A2:B3");
        assertThat(at()).isEqualTo("A2");
        editor.move(Move.UP, true);
        editor.move(Move.UP, true);
        assertThat(editor.area().name()).isEqualTo("A1:B2");
    }

    @Test
    void goingFar() {
        put("B2", "1");
        put("B3", "2");
        put("B4", "3");
        put("B8", "4");
        editor.goTo("B2");
        editor.move(Move.FAR_DOWN, false);
        assertThat(at()).isEqualTo("B4");
        editor.move(Move.FAR_DOWN, false);
        assertThat(at()).isEqualTo("B8");
        editor.move(Move.FAR_DOWN, false);
        assertThat(at()).isEqualTo("B1048576");
        editor.move(Move.FAR_UP, false);
        assertThat(at()).isEqualTo("B8");
        editor.move(Move.FAR_LEFT, false);
        assertThat(at()).isEqualTo("A8");
        editor.move(Move.FAR_RIGHT, false);
        assertThat(at()).isEqualTo("B8");
        editor.end(false);
        assertThat(at()).isEqualTo("B8");
        editor.home(true, false);
        assertThat(at()).isEqualTo("A1");
    }

    @Test
    void enterAndTabStayInWhatsSelected() {
        editor.goTo("A1:B2");
        List<String> down = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            down.add(at());
            editor.next(false, false);
        }
        assertThat(down).containsExactly("A1", "A2", "B1", "B2");
        assertThat(at()).isEqualTo("A1");
        editor.next(true, false);
        assertThat(at()).isEqualTo("B1");
        editor.next(true, true);
        editor.next(true, true);
        assertThat(at()).isEqualTo("B2");
        assertThat(editor.area().name()).isEqualTo("A1:B2");
    }

    @Test
    void whatWasTypedIsAskedAbout() {
        editor.goTo("A1");
        assertThat(editor.type("3/4/2026").ask()).isEqualTo(Entry.Ask.DATE_ORDER);
        editor.entry(new Entry(null, Entry.Order.DAY_FIRST));
        assertThat(editor.type("3/4/2026").ask()).isNull();
        assertThat(shown("A1")).isEqualTo("03/04/2026");
    }

    @Test
    void aFormulaThatCantBeReadChangesNothing() {
        put("A1", "5");
        assertThat(editor.type("=SUM(")).isNull();
        assertThat(said).hasSize(1);
        assertThat(shown("A1")).isEqualTo("5");
    }

    @Test
    void copyingBringsFormulasAndCuttingMovesThem() {
        put("A1", "2");
        put("A2", "3");
        put("B1", "=A1*10");
        String text = editor.copy();
        assertThat(text).isEqualTo("20\n");
        editor.goTo("B2");
        assertThat(editor.paste("20\r\n", Workbook.Paste.ALL)).isZero();
        assertThat(shown("B2")).isEqualTo("30");
        editor.goTo("A1");
        text = editor.cut();
        assertThat(editor.holding()).isEqualTo(Area.of(0, 0));
        editor.goTo("D5");
        editor.paste(text, Workbook.Paste.ALL);
        assertThat(shown("A1")).isEmpty();
        assertThat(shown("B1")).isEqualTo("20");
        assertThat(editor.editing()).isEqualTo("=D5*10");
        assertThat(editor.holding()).isNull();
    }

    @Test
    void anotherProgramsTextIsPastedInstead() {
        put("A1", "2");
        editor.copy();
        editor.goTo("C1");
        assertThat(editor.paste("7\t=A1\n3/4/2026\tx", Workbook.Paste.ALL)).isEqualTo(1);
        assertThat(shown("C1")).isEqualTo("7");
        assertThat(shown("D1")).isEqualTo("=A1");
        assertThat(editor.paste(null, Workbook.Paste.ALL)).isEqualTo(-1);
    }

    @Test
    void linesRoundTheOutsideAreOneChange() {
        Edge edge = new Edge(Weight.THIN, 0);
        editor.goTo("B2:C3");
        editor.lines(Lines.OUTSIDE, edge);
        assertThat(editor.shown().format(1, 1).borders()).isEqualTo(new CellFormat.Borders(edge, null, null, edge));
        assertThat(editor.shown().format(2, 2).borders()).isEqualTo(new CellFormat.Borders(null, edge, edge, null));
        editor.undo();
        assertThat(editor.shown().format(1, 1)).isEqualTo(CellFormat.USUAL);
        assertThat(editor.book().canUndo()).isFalse();
    }

    @Test
    void eachSheetKeepsItsPlace() {
        editor.goTo("C3");
        editor.addSheet();
        assertThat(at()).isEqualTo("A1");
        editor.goTo("E5");
        editor.renameSheet("Costs");
        assertThat(at()).isEqualTo("E5");
        editor.moveSheet(-1);
        assertThat(at()).isEqualTo("E5");
        editor.showSheet(1);
        assertThat(at()).isEqualTo("C3");
        editor.deleteSheet();
        editor.deleteSheet();
        assertThat(said).hasSize(1);
        assertThat(editor.shown().name()).isEqualTo("Costs");
    }

    @Test
    void decimalsAndFinding() {
        put("A1", "1.5");
        editor.decimals(1);
        assertThat(shown("A1")).isEqualTo("1.50");
        editor.decimals(-2);
        assertThat(shown("A1")).isEqualTo("2");
        put("B7", "cat");
        put("A9", "a cat");
        Seek cat = new Seek("cat", false, false);
        editor.goTo("A1");
        assertThat(editor.find(cat, true)).isTrue();
        assertThat(at()).isEqualTo("B7");
        assertThat(editor.replace(cat, "dog")).isTrue();
        assertThat(at()).isEqualTo("A9");
        assertThat(editor.replaceAll(cat, "dog").count()).isEqualTo(1);
        assertThat(editor.find(cat, false)).isFalse();
        assertThat(shown("A9")).isEqualTo("a dog");
    }

    @Test
    void enterAfterTabStartsTheNextRow() {
        editor.select(2, 1, false);
        editor.next(true, false);
        editor.next(true, false);
        editor.next(false, false);
        assertThat(BookCommands.place(editor)).isEqualTo("B4");
        editor.next(true, false);
        editor.select(8, 5, false);
        editor.next(false, false);
        assertThat(BookCommands.place(editor)).isEqualTo("F10");
    }
}
