package com.dframework.fx.busy;

import static com.dframework.fx.FxToolkit.onFx;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import javafx.concurrent.Task;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.TextField;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.dframework.fx.FxToolkit;

class DBusyPaneTest {

    @BeforeAll
    static void startJavaFx() {
        FxToolkit.start();
    }

    private static DBusyPane immediate() throws Exception {
        return onFx(() -> {
            DBusyPane busy = new DBusyPane(new VBox(new TextField()));
            busy.setShowDelay(0);
            return busy;
        });
    }

    /** Waits until queued JavaFX work (runLater, finished tasks) has run. */
    private static void settle() throws Exception {
        for (int i = 0; i < 3; i++) {
            onFx(() -> { });
        }
    }

    @Test
    void startAndStop() throws Exception {
        DBusyPane busy = immediate();
        onFx(() -> busy.start("Working"));
        assertThat(onFx(busy::isBusy)).isTrue();
        assertThat(onFx(busy::isBlocking)).isTrue();
        assertThat(onFx(busy::getMessage)).isEqualTo("Working");
        onFx(busy::stop);
        assertThat(onFx(busy::isBusy)).isFalse();
        assertThat(onFx(busy::isBlocking)).isFalse();
    }

    @Test
    void nestedStartsNeedMatchingStops() throws Exception {
        DBusyPane busy = immediate();
        onFx(() -> {
            busy.start("One");
            busy.start("Two");
            busy.stop();
        });
        assertThat(onFx(busy::isBlocking)).isTrue();
        onFx(busy::stop);
        assertThat(onFx(busy::isBusy)).isFalse();
        onFx(busy::stop);   // an extra stop is harmless
        assertThat(onFx(busy::isBusy)).isFalse();
    }

    @Test
    void quickJobsNeverShowTheOverlay() throws Exception {
        DBusyPane busy = onFx(() -> new DBusyPane(new VBox()));
        onFx(() -> {
            busy.start("Quick");
            busy.stop();
        });
        Thread.sleep(300);
        settle();
        assertThat(onFx(busy::isBlocking)).isFalse();
    }

    @Test
    void runDeliversTheResultOnTheFxThread() throws Exception {
        DBusyPane busy = immediate();
        CountDownLatch done = new CountDownLatch(1);
        AtomicReference<String> result = new AtomicReference<>();
        AtomicBoolean onFxThread = new AtomicBoolean();
        busy.run("Loading", progress -> {
            progress.setProgress(50);
            return "calls";
        }, value -> {
            result.set(value);
            onFxThread.set(javafx.application.Platform.isFxApplicationThread());
            done.countDown();
        });
        assertThat(done.await(30, TimeUnit.SECONDS)).isTrue();
        assertThat(result.get()).isEqualTo("calls");
        assertThat(onFxThread.get()).isTrue();
        assertThat(onFx(busy::isBusy)).isFalse();
    }

    @Test
    void failuresReachTheFailureHandler() throws Exception {
        DBusyPane busy = immediate();
        CountDownLatch done = new CountDownLatch(1);
        AtomicReference<Throwable> error = new AtomicReference<>();
        busy.run("Failing", false, progress -> {
            throw new IllegalStateException("boom");
        }, value -> { }, e -> {
            error.set(e);
            done.countDown();
        });
        assertThat(done.await(30, TimeUnit.SECONDS)).isTrue();
        assertThat(error.get()).hasMessage("boom");
        assertThat(onFx(busy::isBusy)).isFalse();
    }

    @Test
    void escCancelsCancellableWork() throws Exception {
        DBusyPane busy = immediate();
        Button outside = onFx(() -> new Button("Refresh"));
        onFx(() -> new Scene(new HBox(outside, busy)));
        AtomicBoolean succeeded = new AtomicBoolean();
        CountDownLatch running = new CountDownLatch(1);
        Task<String> task = busy.run("Importing", true, progress -> {
            running.countDown();
            while (!progress.isCancelled()) {
                Thread.sleep(10);
            }
            return "never used";
        }, value -> succeeded.set(true), e -> { });
        assertThat(running.await(30, TimeUnit.SECONDS)).isTrue();
        // Pressed while the button that started the work still has focus, as it usually will.
        onFx(() -> outside.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "", "", KeyCode.ESCAPE,
                false, false, false, false)));
        for (int i = 0; i < 50 && onFx(busy::isBusy); i++) {
            Thread.sleep(20);
        }
        assertThat(task.isCancelled()).isTrue();
        assertThat(onFx(busy::isBusy)).isFalse();
        assertThat(succeeded.get()).isFalse();
    }

    /** Whether it has its window's focus. {@code isFocused} also needs the window to be in front, which macOS decides. */
    private static boolean hasFocus(Node node) {
        return node.getScene().getFocusOwner() == node;
    }

    @Test
    void blockedContentGetsNoKeysAndLosesFocus() throws Exception {
        TextField inside = onFx(() -> new TextField());
        Button outside = onFx(() -> new Button("Outside"));
        DBusyPane busy = onFx(() -> new DBusyPane(new VBox(inside)));
        Stage stage = onFx(() -> {
            Stage s = new Stage();
            s.setScene(new Scene(new HBox(busy, outside), 300, 120));
            s.show();
            return s;
        });
        try {
            onFx(() -> {
                busy.setShowDelay(0);
                inside.requestFocus();
                busy.start("Busy");
            });
            settle();
            assertThat(onFx(() -> hasFocus(inside))).isFalse();
            AtomicBoolean typed = new AtomicBoolean();
            onFx(() -> {
                inside.addEventHandler(KeyEvent.KEY_PRESSED, e -> typed.set(true));
                inside.fireEvent(new KeyEvent(KeyEvent.KEY_PRESSED, "a", "a", KeyCode.A,
                        false, false, false, false));
            });
            assertThat(typed.get()).isFalse();

            onFx(inside::requestFocus);   // e.g. Tab from outside
            settle();
            assertThat(onFx(() -> hasFocus(inside))).isFalse();

            onFx(outside::requestFocus);  // the rest of the window still works
            settle();
            assertThat(onFx(() -> hasFocus(outside))).isTrue();

            onFx(busy::stop);
            onFx(inside::requestFocus);
            settle();
            assertThat(onFx(() -> hasFocus(inside))).isTrue();
        } finally {
            onFx(stage::close);
        }
    }
}
