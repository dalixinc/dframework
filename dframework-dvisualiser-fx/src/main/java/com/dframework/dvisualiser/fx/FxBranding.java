package com.dframework.dvisualiser.fx;

import com.dframework.dvisualiser.DVisualiserInfo;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

/** About DVisualiser, with the Image 7 Synthetics logo. */
final class FxBranding {

    /** The cream the logo sits on. */
    private static final String PAPER = "#FDEED3";

    private FxBranding() {
    }

    static Node about() {
        ImageView picture;
        try (InputStream in = DVisualiserInfo.class.getResourceAsStream(DVisualiserInfo.LOGO)) {
            if (in == null) {
                throw new IllegalStateException(DVisualiserInfo.LOGO + " is missing");
            }
            picture = new ImageView(new Image(in));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        picture.setFitWidth(300);
        picture.setPreserveRatio(true);
        picture.setSmooth(true);
        picture.setAccessibleText(DVisualiserInfo.BUILT_BY);
        StackPane logo = new StackPane(picture);
        logo.setPadding(new Insets(8));
        logo.setStyle("-fx-background-color: " + PAPER + ";");
        Label text = new Label(DVisualiserInfo.about());
        text.setId("about");
        text.setWrapText(true);
        text.setMaxWidth(320);
        return new VBox(10, logo, text);
    }

    static void showAbout(Window owner) {
        Alert about = new Alert(Alert.AlertType.NONE, "", ButtonType.OK);
        about.setTitle("About " + DVisualiserInfo.NAME);
        about.setHeaderText(null);
        about.getDialogPane().setContent(about());
        about.initOwner(owner);
        about.showAndWait();
    }
}
