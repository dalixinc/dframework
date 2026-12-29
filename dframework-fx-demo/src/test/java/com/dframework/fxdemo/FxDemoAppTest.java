package com.dframework.fxdemo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import javafx.application.Platform;
import javafx.scene.layout.StackPane;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import com.dframework.fx.nav.DBreadcrumbBar;
import com.dframework.fx.nav.DOutlookBar;

/** The demo's own start: a screen whose icon is missing would stop the whole demo opening. */
class FxDemoAppTest {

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

    @Test
    void buildsEveryScreenOnItsOutlookBar() throws Exception {
        FutureTask<Void> task = new FutureTask<>(() -> {
            FxDemoApp demo = new FxDemoApp();
            try {
                DOutlookBar bar = demo.navigation(new StackPane(), new DBreadcrumbBar());
                assertThat(bar.getGroups()).extracting(DOutlookBar.Group::getTitle)
                        .contains("Showcase", "Admin", "App Decks", "Plugins");
                assertThat(bar.getGroups().stream().filter(g -> g.getTitle().equals("App Decks")).findFirst()
                        .orElseThrow().getItems()).extracting(DOutlookBar.Item::getText)
                        .containsExactly("Tracker\nThree", "DScribbler", "DVisualiser", "DPaint", "Office");
            } finally {
                demo.stop();
            }
        }, null);
        Platform.runLater(task);
        task.get(60, TimeUnit.SECONDS);
    }
}
