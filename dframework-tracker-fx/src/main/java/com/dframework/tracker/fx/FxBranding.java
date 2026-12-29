package com.dframework.tracker.fx;

import com.dframework.core.icon.DIcons;
import com.dframework.tracker.TrackerInfo;
import java.io.InputStream;
import java.util.List;
import java.util.stream.Stream;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.stage.StageStyle;
import javafx.stage.Window;

/**
 * The Image 7 Synthetics logo, on Tracker Three's splash and in About Tracker Three, where Tracker Two had the
 * Independent Systems logo.
 */
public final class FxBranding {

    /** The cream the logo sits on. */
    static final String PAPER = "#FDEED3";

    private static Image logo;

    private FxBranding() {
    }

    public static synchronized Image logo() {
        if (logo == null) {
            try (InputStream in = TrackerInfo.class.getResourceAsStream(TrackerInfo.LOGO)) {
                if (in == null) {
                    throw new IllegalStateException(TrackerInfo.LOGO + " is missing");
                }
                logo = new Image(in);
            } catch (java.io.IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        }
        return logo;
    }

    /** Its icon, for its windows' corners and the taskbar. */
    static List<Image> icons() {
        return Stream.of(32, 64).flatMap(size -> DIcons.spectrum(TrackerInfo.ICON, size, false).stream())
                .map(url -> new Image(url.toExternalForm())).toList();
    }

    /** The logo on its own background, this many pixels wide. */
    public static Node logo(double width) {
        ImageView view = new ImageView(logo());
        view.setFitWidth(width);
        view.setPreserveRatio(true);
        view.setSmooth(true);
        StackPane box = new StackPane(view);
        box.setPadding(new Insets(8));
        box.setStyle("-fx-background-color: " + PAPER + ";");
        return box;
    }

    /** The splash, shown while the database opens. */
    public static Stage splash() {
        Label name = new Label(TrackerInfo.nameAndVersion());
        name.setStyle("-fx-font-size: 20px; -fx-font-weight: bold; -fx-text-fill: #1E1E3A;");
        Label by = new Label("Built by " + TrackerInfo.BUILT_BY);
        by.setStyle("-fx-text-fill: #3A3A55;");
        Label loading = new Label("Opening the database\u2026");
        loading.setStyle("-fx-text-fill: #55556A;");
        VBox box = new VBox(6, logo(420), name, by, loading);
        box.setAlignment(Pos.CENTER);
        box.setPadding(new Insets(18, 26, 18, 26));
        box.setStyle("-fx-background-color: " + PAPER + "; -fx-border-color: #2B2B48; -fx-border-width: 2;");
        Stage stage = new Stage(StageStyle.UNDECORATED);
        stage.setTitle(TrackerInfo.NAME);
        stage.setScene(new Scene(box));
        stage.centerOnScreen();
        return stage;
    }

    /** About Tracker Three: who built it, with the logo. */
    public static void showAbout(Window owner) {
        Alert about = new Alert(Alert.AlertType.NONE, "", ButtonType.OK);
        about.setTitle("About " + TrackerInfo.NAME);
        about.setHeaderText(null);
        Label text = new Label(TrackerInfo.about());
        text.setId("about");
        text.setWrapText(true);
        text.setMaxWidth(320);
        VBox box = new VBox(10, logo(300), text);
        about.getDialogPane().setContent(box);
        if (owner != null) {
            about.initOwner(owner);
        }
        about.showAndWait();
    }
}
