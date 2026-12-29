package com.dframework.dvisualiser.fx;

import com.dframework.core.applet.AppletException;
import com.dframework.core.icon.DIcons;
import com.dframework.dvisualiser.DVisualiserInfo;
import com.dframework.dvisualiser.Help;
import com.dframework.fx.applet.FxApplet;
import com.dframework.fx.theme.FxTheme;
import com.dframework.fx.theme.FxThemeManager;
import com.dframework.kb.DeckHelp;
import com.dframework.kb.fx.FxHelpWindow;
import java.util.function.Consumer;
import javafx.animation.PauseTransition;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.control.Alert;
import javafx.scene.image.Image;
import javafx.scene.input.KeyCombination;
import javafx.stage.Stage;
import javafx.stage.WindowEvent;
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
    /** The Outlook bar's group for what isn't a screen. */
    private static final String ADMIN = "Admin";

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
        fillFileMenu(applet);
        fillHelp(applet);
        // Equations that aren't saved are asked about first, and the window stays if that's cancelled.
        stage.addEventFilter(WindowEvent.WINDOW_CLOSE_REQUEST, e -> equations(applet, view -> {
            if (!view.mayLeave()) {
                e.consume();
            }
        }));
        stage.setAlwaysOnTop(true);   // Windows can open a program started from another one behind it
        PauseTransition front = new PauseTransition(FRONT);
        front.setOnFinished(e -> stage.setAlwaysOnTop(false));
        stage.setOnShown(e -> {
            stage.toFront();
            front.play();
        });
        stage.setOnHidden(e -> Platform.exit());
        stage.show();
        equations(applet, view -> view.onTitle(stage::setTitle));   // there's no view until it's shown
    }

    /** The help, on the Help menu, with F1, and in the Outlook bar's Admin group with About. The screen stays as it is. */
    static void fillHelp(FxApplet applet) {
        FxHelpWindow.addToMenu(applet, Help.DECK);
        FxHelpWindow.addToBar(applet, ADMIN, Help.DECK);
        applet.addBarCommand(ADMIN, Help.DECK.about(), DeckHelp.ABOUT_ICON, () -> FxBranding.showAbout(applet.stage()));
    }

    /** New, Open, Save and Save As, for the equations. */
    static void fillFileMenu(FxApplet applet) {
        applet.addFileCommand("New", KeyCombination.valueOf("Shortcut+N"), () -> equations(applet, FxEquationsView::startNew));
        applet.addFileCommand("Open...", KeyCombination.valueOf("Shortcut+O"), () -> equations(applet, FxEquationsView::open));
        applet.addFileCommand("Save", KeyCombination.valueOf("Shortcut+S"), () -> equations(applet, FxEquationsView::save));
        applet.addFileCommand("Save As...", KeyCombination.valueOf("Shortcut+Shift+S"),
                () -> equations(applet, FxEquationsView::saveAs));
    }

    private static void equations(FxApplet applet, Consumer<FxEquationsView> run) {
        applet.goTo(FxEquationsView.class).ifPresent(run);
    }
}
