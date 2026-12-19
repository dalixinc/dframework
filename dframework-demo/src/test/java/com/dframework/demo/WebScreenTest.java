package com.dframework.demo;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

import java.awt.CardLayout;
import java.awt.GraphicsEnvironment;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;

import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.dframework.serve.WebLauncher;

/**
 * The Web group's screen in each state: not in this copy, not built, built, and serving. Nothing here presses Open,
 * which would start a real browser. The JavaFX demo's {@code WebPageTest} is the same.
 */
class WebScreenTest {

    @TempDir
    Path repo;

    @Test
    void saysWhatToDoUntilTheAppIsBuiltThenServesIt() throws Exception {
        Path web = Files.createDirectories(repo.resolve("web"));
        Files.writeString(web.resolve("package.json"), "{}");
        AtomicReference<WebLauncher.Found> found = new AtomicReference<>(WebLauncher.find(List.of(repo)));
        try (WebLauncher launcher = new WebLauncher()) {
            WebScreen[] screen = new WebScreen[1];
            SwingUtilities.invokeAndWait(() -> {
                screen[0] = new WebScreen(launcher, found::get);
                assertThat(screen[0].status.getText()).contains("npm run build");
                assertThat(screen[0].open.isEnabled()).isFalse();
                assertThat(screen[0].look.isVisible()).isTrue();
            });

            // Build it, and look again.
            Files.createDirectories(web.resolve("dist"));
            Files.writeString(web.resolve("dist/index.html"), "<!DOCTYPE html>");
            found.set(WebLauncher.find(List.of(repo)));
            SwingUtilities.invokeAndWait(() -> {
                screen[0].look.doClick();
                assertThat(screen[0].status.getText()).startsWith("Ready to open");
                assertThat(screen[0].open.isEnabled()).isTrue();
                assertThat(screen[0].stop.isEnabled()).isFalse();
                assertThat(screen[0].look.isVisible()).isFalse();
            });

            // Served (as Open would, without the browser), then stopped.
            String url = launcher.start(web.resolve("dist"));
            SwingUtilities.invokeAndWait(() -> {
                screen[0].lookAgain();
                assertThat(screen[0].status.getText()).contains(url);
                assertThat(screen[0].stop.isEnabled()).isTrue();
                screen[0].stop.doClick();
                assertThat(launcher.url()).isEmpty();
                assertThat(screen[0].status.getText()).startsWith("Ready to open");
            });
        }
    }

    @Test
    void looksAgainWhenShownAgain() throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless(), "needs a display");
        Path web = Files.createDirectories(repo.resolve("web"));
        Files.writeString(web.resolve("package.json"), "{}");
        try (WebLauncher launcher = new WebLauncher()) {
            JFrame[] frame = new JFrame[1];
            WebScreen[] screen = new WebScreen[1];
            CardLayout cards = new CardLayout();
            JPanel screens = new JPanel(cards);
            SwingUtilities.invokeAndWait(() -> {
                screen[0] = new WebScreen(launcher, () -> WebLauncher.find(List.of(repo)));
                screens.add(new JPanel(), "other");
                screens.add(screen[0], "web");
                frame[0] = new JFrame("WebScreenTest");
                frame[0].setContentPane(screens);
                frame[0].setSize(400, 300);
                frame[0].setVisible(true);
                assertThat(screen[0].open.isEnabled()).isFalse();
            });
            try {
                // Built while the demo runs, then the screen chosen on the bar again.
                Files.createDirectories(web.resolve("dist"));
                Files.writeString(web.resolve("dist/index.html"), "<!DOCTYPE html>");
                SwingUtilities.invokeAndWait(() -> cards.show(screens, "web"));
                SwingUtilities.invokeAndWait(() -> assertThat(screen[0].open.isEnabled()).isTrue());
            } finally {
                SwingUtilities.invokeAndWait(() -> frame[0].dispose());
            }
        }
    }

    @Test
    void saysWhereItLookedIfTheAppIsNotInThisCopy() throws Exception {
        try (WebLauncher launcher = new WebLauncher()) {
            SwingUtilities.invokeAndWait(() -> {
                WebScreen screen = new WebScreen(launcher, () -> WebLauncher.find(List.of(repo)));
                assertThat(screen.status.getText()).contains("isn't in this copy").contains(repo.toString());
                assertThat(screen.open.isEnabled()).isFalse();
            });
        }
    }
}
