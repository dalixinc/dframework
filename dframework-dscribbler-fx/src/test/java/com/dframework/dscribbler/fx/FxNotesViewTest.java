package com.dframework.dscribbler.fx;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.dframework.core.applet.AppletException;
import com.dframework.core.audit.AuditLog;
import com.dframework.dscribbler.DScribblerInfo;
import com.dframework.dscribbler.Help;
import com.dframework.dscribbler.Notes;
import com.dframework.fx.applet.FxApplet;
import com.dframework.fx.nav.DOutlookBar;
import com.dframework.fx.plugin.FxPluginHost;
import com.dframework.fx.plugin.FxPluginPane;
import com.dframework.kb.fx.FxHelpWindow;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.prefs.Preferences;
import javafx.application.Platform;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.MenuBar;
import javafx.scene.control.MenuItem;
import javafx.scene.image.WritableImage;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.DataFormat;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** DScribbler's JavaFX screen, used as a person would, with no window. */
class FxNotesViewTest {

    @TempDir
    Path folder;

    private final Preferences settings = Preferences.userRoot().node("com/dframework/test/dscribbler-fx-" + UUID.randomUUID());
    private final FxPluginHost host = new FxPluginHost(AuditLog.inMemory(), settings);
    private Notes notes;
    private FxNotesView view;

    @BeforeAll
    static void startJavaFx() {
        try {
            Platform.startup(() -> { });
            Platform.setImplicitExit(false);
        } catch (IllegalStateException alreadyRunning) {
            // fine
        } catch (RuntimeException | UnsatisfiedLinkError noDisplay) {
            assumeTrue(false, "JavaFX can't start here: " + noDisplay);
        }
    }

    private static void onFx(Runnable work) throws Exception {
        FutureTask<Void> task = new FutureTask<>(work, null);
        Platform.runLater(task);
        task.get(60, TimeUnit.SECONDS);
    }

    @BeforeEach
    void open() throws Exception {
        notes = Notes.open(folder);
        onFx(() -> {
            FxPluginPane pane = host.mount(new FxNotesCartridge(() -> notes));
            pane.start();
            assertThat(pane.isFailed()).isFalse();
            view = (FxNotesView) pane.getView().orElseThrow();
        });
    }

    @AfterEach
    void forget() throws Exception {
        onFx(host::disposeAll);
        notes.close();
        settings.removeNode();
    }

    @Test
    void theCartridgeIsInstalled() {
        assertThat(FxPluginHost.discover()).extracting(p -> p.id()).contains(DScribblerInfo.NOTES_ID);
    }

    @Test
    void typingSavesThePageByItself() throws Exception {
        onFx(() -> {
            view.title.setText("Heard today");
            view.body.text("Something worth keeping");
            assertThat(view.status.getText()).isEqualTo("Saving\u2026");
        });
        String[] said = {""};
        long deadline = System.nanoTime() + 60_000_000_000L;
        while (!said[0].equals("Saved") && System.nanoTime() < deadline) {
            Thread.sleep(20);
            onFx(() -> said[0] = view.status.getText());
        }
        assertThat(notes.search("worth keeping")).singleElement()
                .satisfies(hit -> assertThat(hit.page().name()).isEqualTo("Heard today"));
    }

    @Test
    void closingSavesWhatWasJustTyped() throws Exception {
        onFx(() -> view.body.text("typed, then closed at once"));
        onFx(host::disposeAll);
        notes.close();
        notes = Notes.open(folder);
        assertThat(notes.search("closed at once")).hasSize(1);
    }

    private static final byte[] GIF = java.util.Base64.getDecoder()
            .decode("R0lGODdhAQABAIAAAP8AAAAAACwAAAAAAQABAAACAkQBADs=");

    private static ClipboardContent holding(DataFormat format, Object data) {
        ClipboardContent content = new ClipboardContent();
        content.put(format, data);
        return content;
    }

