package com.dframework.office.swing;

import static org.assertj.core.api.Assertions.assertThat;

import com.dframework.core.applet.Recent;
import com.dframework.core.audit.AuditLog;
import com.dframework.office.OfficeInfo;
import com.dframework.office.answers.BookAnswers;
import com.dframework.office.numeri.Area;
import com.dframework.office.numeri.BookDesk;
import com.dframework.office.numeri.BookEditor;
import com.dframework.office.numeri.BookPages;
import com.dframework.office.numeri.Csv;
import com.dframework.office.numeri.Marks;
import com.dframework.office.numeri.Sight.Box;
import com.dframework.office.numeri.Workbook;
import com.dframework.swing.applet.DApplet;
import com.dframework.swing.nav.DOutlookBar;
import com.dframework.swing.plugin.DPluginPane;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.prefs.Preferences;
import javax.swing.JComponent;
import javax.swing.JToggleButton;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** DNumeri's Swing screen, used as a person would, with no window. */
class NumeriViewTest {

    @TempDir
    Path folder;

    private final BookAnswers answers = new BookAnswers();
    private final Clipboard clipboard = new Clipboard("test");
    private BookDesk desk;
    private NumeriView view;

    private interface Work {
        void run() throws Exception;
    }

    private static void onScreen(Work work) throws Exception {
        Throwable[] failed = new Throwable[1];
        SwingUtilities.invokeAndWait(() -> {
            try {
                work.run();
            } catch (Throwable e) {
                failed[0] = e;
            }
        });
        if (failed[0] != null) {
            throw new AssertionError(failed[0].getMessage(), failed[0]);
        }
    }

    @BeforeEach
    void open() throws Exception {
        onScreen(() -> {
            desk = new BookDesk(answers, new Recent(null));
            view = new NumeriView(desk, null, () -> clipboard);
            view.setSize(900, 600);
            layOut(view);
        });
    }

    private static void layOut(Container container) {
        container.doLayout();
        for (Component each : container.getComponents()) {
            if (each instanceof Container inside) {
                layOut(inside);
            }
        }
    }

    /** A Cartridge starts when it's first shown. Nothing is shown in a test. */
    private static void start(Container container) {
        for (Component each : container.getComponents()) {
            if (each instanceof DPluginPane pane) {
                pane.start();
            } else if (each instanceof Container inside) {
                start(inside);
            }
        }
    }

    private BookEditor editor() {
        return desk.shown().editor();
    }

    /** Types letters on the cells, or in the box over them once it's there. */
    private void type(String text) {
        for (char each : text.toCharArray()) {
            if (view.grid.typing()) {
                view.grid.typing.replaceSelection(String.valueOf(each));   // Swing gives keys only to what's showing
            } else {
                KeyEvent e = new KeyEvent(view.grid.cells, KeyEvent.KEY_TYPED, 0, 0, KeyEvent.VK_UNDEFINED, each);
                Arrays.stream(view.grid.cells.getKeyListeners()).forEach(listener -> listener.keyTyped(e));
            }
        }
    }

