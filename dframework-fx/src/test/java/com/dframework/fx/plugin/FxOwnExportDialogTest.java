package com.dframework.fx.plugin;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.ButtonBase;
import javafx.scene.control.Label;
import javafx.scene.control.RadioButton;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.dframework.core.DFramework;
import com.dframework.core.export.OwnExport;
import com.dframework.core.export.OwnProgram;
import com.dframework.core.export.WebBuild;
import com.dframework.fx.FxToolkit;

/** The export window of an App Deck that's a program of its own, used without showing it. */
class FxOwnExportDialogTest {

    @TempDir
    Path temp;

    @BeforeAll
    static void start() {
        FxToolkit.start();
    }

    private static Stream<Node> all(Parent parent) {
        return parent.getChildrenUnmodifiable().stream()
                .flatMap(each -> each instanceof Parent inside ? Stream.concat(Stream.of(each), all(inside)) : Stream.of(each));
    }

    private static ButtonBase button(Parent in, String text) {
        return all(in).filter(ButtonBase.class::isInstance).map(ButtonBase.class::cast).filter(each -> text.equals(each.getText()))
                .findFirst().orElseThrow();
    }

    private static boolean says(Parent in, String words) throws Exception {
        return FxToolkit.onFx(() -> all(in).filter(Label.class::isInstance).anyMatch(each -> ((Label) each).getText().contains(words)));
    }

    @Test
    void exportsTheKindThatCanBeMadeAndSaysWhyNotTheOthers() throws Exception {
        Path site = temp.resolve("site");
        Files.createDirectories(site.resolve("sketch"));
        Files.writeString(site.resolve("sketch/index.html"), "the page");
        OwnExport export = OwnExport.onServer(new OwnProgram("sketch", "Sketch Pad", "paint", Map.of(), "It opens.", Optional.of(
                new OwnProgram.Server(DFramework.class.getName(), "sketch", 8700, "does the sketching"))), WebBuild.built(site, Optional.empty()));

        FxOwnExportDialog dialog = FxToolkit.onFx(() -> new FxOwnExportDialog(null, export, temp));
        Parent root = dialog.stage().getScene().getRoot();
        assertThat(dialog.stage().getTitle()).isEqualTo("Export Sketch Pad");
        assertThat(((RadioButton) button(root, "Condensed Web Zip")).isSelected()).isTrue();
        assertThat(button(root, "Self-Contained Native Zip").isDisable()).isTrue();
        assertThat(says(root, "Not here: A desktop zip can't be made from the browser.")).isTrue();
        TextField place = (TextField) all(root).filter(TextField.class::isInstance).findFirst().orElseThrow();
        Path zip = temp.resolve("sketch-web.zip");
        assertThat(place.getText()).isEqualTo(zip.toString());
        assertThat(button(root, "Open folder").isDisable()).isTrue();

        FxToolkit.onFx(() -> {
            place.setText(temp.toString());
            button(root, "Export").fire();
            return null;
        });
        assertThat(says(root, "is a folder. Add a name for the zip.")).isTrue();
        assertThat(FxToolkit.onFx(() -> {
            place.setText(zip.toString());
            button(root, "Export").fire();
            return button(root, "Close").isDisable();
        })).as("while it works").isTrue();
        for (int i = 0; i < 300 && FxToolkit.onFx(() -> button(root, "Open folder").isDisable()); i++) {
            Thread.sleep(100);
        }
        assertThat(zip).isRegularFile();
        assertThat(says(root, "sketch-web.zip")).isTrue();
        TextArea output = (TextArea) all(root).filter(TextArea.class::isInstance).findFirst().orElseThrow();
        assertThat(FxToolkit.onFx(() -> output.getText())).contains("Zipping it");
        assertThat(button(root, "Close").isDisable()).isFalse();
    }
}
