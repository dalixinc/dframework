package com.dframework.office.fx;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import com.dframework.core.applet.Recent;
import com.dframework.office.Recovering;
import com.dframework.office.answers.Answers;
import com.dframework.office.recovery.Found;
import com.dframework.office.recovery.Recovery;
import com.dframework.office.recovery.Timing;
import com.dframework.office.verba.Desk;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The Recover Documents window in JavaFX, and the sign in the status line. */
class FxRecoverWindowTest {

    private static final Timing QUICK = new Timing(Duration.ofMillis(20), Duration.ofMillis(100), Duration.ofMillis(300), 1);

    @TempDir
    Path home;
    private final Answers answers = new Answers();
    private Recovery recovery;
    private Desk desk;

    private Path folder() {
        return home.resolve("recovery");
    }

    private void start() {
        recovery = new Recovery("Office", folder(), Recovery.MOST, QUICK);
        desk = new Desk(answers, new Recent(null), recovery);
    }

    @AfterEach
    void stop() {
        recovery.mayGo();
        recovery.close();
    }

    /** Leaves some work that wasn't saved, and starts again. */
    private void left(String... words) {
        start();
        for (int i = 0; i < words.length; i++) {
            if (i > 0) {
                desk.startNew();
            }
            desk.shown().editor().type(words[i]);
        }
        recovery.close();   // with a last copy of each
        start();
    }

    private FxRecoverWindow dialog() {
        return new FxRecoverWindow(null, recovery, new Recovering.Screen() {
            @Override
            public boolean verba(Found found) {
                return desk.recover(found);
            }

            @Override
            public boolean numeri(Found found) {
                return false;
            }

            @Override
            public int choose(String title, String words, String... choices) {
                return answers.choose(title, words, choices);
            }

            @Override
            public void problem(String title, String words) {
                answers.problem(title, words);
            }
        });
    }

    private static List<Button> buttons(Parent in, String text) {
        List<Button> all = new ArrayList<>();
        for (Node each : in.getChildrenUnmodifiable()) {
            if (each instanceof Button button && button.getText().equals(text)) {
                all.add(button);
            } else if (each instanceof Parent inside) {
                all.addAll(buttons(inside, text));
            }
        }
        return all;
    }

    @BeforeAll
    static void startFx() throws InterruptedException {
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

    private static void onFx(Runnable work) throws Exception {
        FutureTask<Void> task = new FutureTask<>(work, null);
        Platform.runLater(task);
        task.get(60, TimeUnit.SECONDS);
    }

    private static void until(String what, BooleanSupplier so) throws Exception {
        long end = System.nanoTime() + Duration.ofSeconds(20).toNanos();
        boolean[] is = new boolean[1];
        while (!is[0]) {
            assertThat(System.nanoTime()).as("It never came to: " + what).isLessThan(end);
            Thread.sleep(10);
            onFx(() -> is[0] = so.getAsBoolean());
        }
    }

    @Test
    void opensOneAndDeletesTheOther() throws Exception {
        left("one", "two");
        onFx(() -> {
            FxRecoverWindow dialog = dialog();
            try {
                assertThat(dialog.intro.getText()).contains(Recovering.FOUND);
                assertThat(dialog.later.getText()).isEqualTo("Decide Later");
                assertThat(buttons(dialog.list, "Open")).hasSize(2);
                buttons(dialog.list, "Open").getFirst().fire();
                assertThat(desk.shown().title()).endsWith("(recovered)");
                assertThat(buttons(dialog.list, "Open")).hasSize(1);
                answers.choices.add(1);   // Cancel
                buttons(dialog.list, "Delete\u2026").getFirst().fire();
                assertThat(recovery.found()).hasSize(1);
                answers.choices.add(0);
                dialog.deleteAll.fire();
                assertThat(recovery.found()).isEmpty();
                assertThat(dialog.intro.getText()).contains(Recovering.NONE);
                assertThat(dialog.deleteAll.isDisabled()).isTrue();
                assertThat(dialog.later.getText()).isEqualTo("Close");
            } finally {
                dialog.close();
            }
        });
    }

    @Test
    void whatIsFoundLaterIsListedToo() throws Exception {
        start();
        Recovery other = new Recovery("Office", folder(), Recovery.MOST, QUICK);
        new Desk(answers, new Recent(null), other).shown().editor().type("one");
        onFx(() -> {
            FxRecoverWindow dialog = dialog();
            try {
                assertThat(buttons(dialog.list, "Open")).isEmpty();
                other.close();
                dialog.again();
                assertThat(buttons(dialog.list, "Open")).hasSize(1);
                assertThat(dialog.later.getText()).isEqualTo("Decide Later");
            } finally {
                dialog.close();
            }
        });
    }

    @Test
    void turningItOffKeepsWhatThereIsUnlessToldNotTo() throws Exception {
        left("one");
        onFx(() -> {
            FxRecoverWindow dialog = dialog();
            try {
                assertThat(dialog.keep.isSelected()).isTrue();
                answers.choices.add(0);   // Keep Them
                dialog.keep.fire();
                assertThat(recovery.on()).isFalse();
                assertThat(recovery.found()).hasSize(1);
                dialog.keep.fire();
                assertThat(recovery.on()).isTrue();
            } finally {
                dialog.close();
            }
        });
    }

    @Test
    void theStatusLineSaysWhatIsNotProtectedUntilItIs() throws Exception {
        Files.writeString(folder(), "in the way");
        start();
        FxVerbaView[] view = new FxVerbaView[1];
        onFx(() -> {
            view[0] = new FxVerbaView(desk, null);
            desk.shown().editor().type("one");
        });
        until("the sign", () -> view[0].sign.getText().equals("Not protected: Untitled"));
        onFx(() -> assertThat(view[0].sign.getTooltip().getText()).startsWith("\u201cUntitled\u201d: Its recovery copy can't be written"));
        Files.delete(folder());
        until("no sign", () -> view[0].sign.getText().isEmpty());
    }
}
