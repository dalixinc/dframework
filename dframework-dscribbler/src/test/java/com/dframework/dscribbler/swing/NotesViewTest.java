package com.dframework.dscribbler.swing;

import static org.assertj.core.api.Assertions.assertThat;

import com.dframework.core.audit.AuditLog;
import com.dframework.core.icon.DIcons;
import com.dframework.core.icon.IconSet;
import com.dframework.dscribbler.DScribblerInfo;
import com.dframework.dscribbler.Notes;
import com.dframework.swing.plugin.DPluginHost;
import com.dframework.swing.plugin.DPluginPane;
import java.awt.Component;
import java.awt.Container;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.prefs.Preferences;
import javax.swing.JButton;
import javax.swing.SwingUtilities;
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
                assertThat(buttons(view)).hasSize(9).allMatch(b -> b.getIcon() != null);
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
}
