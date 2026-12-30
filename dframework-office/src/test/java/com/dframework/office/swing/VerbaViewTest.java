package com.dframework.office.swing;

import static org.assertj.core.api.Assertions.assertThat;

import com.dframework.core.applet.Recent;
import com.dframework.core.audit.AuditLog;
import com.dframework.office.OfficeInfo;
import com.dframework.office.answers.Answers;
import com.dframework.office.answers.Papers;
import com.dframework.office.verba.Doc;
import com.dframework.office.verba.DocFile;
import com.dframework.office.verba.Desk;
import com.dframework.office.verba.Editor;
import com.dframework.office.verba.PageLayout.Box;
import com.dframework.office.verba.PageSetup;
import com.dframework.office.verba.PageSetup.Paper;
import com.dframework.office.verba.PageStack;
import com.dframework.office.verba.Style;
import com.dframework.office.verba.TextForm;
import com.dframework.swing.applet.DApplet;
import com.dframework.swing.nav.DOutlookBar;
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
import java.awt.print.PageFormat;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.UUID;
import java.util.prefs.Preferences;
import javax.swing.JComponent;
import javax.swing.JMenu;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** DVerba's Swing screen, used as a person would, with no window. */
class VerbaViewTest {

    @TempDir
    Path folder;

    private final Answers answers = new Answers();
    private final Clipboard clipboard = new Clipboard("test");
    private Desk desk;
    private VerbaView view;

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
            desk = new Desk(answers, Recent.in(folder));
            view = new VerbaView(desk, null, () -> clipboard);
            view.setSize(880, 560);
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

    private BufferedImage picture() {
        layOut(view);
        layOut(view);   // the page's size depends on the room it was given
        BufferedImage image = new BufferedImage(view.getWidth(), view.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        view.printAll(g);
        g.dispose();
        return image;
    }

    private Editor editor() {
        return desk.shown().editor();
    }

    private void type(String text) {
        for (char c : text.toCharArray()) {
            KeyEvent e = new KeyEvent(view.page, KeyEvent.KEY_TYPED, 0, 0, KeyEvent.VK_UNDEFINED, c);
            Arrays.stream(view.page.getKeyListeners()).forEach(each -> each.keyTyped(e));
        }
    }

    /** Presses keys that something on the screen answers to. */
    private void press(KeyStroke keys) {
        Object name = view.page.getInputMap(JComponent.WHEN_FOCUSED).get(keys);
        JComponent on = name == null ? view : view.page;
        name = name == null ? view.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).get(keys) : name;
        assertThat(name).as("%s does something", keys).isNotNull();
        on.getActionMap().get(name).actionPerformed(null);
    }

    private void press(String keys) {
        press(Keys.of(keys));
    }

    private void mouse(int what, double x, double y, int clicks) {
        view.page.dispatchEvent(new MouseEvent(view.page, what, 0, InputEvent.BUTTON1_DOWN_MASK, (int) x, (int) y, clicks, false, MouseEvent.BUTTON1));
    }

