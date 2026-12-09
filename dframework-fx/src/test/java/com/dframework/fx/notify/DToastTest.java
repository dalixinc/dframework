package com.dframework.fx.notify;

import static com.dframework.fx.FxToolkit.onFx;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import javafx.geometry.Bounds;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.dframework.fx.FxToolkit;

class DToastTest {

    @BeforeAll
    static void startJavaFx() {
        FxToolkit.start();
        DToast.setAnimated(false);
    }

    @AfterAll
    static void animateAgain() {
        DToast.setAnimated(true);
    }

    private static Stage stage(StackPane root) {
        Stage stage = new Stage();
        stage.setScene(new Scene(root, 600, 400));
        stage.show();
        return stage;
    }

    /** Where the toast is on screen, without its shadow. */
    private static Bounds onScreen(DToast toast) {
        return toast.getContent().localToScreen(toast.getContent().getLayoutBounds());
    }

    private static String text(DToast toast) {
        return toast.getContent().lookupAll(".label").stream().map(n -> ((Label) n).getText()).toList().toString();
    }

    @Test
    void stacksUpwardsFromTheCornerAndClosesWhenDismissed() throws Exception {
        onFx(() -> {
            StackPane root = new StackPane();
            Stage stage = stage(root);
            try {
                DToast first = DToast.info(root, "First");
                DToast second = DToast.builder(root).type(DToast.Type.ERROR).title("dig failed").message("timed out")
                        .show();

                assertThat(DToast.showing(stage)).containsExactly(first, second);
                assertThat(text(second)).isEqualTo("[dig failed, timed out]");
                double firstY = onScreen(first).getMinY();
                assertThat(onScreen(first).getMaxY()).as("older toast sits above the newer")
                        .isLessThan(onScreen(second).getMinY());
                assertThat(onScreen(second).getMaxY()).as("inside the window")
                        .isLessThanOrEqualTo(stage.getY() + stage.getHeight());
                assertThat(onScreen(second).getMaxX()).isLessThanOrEqualTo(stage.getX() + stage.getWidth());

                second.dismiss();

                assertThat(second.isShowing()).isFalse();
                assertThat(DToast.showing(stage)).containsExactly(first);
                assertThat(onScreen(first).getMinY()).as("moves down into the gap")
                        .isGreaterThan(firstY);
            } finally {
                stage.close();
            }
        });
    }

    @Test
    void anActionRunsAndClosesTheToast() throws Exception {
        List<String> undone = new ArrayList<>();
        onFx(() -> {
            StackPane root = new StackPane();
            Stage stage = stage(root);
            try {
                DToast toast = DToast.builder(root).message("Deleted").action("Undo", () -> undone.add("undo")).sticky()
                        .show();

                ((Button) toast.getContent().lookup(".button")).fire();

                assertThat(undone).containsExactly("undo");
                assertThat(toast.isShowing()).isFalse();
            } finally {
                stage.close();
            }
        });
    }

    @Test
    void closingTheWindowClosesItsToasts() throws Exception {
        onFx(() -> {
            StackPane root = new StackPane();
            Stage stage = stage(root);
            DToast toast = DToast.builder(root).message("Bye").duration(Duration.ofMinutes(1)).show();

            stage.close();

            assertThat(toast.isShowing()).isFalse();
            assertThat(DToast.showing(stage)).isEmpty();
        });
    }

    @Test
    void needsAShowingWindow() {
        assertThatThrownBy(() -> DToast.info(new Label("not in a window"), "Hello"))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
