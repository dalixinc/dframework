package com.dframework.fxdemo;

import java.io.IOException;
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

    static final String TRACKER_THREE_INTRO = "Tracker Two, the Visual Basic 6 call tracker, rebuilt in Java as an "
            + "App Deck that runs on its own: a splash, a login, then Logging, Reports and Admin, showing only what "
            + "each user's access level allows. It opens in its own window and carries on if this demo closes. "
            + "Log in as alex (Super User), jordan, priya or tom; the first time, each chooses a password.";

    private final StandaloneDeck deck;
    final Label status = wrapped("");
    final Button open;

    DeckPage(StandaloneDeck deck, String intro, String iconId) {
        super(12);
        this.deck = deck;
        open = new Button("Open " + deck.name());
        setPadding(new Insets(16, 18, 16, 18));

        Label heading = new Label(deck.name());
        heading.setStyle("-fx-font-weight: bold; -fx-font-size: 1.3em;");
        heading.setGraphicTextGap(10);
        FxIcons.onChange(() -> heading.setGraphic(FxIcons.view(FxIcons.small(iconId, 32), 32)));
        getChildren().addAll(heading, wrapped(intro), status, new HBox(8, open));

        open.setOnAction(e -> start());
        Optional<String> classPath = deck.classPath(FxDemoApp.class);
        open.setDisable(classPath.isEmpty());
        status.setText(classPath.map(path -> "Under the hood: " + String.join(" ", deck.command("…")))
                .orElse(deck.name() + " isn't installed with this demo. Run the demo with ./gradlew "
                        + ":dframework-fx-demo:run, or from its download, which has a " + deck.id() + " folder."));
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
