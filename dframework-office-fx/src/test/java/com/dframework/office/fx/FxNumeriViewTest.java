package com.dframework.office.fx;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.dframework.core.applet.Recent;
import com.dframework.core.audit.AuditLog;
import com.dframework.fx.applet.FxApplet;
import com.dframework.fx.nav.DOutlookBar;
import com.dframework.fx.plugin.FxPluginPane;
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
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.prefs.Preferences;
import javafx.application.Platform;
import javafx.event.ActionEvent;
import javafx.event.EventType;
import javafx.geometry.Point2D;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.ToggleButton;
import javafx.scene.image.WritableImage;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** DNumeri's JavaFX screen, used as a person would, with no window. */
class FxNumeriViewTest {

    private static final boolean MAC = System.getProperty("os.name", "").startsWith("Mac");

    @TempDir
    Path folder;

    private final BookAnswers answers = new BookAnswers();
    private BookDesk desk;
    private FxNumeriView view;
    private Scene scene;

    private interface Work {
        void run() throws Exception;
    }

    @BeforeAll
    static void start() throws InterruptedException {
        System.setProperty("java.awt.headless", "true");
        CountDownLatch started = new CountDownLatch(1);
        try {
            Platform.startup(started::countDown);
        } catch (IllegalStateException e) {
            started.countDown();   // another test started it
        } catch (UnsupportedOperationException e) {
            assumeTrue(false, "there's no screen for JavaFX");
        }
        assertThat(started.await(30, TimeUnit.SECONDS)).isTrue();
        Platform.setImplicitExit(false);
    }

    private static void onFx(Work work) throws Exception {
        FutureTask<Void> task = new FutureTask<>(() -> {
            work.run();
            return null;
        });
        Platform.runLater(task);
        task.get(120, TimeUnit.SECONDS);
    }

    @BeforeEach
    void open() throws Exception {
        onFx(() -> {
            desk = new BookDesk(answers, new Recent(null));
            view = new FxNumeriView(desk, null);
            scene = new Scene(view, 900, 600);
            scene.snapshot(null);
        });
        onFx(view.grid::requestFocus);
    }

    /** A Cartridge starts when it's first shown. Nothing is shown in a test. */
    private static void start(Node node) {
        if (node instanceof FxPluginPane pane) {
            pane.start();
        } else if (node instanceof Parent parent) {
            parent.getChildrenUnmodifiable().forEach(FxNumeriViewTest::start);
        }
    }

    private BookEditor editor() {
        return desk.shown().editor();
    }

    private Node typedIn() {
        return view.grid.typing() ? view.grid.typing : view.grid;
    }

    private void type(String text) {
        text.codePoints().mapToObj(Character::toString).forEach(each -> typedIn().fireEvent(
                new KeyEvent(KeyEvent.KEY_TYPED, each, "", KeyCode.UNDEFINED, false, false, false, false)));
    }

