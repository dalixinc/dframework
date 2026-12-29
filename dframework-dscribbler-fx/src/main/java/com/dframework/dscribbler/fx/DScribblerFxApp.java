package com.dframework.dscribbler.fx;

import com.dframework.core.applet.AppletException;
import com.dframework.core.icon.DIcons;
import com.dframework.dscribbler.DScribblerInfo;
import com.dframework.dscribbler.Help;
import com.dframework.dscribbler.Notes;
import com.dframework.fx.applet.FxApplet;
import com.dframework.fx.theme.FxTheme;
import com.dframework.fx.theme.FxThemeManager;
import com.dframework.kb.DeckHelp;
import com.dframework.kb.fx.FxHelpWindow;
import java.io.IOException;
import java.util.function.Consumer;
import javafx.animation.PauseTransition;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.control.Alert;
import javafx.scene.image.Image;
import javafx.scene.input.KeyCombination;
import javafx.stage.Stage;
import javafx.util.Duration;

/**
 * DScribbler for JavaFX, as its own application.
 *
 * <p>{@code --applet file} runs that App Deck file instead of the one that comes with DScribbler, such as one with more
 * Cartridges.
 */
public final class DScribblerFxApp extends Application {

    /** How long the window is kept in front of every other as it opens. */
    private static final Duration FRONT = Duration.seconds(1);
    /** The Outlook bar's group for what isn't a screen. */
    private static final String ADMIN = "Admin";

    private FxApplet applet;

    /** JavaFX makes it. */
    public DScribblerFxApp() {
        // Nothing to set up until JavaFX calls start.
    }

    @Override
    public void start(Stage ignored) {
        FxThemeManager.apply(FxTheme.PRIMER_LIGHT);
        try {
            Notes.get();
            applet = FxApplet.create(DScribblerInfo.deck(DScribblerInfo.deckArgument(getParameters().getRaw())));
        } catch (IOException | AppletException e) {
            String what = DScribblerInfo.NAME + " can't start";
            System.err.println(what + ": " + e.getMessage());
            Alert box = new Alert(Alert.AlertType.ERROR, e.getMessage());
            box.setTitle(what);
            box.setHeaderText(what);
            box.showAndWait();
            Platform.exit();
            return;
        }
        // However the program ends, this saves what was typed last.
        Runtime.getRuntime().addShutdownHook(new Thread(applet::dispose, "dscribbler-shutdown"));
        Stage stage = applet.stage();
        DIcons.jewel(DScribblerInfo.NOTES_ICON, 64)
                .ifPresent(url -> stage.getIcons().setAll(new Image(url.toExternalForm())));
        applet.setAbout(() -> FxBranding.showAbout(stage));
        fillFileMenu(applet);
        fillHelp(applet);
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

    /** The help, on the Help menu, with F1, and in the Outlook bar's Admin group with About. The screen stays as it is. */
    static void fillHelp(FxApplet applet) {
        FxHelpWindow.addToMenu(applet, Help.DECK);
        FxHelpWindow.addToBar(applet, ADMIN, Help.DECK);
        applet.addBarCommand(ADMIN, Help.DECK.about(), DeckHelp.ABOUT_ICON, () -> FxBranding.showAbout(applet.stage()));
    }

    /** The three things to add. There's no Save, because a page is saved as it's typed. */
    static void fillFileMenu(FxApplet applet) {
        applet.addFileCommand("New Page", KeyCombination.valueOf("Shortcut+N"), () -> notes(applet, FxNotesView::addPage));
        applet.addFileCommand("New Section...", KeyCombination.valueOf("Shortcut+T"), () -> notes(applet, FxNotesView::addSection));
        applet.addFileCommand("New Notebook...", KeyCombination.valueOf("Shortcut+Shift+N"),
                () -> notes(applet, FxNotesView::addNotebook));
    }

    private static void notes(FxApplet applet, Consumer<FxNotesView> run) {
        applet.goTo(FxNotesView.class).ifPresent(run);
    }
}
