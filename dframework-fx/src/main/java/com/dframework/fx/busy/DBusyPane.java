package com.dframework.fx.busy;

import java.util.Objects;
import java.util.function.Consumer;

import javafx.animation.FadeTransition;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.beans.value.ChangeListener;
import javafx.concurrent.Task;
import javafx.concurrent.WorkerStateEvent;
import javafx.css.PseudoClass;
import javafx.event.Event;
import javafx.event.EventHandler;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

import com.dframework.fx.theme.FxTheme;
import com.dframework.fx.theme.FxThemeManager;

/**
 * Wraps a node so it can be covered with a "busy" overlay (dimmed, with a
 * spinner or progress ring and a message) that blocks mouse and keyboard
 * input to it while work runs. The rest of the window stays usable. The
 * JavaFX counterpart of the Swing {@code DBusyPanel}.
 *
 * <pre>{@code
 * DBusyPane busy = new DBusyPane(callsScreen);     // add busy where callsScreen went
 * busy.run("Loading calls…",
 *         progress -> repository.loadCalls(),       // background thread
 *         calls -> table.getItems().setAll(calls)); // back on the JavaFX thread
 * }</pre>
 *
 * <p>Or drive it by hand with {@link #start(String)} and {@link #stop()}. Calls
 * nest: the overlay stays until every {@code start} has had its {@code stop}.
 * It appears after a short delay, so quick jobs do not flicker. Every method
 * may be called from any thread.
 *
 * <p>Style classes, for a stylesheet: {@code d-busy-pane} on the pane,
 * {@code d-busy-overlay} on the dimmed layer (with the {@code :dark}
 * pseudo-class under a dark theme), {@code d-busy-card} on the card in its
 * middle, and {@code d-busy-message} and {@code d-busy-hint} on its text.
 */
public class DBusyPane extends StackPane {

    private static final System.Logger LOG = System.getLogger(DBusyPane.class.getName());
    private static final PseudoClass DARK = PseudoClass.getPseudoClass("dark");
    private static final Duration FADE = Duration.millis(160);
    private static final String STYLESHEET = Objects.requireNonNull(
            DBusyPane.class.getResource("/com/dframework/fx/dframework-fx.css"), "dframework-fx.css")
            .toExternalForm();

    /** Work to run in the background. */
    @FunctionalInterface
    public interface Work<T> {
        T call(Progress progress) throws Exception;
    }

    /** Lets running {@link Work} report back. Safe to call from any thread. */
    public interface Progress {
        /** 0 to 100, or -1 for "unknown" (spinner). */
        void setProgress(int percent);

        void setMessage(String message);

        /** True once the user has pressed Esc on cancellable work. Check it in loops. */
        boolean isCancelled();
    }

    private final Node content;
    private final StackPane overlay = new StackPane();
    private final ProgressIndicator indicator = new ProgressIndicator(ProgressIndicator.INDETERMINATE_PROGRESS);
    private final Label message = new Label();
    private final Label hint = new Label("Press Esc to cancel");
    private final PauseTransition showDelay = new PauseTransition(Duration.millis(200));
    private final FadeTransition fade = new FadeTransition(FADE, overlay);
    private final Consumer<FxTheme> themeListener = t -> applyTheme();
    private final ChangeListener<Node> focusGuard = (o, was, now) -> keepFocusOut(now);
    // On the scene, because focus is usually outside the pane: on the button that started the work.
    private final EventHandler<KeyEvent> escape = this::escapeCancels;

    private int depth;
    private boolean blocking;
    private Runnable cancel;

