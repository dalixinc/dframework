package com.dframework.dscribbler.swing;

import static org.assertj.core.api.Assertions.assertThat;

import com.dframework.core.audit.AuditLog;
import com.dframework.core.icon.DIcons;
import com.dframework.core.icon.IconSet;
import com.dframework.dscribbler.DScribblerInfo;
import com.dframework.dscribbler.Help;
import com.dframework.dscribbler.Notes;
import com.dframework.kb.swing.HelpWindow;
import com.dframework.swing.applet.DApplet;
import com.dframework.swing.nav.DOutlookBar;
import com.dframework.swing.plugin.DPluginHost;
import com.dframework.swing.plugin.DPluginPane;
import java.awt.Component;
import java.awt.Container;
import java.awt.datatransfer.Clipboard;
import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.Transferable;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.prefs.Preferences;
import javax.swing.JButton;
import javax.swing.JMenu;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.TransferHandler;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** DScribbler's Swing screen, used as a person would, with no window. */
class NotesViewTest {

    @TempDir
    Path folder;

    private final Preferences settings = Preferences.userRoot().node("com/dframework/test/dscribbler-swing-" + UUID.randomUUID());
    private final DPluginHost host = new DPluginHost(AuditLog.inMemory(), settings);
    private Notes notes;

    @BeforeEach
    void open() throws Exception {
        notes = Notes.open(folder);
    }

    @AfterEach
    void forget() throws Exception {
        SwingUtilities.invokeAndWait(host::disposeAll);
        notes.close();
        settings.removeNode();
    }

    private NotesView view() {
        DPluginPane pane = host.mount(new NotesCartridge(() -> notes));
        pane.start();
        assertThat(pane.isFailed()).isFalse();
        return (NotesView) pane.getView().orElseThrow();
    }

    @Test
    void theCartridgeIsInstalled() {
        assertThat(DPluginHost.discover()).extracting(p -> p.id()).contains(DScribblerInfo.NOTES_ID);
    }

    @Test
    void typingSavesThePageByItself() throws Exception {
        NotesView[] view = new NotesView[1];
        SwingUtilities.invokeAndWait(() -> {
            view[0] = view();
            view[0].title.setText("Heard today");
            view[0].body.setText("Something worth keeping");
            assertThat(view[0].status.getText()).isEqualTo("Saving\u2026");
        });
        String[] said = {""};
        long deadline = System.nanoTime() + 60_000_000_000L;
        while (!said[0].equals("Saved") && System.nanoTime() < deadline) {
            Thread.sleep(20);
            SwingUtilities.invokeAndWait(() -> said[0] = view[0].status.getText());
        }
        assertThat(notes.search("worth keeping")).singleElement()
                .satisfies(hit -> assertThat(hit.page().name()).isEqualTo("Heard today"));
    }

    @Test
    void everyButtonShowsSomethingFromTheStartInEveryIconSet() throws Exception {
        IconSet before = DIcons.iconSet();
        try {
            SwingUtilities.invokeAndWait(() -> {
                NotesView view = view();
                assertThat(buttons(view)).filteredOn(b -> !"help".equals(b.getName())).hasSize(9).allMatch(b -> b.getIcon() != null);
                DIcons.setIconSet(IconSet.CLASSIC);
                assertThat(buttons(view)).allMatch(b -> b.getText() != null && !b.getText().isEmpty());
            });
        } finally {
            DIcons.setIconSet(before);
        }
    }

    private static List<JButton> buttons(Container in) {
        List<JButton> found = new ArrayList<>();
        for (Component c : in.getComponents()) {
            if (c instanceof JButton b && b.getToolTipText() != null) {
                found.add(b);
            } else if (c instanceof Container inner) {
                found.addAll(buttons(inner));
            }
        }
        return found;
    }

