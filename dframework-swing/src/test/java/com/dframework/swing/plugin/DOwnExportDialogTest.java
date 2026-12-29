package com.dframework.swing.plugin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeFalse;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.stream.Stream;

import javax.swing.AbstractButton;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.dframework.core.DFramework;
import com.dframework.core.export.OwnExport;
import com.dframework.core.export.OwnProgram;
import com.dframework.core.export.WebBuild;

/** The export window of an App Deck that's a program of its own, used without showing it. */
class DOwnExportDialogTest {

    @TempDir
    Path temp;

    private static <T> T onSwing(Callable<T> work) throws Exception {
        FutureTask<T> task = new FutureTask<>(work);
        SwingUtilities.invokeAndWait(task);
        return task.get();
    }

    private static Stream<Component> all(Container container) {
        return Arrays.stream(container.getComponents())
                .flatMap(each -> each instanceof Container inside ? Stream.concat(Stream.of(each), all(inside)) : Stream.of(each));
    }

    private static AbstractButton button(Container in, String text) {
        return all(in).filter(AbstractButton.class::isInstance).map(AbstractButton.class::cast)
                .filter(each -> text.equals(each.getText())).findFirst().orElseThrow();
    }

    private static boolean says(Container in, String words) throws Exception {
        return onSwing(() -> all(in).filter(JTextArea.class::isInstance).anyMatch(each -> ((JTextArea) each).getText().contains(words)));
    }

    @Test
    void exportsTheKindThatCanBeMadeAndSaysWhyNotTheOthers() throws Exception {
        assumeFalse(GraphicsEnvironment.isHeadless(), "needs a display");
        Path site = temp.resolve("site");
        Files.createDirectories(site.resolve("sketch"));
        Files.writeString(site.resolve("sketch/index.html"), "the page");
        OwnExport export = OwnExport.onServer(new OwnProgram("sketch", "Sketch Pad", "paint", Map.of(), "It opens.", Optional.of(
                new OwnProgram.Server(DFramework.class.getName(), "sketch", 8700, "does the sketching"))), WebBuild.built(site, Optional.empty()));

        DOwnExportDialog dialog = onSwing(() -> new DOwnExportDialog(null, export, temp));
        try {
            assertThat(dialog.getTitle()).isEqualTo("Export Sketch Pad");
            assertThat(button(dialog, "Condensed Web Zip").isSelected()).isTrue();
            assertThat(button(dialog, "Self-Contained Native Zip").isEnabled()).isFalse();
            assertThat(says(dialog, "Not here: A desktop zip can't be made from the browser.")).isTrue();
            JTextField place = (JTextField) all(dialog).filter(JTextField.class::isInstance).findFirst().orElseThrow();
            Path zip = temp.resolve("sketch-web.zip");
            assertThat(place.getText()).isEqualTo(zip.toString());
            assertThat(button(dialog, "Open folder").isEnabled()).isFalse();

            onSwing(() -> {
                place.setText(temp.toString());
                button(dialog, "Export").doClick(0);
                return null;
            });
            assertThat(says(dialog, "is a folder. Add a name for the zip.")).isTrue();
            onSwing(() -> {
                place.setText(zip.toString());
                button(dialog, "Export").doClick(0);
                assertThat(button(dialog, "Close").isEnabled()).as("while it works").isFalse();
                return null;
            });
            for (int i = 0; i < 300 && !onSwing(() -> button(dialog, "Open folder").isEnabled()); i++) {
                Thread.sleep(100);
            }
            assertThat(zip).isRegularFile();
            assertThat(says(dialog, "sketch-web.zip")).isTrue();
            assertThat(says(dialog, "Zipping it")).isTrue();
            assertThat(button(dialog, "Close").isEnabled()).isTrue();
        } finally {
            onSwing(() -> {
                dialog.dispose();
                return null;
            });
        }
    }
}
