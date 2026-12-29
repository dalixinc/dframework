package com.dframework.kb.fx;

import com.dframework.fx.applet.FxApplet;
import com.dframework.kb.DeckHelp;
import java.util.List;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyCombination;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import javafx.stage.Window;

/**
 * An App Deck's online help, beside its own window, which can still be used. It has the help, and the User Guide's chapter
 * for more. Esc closes it. Every App Deck's JavaFX version uses this one.
 */
public final class FxHelpWindow extends Stage {

    /** Where the window it's for keeps it. */
    private static final String KEY = FxHelpWindow.class.getName();
    private static final KeyCombination F1 = KeyCombination.valueOf("F1");

    private final ToggleButton topicsShown;
    private final ToggleButton guideShown = new ToggleButton(DeckHelp.GUIDE_TITLE);
    private final ArticleView topics;
    private final ArticleView guide;

    private FxHelpWindow(Window owner, DeckHelp help) {
        initOwner(owner);
        setTitle(help.title());
        topicsShown = new ToggleButton(help.title());
        topics = new ArticleView(help.topics(), "", this::follow);
        guide = new ArticleView(help.guide(), "", null);
        ToggleGroup both = new ToggleGroup();
        for (ToggleButton each : List.of(topicsShown, guideShown)) {
            each.setToggleGroup(both);
            each.setOnAction(e -> show(each));   // pressing the one that's shown leaves it shown
        }
        show(topicsShown);
        HBox top = new HBox(4, topicsShown, guideShown);
        top.setPadding(new Insets(6, 8, 0, 8));
        BorderPane root = new BorderPane(new StackPane(topics, guide));
        root.setTop(top);
        Scene scene = new Scene(root, 760, 560);
        // A filter, as what has the keyboard could keep Esc for itself.
        scene.addEventFilter(KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() == KeyCode.ESCAPE) {
                e.consume();
                hide();
            }
        });
        setScene(scene);
    }

    /** The help for this window: the one it has already, if it has been open before. */
    public static FxHelpWindow of(Window owner, DeckHelp help) {
        return (FxHelpWindow) owner.getProperties().computeIfAbsent(KEY, key -> new FxHelpWindow(owner, help));
    }

    /** Shows the help, in front, for this window. */
    public static void open(Window owner, DeckHelp help) {
        FxHelpWindow window = of(owner, help);
        window.show();
        window.toFront();
        window.topics.focusContents();
    }

    /** Opens the help from the App Deck's Help menu, and with F1. */
    public static void addToMenu(FxApplet applet, DeckHelp help) {
        applet.addHelpCommand(help.title(), F1, () -> open(applet.stage(), help));
    }

    /** Opens the help from this group of the App Deck's Outlook bar. The screen that's open stays open. */
    public static void addToBar(FxApplet applet, String group, DeckHelp help) {
        applet.addBarCommand(group, help.title(), DeckHelp.ICON, () -> open(applet.stage(), help));
    }

    /** Opens the help with F1 in a window that has no Help menu, such as a login. */
    public static void openWithF1(Scene scene, DeckHelp help) {
        scene.getAccelerators().put(F1, () -> open(scene.getWindow(), help));
    }

    /** A Help button for a screen. It opens the help of the window the screen is in. */
    public static Button button(DeckHelp help) {
        Button button = new Button("Help");
        button.setId("help");
        button.setMinWidth(Region.USE_PREF_SIZE);
        button.setTooltip(new Tooltip(DeckHelp.HINT));
        button.setOnAction(e -> open(button.getScene().getWindow(), help));
        return button;
    }

    /** The page with the help. */
    public ArticleView topics() {
        return topics;
    }

    /** The page with the User Guide's chapter. */
    public ArticleView guide() {
        return guide;
    }

    /** Goes back to the help from the chapter, as its button does. */
    public void showTopics() {
        topicsShown.fire();
    }

    private void show(ToggleButton which) {
        which.setSelected(true);
        topics.setVisible(which == topicsShown);
        guide.setVisible(which == guideShown);
    }

    /** Follows a link in the help to the User Guide's chapter. */
    public void follow(String link) {
        if (link.startsWith(DeckHelp.GUIDE_LINK)) {
            show(guideShown);
            guide.focusContents();   // the link had it, and is hidden now
            // Once it's laid out, so that it knows how far down the heading is.
            Platform.runLater(() -> guide.goTo(link.substring(DeckHelp.GUIDE_LINK.length())));
        }
    }
}