    @Test
    void closingSavesWhatWasJustTyped() throws Exception {
        SwingUtilities.invokeAndWait(() -> view().body.setText("typed, then closed at once"));
        SwingUtilities.invokeAndWait(host::disposeAll);
        notes.close();
        notes = Notes.open(folder);
        assertThat(notes.search("closed at once")).hasSize(1);
    }

    private static final byte[] GIF = java.util.Base64.getDecoder()
            .decode("R0lGODdhAQABAIAAAP8AAAAAACwAAAAAAQABAAACAkQBADs=");

    private static void paste(NotesView view, Transferable what) {
        view.body.getTransferHandler().importData(new TransferHandler.TransferSupport(view.body, what));
    }

    private static Transferable holding(DataFlavor flavor, Object data) {
        return new Transferable() {
            @Override
            public DataFlavor[] getTransferDataFlavors() {
                return new DataFlavor[] {flavor};
            }

            @Override
            public boolean isDataFlavorSupported(DataFlavor asked) {
                return asked.equals(flavor);
            }

            @Override
            public Object getTransferData(DataFlavor asked) {
                return data;
            }
        };
    }

    @Test
    void aPastedPictureGoesAtTheCursorAndIsThereNextTime() throws Exception {
        Path gif = Files.write(folder.resolve("cat.gif"), GIF);
        String[] text = new String[1];
        SwingUtilities.invokeAndWait(() -> {
            NotesView view = view();
            view.body.setText("before after");
            view.body.setCaretPosition(7);
            BufferedImage shot = new BufferedImage(3, 2, BufferedImage.TYPE_INT_RGB);
            paste(view, holding(DataFlavor.imageFlavor, shot));
            assertThat(view.body.getText()).matches("before \\[picture: \\S+-picture-1\\.png]after");
            paste(view, holding(DataFlavor.javaFileListFlavor, List.of(gif.toFile())));
            assertThat(view.body.getText()).matches("before \\[picture: \\S+-1\\.png]\\[picture: \\S+-2\\.gif]after");
            assertThat(view.body.getDocument().getLength()).isEqualTo("before after".length() + 2);
            paste(view, holding(DataFlavor.javaFileListFlavor, List.of(folder.resolve("song.mp3").toFile())));
            assertThat(view.status.getText()).contains("Only PNG, GIF and JPEG");
            text[0] = view.body.getText();
        });
        SwingUtilities.invokeAndWait(host::disposeAll);
        notes.close();
        notes = Notes.open(folder);
        SwingUtilities.invokeAndWait(() -> {
            NotesView view = view();
            assertThat(view.body.getText()).isEqualTo(text[0]);
            assertThat(view.body.getDocument().getLength()).isEqualTo("before after".length() + 2);
        });
        assertThat(notes.search("before")).singleElement().satisfies(hit -> assertThat(
                Files.readAllBytes(notes.picture(hit.page(), hit.page().pictures().get(1)))).isEqualTo(GIF));
    }

