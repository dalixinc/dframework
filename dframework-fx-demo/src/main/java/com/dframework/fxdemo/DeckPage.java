package com.dframework.fxdemo;

import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.function.BiFunction;

import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import com.dframework.core.applet.StandaloneDeck;
import com.dframework.fx.FxIcons;
import com.dframework.fx.notify.DToast;

/**
 * The App Decks group's page for one App Deck that runs as its own application, such as Tracker Three: a button
 * that starts it in its own window and its own process, and the command that does it. The Swing demo's
 * {@code DeckScreen} is the same screen.
 */
final class DeckPage extends VBox {

    /** Tracker Three for JavaFX, from the jars the build puts beside this demo. */
    static final StandaloneDeck TRACKER_THREE = new StandaloneDeck("tracker-three", "Tracker Three",
            "com.dframework.tracker.fx.TrackerThreeFx");

    /** Tracker Three for the web: its server, started with --open, which opens it in the browser. */
    static final StandaloneDeck TRACKER_THREE_WEB = new StandaloneDeck("tracker-three-web", "Tracker Three for the web",
            "com.dframework.tracker.web.TrackerWeb");

    /** DScribbler for JavaFX, from the jars the build puts beside this program. */
    static final StandaloneDeck DSCRIBBLER = new StandaloneDeck("dscribbler", "DScribbler",
            "com.dframework.dscribbler.fx.DScribblerFx");

    /** DScribbler for the web: its server, started with --open, which opens it in the browser. */
    static final StandaloneDeck DSCRIBBLER_WEB = new StandaloneDeck("dscribbler-web", "DScribbler for the web",
            "com.dframework.dscribbler.web.DScribblerWeb");

    /** DVisualiser for JavaFX, from the jars the build puts beside this program. */
    static final StandaloneDeck DVISUALISER = new StandaloneDeck("dvisualiser", "DVisualiser",
            "com.dframework.dvisualiser.fx.DVisualiserFx");

    /** DVisualiser for the web: its server, started with --open, which opens it in the browser. */
    static final StandaloneDeck DVISUALISER_WEB = new StandaloneDeck("dvisualiser-web", "DVisualiser for the web",
            "com.dframework.dvisualiser.web.DVisualiserWeb");

    static final String DVISUALISER_INTRO = "Graphs of equations: type several, one under another, such as y = x^2 or "
            + "y = a*x^2 + b*x + c, and see them all on one graph, each in its own colour. Each letter has a box for its "
            + "value, and the graph is drawn again as you type. It opens in its own window and carries on if Master Studio "
            + "closes. Open in browser starts the web version, which draws the same graphs in your browser.";

    /** DPaint for JavaFX, from the jars the build puts beside this program. */
    static final StandaloneDeck DPAINT = new StandaloneDeck("dpaint", "DPaint",
            "com.dframework.dpaint.fx.DPaintFx");

    /** DPaint for the web: its server, started with --open, which opens it in the browser. */
    static final StandaloneDeck DPAINT_WEB = new StandaloneDeck("dpaint-web", "DPaint for the web",
            "com.dframework.dpaint.web.DPaintWeb");

    static final String DPAINT_INTRO = "Paint on pictures: open a PNG, a JPEG or a GIF, or start with a blank one. Draw with a "
            + "pencil, lines, rectangles and ellipses, fill an area with colour, crop it, scale it, and save it as a PNG or "
            + "a JPEG. It opens in its own window and carries on if Master Studio closes. Open in browser starts the web "
            + "version, which paints in the same way in your browser. Your pictures stay on this computer.";

    static final String DSCRIBBLER_INTRO = "A place to put down whatever you hear, read or think, inspired by "
            + "Microsoft OneNote: notebooks, sections and pages of text and pictures on one screen, saved as you type, "
            + "with a search across every page. It opens in its own window and carries on if Master Studio closes. Your "
            + "notes are kept on this computer, in .dframework/dscribbler in your home folder. Open in browser starts the "
            + "web version, with the same notes: close one DScribbler before you open the other.";