    public DBusyPane(Node content) {
        this.content = Objects.requireNonNull(content, "content");
        getStyleClass().add("d-busy-pane");
        getStylesheets().add(STYLESHEET);

        message.getStyleClass().add("d-busy-message");
        message.setWrapText(true);
        hint.getStyleClass().add("d-busy-hint");
        hint.setVisible(false);
        hint.setManaged(false);
        indicator.setPrefSize(44, 44);
        indicator.setMaxSize(44, 44);
        indicator.setFocusTraversable(false);

        VBox card = new VBox(10, indicator, message, hint);
        card.getStyleClass().add("d-busy-card");
        card.setAlignment(Pos.CENTER);
        card.setMaxSize(USE_PREF_SIZE, USE_PREF_SIZE);
        card.setMaxWidth(360);

        overlay.getStyleClass().add("d-busy-overlay");
        overlay.getChildren().add(card);
        overlay.setVisible(false);
        overlay.setFocusTraversable(false);
        // The overlay sits over the content, so it takes every click, drag and scroll meant for it.
        overlay.addEventHandler(MouseEvent.ANY, Event::consume);
        overlay.addEventHandler(ScrollEvent.ANY, Event::consume);
        // Keys go to whatever has focus, so filter them on their way down instead.
        addEventFilter(KeyEvent.ANY, this::filterKey);

        getChildren().addAll(content, overlay);

        showDelay.setOnFinished(e -> reveal());
        sceneProperty().addListener((o, was, now) -> {
            if (was != null) {
                was.focusOwnerProperty().removeListener(focusGuard);
                was.removeEventFilter(KeyEvent.KEY_PRESSED, escape);
                FxThemeManager.removeThemeListener(themeListener);
            }
            if (now != null) {
                FxThemeManager.addThemeListener(themeListener);
                if (blocking) {
                    now.focusOwnerProperty().addListener(focusGuard);
                    now.addEventFilter(KeyEvent.KEY_PRESSED, escape);
                }
            }
        });
        applyTheme();
    }

    /** The wrapped node. */
    public Node getContent() {
        return content;
    }

    /** Shows the overlay (after the show delay) with {@code text}. */
    public void start(String text) {
        onFx(() -> {
            message.setText(text);
            if (depth++ == 0) {
                if (showDelay.getDuration().lessThanOrEqualTo(Duration.ZERO)) {
                    reveal();
                } else {
                    showDelay.playFromStart();
                }
            }
        });
    }

    /** Ends one {@link #start}; the overlay goes when every start has ended. */
    public void stop() {
        onFx(() -> {
            if (depth == 0) {
                return;
            }
            if (--depth == 0) {
                showDelay.stop();
                fade.stop();
                overlay.setVisible(false);
                setCancel(null);
                indicator.setProgress(ProgressIndicator.INDETERMINATE_PROGRESS);
                setBlocking(false);
            }
        });
    }

    /** Whether the overlay is active (including during the show delay). Read it on the JavaFX thread. */
    public boolean isBusy() {
        return depth > 0;
    }

    /** Whether input is currently blocked, i.e. the overlay is actually showing. Read it on the JavaFX thread. */
    public boolean isBlocking() {
        return blocking;
    }

    /** The message on the overlay's card. */
    public String getMessage() {
        return message.getText();
    }

    public void setMessage(String text) {
        onFx(() -> message.setText(text));
    }

    /** 0 to 100 shows a progress ring; -1 (the default) shows a spinner. */
    public void setProgress(int percent) {
        onFx(() -> indicator.setProgress(percent < 0
                ? ProgressIndicator.INDETERMINATE_PROGRESS
                : Math.min(100, percent) / 100.0));
    }

    /** Milliseconds to wait before showing the overlay, so quick jobs don't flash it. Default 200. */
    public void setShowDelay(int millis) {
        onFx(() -> showDelay.setDuration(Duration.millis(Math.max(0, millis))));
    }

    /**
     * Runs {@code work} on a background thread with the overlay up.
     *
     * @param onSuccess called on the JavaFX thread with the result
     * @return the task, e.g. to cancel it
     */
    public <T> Task<T> run(String text, Work<T> work, Consumer<? super T> onSuccess) {
        return run(text, false, work, onSuccess, null);
    }