    @Test
    void aWidePictureShrinksToThePage() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            NotesView view = view();
            paste(view, holding(DataFlavor.imageFlavor, new BufferedImage(1600, 300, BufferedImage.TYPE_INT_RGB)));
            view.body.setSize(400, 400);
            assertThat(view.body.getPreferredSize().height).isBetween(60, 130);   // 300 high, shrunk to a quarter
            view.body.selectAll();
            Clipboard clipboard = new Clipboard("test");
            view.body.getTransferHandler().exportToClipboard(view.body, clipboard, TransferHandler.COPY);
            view.body.setCaretPosition(1);
            paste(view, clipboard.getContents(null));
            assertThat(view.body.getPreferredSize().height).isBetween(130, 230);   // the second is under the first
            view.body.setSize(800, 400);
            assertThat(view.body.getPreferredSize().height).isBetween(270, 420);
            assertThat(view.body.getScrollableTracksViewportWidth()).isTrue();
        });
    }

    @Test
    void removingAPictureAsksFirstHoweverItIsDone() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            NotesView view = view();
            view.body.setText("ab");
            view.body.setCaretPosition(1);
            paste(view, holding(DataFlavor.imageFlavor, new BufferedImage(3, 2, BufferedImage.TYPE_INT_RGB)));
            String with = view.body.getText();
            List<String> asked = new ArrayList<>();
            view.confirmRemove = question -> !asked.add(question);
            view.body.removePicture(1);
            view.body.selectAll();
            view.body.replaceSelection("typed over");
            assertThat(view.body.getText()).isEqualTo(with);
            assertThat(asked).hasSize(2).containsOnly("Remove this picture from the page?");
            view.confirmRemove = question -> true;
            view.body.removePicture(1);
            assertThat(view.body.getText()).isEqualTo("ab");
            view.confirmRemove = question -> false;
            view.body.getActionMap().get(view.body.getInputMap().get(KeyStroke.getKeyStroke(KeyEvent.VK_Z,
                    System.getProperty("os.name").startsWith("Mac") ? InputEvent.META_DOWN_MASK
                            : InputEvent.CTRL_DOWN_MASK))).actionPerformed(null);
            assertThat(view.body.getText()).isEqualTo(with);
            view.addPage();   // moving on doesn't ask
            assertThat(view.body.getText()).isEmpty();
        });
    }

    @Test
    void copiedPicturesCanBePastedOnAnotherPage() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            NotesView view = view();
            paste(view, holding(DataFlavor.imageFlavor, new BufferedImage(3, 2, BufferedImage.TYPE_INT_RGB)));
            view.body.replaceSelection("words");
            view.body.selectAll();
            Clipboard clipboard = new Clipboard("test");
            view.body.getTransferHandler().exportToClipboard(view.body, clipboard, TransferHandler.COPY);
            Transferable copied = clipboard.getContents(null);
            try {
                assertThat(copied.getTransferData(DataFlavor.stringFlavor)).isEqualTo("words");
            } catch (Exception e) {
                throw new AssertionError(e);
            }
            String first = view.body.getText();
            view.addPage();
            paste(view, copied);
            assertThat(view.body.getText()).startsWith("[picture: ").endsWith("-picture-1.png]words")
                    .isNotEqualTo(first);
        });
    }

    @Test
    void addRenameSearchAndDelete() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            NotesView view = view();
            view.title.setText("First");
            view.body.setText("apples");
            view.askName = (what, start) -> "Ideas";
            view.addSection();
            assertThat(view.sections.getModel().getSize()).isEqualTo(2);
            assertThat(view.sections.getSelectedValue().name()).isEqualTo("Ideas");
            assertThat(view.body.getText()).isEmpty();
            view.body.setText("pears");
            view.addPage();
            assertThat(view.pages.getModel().getSize()).isEqualTo(2);

            view.search.setText("APPLES");
            assertThat(view.results.getModel().getSize()).isEqualTo(1);
            view.results.setSelectedIndex(0);
            assertThat(view.title.getText()).isEqualTo("First");
            assertThat(view.sections.getSelectedValue().name()).isEqualTo("Notes");
            view.search.setText("");

            view.askName = (what, start) -> start + " 2";
            view.rename(view.notebooks.getSelectedValue());
            assertThat(view.notebooks.getSelectedValue().name()).isEqualTo("My notebook 2");

            view.sections.setSelectedIndex(1);
            assertThat(view.body.getText()).isEqualTo("pears");
            view.confirm = question -> false;
            view.delete(view.sections.getSelectedValue());
            assertThat(view.sections.getModel().getSize()).isEqualTo(2);
            view.confirm = question -> question.contains("Ideas") && question.contains("2 pages");
            view.delete(view.sections.getSelectedValue());
            assertThat(view.sections.getModel().getSize()).isEqualTo(1);
            view.confirm = question -> true;
            view.delete(view.notebooks.getSelectedValue());
            assertThat(view.body.isEnabled()).isFalse();
            assertThat(view.status.getText()).startsWith("No notebooks");
        });
    }

    @Test
    void theFileMenuAddsAPageASectionAndANotebook() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            try {
                DApplet applet = new DApplet(DScribblerInfo.deck(null), () -> List.of(new NotesCartridge(() -> notes)),
                        AuditLog.inMemory(), settings);
                DScribblerApp.fillFileMenu(applet);
                applet.host().getPanes().forEach(DPluginPane::start);
                NotesView view = applet.goTo(NotesView.class).orElseThrow();
                view.askName = (question, start) -> question.contains("section") ? "A section" : "A notebook";
                JMenu file = applet.frame().getJMenuBar().getMenu(0);
                assertThat(List.of(file.getItem(0).getText(), file.getItem(1).getText(), file.getItem(2).getText()))
                        .containsExactly("New Page", "New Section...", "New Notebook...");
                int pages = view.pages.getModel().getSize();
                file.getItem(0).doClick(0);
                assertThat(view.pages.getModel().getSize()).isEqualTo(pages + 1);
                file.getItem(1).doClick(0);
                assertThat(view.sections.getSelectedValue().name()).isEqualTo("A section");
                file.getItem(2).doClick(0);
                assertThat(view.notebooks.getSelectedValue().name()).isEqualTo("A notebook");
                applet.dispose();
            } catch (Exception e) {
                throw new AssertionError(e);
            }
        });
    }

    @Test
    void theHelpIsOnTheMenuAndTheBarAndTheScreenStays() throws Exception {
        SwingUtilities.invokeAndWait(() -> {
            try {
                DApplet applet = new DApplet(DScribblerInfo.deck(null), () -> List.of(new NotesCartridge(() -> notes)), AuditLog.inMemory(), settings);
                DScribblerApp.fillFileMenu(applet);
                DScribblerApp.fillAdmin(applet, DScribblerApp.export(DScribblerInfo.deck(null)));
                assertThat(java.util.Arrays.stream(applet.frame().getJMenuBar().getMenu(0).getMenuComponents())
                        .filter(javax.swing.JMenuItem.class::isInstance).map(item -> ((javax.swing.JMenuItem) item).getText()))
                        .contains("Export DScribbler…");
                JMenu menu = applet.frame().getJMenuBar().getMenu(applet.frame().getJMenuBar().getMenuCount() - 1);
                assertThat(List.of(menu.getItem(0).getText(), menu.getItem(1).getText())).containsExactly("DScribbler Help", "About DScribbler");
                assertThat(menu.getItem(0).getAccelerator()).isEqualTo(KeyStroke.getKeyStroke("F1"));
                assertThat(applet.bar().getGroups()).extracting(DOutlookBar.Group::getTitle).containsExactly("DScribbler", "Admin");
                List<DOutlookBar.Item> admin = applet.bar().getGroups().get(1).getItems();
                assertThat(admin).extracting(DOutlookBar.Item::getText).containsExactly("DScribbler Help", "Export DScribbler", "About DScribbler");
                assertThat(admin).allSatisfy(item -> assertThat(item.getIcon()).isNotNull());
                DOutlookBar.Item before = applet.bar().getSelectedItem().orElseThrow();
                HelpWindow help = HelpWindow.of(applet.frame(), Help.DECK);
                help.setFocusableWindowState(false);   // other modules' tests, at the same time, may need the keyboard
                applet.bar().setSelectedItem(admin.get(0));
                assertThat(help.isVisible()).isTrue();
                assertThat(help.getModalityType()).isEqualTo(java.awt.Dialog.ModalityType.MODELESS);
                assertThat(applet.bar().getSelectedItem()).contains(before);
                applet.frame().dispose();
                applet.dispose();
            } catch (Exception e) {
                throw new AssertionError(e);
            }
        });
    }
}
