package com.dframework.dpaint.fx;

import com.dframework.core.applet.AppletConfig;
import com.dframework.core.applet.AppletException;
import com.dframework.core.export.OwnExport;
import com.dframework.core.icon.DIcons;
import com.dframework.dpaint.DPaintInfo;
import com.dframework.dpaint.Help;
import com.dframework.core.applet.Recent;
import com.dframework.fx.applet.FxApplet;
import com.dframework.fx.plugin.FxLogin;
import com.dframework.fx.plugin.FxOwnExportDialog;
import com.dframework.fx.theme.FxTheme;
import com.dframework.fx.theme.FxThemeManager;
import com.dframework.kb.DeckHelp;
import com.dframework.kb.fx.FxHelpWindow;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;
import javafx.animation.PauseTransition;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.control.Alert;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.image.Image;
import javafx.scene.input.KeyCombination;
import javafx.stage.Stage;
import javafx.stage.WindowEvent;
import javafx.util.Duration;

/**
 * DPaint for JavaFX, as its own application.
 *
 * <p>{@code --applet file} runs that App Deck file instead of the one that comes with DPaint, such as one with more
 * Cartridges.
 */
public final class DPaintFxApp extends Application {

    /** How long the window is kept in front of every other as it opens. */
    private static final Duration FRONT = Duration.seconds(1);

    private FxApplet applet;

    /** JavaFX makes it. */
    public DPaintFxApp() {
        // Nothing to set up until JavaFX calls start.
    }

    @Override
    public void start(Stage ignored) {
        FxThemeManager.apply(FxTheme.PRIMER_LIGHT);
        Platform.setImplicitExit(false);   // the login closes before the window opens
        enter(FxLogin.of(DPaintInfo.PROGRAM, icons(), scene -> {
            FxHelpWindow.openWithF1(scene, Help.DECK);
            return FxHelpWindow.button(Help.DECK);
        }));
    }

    private static List<Image> icons() {
        return DIcons.spectrum(DPaintInfo.PAINT_ICON, 64, false).stream().map(url -> new Image(url.toExternalForm())).toList();
    }

    /** Opens the window, once whoever it is has logged in, if they have to. */
    private void enter(FxLogin login) {
        if (!login.enter()) {
            Platform.exit();
            return;
        }
        OwnExport export;
        try {
            AppletConfig config = DPaintInfo.deck(DPaintInfo.deckArgument(getParameters().getRaw()));
            applet = FxApplet.create(config);
            export = export(config);
        } catch (AppletException e) {
            String what = DPaintInfo.NAME + " can't start";
            System.err.println(what + ": " + e.getMessage());
            Alert box = new Alert(Alert.AlertType.ERROR, e.getMessage());
            box.setTitle(what);
            box.setHeaderText(what);
            box.showAndWait();
            Platform.exit();
            return;
        }
        Runtime.getRuntime().addShutdownHook(new Thread(applet::dispose, "dpaint-shutdown"));
        Stage stage = applet.stage();
        stage.getIcons().setAll(icons());
        applet.setAbout(() -> FxBranding.showAbout(stage));
        fillFileMenu(applet, export);
        fillHelpMenu(applet);
        fillAdmin(applet, export);
        login.addTo(applet, DPaintInfo.ADMIN, () -> mayLeave(stage),
                () -> enter(login));
        stage.setAlwaysOnTop(true);   // Windows can open a program started from another one behind it
        PauseTransition front = new PauseTransition(FRONT);
        front.setOnFinished(e -> stage.setAlwaysOnTop(false));
        stage.setOnShown(e -> {
            stage.toFront();
            front.play();
        });
        // A picture that isn't saved is asked about first, and the window stays if that's cancelled.
        stage.addEventFilter(WindowEvent.WINDOW_CLOSE_REQUEST, e -> {
            if (!mayLeave(stage)) {
                e.consume();
            }
        });
        stage.setOnHidden(e -> Platform.exit());
        stage.show();
    }

    private static boolean mayLeave(Stage stage) {
        return !(stage.getScene().getRoot().lookup("#" + FxPaintView.ID) instanceof FxPaintView view) || view.mayLeave();
    }

    /** New, Open, Save and Save As, which the toolbar has too, with the same keys, and the export. */
    static void fillFileMenu(FxApplet applet, OwnExport export) {
        applet.addFileCommand("New...", KeyCombination.valueOf("Shortcut+N"), () -> paint(applet, FxPaintView::startNew));
        applet.addFileCommand("Open...", KeyCombination.valueOf("Shortcut+O"), () -> paint(applet, FxPaintView::open));
        applet.addFileList("Open Recent", menu -> paint(applet, view -> fillRecent(menu, view)));
        applet.addFileCommand("Save", KeyCombination.valueOf("Shortcut+S"), () -> paint(applet, FxPaintView::save));
        applet.addFileCommand("Save As...", KeyCombination.valueOf("Shortcut+Shift+S"), () -> paint(applet, FxPaintView::saveAs));
        FxOwnExportDialog.addToMenu(applet, export);
    }

    /** The help, with F1, above About DPaint. */
    static void fillHelpMenu(FxApplet applet) {
        FxHelpWindow.addToMenu(applet, Help.DECK);
    }

    /** The Outlook bar's Admin group. What it opens leaves the picture on screen. */
    static void fillAdmin(FxApplet applet, OwnExport export) {
        FxHelpWindow.addToBar(applet, DPaintInfo.ADMIN, Help.DECK);
        FxOwnExportDialog.addToBar(applet, DPaintInfo.ADMIN, export);
        applet.addBarCommand(DPaintInfo.ADMIN, Help.DECK.about(), DeckHelp.ABOUT_ICON, () -> FxBranding.showAbout(applet.stage()));
    }

    /** Exports DPaint with the App Deck it's showing. */
    static OwnExport export(AppletConfig deck) {
        return FxOwnExportDialog.of(DPaintInfo.PROGRAM, DPaintFxApp.class, deck);
    }

    private static void fillRecent(Menu menu, FxPaintView view) {
        for (Path file : view.recent().files()) {
            MenuItem item = new MenuItem(Recent.label(file));
            item.setMnemonicParsing(false);   // a name can have a _ in it
            item.setOnAction(e -> view.open(file));
            menu.getItems().add(item);
        }
        if (menu.getItems().isEmpty()) {
            MenuItem none = new MenuItem("No files yet");
            none.setDisable(true);
            menu.getItems().add(none);
            return;
        }
        MenuItem clear = new MenuItem("Clear the List");
        clear.setOnAction(e -> view.recent().clear());
        menu.getItems().addAll(new SeparatorMenuItem(), clear);
    }

    private static void paint(FxApplet applet, Consumer<FxPaintView> run) {
        applet.goTo(FxPaintView.class).ifPresent(run);
    }
}
