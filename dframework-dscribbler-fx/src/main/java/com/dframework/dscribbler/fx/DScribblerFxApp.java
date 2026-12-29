package com.dframework.dscribbler.fx;

import com.dframework.core.applet.AppletConfig;
import com.dframework.core.applet.AppletException;
import com.dframework.core.export.OwnExport;
import com.dframework.core.icon.DIcons;
import com.dframework.dscribbler.DScribblerInfo;
import com.dframework.dscribbler.Help;
import com.dframework.dscribbler.Notes;
import com.dframework.fx.applet.FxApplet;
import com.dframework.fx.plugin.FxLogin;
import com.dframework.fx.plugin.FxOwnExportDialog;
import com.dframework.fx.theme.FxTheme;
import com.dframework.fx.theme.FxThemeManager;
import com.dframework.kb.DeckHelp;
import com.dframework.kb.fx.FxHelpWindow;
import java.io.IOException;
import java.util.List;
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

    private FxApplet applet;

    /** JavaFX makes it. */
    public DScribblerFxApp() {
        // Nothing to set up until JavaFX calls start.
    }

    @Override
    public void start(Stage ignored) {
        FxThemeManager.apply(FxTheme.PRIMER_LIGHT);
        Platform.setImplicitExit(false);   // the login closes before the window opens
        enter(FxLogin.of(DScribblerInfo.PROGRAM, icons(), scene -> {
            FxHelpWindow.openWithF1(scene, Help.DECK);
            return FxHelpWindow.button(Help.DECK);
        }));
    }

    private static List<Image> icons() {
        return DIcons.jewel(DScribblerInfo.NOTES_ICON, 64).stream().map(url -> new Image(url.toExternalForm())).toList();
    }

    /** Opens the window, once whoever it is has logged in, if they have to. */
    private void enter(FxLogin login) {
        if (!login.enter()) {
            Platform.exit();
            return;
        }
        AppletConfig config;
        try {
            Notes.get();
            config = DScribblerInfo.deck(DScribblerInfo.deckArgument(getParameters().getRaw()));
            applet = FxApplet.create(config);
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
        stage.getIcons().setAll(icons());
        applet.setAbout(() -> FxBranding.showAbout(stage));
        fillFileMenu(applet);
        fillAdmin(applet, export(config));
        login.addTo(applet, DScribblerInfo.ADMIN, () -> true,
                () -> enter(login));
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

    /**
     * The help, on the Help menu, with F1, and the export, on the File menu. Both are in the Outlook bar's Admin group too, with
     * About. The screen stays as it is.
     */
    static void fillAdmin(FxApplet applet, OwnExport export) {
        FxOwnExportDialog.addToMenu(applet, export);
        FxHelpWindow.addToMenu(applet, Help.DECK);
        FxHelpWindow.addToBar(applet, DScribblerInfo.ADMIN, Help.DECK);
        FxOwnExportDialog.addToBar(applet, DScribblerInfo.ADMIN, export);
        applet.addBarCommand(DScribblerInfo.ADMIN, Help.DECK.about(), DeckHelp.ABOUT_ICON, () -> FxBranding.showAbout(applet.stage()));
    }

    /** Exports DScribbler with the App Deck it's showing. */
    static OwnExport export(AppletConfig deck) {
        return FxOwnExportDialog.of(DScribblerInfo.PROGRAM, DScribblerFxApp.class, deck);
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
