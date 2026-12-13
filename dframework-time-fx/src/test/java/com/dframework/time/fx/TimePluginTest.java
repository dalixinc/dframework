package com.dframework.time.fx;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.prefs.Preferences;

import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.paint.Color;
import javafx.scene.text.Text;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.dframework.core.audit.AuditLog;
import com.dframework.core.plugin.PluginCommand;
import com.dframework.fx.plugin.FxPlugin;
import com.dframework.fx.plugin.FxPluginHost;
import com.dframework.fx.plugin.FxPluginPane;
import com.dframework.time.Lesson;
import com.dframework.time.Lessons;
import com.dframework.time.SnippetRunner;
import com.dframework.time.TimeInfo;
import com.dframework.time.TimeReport;

class TimePluginTest {

    // A throwaway settings root, so the tests never touch the user's real plugin settings.
    private final Preferences settings = Preferences.userRoot().node("com/dframework/test/time-fx-" + UUID.randomUUID());
    private final AuditLog audit = AuditLog.inMemory();
    private final FxPluginHost host = new FxPluginHost(audit, settings);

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

    @AfterEach
    void cleanUp() throws Exception {
        onFx(() -> {
            host.disposeAll();
            return null;
        });
        settings.removeNode();
    }

    private static <T> T onFx(Callable<T> work) throws Exception {
        FutureTask<T> task = new FutureTask<>(work);
        Platform.runLater(task);
        return task.get(60, TimeUnit.SECONDS);   // generous: a busy parallel build can hold up the JavaFX thread
    }

    private static void onFx(Runnable work) throws Exception {
        onFx(() -> {
            work.run();
            return null;
        });
    }

    private TimeView openView() throws Exception {
        return onFx(() -> {
            FxPluginPane pane = host.mount(new TimePlugin());
            pane.start();
            assertThat(pane.isFailed()).as("view built").isFalse();
            TimeView view = (TimeView) pane.getView().orElseThrow();
            new Scene(pane, 1000, 700);
            return view;
        });
    }

    private static void key(TimeView view, KeyCode code) throws Exception {
        onFx(() -> view.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", code, false, false, false, false)));
    }

    @Test
    void isFoundByTheHostWithTheSameIdAsTheSwingPlugin() throws Exception {
        assertThat(FxPluginHost.discover()).anySatisfy(p -> {
            assertThat(p).isInstanceOf(TimePlugin.class);
            assertThat(p.id()).isEqualTo(TimeInfo.ID);
            assertThat(p.name()).isEqualTo("Time in Java");
            assertThat(p.iconUrl()).isNotNull();
        });
        openView();
        assertThat(host.getCommands()).extracting(PluginCommand::name)
                .contains("Next Lesson", "Previous Lesson", "Run Both Examples", "Presenter Mode On or Off");
    }

    @Test
    void opensAtTheRememberedLessonAndPagesThroughThem() throws Exception {
        settings.node(TimeInfo.ID).putInt("lesson", 2);
        TimeView view = openView();
        List<Lesson> lessons = Lessons.all();
        assertThat(onFx(view::currentIndex)).isEqualTo(2);
        assertThat(onFx(view::titleText)).isEqualTo(TimeReport.title(2, lessons.get(2)));

        key(view, KeyCode.PAGE_DOWN);
        assertThat(onFx(view::currentIndex)).isEqualTo(3);
        key(view, KeyCode.LEFT);
        key(view, KeyCode.LEFT);
        assertThat(onFx(view::currentIndex)).isEqualTo(1);
        assertThat(settings.node(TimeInfo.ID).getInt("lesson", -1)).isEqualTo(1);

        onFx(() -> view.timeline().choose(Lesson.Era.JODA));
        assertThat(onFx(view::currentIndex)).isEqualTo(TimeReport.firstOf(lessons, Lesson.Era.JODA));
        assertThat(onFx(() -> view.timeline().getCurrent())).isEqualTo(Lesson.Era.JODA);
    }

    @Test
    void runsBothExamplesShowingWhatTheyPrintAndAuditingEach() throws Exception {
        assumeTrue(SnippetRunner.isAvailable(), "needs a JDK");
        TimeView view = openView();
        onFx(view::runBothExamples);
        long deadline = System.currentTimeMillis() + 60_000;
        while (audit.recent(TimeInfo.ID).stream().filter(e -> e.action().equals(TimeInfo.RUN_ACTION)).count() < 2
                || onFx(view::isRunning)) {
            assertThat(System.currentTimeMillis()).as("both examples ran in time").isLessThan(deadline);
            Thread.sleep(50);
        }
        assertThat(onFx(() -> view.before().outputText())).contains("compiled in");
        assertThat(onFx(() -> view.after().outputText())).contains("compiled in");
        Lesson first = Lessons.all().get(0);
        assertThat(audit.recent(TimeInfo.ID)).filteredOn(e -> e.action().equals(TimeInfo.RUN_ACTION))
                .extracting(e -> e.details().get("example"))
                .containsExactly(first.before().heading(), first.after().heading());
    }

    @Test
    void editsAreKeptPerLessonAndResetPutsTheOriginalBack() throws Exception {
        TimeView view = openView();
        String original = onFx(() -> view.before().code());

        onFx(() -> view.before().codeView().editor().setText("out.println(\"edited\");"));
        assertThat(onFx(() -> view.before().isEdited())).isTrue();

        onFx(view::nextLesson);
        onFx(view::previousLesson);
        assertThat(onFx(() -> view.before().code())).as("kept when coming back").isEqualTo("out.println(\"edited\");");

        onFx(() -> view.before().setCode(original));
        assertThat(onFx(() -> view.before().isEdited())).isFalse();
    }

    @Test
    void codeIsColouredToReadAndPlainToEdit() throws Exception {
        TimeView view = openView();
        CodeView code = view.before().codeView();
        onFx(() -> code.setCode("// a comment\nString s = \"text\";\nint n = 42;"));

        List<Text> pieces = onFx(code::pieces);
        assertThat(pieces).extracting(Text::getText).contains("// a comment", "String", "\"text\"", "int", "42");
        Color comment = (Color) pieces.stream().filter(t -> t.getText().startsWith("//")).findFirst().orElseThrow().getFill();
        Color keyword = (Color) pieces.stream().filter(t -> t.getText().equals("int")).findFirst().orElseThrow().getFill();
        assertThat(comment).isNotEqualTo(keyword);
        assertThat(onFx(code::isEditing)).isFalse();

        onFx(() -> code.edit(3));
        assertThat(onFx(code::isEditing)).isTrue();
        assertThat(onFx(() -> code.editor().getCaretPosition())).isEqualTo(3);
        onFx(() -> code.setCode("int x = 1;"));
        assertThat(onFx(code::isEditing)).as("new code is shown coloured").isFalse();
    }

    @Test
    void presenterModeHidesTheListAndIsRemembered() throws Exception {
        TimeView view = openView();
        assertThat(onFx(view::isListShowing)).isTrue();
        onFx(view::togglePresenterMode);
        assertThat(onFx(view::isListShowing)).isFalse();
        assertThat(onFx(view::isPresenting)).isTrue();
        assertThat(settings.node(TimeInfo.ID).getBoolean("presenter", false)).isTrue();
    }
}