    /** What the web version is started with: open it in the browser once it's ready. */
    static final List<String> WEB_ARGS = List.of("--open");

    static final String TRACKER_THREE_INTRO = "Tracker Two, the Visual Basic 6 call tracker, rebuilt in Java as an "
            + "App Deck that runs on its own: a splash, a login, then Logging, Reports and Admin, showing only what "
            + "each user's access level allows. It opens in its own window and carries on if Master Studio closes. "
            + "Log in as alex (Super User), jordan, priya or tom; the first time, each chooses a password. "
            + "Open in browser starts the web version: the same screens, bar and database, served on this computer "
            + "and opened in your browser.";

    private final StandaloneDeck deck;
    private final StandaloneDeck web;
    final Label status = wrapped("");
    final Button open;
    /** Starts the web version, or null when there isn't one. */
    final Button browser;

    DeckPage(StandaloneDeck deck, String intro, String iconId) {
        this(deck, null, intro, iconId);
    }

    /** @param web its web version, started with {@link #WEB_ARGS}, or {@code null} */
    DeckPage(StandaloneDeck deck, StandaloneDeck web, String intro, String iconId) {
        super(12);
        this.deck = deck;
        this.web = web;
        open = new Button("Open " + deck.name());
        browser = web == null ? null : new Button("Open in browser");
        setPadding(new Insets(16, 18, 16, 18));

        Label heading = new Label(deck.name());
        heading.setStyle("-fx-font-weight: bold; -fx-font-size: 1.3em;");
        heading.setGraphicTextGap(10);
        heading.setGraphic(FxIcons.view(FxIcons.small(iconId, 32), 32));
        FxIcons.onChange(() -> heading.setGraphic(FxIcons.view(FxIcons.small(iconId, 32), 32)));
        HBox buttons = new HBox(8, open);
        if (browser != null) {
            buttons.getChildren().add(browser);
        }
        getChildren().addAll(heading, wrapped(intro), status, buttons);

        open.setOnAction(e -> start());
        Optional<String> classPath = deck.classPath(FxDemoApp.class);
        open.setDisable(classPath.isEmpty());
        String said = classPath.map(path -> "Under the hood: " + String.join(" ", deck.command("…")))
                .orElse(deck.name() + " isn't installed with this Master Studio. Run it with ./gradlew "
                        + ":dframework-fx-demo:run, or from its download, which has a " + deck.id() + " folder.");
        if (web != null) {
            browser.setOnAction(e -> startWeb());
            Optional<String> webPath = web.classPath(FxDemoApp.class);
            browser.setDisable(webPath.isEmpty());
            said += webPath.map(path -> " For the browser: " + String.join(" ", web.command("…", WEB_ARGS)))
                    .orElse(" " + web.name() + " isn't installed with this Master Studio: its download has a " + web.id()
                            + " folder.");
        }
        status.setText(said);
    }

    /** Starts the web version in its own process, which opens the browser when it's ready. */
    void startWeb() {
        try {
            web.start(FxDemoApp.class, WEB_ARGS);
            toast(DToast::success, web.name() + " is starting, and will open in your browser.");
        } catch (IOException e) {
            status.setText(e.getMessage());
            toast(DToast::error, "Can't start " + web.name());
        }
    }

    /** Starts it in its own process. */
    void start() {
        try {
            deck.start(FxDemoApp.class);
            toast(DToast::success, deck.name() + " is starting in its own window.");
        } catch (IOException e) {
            status.setText(e.getMessage());
            toast(DToast::error, "Can't start " + deck.name());
        }
    }

    private void toast(BiFunction<Node, String, DToast> kind, String message) {
        if (getScene() != null && getScene().getWindow() != null && getScene().getWindow().isShowing()) {
            kind.apply(this, message);
        }
    }

    private static Label wrapped(String text) {
        Label label = new Label(text);
        label.setWrapText(true);
        label.setMinHeight(Region.USE_PREF_SIZE);
        return label;
    }
}