    @Test
    void aPastedPictureGoesAtTheCursorAndIsThereNextTime() throws Exception {
        Path gif = Files.write(folder.resolve("cat.gif"), GIF);
        String[] text = new String[1];
        onFx(() -> {
            view.body.text("before after");
            view.body.moveTo(7);
            view.body.paste(holding(DataFormat.IMAGE, new WritableImage(3, 2)));
            assertThat(view.body.text()).matches("before \\[picture: \\S+-picture-1\\.png]after");
            view.body.paste(holding(DataFormat.FILES, List.of(gif.toFile())));
            assertThat(view.body.text()).matches("before \\[picture: \\S+-1\\.png]\\[picture: \\S+-2\\.gif]after");
            assertThat(view.body.getLength()).isEqualTo("before after".length() + 2);
            view.body.paste(holding(DataFormat.FILES, List.of(folder.resolve("song.mp3").toFile())));
            assertThat(view.status.getText()).contains("Only PNG, GIF and JPEG");
            text[0] = view.body.text();
        });
        onFx(host::disposeAll);
        notes.close();
        open();
        onFx(() -> {
            assertThat(view.body.text()).isEqualTo(text[0]);
            assertThat(view.body.getLength()).isEqualTo("before after".length() + 2);
        });
        assertThat(notes.search("before")).singleElement().satisfies(hit -> assertThat(
                Files.readAllBytes(notes.picture(hit.page(), hit.page().pictures().get(1)))).isEqualTo(GIF));
    }

    @Test
    void removingAPictureAsksFirstHoweverItIsDone() throws Exception {
        onFx(() -> {
            view.body.text("ab");
            view.body.moveTo(1);
            view.body.paste(holding(DataFormat.IMAGE, new WritableImage(3, 2)));
            String with = view.body.text();
            List<String> asked = new ArrayList<>();
            view.confirmRemove = question -> !asked.add(question);
            view.body.deletePreviousChar();
            view.body.selectAll();
            view.body.replaceSelection("typed over");
            assertThat(view.body.text()).isEqualTo(with);
            assertThat(asked).hasSize(2).containsOnly("Remove this picture from the page?");
            view.confirmRemove = question -> true;
            item(view.body.menu(1), "Remove picture\u2026").fire();
            assertThat(view.body.text()).isEqualTo("ab");
            view.confirmRemove = question -> false;
            view.body.undo();
            assertThat(view.body.text()).isEqualTo(with);
            view.addPage();   // moving on doesn't ask
            assertThat(view.body.text()).isEmpty();
        });
    }

    private static MenuItem item(ContextMenu menu, String text) {
        return menu.getItems().stream().filter(i -> text.equals(i.getText())).findFirst().orElseThrow();
    }

    @Test
    void copiedPicturesCanBePastedOnAnotherPageAndTheMenuCanPaste() throws Exception {
        onFx(() -> {
            view.body.paste(holding(DataFormat.IMAGE, new WritableImage(3, 2)));
            view.body.replaceSelection("words");
            assertThat(item(view.body.menu(-1), "Paste").isDisable()).isFalse();
            assertThat(item(view.body.menu(-1), "Copy").isDisable()).isTrue();
            view.body.selectAll();
            assertThat(item(view.body.menu(-1), "Copy").isDisable()).isFalse();
            ClipboardContent copied = view.body.copied();
            assertThat(copied.getString()).isEqualTo("words");
            String first = view.body.text();
            view.addPage();
            view.body.paste(copied);
            assertThat(view.body.text()).startsWith("[picture: ").endsWith("-picture-1.png]words").isNotEqualTo(first);
        });
    }

    @Test
    void addRenameSearchAndDelete() throws Exception {
        onFx(() -> {
            view.title.setText("First");
            view.body.text("apples");
            view.askName = (what, start) -> "Ideas";
            view.addSection();
            assertThat(view.sections.getItems()).hasSize(2);
            assertThat(view.sections.getSelectionModel().getSelectedItem().name()).isEqualTo("Ideas");
            view.body.text("pears");
            view.addPage();
            assertThat(view.pages.getItems()).hasSize(2);
            view.search.setText("APPLES");
            assertThat(view.results.getItems()).hasSize(1);
            view.results.getSelectionModel().select(0);
        });
        onFx(() -> {
            assertThat(view.title.getText()).isEqualTo("First");
            assertThat(view.sections.getSelectionModel().getSelectedItem().name()).isEqualTo("Notes");
            view.search.clear();
            view.askName = (what, start) -> start + " 2";
            view.rename(view.notebooks.getSelectionModel().getSelectedItem());
            assertThat(view.notebooks.getSelectionModel().getSelectedItem().name()).isEqualTo("My notebook 2");
            view.sections.getSelectionModel().select(1);
        });
        onFx(() -> {
            assertThat(view.body.text()).isEqualTo("pears");
            view.confirm = question -> false;
            view.delete(view.sections.getSelectionModel().getSelectedItem());
            assertThat(view.sections.getItems()).hasSize(2);
            view.confirm = question -> question.contains("Ideas") && question.contains("2 pages");
            view.delete(view.sections.getSelectionModel().getSelectedItem());
            assertThat(view.sections.getItems()).hasSize(1);
            view.confirm = question -> true;
            view.delete(view.notebooks.getSelectionModel().getSelectedItem());
            assertThat(view.body.isDisable()).isTrue();
            assertThat(view.status.getText()).startsWith("No notebooks");
        });
    }