    private void press(int code, int modifiers) {
        if (view.grid.typing()) {
            KeyEvent e = new KeyEvent(view.grid.typing, KeyEvent.KEY_PRESSED, 0, modifiers, code, KeyEvent.CHAR_UNDEFINED);
            Arrays.stream(view.grid.typing.getKeyListeners()).forEach(listener -> listener.keyPressed(e));
            return;
        }
        KeyStroke keys = KeyStroke.getKeyStroke(code, modifiers);
        Object name = view.grid.cells.getInputMap(JComponent.WHEN_FOCUSED).get(keys);
        JComponent on = name == null ? view : view.grid.cells;
        name = name == null ? view.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).get(keys) : name;
        assertThat(name).as(keys.toString()).isNotNull();
        on.getActionMap().get(name).actionPerformed(null);
    }

    private void press(String keys) {
        KeyStroke stroke = Keys.of(keys);
        press(stroke.getKeyCode(), stroke.getModifiers() & ~0x3F);
    }

    private void enter(String text) {
        type(text);
        press(KeyEvent.VK_ENTER, 0);
    }

    private String shown(int row, int column) {
        return editor().book().shown(editor().sheet(), row, column, editor().marks());
    }

    private void mouse(int id, double x, double y, int clicks, int modifiers) {
        view.grid.cells.dispatchEvent(new MouseEvent(view.grid.cells, id, 0, modifiers | InputEvent.BUTTON1_DOWN_MASK, (int) x, (int) y, clicks, false, MouseEvent.BUTTON1));
    }

    private void click(int row, int column, int clicks) {
        Box box = view.grid.sight().cell(row, column);
        mouse(MouseEvent.MOUSE_PRESSED, box.x() + 10, box.y() + 10, clicks, 0);
        mouse(MouseEvent.MOUSE_RELEASED, box.x() + 10, box.y() + 10, clicks, 0);
    }

    private void drag(int row, int column, int toRow, int toColumn) {
        Box from = view.grid.sight().cell(row, column);
        Box to = view.grid.sight().cell(toRow, toColumn);
        mouse(MouseEvent.MOUSE_PRESSED, from.x() + 10, from.y() + 10, 1, 0);
        mouse(MouseEvent.MOUSE_DRAGGED, to.x() + 10, to.y() + 10, 1, 0);
        mouse(MouseEvent.MOUSE_RELEASED, to.x() + 10, to.y() + 10, 1, 0);
    }

    private BufferedImage picture() {
        BufferedImage image = new BufferedImage(view.grid.cells.getWidth(), view.grid.cells.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        view.grid.cells.paint(g);
        g.dispose();
        return image;
    }

    @Test
    void typingAndMoving() throws Exception {
        onScreen(() -> {
            enter("12");
            enter("30");
            enter("=SUM(A1:A2)");
            assertThat(shown(2, 0)).isEqualTo("42");
            type("7");
            press(KeyEvent.VK_RIGHT, 0);
            assertThat(shown(3, 0)).isEqualTo("7");
            assertThat(editor().column()).isEqualTo(1);
            type("no");
            press(KeyEvent.VK_ESCAPE, 0);
            assertThat(shown(3, 1)).isEmpty();
            click(2, 0, 1);
            assertThat(view.formula.getText()).isEqualTo("=SUM(A1:A2)");
            assertThat(view.place.getText()).isEqualTo("A3");
            press("DELETE");
            assertThat(shown(2, 0)).isEmpty();
            press("Shortcut+Z");
            assertThat(shown(2, 0)).isEqualTo("42");
        });
    }

    @Test
    void pointingAtCellsAndAnotherSheet() throws Exception {
        onScreen(() -> {
            enter("5");
            enter("6");
            type("=SUM(");
            drag(0, 0, 1, 0);
            assertThat(view.formula.getText()).isEqualTo("=SUM(A1:A2");
            type(")");
            press(KeyEvent.VK_ENTER, 0);
            assertThat(shown(2, 0)).isEqualTo("11");
            press("Shift+F11");
            assertThat(editor().sheet()).isEqualTo(1);
            type("=");
            ((JToggleButton) view.sheets.getComponent(0)).doClick();
            assertThat(view.grid.typing()).isTrue();
            click(2, 0, 1);
            assertThat(view.formula.getText()).isEqualTo("=Sheet1!A3");
            assertThat(view.grid.finish()).isTrue();
            assertThat(editor().sheet()).isEqualTo(1);
            assertThat(shown(0, 0)).isEqualTo("11");
        });
    }

    @Test
    void whatCantBeReadStaysToBePutRight() throws Exception {
        onScreen(() -> {
            type("=SUM((");
            press(KeyEvent.VK_ENTER, 0);
            assertThat(view.grid.typing()).isTrue();
            assertThat(view.grid.typing.getText()).isEqualTo("=SUM((");
            assertThat(answers.said).hasSize(1);
            assertThat(view.mayLeave()).isFalse();
            press(KeyEvent.VK_ESCAPE, 0);
            assertThat(view.mayLeave()).isTrue();
        });
    }

    /** Saving in the middle of typing saves what's been typed. */
    @Test
    void savingFinishesTheTyping() throws Exception {
        onScreen(() -> {
            Path file = folder.resolve("a.csv");
            answers.files.add(file);
            type("halfway");
            view.run(view.commands().save);
            assertThat(Files.readString(file)).isEqualTo("halfway\r\n");
            assertThat(view.tabs.getTitleAt(0)).isEqualTo("a.csv");
        });
    }

    @Test
    void theClipboard() throws Exception {
        onScreen(() -> {
            enter("3");
            enter("=A1*2");
            click(1, 0, 1);
            press("Shortcut+C");
            assertThat(clipboard.getData(DataFlavor.stringFlavor)).isEqualTo("6\n");
            click(1, 1, 1);
            press("Shortcut+V");
            assertThat(view.formula.getText()).isEqualTo("=B1*2");
            click(1, 2, 1);
            press("Shortcut+Shift+V");
            assertThat(view.formula.getText()).isEqualTo("6");
            clipboard.setContents(new StringSelection("a\tb\nc\td"), null);
            press("Shortcut+V");
            assertThat(shown(2, 3)).isEqualTo("d");
            assertThat(editor().area().name()).isEqualTo("C2:D3");
        });
    }

    @Test
    void theMouse() throws Exception {
        onScreen(() -> {
            drag(1, 1, 4, 3);
            assertThat(editor().area().name()).isEqualTo("B2:D5");
            mouse(MouseEvent.MOUSE_PRESSED, view.grid.sight().cell(0, 2).x() + 30, 5, 1, 0);
            assertThat(editor().area()).isEqualTo(Area.columns(2, 2));
            Box first = view.grid.sight().cell(0, 0);
            double edge = first.x() + first.wide() - 1;
            mouse(MouseEvent.MOUSE_PRESSED, edge, 5, 1, 0);
            mouse(MouseEvent.MOUSE_DRAGGED, edge + 40, 5, 1, 0);
            mouse(MouseEvent.MOUSE_RELEASED, edge + 40, 5, 1, 0);
            assertThat(editor().shown().width(0)).isBetween(93.0, 95.0);
            click(0, 0, 1);
            enter("something much longer than the column");
            mouse(MouseEvent.MOUSE_PRESSED, view.grid.sight().cell(0, 1).x() - 1, 5, 2, 0);
            assertThat(editor().shown().width(0)).isGreaterThan(150);
            click(0, 0, 2);
            assertThat(view.grid.typing()).isTrue();
        });
    }

    @Test
    void goingFarAndComingBack() throws Exception {
        onScreen(() -> {
            view.place.setText("ZZ90000");
            view.place.postActionEvent();
            assertThat(view.grid.sight().cell(89_999, 701)).isNotNull();
            picture();
            press(KeyEvent.VK_HOME, Keys.shortcut());
            assertThat(view.grid.sight().cell(0, 0)).isNotNull();
            view.place.setText("nowhere");
            view.place.postActionEvent();
            assertThat(view.note.getText()).contains("no cell called");
            assertThat(view.place.getText()).isEqualTo("A1");
        });
    }

    @Test
    void frozenRowsStay() throws Exception {
        onScreen(() -> {
            enter("heading");
            view.commands().freeze.run().run();
            assertThat(editor().shown().frozenRows()).isEqualTo(1);
            view.place.setText("A500");
            view.place.postActionEvent();
            assertThat(view.grid.sight().cell(0, 0)).isNotNull();
            assertThat(view.grid.sight().cell(499, 0)).isNotNull();
            picture();
        });
    }

    @Test
    void theBarsShowTheCell() throws Exception {
        onScreen(() -> {
            type("0.5");
            press(KeyEvent.VK_ENTER, 0);
            click(0, 0, 1);
            view.shape.setSelectedIndex(6);
            assertThat(shown(0, 0)).isEqualTo("50.0%");
            view.buttons.get(view.commands().effects.getFirst()).doClick();
            assertThat(editor().look().bold()).isTrue();
            assertThat(view.buttons.get(view.commands().effects.getFirst()).isSelected()).isTrue();
            click(1, 0, 1);
            assertThat(view.shape.getSelectedIndex()).isZero();
            assertThat(view.buttons.get(view.commands().effects.getFirst()).isSelected()).isFalse();
            drag(0, 0, 2, 0);
            assertThat(view.status.getText()).startsWith("Sum 50.0%");
            assertThat(view.menuItems()).hasSizeGreaterThan(8);
        });
    }

    @Test
    void findingAndReplacing() throws Exception {
        onScreen(() -> {
            enter("cat");
            enter("dog");
            enter("cat");
            view.commands().find.run().run();
            assertThat(view.finding.isVisible()).isTrue();
            view.findWords.setText("cat");
            view.findNext(true);
            assertThat(editor().row()).isZero();
            view.replaceWith.setText("cow");
            view.replaceAll();
            assertThat(view.note.getText()).isEqualTo("Replaced it in 2 cells.");
            view.findNext(true);
            assertThat(view.note.getText()).contains("There's no \u201ccat\u201d");
        });
    }

    @Test
    void theForms() throws Exception {
        onScreen(() -> {
            NumeriAsks.CsvForm csv = new NumeriAsks.CsvForm("a;1,5\nb;2,5\n".getBytes(StandardCharsets.UTF_8), Csv.guess("a;1,5\nb;2,5\n".getBytes(StandardCharsets.UTF_8)));
            assertThat(csv.preview.getColumnCount()).isEqualTo(2);
            csv.decimal.setSelectedIndex(1);
            assertThat(csv.form().decimal()).isEqualTo(Marks.COMMA);
            assertThat(csv.form().order()).isNull();
            csv.separator.setSelectedIndex(2);
            assertThat(csv.preview.getColumnCount()).isEqualTo(1);
            NumeriAsks.SortForm sort = new NumeriAsks.SortForm(new Area(0, 2, 5, 4), List.of("x", "y", ""));
            assertThat(sort.sorting()).isEqualTo(new BookDesk.Sorting(List.of(new Workbook.Order(2, false)), false));
            sort.columns.get(1).setSelectedIndex(3);
            sort.ways.get(1).setSelectedIndex(1);
            assertThat(sort.sorting().by()).containsExactly(new Workbook.Order(2, false), new Workbook.Order(4, true));
            assertThat(new NumeriAsks.PageForm(BookPages.Setup.USUAL).setup()).isEqualTo(BookPages.Setup.USUAL);
        });
    }

    /** New makes a document or a workbook, whichever program is on the screen. */
    @Test
    void theFileMenuIsForWhicheverIsOnTheScreen() throws Exception {
        onScreen(() -> {
            DApplet applet = new DApplet(OfficeInfo.deck(null), () -> List.of(new VerbaCartridge(), new NumeriCartridge()), AuditLog.inMemory(),
                    Preferences.userRoot().node("dframework-test/" + UUID.randomUUID()));
            try {
                String[] used = new String[1];
                start(applet.frame().getContentPane());
                List<DOutlookBar.Item> items = applet.bar().getGroups().getFirst().getItems();
                applet.bar().setSelectedItem(items.getFirst());
                OfficeApp.use(applet, verba -> used[0] = "verba", numeri -> used[0] = "numeri");
                assertThat(used[0]).isEqualTo("verba");
                applet.bar().setSelectedItem(items.getLast());
                assertThat(applet.goTo(NumeriView.class)).isPresent();
                OfficeApp.use(applet, verba -> used[0] = "verba", numeri -> used[0] = "numeri");
                assertThat(used[0]).isEqualTo("numeri");
                applet.goTo(VerbaView.class);
                OfficeApp.use(applet, verba -> used[0] = "verba", numeri -> used[0] = "numeri");
                assertThat(used[0]).isEqualTo("verba");
            } finally {
                applet.dispose();
            }
        });
    }

    /** A letter, an answer and the drawing, with 100,000 filled cells and 10,000 formulas. */
    @Test
    void aLargeSheetIsComfortable() throws Exception {
        onScreen(() -> {
            StringBuilder csv = new StringBuilder();
            for (int row = 0; row < 10_000; row++) {
                for (int column = 0; column < 10; column++) {
                    csv.append(column == 0 ? "" : ",").append(row * column % 977);
                }
                csv.append('\n');
            }
            desk.open(Files.writeString(folder.resolve("big.csv"), csv));
            editor().goTo("K1");
            desk.type("=SUM(A1:J1)*2");
            editor().goTo("K1:K10000");
            editor().fillDown();
            double[] times = new double[60];
            for (int i = 0; i < times.length; i++) {
                editor().select(5000 + i, 3, false);
                long start = System.nanoTime();
                enter("7");
                picture();
                times[i] = (System.nanoTime() - start) / 1e6;
                assertThat(shown(5000 + i, 3)).isEqualTo("7");
            }
            double[] late = Arrays.copyOfRange(times, 20, times.length);
            Arrays.sort(late);
            System.out.printf("Swing, 100,000 cells and 10,000 formulas: a value with its drawing %.1f ms, and the slowest in twenty %.1f ms%n", late[late.length / 2],
                    late[late.length * 19 / 20]);
            assertThat(late[late.length / 2]).isLessThan(150);
        });
    }
}
