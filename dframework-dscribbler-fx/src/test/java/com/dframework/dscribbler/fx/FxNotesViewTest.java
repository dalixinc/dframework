package com.dframework.dscribbler.fx;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.dframework.core.audit.AuditLog;
import com.dframework.dscribbler.DScribblerInfo;
import com.dframework.dscribbler.Notes;
import com.dframework.fx.plugin.FxPluginHost;
import com.dframework.fx.plugin.FxPluginPane;
import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.prefs.Preferences;
import javafx.application.Platform;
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
            view.body.setText("Something worth keeping");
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
        onFx(() -> view.body.setText("typed, then closed at once"));
        onFx(host::disposeAll);
        notes.close();
        notes = Notes.open(folder);
        assertThat(notes.search("closed at once")).hasSize(1);
    }

    @Test
    void addRenameSearchAndDelete() throws Exception {
        onFx(() -> {
            view.title.setText("First");
            view.body.setText("apples");
            view.askName = (what, start) -> "Ideas";
            view.addSection();
            assertThat(view.sections.getItems()).hasSize(2);
            assertThat(view.sections.getSelectionModel().getSelectedItem().name()).isEqualTo("Ideas");
            view.body.setText("pears");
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
            assertThat(view.body.getText()).isEqualTo("pears");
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
}