    @Test
    void theFileMenuAddsAPageASectionAndANotebook() throws Exception {
        onFx(() -> {
            FxApplet applet;
            try {
                applet = new FxApplet(DScribblerInfo.deck(null), () -> List.of(new FxNotesCartridge(() -> notes)),
                        AuditLog.inMemory(), settings);
            } catch (AppletException e) {
                throw new AssertionError(e);
            }
            DScribblerFxApp.fillFileMenu(applet);
            applet.host().getPanes().forEach(FxPluginPane::start);
            FxNotesView shown = applet.goTo(FxNotesView.class).orElseThrow();
            shown.askName = (question, start) -> question.contains("section") ? "A section" : "A notebook";
            List<MenuItem> file = ((MenuBar) applet.stage().getScene().getRoot().lookup(".menu-bar")).getMenus().get(0).getItems();
            assertThat(file.subList(0, 3)).extracting(MenuItem::getText)
                    .containsExactly("New Page", "New Section...", "New Notebook...");
            int pages = shown.pages.getItems().size();
            file.get(0).fire();
            assertThat(shown.pages.getItems()).hasSize(pages + 1);
            file.get(1).fire();
            assertThat(shown.sections.getSelectionModel().getSelectedItem().name()).isEqualTo("A section");
            file.get(2).fire();
            assertThat(shown.notebooks.getSelectionModel().getSelectedItem().name()).isEqualTo("A notebook");
            applet.dispose();
        });
    }

    @Test
    void theHelpIsOnTheMenuAndTheBarAndTheScreenStays() throws Exception {
        onFx(() -> {
            FxApplet applet;
            try {
                applet = new FxApplet(DScribblerInfo.deck(null), () -> List.of(new FxNotesCartridge(() -> notes)), AuditLog.inMemory(), settings);
            } catch (AppletException e) {
                throw new AssertionError(e);
            }
            DScribblerFxApp.fillFileMenu(applet);
            try {
                DScribblerFxApp.fillAdmin(applet, DScribblerFxApp.export(DScribblerInfo.deck(null)));
            } catch (AppletException e) {
                throw new AssertionError(e);
            }
            assertThat(((MenuBar) applet.stage().getScene().getRoot().lookup(".menu-bar")).getMenus().getFirst().getItems())
                    .extracting(MenuItem::getText).contains("Export DScribbler…");
            applet.stage().show();
            List<MenuItem> menu = ((MenuBar) applet.stage().getScene().getRoot().lookup(".menu-bar")).getMenus().getLast().getItems();
            assertThat(menu).extracting(MenuItem::getText).containsExactly("DScribbler Help", "About DScribbler");
            assertThat(menu.get(0).getAccelerator()).isEqualTo(javafx.scene.input.KeyCombination.valueOf("F1"));
            assertThat(applet.bar().getGroups()).extracting(DOutlookBar.Group::getTitle).containsExactly("DScribbler", "Admin");
            List<DOutlookBar.Item> admin = applet.bar().getGroups().get(1).getItems();
            assertThat(admin).extracting(DOutlookBar.Item::getText).containsExactly("DScribbler Help", "Export DScribbler", "About DScribbler");
            assertThat(admin).allSatisfy(item -> assertThat(item.getIcon()).isNotNull());
            DOutlookBar.Item before = applet.bar().getSelectedItem();
            applet.bar().setSelectedItem(admin.get(0));
            FxHelpWindow help = FxHelpWindow.of(applet.stage(), Help.DECK);
            assertThat(help.isShowing()).isTrue();
            assertThat(help.getModality()).isEqualTo(javafx.stage.Modality.NONE);
            assertThat(applet.bar().getSelectedItem()).isSameAs(before);
            applet.stage().hide();
            applet.dispose();
        });
    }
}