    @Test
    void writingWithTheKeyboardAndTheBar() throws Exception {
        onScreen(() -> {
            type("Caf\u00e9 \u0395\u03bb\u03bb\u03ac\u03b4\u03b1 ");
            press("Shortcut+B");
            type("bold");
            press("Shortcut+B");
            press(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0));
            view.style.setSelectedItem(Style.HEADING_1.label());
            type("Title \ud83d\ude00");
            assertThat(editor().doc().text()).isEqualTo("Caf\u00e9 \u0395\u03bb\u03bb\u03ac\u03b4\u03b1 bold\nTitle \ud83d\ude00");
            assertThat(editor().doc().paragraphs().get(1).style()).isEqualTo(Style.HEADING_1);
            assertThat(view.size.getSelectedItem()).isEqualTo("20");
            assertThat(view.tabs.getTitleAt(0)).isEqualTo("\u2022 Untitled");
            press("Shortcut+Z");
            press(KeyStroke.getKeyStroke(KeyEvent.VK_LEFT, Keys.shortcut() | InputEvent.SHIFT_DOWN_MASK));
            assertThat(editor().selected()).isTrue();
            press("Shortcut+A");
            view.size.setSelectedItem("14,5");
            assertThat(editor().now().look().size()).isEqualTo(14.5);
            view.size.setSelectedItem("large");
            assertThat(view.size.getSelectedItem()).as("what isn't a size does nothing").isEqualTo("14.5");
            view.buttons.get(view.commands().aligns.get(1)).doClick();
            assertThat(view.buttons.get(view.commands().aligns.get(1)).isSelected()).isTrue();
            assertThat(view.buttons.get(view.commands().aligns.get(0)).isSelected()).isFalse();
            view.count();
            assertThat(view.status.getText()).startsWith("Page 1 of 1").contains("selected").endsWith("Rich Text");
            assertThat(view.menuItems()).hasSize(7).allMatch(Component::isEnabled);
        });
    }

    @Test
    void theMouseAndTheTabs() throws Exception {
        onScreen(() -> {
            type("one two three");
            picture();
            Box two = view.page.stack().shown(view.page.stack().layout().caret(5));
            mouse(MouseEvent.MOUSE_PRESSED, two.x(), two.y() + 5, 2);
            mouse(MouseEvent.MOUSE_RELEASED, two.x(), two.y() + 5, 2);
            assertThat(editor().copied().text().strip()).isEqualTo("two");
            java.awt.Point at = SwingUtilities.convertPoint(view.page, (int) two.x() + 1, (int) two.y() + 1, view);
            assertThat(picture().getRGB(at.x, at.y) & 0xFFFFFF).as("what's selected is shown").isNotEqualTo(0xFFFFFF);
            press("Shortcut+N");
            assertThat(view.tabs.getTabCount()).isEqualTo(2);
            type("second");
            view.tabs.setSelectedIndex(0);
            assertThat(editor().doc().text()).isEqualTo("one two three");
            answers.choices.add(-1);
            press("Shortcut+W");
            assertThat(view.tabs.getTabCount()).as("cancelled").isEqualTo(2);
            answers.choices.add(1);
            press("Shortcut+W");
            assertThat(view.tabs.getTabCount()).isEqualTo(1);
            assertThat(editor().doc().text()).isEqualTo("second");
        });
    }

    @Test
    void whatsSavedHereIsWhatOpens() throws Exception {
        onScreen(() -> {
            type("Words ");
            press("Shortcut+I");
            type("leaning");
            Path photo = Files.write(folder.resolve("photo.jpg"), Papers.photo("jpg", 60, 40, 1));
            answers.files.add(photo);
            view.buttons.get(view.commands().picture).doClick();
            Path file = folder.resolve("letter.rtf");
            answers.files.add(file);
            press("Shortcut+S");
            assertThat(DocFile.open(file).doc()).isEqualTo(editor().doc());
            assertThat(view.tabs.getTitleAt(0)).isEqualTo("letter.rtf");
            Doc was = editor().doc();
            press("Shortcut+N");
            answers.files.add(file);
            press("Shortcut+O");
            assertThat(editor().doc()).isEqualTo(was);
            answers.files.add(folder.resolve("letter.pdf"));
            press("Shortcut+Shift+E");
            assertThat(Files.size(folder.resolve("letter.pdf"))).isGreaterThan(1000);
        });
    }

    @Test
    void theClipboard() throws Exception {
        onScreen(() -> {
            type("plain ");
            press("Shortcut+B");
            type("bold");
            press("Shortcut+A");
            press("Shortcut+C");
            assertThat(clipboard.getData(DataFlavor.stringFlavor)).isEqualTo("plain bold");
            assertThat((String) clipboard.getData(DataFlavor.allHtmlFlavor)).contains("bold");
            DataFlavor rtf = Arrays.stream(clipboard.getAvailableDataFlavors()).filter(each -> each.isMimeTypeEqual("text/rtf")).findFirst().orElseThrow();
            byte[] file = ((InputStream) clipboard.getData(rtf)).readAllBytes();
            assertThat(DocFile.read(file, "x.rtf").doc().text()).isEqualTo("plain bold");
            Doc was = editor().doc();
            press("Shortcut+X");
            assertThat(editor().doc().text()).isEmpty();
            press("Shortcut+V");
            assertThat(editor().doc()).isEqualTo(was);
            clipboard.setContents(new StringSelection("from elsewhere"), null);
            press("Shortcut+Shift+V");
            assertThat(editor().doc().text()).isEqualTo("plain boldfrom elsewhere");
        });
    }

    @Test
    void findingAndReplacing() throws Exception {
        onScreen(() -> {
            type("cat dog cat");
            view.commands().find.run().run();
            assertThat(view.finding.isVisible()).isTrue();
            view.findWords.setText("cat");
            view.findNext(true);
            assertThat(editor().from()).isZero();
            view.findWords.setText("bird");
            view.findNext(true);
            assertThat(view.note.getText()).contains("There's no \u201cbird\u201d");
        });
    }

    /** The page is white in the dark theme too, and a picture that can't be read has a box that says so. */
    @Test
    void aDamagedPictureStopsNothing() throws Exception {
        onScreen(() -> {
            type("before ");
            editor().insert(Papers.damaged());
            type(" after");
            picture();
            press(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0));
            type("still typing");
            BufferedImage printed = print(0);
            Box box = editor().layout().picture(7).orElseThrow();
            assertThat(printed.getRGB((int) (box.x() + 4), (int) (box.y() + 4)) & 0xFFFFFF).isEqualTo(0xEFEFEF);
            assertThat(new PagePrinter(editor().layout()).print(printed.createGraphics(), new PageFormat(), 1)).isEqualTo(PagePrinter.NO_SUCH_PAGE);
        });
    }

    private BufferedImage print(int page) {
        PagePrinter printer = new PagePrinter(editor().layout());
        PageFormat format = printer.getPageFormat(page);
        BufferedImage paper = new BufferedImage((int) format.getWidth(), (int) format.getHeight(), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = paper.createGraphics();
        g.setColor(java.awt.Color.WHITE);
        g.fillRect(0, 0, paper.getWidth(), paper.getHeight());
        assertThat(printer.print(g, format, page)).isEqualTo(PagePrinter.PAGE_EXISTS);
        g.dispose();
        return paper;
    }

    @Test
    void thePagesFormSaysWhatItWasToldAndChangesOnlyThat() throws Exception {
        onScreen(() -> {
            PageSetup odd = new PageSetup(500, 700, 71, 72, 73, 74);
            assertThat(new SwingAsks.PageForm(odd).page()).isEqualTo(odd);
            SwingAsks.PageForm form = new SwingAsks.PageForm(PageSetup.A4);
            assertThat(form.page()).isEqualTo(PageSetup.A4);
            form.paper.setSelectedItem(Paper.LETTER.label());
            form.way.setSelectedIndex(1);
            form.margins.get(0).setValue(1.0);
            PageSetup page = form.page();
            assertThat(page.width()).isEqualTo(792);
            assertThat(page.top()).isBetween(28.3, 28.4);
            assertThat(page.left()).isEqualTo(72);
        });
    }

    @Test
    void theAppDeckHasDVerbaAndItsFileMenu() throws Exception {
        onScreen(() -> {
            DApplet applet = new DApplet(OfficeInfo.deck(null), () -> java.util.List.of(new VerbaCartridge()), AuditLog.inMemory(),
                    Preferences.userRoot().node("dframework-test/" + UUID.randomUUID()));
            try {
                var export = OfficeApp.export(OfficeInfo.deck(null));
                OfficeApp.fillFileMenu(applet, export);
                OfficeApp.fillHelpMenu(applet);
                OfficeApp.fillAdmin(applet, export);
                assertThat(applet.bar().getGroups()).extracting(DOutlookBar.Group::getTitle).containsExactly("Office", "Admin");
                assertThat(applet.bar().getGroups().getLast().getItems()).extracting(DOutlookBar.Item::getText)
                        .containsExactly("Office Help", "Export Office", "About Office");
                assertThat(applet.bar().getGroups()).allSatisfy(group -> assertThat(group.getItems()).isNotEmpty()
                        .allSatisfy(item -> assertThat(item.getIcon()).isNotNull()));
                JMenu file = applet.frame().getJMenuBar().getMenu(0);
                assertThat(Arrays.stream(file.getMenuComponents()).filter(javax.swing.JMenuItem.class::isInstance).map(each -> ((javax.swing.JMenuItem) each).getText()))
                        .contains("New", "Open...", "Open Recent", "Save", "Save As...", "Save as PDF...", "Print...", "Close Document", "Export Office\u2026");
            } finally {
                applet.dispose();
            }
        });
    }

    /** Typing in the middle of a hundred pages with photos, with the drawing. */
    @Test
    void aHundredPagesAreComfortable() throws Exception {
        onScreen(() -> {
            Path file = folder.resolve("long.rtf");
            DocFile.save(Papers.hundredPages(), file, TextForm.USUAL);
            desk.open(file);
            editor().select(editor().doc().length() / 2, editor().doc().length() / 2);
            picture();
            view.page.reveal();
            BufferedImage screen = new BufferedImage(1000, 640, BufferedImage.TYPE_INT_RGB);
            PageStack stack = view.page.stack();
            double[] times = new double[300];
            for (int i = 0; i < times.length; i++) {
                long start = System.nanoTime();
                type(i % 7 == 6 ? " " : "w");
                Graphics2D g = screen.createGraphics();
                java.awt.Rectangle seen = view.page.getVisibleRect();
                g.translate(-seen.x, -seen.y);
                g.setClip(seen);
                view.page.paint(g);
                g.dispose();
                times[i] = (System.nanoTime() - start) / 1e6;
            }
            double[] late = Arrays.copyOfRange(times, 100, times.length);
            Arrays.sort(late);
            System.out.printf("Swing, %d pages: a letter with its drawing %.1f ms, and the slowest in twenty %.1f ms%n", stack.layout().pages(), late[late.length / 2],
                    late[late.length * 19 / 20]);
            assertThat(late[late.length / 2]).isLessThan(100);
        });
    }
}
