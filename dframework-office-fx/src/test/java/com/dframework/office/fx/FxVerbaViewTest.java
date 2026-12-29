package com.dframework.office.fx;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.dframework.core.applet.Recent;
import com.dframework.core.audit.AuditLog;
import com.dframework.fx.applet.FxApplet;
import com.dframework.fx.nav.DOutlookBar;
import com.dframework.office.OfficeInfo;
import com.dframework.office.answers.Answers;
import com.dframework.office.answers.Papers;
import com.dframework.office.verba.Clipped;
import com.dframework.office.verba.Desk;
import com.dframework.office.verba.Doc;
import com.dframework.office.verba.DocFile;
import com.dframework.office.verba.Editor;
import com.dframework.office.verba.PageLayout.Box;
import com.dframework.office.verba.PageSetup;
import com.dframework.office.verba.PageSetup.Paper;
import com.dframework.office.verba.Style;
import com.dframework.office.verba.TextForm;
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
import javafx.event.EventType;
import javafx.geometry.Point2D;
import javafx.scene.Group;
import javafx.scene.Scene;
import javafx.scene.SnapshotParameters;
import javafx.scene.image.WritableImage;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** DVerba's JavaFX screen, used as a person would, with no window. */
class FxVerbaViewTest {

    private static final boolean MAC = System.getProperty("os.name", "").startsWith("Mac");

    @TempDir
    Path folder;