    /**
     * Runs {@code work} on a background thread with the overlay up.
     *
     * @param cancellable whether <kbd>Esc</kbd> cancels it (the work should check
     *                    {@link Progress#isCancelled()}; its thread is also interrupted)
     * @param onSuccess   called on the JavaFX thread with the result (not called if cancelled)
     * @param onFailure   called on the JavaFX thread with the exception the work threw;
     *                    {@code null} logs it instead
     * @return the task, e.g. to cancel it
     */
    public <T> Task<T> run(String text, boolean cancellable, Work<T> work,
            Consumer<? super T> onSuccess, Consumer<? super Throwable> onFailure) {
        Objects.requireNonNull(work, "work");
        Task<T> task = new Task<>() {
            private final Progress progress = new Progress() {
                @Override
                public void setProgress(int percent) {
                    DBusyPane.this.setProgress(percent);
                }

                @Override
                public void setMessage(String text) {
                    DBusyPane.this.setMessage(text);
                }

                @Override
                public boolean isCancelled() {
                    return taskCancelled();
                }
            };

            private boolean taskCancelled() {
                return isCancelled();
            }

            @Override
            protected T call() throws Exception {
                return work.call(progress);
            }
        };
        // Handlers rather than setOnSucceeded and friends, so callers can still set those.
        task.addEventHandler(WorkerStateEvent.WORKER_STATE_SUCCEEDED, e -> {
            stop();
            if (onSuccess != null) {
                onSuccess.accept(task.getValue());
            }
        });
        task.addEventHandler(WorkerStateEvent.WORKER_STATE_CANCELLED, e -> stop());
        task.addEventHandler(WorkerStateEvent.WORKER_STATE_FAILED, e -> {
            stop();
            if (onFailure != null) {
                onFailure.accept(task.getException());
            } else {
                LOG.log(System.Logger.Level.ERROR, "Background work failed: " + text, task.getException());
            }
        });
        onFx(() -> {
            indicator.setProgress(ProgressIndicator.INDETERMINATE_PROGRESS);
            start(text);
            setCancel(cancellable ? () -> task.cancel(true) : null);
            Thread thread = new Thread(task, "dframework-busy");
            thread.setDaemon(true);
            thread.start();
        });
        return task;
    }

    private void setCancel(Runnable action) {
        cancel = action;
        hint.setVisible(action != null);
        hint.setManaged(action != null);
    }

    private void reveal() {
        if (depth == 0) {
            return;
        }
        overlay.setOpacity(0);
        overlay.setVisible(true);
        fade.setFromValue(0);
        fade.setToValue(1);
        fade.playFromStart();
        setBlocking(true);
    }

    private void setBlocking(boolean on) {
        blocking = on;
        Scene scene = getScene();
        if (scene == null) {
            return;
        }
        scene.focusOwnerProperty().removeListener(focusGuard);
        scene.removeEventFilter(KeyEvent.KEY_PRESSED, escape);
        if (on) {
            scene.focusOwnerProperty().addListener(focusGuard);
            scene.addEventFilter(KeyEvent.KEY_PRESSED, escape);
            keepFocusOut(scene.getFocusOwner());
        }
    }

    /** Takes focus off the blocked content, however it got there (a click, Tab from outside, code). */
    private void keepFocusOut(Node owner) {
        if (blocking && owner != null && isInside(owner, content)) {
            // Run later: changing focus from inside a focus change confuses the scene.
            Platform.runLater(() -> {
                if (blocking && getScene() != null && isInside(getScene().getFocusOwner(), content)) {
                    requestFocus();
                }
            });
        }
    }

    private void filterKey(KeyEvent e) {
        if (blocking) {
            e.consume();
        }
    }

    /** Esc anywhere in the window cancels cancellable work, as the card says. */
    private void escapeCancels(KeyEvent e) {
        if (blocking && cancel != null && e.getCode() == KeyCode.ESCAPE) {
            Runnable c = cancel;
            setCancel(null);
            c.run();
            e.consume();
        }
    }

    private void applyTheme() {
        overlay.pseudoClassStateChanged(DARK, FxThemeManager.current().map(FxTheme::isDark).orElse(false));
    }

    private static boolean isInside(Node node, Node ancestor) {
        for (Node n = node; n != null; n = n.getParent()) {
            if (n == ancestor) {
                return true;
            }
        }
        return false;
    }

    private static void onFx(Runnable action) {
        if (Platform.isFxApplicationThread()) {
            action.run();
        } else {
            Platform.runLater(action);
        }
    }
}
