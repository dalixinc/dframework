package com.dframework.office.fx;

import com.dframework.core.applet.AppletConfig;
import com.dframework.core.applet.AppletException;
import com.dframework.core.applet.Recent;
import com.dframework.core.export.OwnExport;
import com.dframework.core.icon.DIcons;
import com.dframework.fx.applet.FxApplet;
import com.dframework.fx.plugin.FxLogin;
import com.dframework.fx.plugin.FxOwnExportDialog;
import com.dframework.fx.theme.FxTheme;
import com.dframework.fx.theme.FxThemeManager;
import com.dframework.kb.DeckHelp;
import com.dframework.kb.fx.FxHelpWindow;
import com.dframework.office.Help;
import com.dframework.office.OfficeInfo;
import com.dframework.office.verba.Commands;
import com.dframework.office.verba.Commands.Command;
import com.dframework.office.verba.Typefaces;
import java.nio.file.Path;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Stream;
import javafx.animation.PauseTransition;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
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
 * Office for JavaFX, as its own application.
 *
 * <p>{@code --applet file} runs that App Deck file instead of the one that comes with Office, such as one with more
 * Cartridges.
 */
public final class OfficeFxApp extends Application {

    /** How long the window is kept in front of every other as it opens. */
    private static final Duration FRONT = Duration.seconds(1);

    /** JavaFX makes it. */
    public OfficeFxApp() {
        // Nothing to set up until JavaFX calls start.
    }

    @Override
    public void init() {
        Thread.ofVirtual().start(Typefaces::here);   // looking for the fonts takes a moment, so it starts now
    }

    @Override
    public void start(Stage ignored) {
        FxThemeManager.apply(FxTheme.PRIMER_LIGHT);
        Platform.setImplicitExit(false);   // the login closes before the window opens
        enter(FxLogin.of(OfficeInfo.PROGRAM, icons(), scene -> {
            FxHelpWindow.openWithF1(scene, Help.DECK);
            return FxHelpWindow.button(Help.DECK);
        }));
    }

    private static List<Image> icons() {
        return DIcons.spectrum(OfficeInfo.VERBA_ICON, 64, false).stream().map(url -> new Image(url.toExternalForm())).toList();
    }

    /** Opens the window, once whoever it is has logged in, if they have to. */
    private void enter(FxLogin login) {
        if (!login.enter()) {
            Platform.exit();
            return;
        }
        FxApplet applet;
        OwnExport export;
        try {
            AppletConfig config = OfficeInfo.deck(OfficeInfo.deckArgument(getParameters().getRaw()));
            applet = FxApplet.create(config);
            export = export(config);
        } catch (AppletException e) {
            String what = OfficeInfo.NAME + " can't start";
            System.err.println(what + ": " + e.getMessage());
            Alert box = new Alert(Alert.AlertType.ERROR, e.getMessage());
            box.setTitle(what);
            box.setHeaderText(what);
            box.showAndWait();
            Platform.exit();
            return;
        }
        Runtime.getRuntime().addShutdownHook(new Thread(applet::dispose, "office-shutdown"));
        Stage stage = applet.stage();
        stage.getIcons().setAll(icons());
        applet.setAbout(() -> FxBranding.showAbout(stage));
        fillFileMenu(applet, export);
        fillHelpMenu(applet);
        fillAdmin(applet, export);
        login.addTo(applet, OfficeInfo.ADMIN, () -> mayLeave(stage), () -> enter(login));
        stage.setAlwaysOnTop(true);   // Windows can open a program started from another one behind it
        PauseTransition front = new PauseTransition(FRONT);
        front.setOnFinished(e -> stage.setAlwaysOnTop(false));
        stage.setOnShown(e -> {
            stage.toFront();
            front.play();
        });
        // Each document that isn't saved is asked about first, and the window stays if that's cancelled.
        stage.addEventFilter(WindowEvent.WINDOW_CLOSE_REQUEST, e -> {
            if (!mayLeave(stage)) {
                e.consume();
            }
        });
        stage.setOnHidden(e -> Platform.exit());
        stage.show();
    }

    private static boolean mayLeave(Stage stage) {
        return views(stage.getScene().getRoot()).allMatch(view -> view.desk().mayLeave());
    }

    private static Stream<FxVerbaView> views(Node node) {
        return node instanceof FxVerbaView view ? Stream.of(view)
                : node instanceof Parent parent ? parent.getChildrenUnmodifiable().stream().flatMap(OfficeFxApp::views) : Stream.empty();
    }

    /** What the toolbar has too, with the same keys, and the export. */
    static void fillFileMenu(FxApplet applet, OwnExport export) {
        add(applet, "New", "Shortcut+N", commands -> commands.startNew);
        add(applet, "Open...", "Shortcut+O", commands -> commands.open);
        applet.addFileList("Open Recent", menu -> verba(applet, view -> fillRecent(menu, view)));
        add(applet, "Save", "Shortcut+S", commands -> commands.save);
        add(applet, "Save As...", "Shortcut+Shift+S", commands -> commands.saveAs);
        add(applet, "Save as PDF...", "Shortcut+Shift+E", commands -> commands.savePdf);
        add(applet, "Page Setup...", "", commands -> commands.pageSetup);
        add(applet, "Print...", "Shortcut+P", commands -> commands.print);
        add(applet, "Close Document", "Shortcut+W", commands -> commands.close);
        FxOwnExportDialog.addToMenu(applet, export);
    }

    /** The help, with F1, above About Office. */
    static void fillHelpMenu(FxApplet applet) {
        FxHelpWindow.addToMenu(applet, Help.DECK);
    }

    /** Exports Office with the App Deck it's showing. */
    static OwnExport export(AppletConfig deck) {
        return FxOwnExportDialog.of(OfficeInfo.PROGRAM, OfficeFxApp.class, deck);
    }

    private static void add(FxApplet applet, String words, String keys, Function<Commands, Command> which) {
        applet.addFileCommand(words, keys.isEmpty() ? null : KeyCombination.valueOf(keys), () -> verba(applet, view -> which.apply(view.commands()).run().run()));
    }

    /** The Outlook bar's Admin group. What it opens leaves the document on screen. */
    static void fillAdmin(FxApplet applet, OwnExport export) {
        FxHelpWindow.addToBar(applet, OfficeInfo.ADMIN, Help.DECK);
        FxOwnExportDialog.addToBar(applet, OfficeInfo.ADMIN, export);
        applet.addBarCommand(OfficeInfo.ADMIN, Help.DECK.about(), DeckHelp.ABOUT_ICON, () -> FxBranding.showAbout(applet.stage()));
    }

    private static void fillRecent(Menu menu, FxVerbaView view) {
        Recent recent = view.desk().recent();
        for (Path file : recent.files()) {
            MenuItem item = new MenuItem(Recent.label(file));
            item.setMnemonicParsing(false);   // a name can have a _ in it
            item.setOnAction(e -> view.desk().open(file));
            menu.getItems().add(item);
        }
        if (menu.getItems().isEmpty()) {
            MenuItem none = new MenuItem("No files yet");
            none.setDisable(true);
            menu.getItems().add(none);
            return;
        }
        MenuItem clear = new MenuItem("Clear the List");
        clear.setOnAction(e -> recent.clear());
        menu.getItems().addAll(new SeparatorMenuItem(), clear);
    }

    private static void verba(FxApplet applet, Consumer<FxVerbaView> run) {
        applet.goTo(FxVerbaView.class).ifPresent(run);
    }
}