    private final Answers answers = new Answers();
    private Desk desk;
    private FxVerbaView view;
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
            desk = new Desk(answers, Recent.in(folder));
            view = new FxVerbaView(desk, null);
            scene = new Scene(view, 880, 560);
            scene.snapshot(null);
        });
        onFx(view.page::requestFocus);
    }

    private Editor editor() {
        return desk.shown().editor();
    }

    private void type(String text) {
        text.codePoints().mapToObj(Character::toString).forEach(each -> view.page.fireEvent(
                new KeyEvent(KeyEvent.KEY_TYPED, each, "", KeyCode.UNDEFINED, false, false, false, false)));
    }

    /** With Ctrl, or Cmd on a Mac. */
    private void press(KeyCode code, boolean shortcut, boolean shift) {
        view.page.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, shift, shortcut && !MAC, false, shortcut && MAC));
    }

    private void press(KeyCode code) {
        press(code, true, false);
    }

    private void mouse(EventType<MouseEvent> what, double x, double y, int clicks) {
        Point2D at = view.page.localToScene(x, y);
        view.page.fireEvent(new MouseEvent(what, at.getX(), at.getY(), at.getX(), at.getY(), MouseButton.PRIMARY, clicks, false, false, false, false, true, false,
                false, true, false, false, null));
    }

    @Test
    void writingWithTheKeyboardAndTheBar() throws Exception {
        onFx(() -> {
            type("Caf\u00e9 \u0395\u03bb\u03bb\u03ac\u03b4\u03b1 ");
            press(KeyCode.B);
            type("bold");
            press(KeyCode.B);
            press(KeyCode.ENTER, false, false);
            view.style.setValue(Style.HEADING_1.label());
            type("Title \ud83d\ude00");
            assertThat(editor().doc().text()).isEqualTo("Caf\u00e9 \u0395\u03bb\u03bb\u03ac\u03b4\u03b1 bold\nTitle \ud83d\ude00");
            assertThat(editor().doc().paragraphs().get(1).style()).isEqualTo(Style.HEADING_1);
            assertThat(view.size.getValue()).isEqualTo("20");
            assertThat(view.tabs.getTabs().getFirst().getText()).isEqualTo("\u2022 Untitled");
            press(KeyCode.Z);
            press(KeyCode.A);
            assertThat(editor().selected()).isTrue();
            view.size.setValue("14,5");
            assertThat(editor().now().look().size()).isEqualTo(14.5);
            view.size.setValue("large");
            assertThat(view.size.getValue()).as("what isn't a size does nothing").isEqualTo("14.5");
            view.buttons.get(view.commands().aligns.get(1)).fire();
            assertThat(view.buttons.get(view.commands().aligns.get(1)).getPseudoClassStates()).anyMatch(each -> each.getPseudoClassName().equals("selected"));
            view.count();
            assertThat(view.status.getText()).startsWith("Page 1 of 1").contains("selected").endsWith("Rich Text");
            assertThat(view.menuItems()).hasSize(7).noneMatch(javafx.scene.control.MenuItem::isDisable);
        });
    }

    @Test
    void theMouseAndTheTabs() throws Exception {
        onFx(() -> {
            type("one two three");
            WritableImage before = scene.snapshot(null);
            Box two = view.page.stack().shown(view.page.stack().layout().caret(5));
            mouse(MouseEvent.MOUSE_PRESSED, two.x(), two.y() + 5, 2);
            mouse(MouseEvent.MOUSE_RELEASED, two.x(), two.y() + 5, 2);
            assertThat(editor().copied().text().strip()).isEqualTo("two");
            Point2D at = view.page.localToScene(two.x() + 1, two.y() + 1);
            assertThat(before.getPixelReader().getArgb((int) at.getX(), (int) at.getY())).isEqualTo(0xFFFFFFFF);
            assertThat(scene.snapshot(null).getPixelReader().getArgb((int) at.getX(), (int) at.getY())).as("what's selected is shown").isNotEqualTo(0xFFFFFFFF);
            press(KeyCode.N);
            assertThat(view.tabs.getTabs()).hasSize(2);
            type("second");
            view.tabs.getSelectionModel().select(0);
            assertThat(editor().doc().text()).isEqualTo("one two three");
            answers.choices.add(-1);
            press(KeyCode.W);
            assertThat(view.tabs.getTabs()).as("cancelled").hasSize(2);
            answers.choices.add(1);
            press(KeyCode.W);
            assertThat(view.tabs.getTabs()).hasSize(1);
            assertThat(editor().doc().text()).isEqualTo("second");
        });
    }

    @Test
    void whatsSavedHereIsWhatOpens() throws Exception {
        onFx(() -> {
            type("Words ");
            press(KeyCode.I);
            type("leaning");
            answers.files.add(Files.write(folder.resolve("photo.jpg"), Papers.photo("jpg", 60, 40, 1)));
            view.buttons.get(view.commands().picture).fire();
            Path file = folder.resolve("letter.rtf");
            answers.files.add(file);
            press(KeyCode.S);
            assertThat(DocFile.open(file).doc()).isEqualTo(editor().doc());
            assertThat(view.tabs.getTabs().getFirst().getText()).isEqualTo("letter.rtf");
            Doc was = editor().doc();
            press(KeyCode.N);
            answers.files.add(file);
            press(KeyCode.O);
            assertThat(editor().doc()).isEqualTo(was);
            answers.files.add(folder.resolve("letter.pdf"));
            press(KeyCode.E, true, true);
            assertThat(Files.size(folder.resolve("letter.pdf"))).isGreaterThan(1000);
        });
    }

    /** What's put on the clipboard. The computer's own one belongs to whoever is using it, so a test leaves it alone. */
    @Test
    void whatsCopiedSuitsOtherPrograms() throws Exception {
        onFx(() -> {
            type("plain ");
            press(KeyCode.B);
            type("bold");
            press(KeyCode.A);
            var content = FxClips.content(editor().copied());
            assertThat(content.getString()).isEqualTo("plain bold");
            assertThat(content.getHtml()).contains("bold");
            assertThat(DocFile.read(content.getRtf().getBytes(StandardCharsets.US_ASCII), "x.rtf").doc().text()).isEqualTo("plain bold");
            WritableImage image = new WritableImage(20, 10);
            image.getPixelWriter().setArgb(3, 3, 0xFFFF0000);
            desk.paste(new Clipped(null, null, null, null, FxClips.picture(image), null));
            assertThat(editor().doc().text()).isEqualTo("\uFFFC");
        });
    }

    @Test
    void findingAndReplacing() throws Exception {
        onFx(() -> {
            type("cat dog cat");
            press(KeyCode.F);
            assertThat(view.finding.isVisible()).isTrue();
            view.findWords.setText("cat");
            view.findNext(true);
            assertThat(editor().from()).isZero();
            view.findWords.setText("bird");
            view.findNext(true);
            assertThat(view.note.getText()).contains("There's no \u201cbird\u201d");
        });
    }

    @Test
    void aDamagedPictureStopsNothing() throws Exception {
        onFx(() -> {
            type("before ");
            editor().insert(Papers.damaged());
            type(" after");
            scene.snapshot(null);
            press(KeyCode.ENTER, false, false);
            type("still typing");
            scene.snapshot(null);
            Group paper = PaperPen.page(editor().layout(), 0);
            new Scene(paper);
            WritableImage printed = paper.snapshot(new SnapshotParameters(), null);
            Box box = editor().layout().picture(7).orElseThrow();
            assertThat(printed.getPixelReader().getArgb((int) box.x() + 4, (int) box.y() + 4)).isEqualTo(0xFFEFEFEF);
            assertThat(printed.getWidth()).isBetween(595.0, 597.0);
        });
    }

    @Test
    void thePagesFormSaysWhatItWasToldAndChangesOnlyThat() throws Exception {
        onFx(() -> {
            PageSetup odd = new PageSetup(500, 700, 71, 72, 73, 74);
            assertThat(new FxAsks.PageForm(odd).page()).isEqualTo(odd);
            FxAsks.PageForm form = new FxAsks.PageForm(PageSetup.A4);
            assertThat(form.page()).isEqualTo(PageSetup.A4);
            form.paper.setValue(Paper.LETTER.label());
            form.way.getSelectionModel().select(1);
            form.margins.get(0).getValueFactory().setValue(1.0);
            PageSetup page = form.page();
            assertThat(page.width()).isEqualTo(792);
            assertThat(page.top()).isBetween(28.3, 28.4);
            assertThat(page.left()).isEqualTo(72);
            FxPrinting.Form print = new FxPrinting.Form(List.of(), null, 7);
            print.from.getValueFactory().setValue(5);
            print.to.getValueFactory().setValue(2);
            assertThat(print.choice()).isEqualTo(new FxPrinting.Choice(null, 2, 5, 1));
            assertThat(FxPrinting.paper(PageSetup.A4, List.of(javafx.print.Paper.NA_LETTER, javafx.print.Paper.A4))).isEqualTo(javafx.print.Paper.A4);
        });
    }

    @Test
    void theAppDeckHasDVerbaAndItsFileMenu() throws Exception {
        onFx(() -> {
            FxApplet applet = new FxApplet(OfficeInfo.deck(null), () -> List.of(new FxVerbaCartridge()), AuditLog.inMemory(),
                    Preferences.userRoot().node("dframework-test/" + UUID.randomUUID()));
            try {
                var export = OfficeFxApp.export(OfficeInfo.deck(null));
                OfficeFxApp.fillFileMenu(applet, export);
                OfficeFxApp.fillHelpMenu(applet);
                OfficeFxApp.fillAdmin(applet, export);
                assertThat(applet.bar().getGroups()).extracting(DOutlookBar.Group::getTitle).containsExactly("Office", "Admin");
                assertThat(applet.bar().getGroups().getLast().getItems()).extracting(DOutlookBar.Item::getText)
                        .containsExactly("Office Help", "Export Office", "About Office");
            } finally {
                applet.dispose();
            }
        });
    }

    /** Typing in the middle of a hundred pages with photos, with the drawing. */
    @Test
    void aHundredPagesAreComfortable() throws Exception {
        Path file = folder.resolve("long.rtf");
        DocFile.save(Papers.hundredPages(), file, TextForm.USUAL);
        double[] times = new double[200];
        double[] idle = {0};
        onFx(() -> {
            desk.open(file);
            editor().select(editor().doc().length() / 2, editor().doc().length() / 2);
            WritableImage screen = scene.snapshot(null);
            for (int i = 0; i < times.length; i++) {
                long start = System.nanoTime();
                type(i % 7 == 6 ? " " : "w");
                scene.snapshot(screen);
                times[i] = (System.nanoTime() - start) / 1e6;
            }
            long start = System.nanoTime();
            for (int i = 0; i < 50; i++) {
                scene.snapshot(screen);
            }
            idle[0] = (System.nanoTime() - start) / 1e6 / 50;
        });
        double[] late = Arrays.copyOfRange(times, 80, times.length);
        Arrays.sort(late);
        System.out.printf("JavaFX, %d pages: a letter with the whole window drawn %.1f ms, the slowest in twenty %.1f ms, and the window without a letter %.1f ms%n",
                editor().layout().pages(), late[late.length / 2], late[late.length * 19 / 20], idle[0]);
        assertThat(late[late.length / 2]).isLessThan(200);
    }
}
