package com.dframework.swing.busy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

import java.awt.BorderLayout;
import java.awt.GraphicsEnvironment;
import java.awt.KeyboardFocusManager;
import java.awt.event.KeyEvent;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;

import org.junit.jupiter.api.Test;

class DBusyPanelTest {

    private final DBusyPanel busy = new DBusyPanel(new JButton("Content"));

    @Test
    void startAndStop() throws Exception {
        busy.setShowDelay(0);
        SwingUtilities.invokeAndWait(() -> busy.start("Loading"));
        assertThat(busy.isBusy()).isTrue();
        assertThat(busy.isBlocking()).isTrue();

        SwingUtilities.invokeAndWait(busy::stop);
        assertThat(busy.isBusy()).isFalse();
        assertThat(busy.isBlocking()).isFalse();
    }

    @Test
    void nestedStartsNeedMatchingStops() throws Exception {
        busy.setShowDelay(0);
        SwingUtilities.invokeAndWait(() -> {
            busy.start("One");
            busy.start("Two");
            busy.stop();
        });
        assertThat(busy.isBusy()).isTrue();

        SwingUtilities.invokeAndWait(busy::stop);
        assertThat(busy.isBusy()).isFalse();
    }

    @Test
    void quickJobsNeverShowTheOverlay() throws Exception {
        busy.setShowDelay(300);
        SwingUtilities.invokeAndWait(() -> busy.start("Quick"));
        assertThat(busy.isBusy()).isTrue();
        assertThat(busy.isBlocking()).as("still within the show delay").isFalse();

        SwingUtilities.invokeAndWait(busy::stop);
        Thread.sleep(450);
        SwingUtilities.invokeAndWait(() -> { });
        assertThat(busy.isBlocking()).isFalse();
    }

    @Test
    void runDeliversTheResultOnTheEdt() throws Exception {
        CountDownLatch done = new CountDownLatch(1);
        AtomicReference<String> result = new AtomicReference<>();
        AtomicReference<Boolean> onEdt = new AtomicReference<>();

        busy.run("Working", progress -> {
            progress.setProgress(50);
            return "calls loaded";
        }, value -> {
            result.set(value);
            onEdt.set(SwingUtilities.isEventDispatchThread());
            done.countDown();
        });

        assertThat(done.await(30, TimeUnit.SECONDS)).isTrue();
        assertThat(result).hasValue("calls loaded");
        assertThat(onEdt).hasValue(true);
        assertThat(busy.isBusy()).isFalse();
    }

    @Test
    void failuresReachTheFailureHandler() throws Exception {
        CountDownLatch done = new CountDownLatch(1);
        AtomicReference<Throwable> failure = new AtomicReference<>();

        busy.run("Working", false, progress -> {
            throw new IllegalStateException("database offline");
        }, value -> { }, error -> {
            failure.set(error);
            done.countDown();
        });

        assertThat(done.await(30, TimeUnit.SECONDS)).isTrue();
        assertThat(failure.get()).isInstanceOf(IllegalStateException.class).hasMessage("database offline");
        assertThat(busy.isBusy()).isFalse();
    }

    @Test
    void cancelledTasksSkipTheSuccessHandler() throws Exception {
        CountDownLatch started = new CountDownLatch(1);
        AtomicReference<Boolean> succeeded = new AtomicReference<>(false);
        AtomicReference<Boolean> sawCancel = new AtomicReference<>(false);

        SwingWorker<String, Void> worker = busy.run("Long job", true, progress -> {
            started.countDown();
            while (!progress.isCancelled()) {
                Thread.onSpinWait();
            }
            sawCancel.set(true);
            return "never used";
        }, value -> succeeded.set(true), null);

        assertThat(started.await(30, TimeUnit.SECONDS)).isTrue();
        worker.cancel(false);   // what Esc does (with interruption)
        Thread.sleep(200);
        SwingUtilities.invokeAndWait(() -> { });

        assertThat(sawCancel).hasValue(true);
        assertThat(succeeded).hasValue(false);
        assertThat(busy.isBusy()).isFalse();
    }

    @Test
    void escCancelsEvenWhenFocusIsOutsideThePanel() throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless(), "needs a display");
        JButton refresh = new JButton("Refresh");
        JFrame[] frame = new JFrame[1];
        SwingUtilities.invokeAndWait(() -> {
            frame[0] = new JFrame();
            frame[0].add(refresh, BorderLayout.NORTH);
            frame[0].add(busy, BorderLayout.CENTER);
            frame[0].pack();
        });
        try {
            busy.setShowDelay(0);
            CountDownLatch started = new CountDownLatch(1);
            AtomicReference<Boolean> succeeded = new AtomicReference<>(false);
            SwingWorker<String, Void> worker = busy.run("Long job", true, progress -> {
                started.countDown();
                while (!progress.isCancelled()) {
                    Thread.onSpinWait();
                }
                return "never used";
            }, value -> succeeded.set(true), null);
            assertThat(started.await(30, TimeUnit.SECONDS)).isTrue();
            SwingUtilities.invokeAndWait(() -> { });

            // Esc pressed on the button that started the work, as it usually is.
            SwingUtilities.invokeAndWait(() -> KeyboardFocusManager.getCurrentKeyboardFocusManager().dispatchEvent(
                    new KeyEvent(refresh, KeyEvent.KEY_PRESSED, System.currentTimeMillis(), 0,
                            KeyEvent.VK_ESCAPE, KeyEvent.CHAR_UNDEFINED)));
            Thread.sleep(200);
            SwingUtilities.invokeAndWait(() -> { });

            assertThat(worker.isCancelled()).isTrue();
            assertThat(succeeded).hasValue(false);
            assertThat(busy.isBusy()).isFalse();
        } finally {
            SwingUtilities.invokeAndWait(frame[0]::dispose);
        }
    }
}
