package com.dframework.dvisualiser.fx;

import com.dframework.core.applet.AppletConfig;
import com.dframework.core.applet.AppletException;
import com.dframework.core.export.OwnExport;
import com.dframework.core.icon.DIcons;
import com.dframework.dvisualiser.DVisualiserInfo;
import com.dframework.dvisualiser.Help;
import com.dframework.fx.applet.FxApplet;
import com.dframework.fx.plugin.FxLogin;
import com.dframework.fx.plugin.FxOwnExportDialog;
import com.dframework.fx.theme.FxTheme;
import com.dframework.fx.theme.FxThemeManager;
import com.dframework.kb.DeckHelp;
import com.dframework.kb.fx.FxHelpWindow;
import java.util.List;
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

    private FxApplet applet;

    /** JavaFX makes it. */
    public DVisualiserFxApp() {
        // Nothing to set up until JavaFX calls start.
    }

    @Override
    public void start(Stage ignored) {
        FxThemeManager.apply(FxTheme.PRIMER_LIGHT);
        Platform.setImplicitExit(false);   // the login closes before the window opens
        enter(FxLogin.of(DVisualiserInfo.PROGRAM, icons(), scene -> {
            FxHelpWindow.openWithF1(scene, Help.DECK);
            return FxHelpWindow.button(Help.DECK);
        }));
    }

    private static List<Image> icons() {
        return DIcons.spectrum(DVisualiserInfo.EQUATIONS_ICON, 64, false).stream().map(url -> new Image(url.toExternalForm())).toList();
    }

    /** Opens the window, once whoever it is has logged in, if they have to. */
    private void enter(FxLogin login) {
        if (!login.enter()) {
            Platform.exit();
            return;
        }
        AppletConfig config;
        try {
            config = DVisualiserInfo.deck(DVisualiserInfo.deckArgument(getParameters().getRaw()));
            applet = FxApplet.create(config);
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
        stage.getIcons().setAll(icons());
        applet.setAbout(() -> FxBranding.showAbout(stage));
        fillFileMenu(applet);
        fillAdmin(applet, export(config));
        login.addTo(applet, DVisualiserInfo.ADMIN, () -> applet.goTo(FxEquationsView.class).map(FxEquationsView::mayLeave).orElse(true),
                () -> enter(login));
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

    /**
     * The help, on the Help menu, with F1, and the export, on the File menu. Both are in the Outlook bar's Admin group too, with
     * About. The screen stays as it is.
     */
    static void fillAdmin(FxApplet applet, OwnExport export) {
        FxOwnExportDialog.addToMenu(applet, export);
        FxHelpWindow.addToMenu(applet, Help.DECK);
        FxHelpWindow.addToBar(applet, DVisualiserInfo.ADMIN, Help.DECK);
        FxOwnExportDialog.addToBar(applet, DVisualiserInfo.ADMIN, export);
        applet.addBarCommand(DVisualiserInfo.ADMIN, Help.DECK.about(), DeckHelp.ABOUT_ICON, () -> FxBranding.showAbout(applet.stage()));
    }

    /** Exports DVisualiser with the App Deck it's showing. */
    static OwnExport export(AppletConfig deck) {
        return FxOwnExportDialog.of(DVisualiserInfo.PROGRAM, DVisualiserFxApp.class, deck);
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
