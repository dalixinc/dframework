package com.dframework.fxdemo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import javafx.application.Platform;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.dframework.serve.WebLauncher;

/**
 * The Web group's screen in each state: not in this copy, not built, built, and serving. Nothing here presses Open,
 * which would start a real browser. Mirrors the Swing demo's {@code WebPageTest}.
 */
class WebPageTest {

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
        task.get(60, TimeUnit.SECONDS);
    }

    @TempDir
    Path repo;

    @Test
    void saysWhatToDoUntilTheAppIsBuiltThenServesIt() throws Exception {
        Path web = Files.createDirectories(repo.resolve("web"));
        Files.writeString(web.resolve("package.json"), "{}");
        AtomicReference<WebLauncher.Found> found = new AtomicReference<>(WebLauncher.find(List.of(repo)));
        try (WebLauncher launcher = new WebLauncher()) {
            WebPage[] screen = new WebPage[1];
            onFx(() -> {
                screen[0] = new WebPage(launcher, found::get);
                assertThat(screen[0].status.getText()).contains("npm run build");
                assertThat(screen[0].open.isDisabled()).isTrue();
                assertThat(screen[0].look.isVisible()).isTrue();
            });

            // Build it, and look again.
            Files.createDirectories(web.resolve("dist"));
            Files.writeString(web.resolve("dist/index.html"), "<!DOCTYPE html>");
            found.set(WebLauncher.find(List.of(repo)));
            onFx(() -> {
                screen[0].setVisible(false);
                screen[0].setVisible(true);   // shown again, as the showcase does: it looks again by itself
                assertThat(screen[0].status.getText()).startsWith("Ready to open");
                assertThat(screen[0].open.isDisabled()).isFalse();
                assertThat(screen[0].stop.isDisabled()).isTrue();
                assertThat(screen[0].look.isVisible()).isFalse();
            });

            // Served (as Open would, without the browser), then stopped.
            String url = launcher.start(web.resolve("dist"));
            onFx(() -> {
                screen[0].lookAgain();
                assertThat(screen[0].status.getText()).contains(url);
                assertThat(screen[0].stop.isDisabled()).isFalse();
                screen[0].stop.fire();
                assertThat(launcher.url()).isEmpty();
                assertThat(screen[0].status.getText()).startsWith("Ready to open");
            });
        }
    }

    @Test
    void saysWhereItLookedIfTheAppIsNotInThisCopy() throws Exception {
        try (WebLauncher launcher = new WebLauncher()) {
            onFx(() -> {
                WebPage screen = new WebPage(launcher, () -> WebLauncher.find(List.of(repo)));
                assertThat(screen.status.getText()).contains("isn't in this copy").contains(repo.toString());
                assertThat(screen.open.isDisabled()).isTrue();
            });
        }
    }
}
