package com.dframework.builder.fx;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

/** Running the builder's tests on the JavaFX thread, in windows the size of the user's. */
final class Fx {

    private static final List<Stage> STAGES = new ArrayList<>();

    private Fx() {
    }

    static void start() {
        try {
            Platform.startup(() -> { });
            Platform.setImplicitExit(false);
        } catch (IllegalStateException alreadyRunning) {
            // fine
        } catch (RuntimeException | UnsatisfiedLinkError noDisplay) {
            assumeTrue(false, "JavaFX can't start here: " + noDisplay);
        }
    }

    static <T> T on(Callable<T> work) throws Exception {
        FutureTask<T> task = new FutureTask<>(work);
        Platform.runLater(task);
        try {
            return task.get(60, TimeUnit.SECONDS);
        } catch (ExecutionException e) {
            if (e.getCause() instanceof Exception cause) {
                throw cause;
            }
            throw e;
        }
    }

    static void run(Runnable work) throws Exception {
        on(() -> {
            work.run();
            return null;
        });
    }

    /** Shows {@code node} in a 1000 × 640 window, laid out, so toasts have somewhere to go. On the JavaFX thread. */
    static void show(Node node) {
        Stage stage = new Stage();
        stage.setScene(new Scene(new StackPane(node), 1000, 640));
        stage.show();
        stage.getScene().getRoot().applyCss();
        stage.getScene().getRoot().layout();
        STAGES.add(stage);
    }

    static void closeAll() throws Exception {
        run(() -> {
            STAGES.forEach(Stage::close);
            STAGES.clear();
        });
    }

    static void await(BooleanSupplier done) throws Exception {
        Thread.sleep(50);
        long deadline = System.currentTimeMillis() + 30_000;
        while (!on(done::getAsBoolean)) {
            assertThat(System.currentTimeMillis()).as("waited too long").isLessThan(deadline);
            Thread.sleep(50);
        }
    }

    /** All the labels' words under {@code node}, one after another. */
    static String text(Node node) {
        StringBuilder out = new StringBuilder();
        collect(node, n -> {
            if (n instanceof Label l && l.getText() != null) {
                out.append(l.getText()).append('\n');
            }
        });
        return out.toString();
    }

    static Button button(Node node, String text) {
        List<Button> found = new ArrayList<>();
        collect(node, n -> {
            if (n instanceof Button b && text.equals(b.getText())) {
                found.add(b);
            }
        });
        return found.isEmpty() ? null : found.getFirst();
    }

    private static void collect(Node node, java.util.function.Consumer<Node> each) {
        each.accept(node);
        if (node instanceof javafx.scene.control.ScrollPane s && s.getContent() != null) {
            collect(s.getContent(), each);
        }
        if (node instanceof Parent p) {
            p.getChildrenUnmodifiable().forEach(c -> collect(c, each));
        }
    }
}