    /** With Ctrl, or Cmd on a Mac. */
    private void press(KeyCode code, boolean shortcut, boolean shift) {
        typedIn().fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, shift, shortcut && !MAC, false, shortcut && MAC));
    }

    private void enter(String text) {
        type(text);
        press(KeyCode.ENTER, false, false);
    }

    private String shown(int row, int column) {
        return editor().book().shown(editor().sheet(), row, column, editor().marks());
    }

    private void mouse(EventType<MouseEvent> what, double x, double y, int clicks) {
        Point2D at = view.grid.localToScene(x, y);
        view.grid.fireEvent(new MouseEvent(what, at.getX(), at.getY(), at.getX(), at.getY(), MouseButton.PRIMARY, clicks, false, false, false, false, true, false,
                false, true, false, false, null));
    }

    private void click(int row, int column, int clicks) {
        Box box = view.grid.sight().cell(row, column);
        mouse(MouseEvent.MOUSE_PRESSED, box.x() + 10, box.y() + 10, clicks);
        mouse(MouseEvent.MOUSE_RELEASED, box.x() + 10, box.y() + 10, clicks);
    }

    private void drag(int row, int column, int toRow, int toColumn) {
        Box from = view.grid.sight().cell(row, column);
        Box to = view.grid.sight().cell(toRow, toColumn);
        mouse(MouseEvent.MOUSE_PRESSED, from.x() + 10, from.y() + 10, 1);
        mouse(MouseEvent.MOUSE_DRAGGED, to.x() + 10, to.y() + 10, 1);
        mouse(MouseEvent.MOUSE_RELEASED, to.x() + 10, to.y() + 10, 1);
    }

    @Test
    void typingAndMoving() throws Exception {
        onFx(() -> {
            enter("12");
            enter("30");
            enter("=SUM(A1:A2)");
            assertThat(shown(2, 0)).isEqualTo("42");
            type("7");
            press(KeyCode.RIGHT, false, false);
            assertThat(shown(3, 0)).isEqualTo("7");
            assertThat(editor().column()).isEqualTo(1);
            type("no");
            press(KeyCode.ESCAPE, false, false);
            assertThat(shown(3, 1)).isEmpty();
            click(2, 0, 1);
            assertThat(view.formula.getText()).isEqualTo("=SUM(A1:A2)");
            assertThat(view.place.getText()).isEqualTo("A3");
            press(KeyCode.DELETE, false, false);
            assertThat(shown(2, 0)).isEmpty();
            press(KeyCode.Z, true, false);
            assertThat(shown(2, 0)).isEqualTo("42");
        });
    }

    @Test
    void pointingAtCellsAndAnotherSheet() throws Exception {
        onFx(() -> {
            enter("5");
            enter("6");
            type("=SUM(");
            drag(0, 0, 1, 0);
            assertThat(view.formula.getText()).isEqualTo("=SUM(A1:A2");
            type(")");
            press(KeyCode.ENTER, false, false);
            assertThat(shown(2, 0)).isEqualTo("11");
            press(KeyCode.F11, false, true);
            assertThat(editor().sheet()).isEqualTo(1);
            type("=");
            ((ToggleButton) view.sheets.getChildren().getFirst()).fire();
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
        onFx(() -> {
            type("=SUM((");
            press(KeyCode.ENTER, false, false);
            assertThat(view.grid.typing()).isTrue();
            assertThat(view.grid.typing.getText()).isEqualTo("=SUM((");
            assertThat(answers.said).hasSize(1);
            assertThat(view.mayLeave()).isFalse();
            press(KeyCode.ESCAPE, false, false);
            assertThat(view.mayLeave()).isTrue();
        });
    }

    /** Saving in the middle of typing saves what's been typed. */
    @Test
    void savingFinishesTheTyping() throws Exception {
        onFx(() -> {
            Path file = folder.resolve("a.csv");
            answers.files.add(file);
            type("halfway");
            view.run(view.commands().save);
            assertThat(Files.readString(file)).isEqualTo("halfway\r\n");
            assertThat(view.tabs.getTabs().getFirst().getText()).isEqualTo("a.csv");
        });
    }

    @Test
    void theClipboard() throws Exception {
        onFx(() -> {
            enter("3");
            enter("=A1*2");
            click(1, 0, 1);
            press(KeyCode.C, true, false);
            assertThat(Clipboard.getSystemClipboard().getString()).isEqualTo("6\n");
            click(1, 1, 1);
            press(KeyCode.V, true, false);
            assertThat(view.formula.getText()).isEqualTo("=B1*2");
            click(1, 2, 1);
            press(KeyCode.V, true, true);
            assertThat(view.formula.getText()).isEqualTo("6");
            ClipboardContent content = new ClipboardContent();
            content.putString("a\tb\nc\td");
            Clipboard.getSystemClipboard().setContent(content);
            press(KeyCode.V, true, false);
            assertThat(shown(2, 3)).isEqualTo("d");
            assertThat(editor().area().name()).isEqualTo("C2:D3");
        });
    }

    @Test
    void theMouse() throws Exception {
        onFx(() -> {
            drag(1, 1, 4, 3);
            assertThat(editor().area().name()).isEqualTo("B2:D5");
            mouse(MouseEvent.MOUSE_PRESSED, view.grid.sight().cell(0, 2).x() + 30, 5, 1);
            assertThat(editor().area()).isEqualTo(Area.columns(2, 2));
            Box first = view.grid.sight().cell(0, 0);
            double edge = first.x() + first.wide() - 1;
            mouse(MouseEvent.MOUSE_PRESSED, edge, 5, 1);
            mouse(MouseEvent.MOUSE_DRAGGED, edge + 40, 5, 1);
            mouse(MouseEvent.MOUSE_RELEASED, edge + 40, 5, 1);
            assertThat(editor().shown().width(0)).isBetween(93.0, 95.0);
            click(0, 0, 1);
            enter("something much longer than the column");
            mouse(MouseEvent.MOUSE_PRESSED, view.grid.sight().cell(0, 1).x() - 1, 5, 2);
            assertThat(editor().shown().width(0)).isGreaterThan(150);
            click(0, 0, 2);
            assertThat(view.grid.typing()).isTrue();
        });
    }

    @Test
    void goingFarAndComingBack() throws Exception {
        onFx(() -> {
            view.place.setText("ZZ90000");
            view.place.fireEvent(new ActionEvent());
            assertThat(view.grid.sight().cell(89_999, 701)).isNotNull();
            scene.snapshot(null);
            press(KeyCode.HOME, true, false);
            assertThat(view.grid.sight().cell(0, 0)).isNotNull();
            view.place.setText("nowhere");
            view.place.fireEvent(new ActionEvent());
            assertThat(view.note.getText()).contains("no cell called");
            assertThat(view.place.getText()).isEqualTo("A1");
        });
    }

    @Test
    void frozenRowsStay() throws Exception {
        onFx(() -> {
            enter("heading");
            view.commands().freeze.run().run();
            assertThat(editor().shown().frozenRows()).isEqualTo(1);
            view.place.setText("A500");
            view.place.fireEvent(new ActionEvent());
            assertThat(view.grid.sight().cell(0, 0)).isNotNull();
            assertThat(view.grid.sight().cell(499, 0)).isNotNull();
            scene.snapshot(null);
        });
    }

    @Test
    void theBarsShowTheCell() throws Exception {
        onFx(() -> {
            type("0.5");
            press(KeyCode.ENTER, false, false);
            click(0, 0, 1);
            view.shape.getSelectionModel().select(6);
            assertThat(shown(0, 0)).isEqualTo("50.0%");
            view.buttons.get(view.commands().effects.getFirst()).fire();
            assertThat(editor().look().bold()).isTrue();
            assertThat(((ToggleButton) view.buttons.get(view.commands().effects.getFirst())).isSelected()).isTrue();
            click(1, 0, 1);
            assertThat(view.shape.getSelectionModel().getSelectedIndex()).isZero();
            assertThat(((ToggleButton) view.buttons.get(view.commands().effects.getFirst())).isSelected()).isFalse();
            drag(0, 0, 2, 0);
            assertThat(view.status.getText()).startsWith("Sum 50.0%");
            assertThat(view.menuItems()).hasSizeGreaterThan(8);
        });
    }

    @Test
    void findingAndReplacing() throws Exception {
        onFx(() -> {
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
        onFx(() -> {
            FxNumeriAsks.CsvForm csv = new FxNumeriAsks.CsvForm("a;1,5\nb;2,5\n".getBytes(StandardCharsets.UTF_8), Csv.guess("a;1,5\nb;2,5\n".getBytes(StandardCharsets.UTF_8)));
            assertThat(csv.preview.getColumns()).hasSize(2);
            csv.decimal.getSelectionModel().select(1);
            assertThat(csv.form().decimal()).isEqualTo(Marks.COMMA);
            assertThat(csv.form().order()).isNull();
            csv.separator.getSelectionModel().select(2);
            assertThat(csv.preview.getColumns()).hasSize(1);
            FxNumeriAsks.SortForm sort = new FxNumeriAsks.SortForm(new Area(0, 2, 5, 4), List.of("x", "y", ""));
            assertThat(sort.sorting()).isEqualTo(new BookDesk.Sorting(List.of(new Workbook.Order(2, false)), false));
            sort.columns.get(1).getSelectionModel().select(3);
            sort.ways.get(1).getSelectionModel().select(1);
            assertThat(sort.sorting().by()).containsExactly(new Workbook.Order(2, false), new Workbook.Order(4, true));
            assertThat(new FxNumeriAsks.PageForm(BookPages.Setup.USUAL).setup()).isEqualTo(BookPages.Setup.USUAL);
        });
    }

    /** New makes a document or a workbook, whichever program is on the screen. */
    @Test
    void theFileMenuIsForWhicheverIsOnTheScreen() throws Exception {
        onFx(() -> {
            FxApplet applet = new FxApplet(OfficeInfo.deck(null), () -> List.of(new FxVerbaCartridge(), new FxNumeriCartridge()), AuditLog.inMemory(),
                    Preferences.userRoot().node("dframework-test/" + UUID.randomUUID()));
            try {
                String[] used = new String[1];
                start(applet.stage().getScene().getRoot());
                List<DOutlookBar.Item> items = applet.bar().getGroups().getFirst().getItems();
                applet.bar().setSelectedItem(items.getFirst());
                OfficeFxApp.use(applet, verba -> used[0] = "verba", numeri -> used[0] = "numeri");
                assertThat(used[0]).isEqualTo("verba");
                applet.bar().setSelectedItem(items.getLast());
                OfficeFxApp.use(applet, verba -> used[0] = "verba", numeri -> used[0] = "numeri");
                assertThat(used[0]).isEqualTo("numeri");
                applet.bar().setSelectedItem(items.getFirst());
                OfficeFxApp.use(applet, verba -> used[0] = "verba", numeri -> used[0] = "numeri");
                assertThat(used[0]).isEqualTo("verba");
            } finally {
                applet.dispose();
            }
        });
    }

    /** A value, its formulas and the drawing, with 100,000 filled cells and 10,000 formulas. */
    @Test
    void aLargeSheetIsComfortable() throws Exception {
        StringBuilder csv = new StringBuilder();
        for (int row = 0; row < 10_000; row++) {
            for (int column = 0; column < 10; column++) {
                csv.append(column == 0 ? "" : ",").append(row * column % 977);
            }
            csv.append('\n');
        }
        Path file = Files.writeString(folder.resolve("big.csv"), csv);
        double[] times = new double[60];
        double[] idle = {0};
        onFx(() -> {
            desk.open(file);
            editor().goTo("K1");
            desk.type("=SUM(A1:J1)*2");
            editor().goTo("K1:K10000");
            editor().fillDown();
            WritableImage screen = scene.snapshot(null);
            for (int i = 0; i < times.length; i++) {
                editor().select(5000 + i, 3, false);
                long start = System.nanoTime();
                enter("7");
                scene.snapshot(screen);
                times[i] = (System.nanoTime() - start) / 1e6;
                assertThat(shown(5000 + i, 3)).isEqualTo("7");
            }
            long start = System.nanoTime();
            for (int i = 0; i < 40; i++) {
                scene.snapshot(screen);
            }
            idle[0] = (System.nanoTime() - start) / 1e6 / 40;
        });
        double[] late = Arrays.copyOfRange(times, 20, times.length);
        Arrays.sort(late);
        System.out.printf("JavaFX, 100,000 cells and 10,000 formulas: a value with the whole window drawn %.1f ms, the slowest in twenty %.1f ms, and the window without one %.1f ms%n",
                late[late.length / 2], late[late.length * 19 / 20], idle[0]);
        assertThat(late[late.length / 2]).isLessThan(250);
    }
}
