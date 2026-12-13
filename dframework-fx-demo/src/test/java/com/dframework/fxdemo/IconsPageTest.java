package com.dframework.fxdemo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import javafx.application.Platform;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.stage.Stage;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.dframework.core.icon.IconCatalogue;
import com.dframework.core.icon.IconCatalogue.Entry;
import com.dframework.core.icon.IconColour;

/** Mirrors the Swing demo's {@code IconsScreenTest}. */
class IconsPageTest {

    private final List<String> copied = new ArrayList<>();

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
        task.get(60, TimeUnit.SECONDS);   // generous: a busy parallel build can hold up the JavaFX thread
    }

    /** A page that has been hidden and shown, as the showcase does. */
    private IconsPage shownPage() {
        IconsPage page = new IconsPage(copied::add);
        page.setVisible(false);
        page.setVisible(true);
        return page;
    }

    @Test
    void showsEveryIconInEveryColourSizeAndTheme() throws Exception {
        onFx(() -> {
            IconsPage page = shownPage();
            for (IconCatalogue pack : IconCatalogue.values()) {
                page.pack.setValue(pack);
                assertThat(page.icons.getChildren()).hasSize(pack.entries().size());
                for (int size : pack.sizes()) {
                    page.size.setValue(size);
                    for (IconColour colour : IconColour.values()) {
                        page.colour.setValue(colour);
                        for (IconsPage.Backdrop backdrop : IconsPage.Backdrop.values()) {
                            page.backdrop.setValue(backdrop);
                            Entry last = pack.entries().get(pack.entries().size() - 1);
                            assertThat(page.picture(last)).as(pack + " " + size + " " + colour + " " + backdrop)
                                    .hasValueSatisfying(image -> assertThat(image.isError()).isFalse());
                        }
                    }
                }
            }
        });
    }

    @Test
    void loadsNothingUntilItIsShown() throws Exception {
        onFx(() -> {
            IconsPage page = new IconsPage(copied::add);
            page.setVisible(false);
            page.colour.setValue(IconColour.RUBY);
            assertThat(page.icons.getChildren()).isEmpty();
            page.setVisible(true);
            assertThat(page.icons.getChildren()).hasSize(34);
        });
    }

    @Test
    void searchNarrowsTheListAndCounts() throws Exception {
        onFx(() -> {
            IconsPage page = shownPage();
            assertThat(page.count.getText()).isEqualTo("34 of 34");
            page.search.setText("server");
            page.colour.setValue(IconColour.RUBY);   // draws again, without waiting for the search delay

            assertThat(page.count.getText()).isEqualTo("1 of 34");
            assertThat(((Button) page.icons.getChildren().get(0)).getText()).isEqualTo("d-server");
        });
    }

    @Test
    void clickingATileCopiesItsId() throws Exception {
        onFx(() -> {
            IconsPage page = shownPage();
            Stage stage = new Stage();
            stage.setScene(new Scene(page, 800, 500));
            stage.show();
            try {
                ((Button) page.icons.getChildren().get(0)).fire();
            } finally {
                stage.close();
            }
        });
        assertThat(copied).containsExactly("controls");
    }

    @Test
    void changingPackKeepsTheSizeIfItCan() throws Exception {
        onFx(() -> {
            IconsPage page = shownPage();
            page.size.setValue(64);
            page.pack.setValue(IconCatalogue.SPECTRUM);
            assertThat(page.size.getValue()).isEqualTo(64);
            page.size.setValue(16);
            page.pack.setValue(IconCatalogue.JEWELS);
            assertThat(page.size.getValue()).as("jewels have no 16").isEqualTo(48);
        });
    }
}
