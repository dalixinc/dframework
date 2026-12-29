package com.dframework.tracker.fx;

import com.dframework.core.applet.AppletConfig;
import com.dframework.core.applet.AppletException;
import com.dframework.core.export.AppDeckFile;
import com.dframework.core.export.OwnExport;
import com.dframework.fx.applet.FxApplet;
import com.dframework.fx.plugin.FxMetaCreator;
import com.dframework.fx.plugin.FxOwnExportDialog;
import com.dframework.fx.theme.FxTheme;
import com.dframework.fx.theme.FxThemeManager;
import com.dframework.kb.DeckHelp;
import com.dframework.kb.fx.FxHelpWindow;
import com.dframework.tracker.AccessFlag;
import com.dframework.tracker.Help;
import com.dframework.tracker.Session;
import com.dframework.tracker.Tracker;
import com.dframework.tracker.TrackerDeck;
import com.dframework.tracker.TrackerInfo;
import com.dframework.tracker.page.LoginPage;
import com.dframework.tracker.report.Reports;
import java.nio.file.Path;
import java.util.List;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.concurrent.Task;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Menu;
import javafx.scene.control.MenuBar;
import javafx.scene.control.MenuItem;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;

/**
 * Tracker Three for JavaFX, as its own application: the splash, then the login, then the App Deck, with the Outlook
 * bar showing only what the user's access level allows.
 *
 * <p>{@code --applet file} runs that App Deck file instead of the one that comes with Tracker Three, as the Meta
 * Creator's Test run does after Cartridges are added to it.
 */
public final class TrackerThreeFxApp extends Application {

    /** How long the splash stays, at the least, as Tracker Two's did. */
    static final long SPLASH_MILLIS = 2000;

    /** The Outlook bar's group for the help and About. */
    static final String HELP = "Help";

    private FxApplet applet;

    /** JavaFX makes it. */
    public TrackerThreeFxApp() {
        // Nothing to set up until JavaFX calls start.
    }

    @Override
    public void start(Stage ignored) {
        Platform.setImplicitExit(false);
        FxThemeManager.apply(FxTheme.PRIMER_LIGHT);
        Path deck = deck(getParameters().getRaw());
        Stage splash = FxBranding.splash();
        splash.show();
        long shown = System.currentTimeMillis();
        Task<Tracker> open = new Task<>() {
            @Override
            protected Tracker call() throws Exception {
                Tracker tracker = Tracker.get();
                Reports.warmUp();
                Thread.sleep(Math.max(0, SPLASH_MILLIS - (System.currentTimeMillis() - shown)));
                return tracker;
            }
        };
        open.setOnSucceeded(e -> {
            splash.close();
            logIn(open.getValue(), deck);
        });
        open.setOnFailed(e -> {
            splash.close();
            fail("Tracker Three can't open its database", open.getException());
        });
        Thread thread = new Thread(open, "tracker-three-open");
        thread.setDaemon(true);
        thread.start();
    }

    @Override
    public void stop() {
        Tracker.ifOpen().ifPresent(Tracker::closing);
        if (applet != null) {
            applet.dispose();
        }
    }

    static Path deck(List<String> args) {
        return AppDeckFile.given(args).orElse(null);
    }

    private void logIn(Tracker tracker, Path deck) {
        Stage login = new Stage();
        login.setTitle("Log in to " + TrackerInfo.NAME);
        login.getIcons().setAll(FxBranding.icons());
        FxPageView view = new FxPageView(new LoginPage(tracker, session -> Platform.runLater(() -> {
            login.close();
            applet = openDeck(tracker, session, deck);
        })), outcome -> { });
        VBox root = new VBox(FxBranding.logo(260), view);
        login.setScene(new Scene(root, 640, 590));
        FxHelpWindow.openWithF1(login.getScene(), Help.DECK);
        login.setOnCloseRequest(e -> {
            if (tracker.session().isEmpty()) {
                Platform.exit();
            }
        });
        view.start();
        login.show();
        view.focusFirst();
    }

    /** Shows the App Deck for someone logged in, and gives it back. */
    static FxApplet openDeck(Tracker tracker, Session session, Path deck) {
        try {
            AppletConfig whole = TrackerDeck.read(deck);
            AppletConfig config = TrackerDeck.forSession(whole, session);
            FxApplet applet = FxApplet.create(config);
            Stage stage = applet.stage();
            stage.getIcons().setAll(FxBranding.icons());
            applet.setAbout(() -> FxBranding.showAbout(stage));
            fillExport(applet, session, export(whole));
            fillHelp(applet);
            stage.setTitle(TrackerDeck.title(tracker, session));
            if (session.may(AccessFlag.SET_SYSTEM_PARAMETERS)
                    && stage.getScene().getRoot() instanceof BorderPane root
                    && root.getTop() instanceof MenuBar menus) {
                MenuItem creator = new MenuItem("Meta Creator\u2026");
                creator.setOnAction(e -> metaCreator(applet));
                menus.getMenus().add(menus.getMenus().size() - 1, new Menu("Tools", null, creator));
            }
            stage.setOnHidden(e -> Platform.exit());
            stage.show();
            return applet;
        } catch (AppletException e) {
            fail("Tracker Three can't start", e);
            return null;
        }
    }

    /**
     * The export, on the File menu and in the Outlook bar's Admin group, for those whose access level has that group. The
     * Outlook bar is as they may see it, but the export is of the whole App Deck.
     */
    static void fillExport(FxApplet applet, Session session, OwnExport export) {
        if (session.may(AccessFlag.ADMIN_BAR)) {
            FxOwnExportDialog.addToMenu(applet, export);
            FxOwnExportDialog.addToBar(applet, TrackerInfo.ADMIN, export);
        }
    }

    /** Exports Tracker Three with this App Deck. None of its data goes in. */
    static OwnExport export(AppletConfig deck) {
        return FxOwnExportDialog.of(TrackerInfo.PROGRAM, TrackerThreeFxApp.class, deck);
    }

    /**
     * The help, on the Help menu, with F1, and in an Outlook bar group with About. It's a group of its own, as Admin is only
     * for those whose access level has it, and the help is for everyone.
     */
    static void fillHelp(FxApplet applet) {
        FxHelpWindow.addToMenu(applet, Help.DECK);
        FxHelpWindow.addToBar(applet, HELP, Help.DECK);
        applet.addBarCommand(HELP, Help.DECK.about(), DeckHelp.ABOUT_ICON, () -> FxBranding.showAbout(applet.stage()));
    }

    private static void metaCreator(FxApplet applet) {
        FxMetaCreator creator = new FxMetaCreator(applet.host());
        creator.allowTestRun(TrackerThreeFx.class);
        Stage window = new Stage();
        window.setTitle("Meta Creator - " + TrackerInfo.NAME);
        window.initOwner(applet.stage());
        window.setScene(new Scene(creator, 960, 600));
        window.show();
    }

    private static void fail(String what, Throwable e) {
        System.err.println(what + ": " + e.getMessage());
        Alert box = new Alert(Alert.AlertType.ERROR, e.getMessage());
        box.setHeaderText(what);
        box.showAndWait();
        Platform.exit();
    }

    /** For the tests: how long the splash waits, as a JavaFX duration. */
    static Duration splashTime() {
        return Duration.millis(SPLASH_MILLIS);
    }
}
