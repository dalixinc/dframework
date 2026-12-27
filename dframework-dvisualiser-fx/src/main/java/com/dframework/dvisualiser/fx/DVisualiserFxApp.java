package com.dframework.dvisualiser.fx;

import com.dframework.core.applet.AppletException;
import com.dframework.core.icon.DIcons;
import com.dframework.dvisualiser.DVisualiserInfo;
import com.dframework.fx.applet.FxApplet;
import com.dframework.fx.theme.FxTheme;
import com.dframework.fx.theme.FxThemeManager;
import javafx.animation.PauseTransition;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.control.Alert;
import javafx.scene.image.Image;
import javafx.stage.Stage;
import javafx.util.Duration;

/**
 * DVisualiser for JavaFX, as its own application.
 *
 * <p>{@code --applet file} runs that App Deck file instead of the one that comes with DVisualiser, such as one with more
 * Cartridges.
 */
public final class DVisualiserFxApp extends Application {

    /** How long the window is kept in front of every other as it opens. */
    private static final Duration FRONT = Duration.seconds(1);

    private FxApplet applet;

    /** JavaFX makes it. */
    public DVisualiserFxApp() {
        // Nothing to set up until JavaFX calls start.
    }

    @Override
    public void start(Stage ignored) {
        FxThemeManager.apply(FxTheme.PRIMER_LIGHT);
        try {
            applet = FxApplet.create(DVisualiserInfo.deck(DVisualiserInfo.deckArgument(getParameters().getRaw())));
        } catch (AppletException e) {
            String what = DVisualiserInfo.NAME + " can't start";
            System.err.println(what + ": " + e.getMessage());
            Alert box = new Alert(Alert.AlertType.ERROR, e.getMessage());
            box.setTitle(what);
            box.setHeaderText(what);
            box.showAndWait();
            Platform.exit();
            return;
        }
        Runtime.getRuntime().addShutdownHook(new Thread(applet::dispose, "dvisualiser-shutdown"));
        Stage stage = applet.stage();
        DIcons.spectrum(DVisualiserInfo.EQUATIONS_ICON, 64, false)
                .ifPresent(url -> stage.getIcons().setAll(new Image(url.toExternalForm())));
        applet.setAbout(() -> FxBranding.showAbout(stage));
        stage.setAlwaysOnTop(true);   // Windows can open a program started from another one behind it
        PauseTransition front = new PauseTransition(FRONT);
        front.setOnFinished(e -> stage.setAlwaysOnTop(false));
        stage.setOnShown(e -> {
            stage.toFront();
            front.play();
        });
        stage.setOnHidden(e -> Platform.exit());
        stage.show();
    }
}
