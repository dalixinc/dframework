package com.dframework.fxdemo;

import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.function.BiFunction;

import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import com.dframework.core.applet.StandaloneDeck;
import com.dframework.core.export.ExportText;
import com.dframework.core.export.OwnExport;
import com.dframework.core.export.OwnProgram;
import com.dframework.core.export.Toolkit;
import com.dframework.fx.FxIcons;
import com.dframework.fx.notify.DToast;
import com.dframework.fx.plugin.FxOwnExportDialog;

/**
 * The App Decks group's page for one App Deck that runs as its own application, such as Tracker Three: a button
 * that starts it in its own window and its own process, one for its web version, one that exports it as a zip, and the
 * command that starts it. The Swing demo's
 * {@code DeckScreen} is the same screen.
 */
final class DeckPage extends VBox {

    /** What the web version is started with: open it in the browser once it's ready. */
    static final List<String> WEB_ARGS = List.of("--open");

    private final OwnProgram program;
    private final StandaloneDeck deck;
    private final StandaloneDeck web;
    final Label status = wrapped("");
    final Button open;
    /** Starts the web version, or null when there isn't one. */
    final Button browser;
    /** Opens the window that makes it into a zip. */
    final Button export = new Button(ExportText.EXPORT);

    /**
     * @param program the App Deck, with its icon and its web version, if it has one, which is started with {@link #WEB_ARGS}
     */
    DeckPage(OwnProgram program) {
        super(12);
        this.program = program;
        deck = program.deck(Toolkit.JAVAFX);
        web = program.web().isPresent() ? program.webDeck() : null;
        open = new Button("Open " + deck.name());
        browser = web == null ? null : new Button("Open in browser");
        setPadding(new Insets(16, 18, 16, 18));

        Label heading = new Label(deck.name());
        heading.setStyle("-fx-font-weight: bold; -fx-font-size: 1.3em;");
        heading.setGraphicTextGap(10);
        heading.setGraphic(FxIcons.view(FxIcons.small(program.iconId(), 32), 32));
        FxIcons.onChange(() -> heading.setGraphic(FxIcons.view(FxIcons.small(program.iconId(), 32), 32)));
        HBox buttons = new HBox(8, open);
        if (browser != null) {
            buttons.getChildren().add(browser);
        }
        buttons.getChildren().add(export);
        export.setTooltip(new Tooltip("Make " + deck.name() + " into one zip that someone else can run"));
        export.setOnAction(e -> FxOwnExportDialog.open(getScene().getWindow(), export()));
        getChildren().addAll(heading, wrapped(program.intro()), status, buttons);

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
        export.setDisable(open.isDisable() && (browser == null || browser.isDisable()));
    }

    /** What the Export… button offers, from the App Deck's own jars and page. */
    OwnExport export() {
        return OwnExport.beside(program, Toolkit.JAVAFX, FxDemoApp.class);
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
