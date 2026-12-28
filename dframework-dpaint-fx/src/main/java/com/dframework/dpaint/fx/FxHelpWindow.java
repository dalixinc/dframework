package com.dframework.dpaint.fx;

import com.dframework.dpaint.Help;
import com.dframework.kb.fx.ArticleView;
import java.util.List;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;
import javafx.stage.Window;

/**
 * DPaint's online help, beside the picture, which can still be painted on. It has the help, and the User Guide's chapter
 * for more.
 */
final class FxHelpWindow extends Stage {

    /** Where the window it's for keeps it. */
    private static final String KEY = FxHelpWindow.class.getName();

    final ToggleButton topicsShown = new ToggleButton(Help.TITLE);
    final ToggleButton guideShown = new ToggleButton(Help.GUIDE_TITLE);
    final ArticleView topics;
    final ArticleView guide;

    private FxHelpWindow(Window owner) {
        initOwner(owner);
        setTitle(Help.TITLE);
        topics = new ArticleView(Help.topics(), "", this::follow);
        guide = new ArticleView(Help.guide(), "", null);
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
    static FxHelpWindow of(Window owner) {
        return (FxHelpWindow) owner.getProperties().computeIfAbsent(KEY, key -> new FxHelpWindow(owner));
    }

    /** Shows the help, in front, for this window. */
    static void open(Window owner) {
        FxHelpWindow help = of(owner);
        help.show();
        help.toFront();
        help.topics.focusContents();
    }

    private void show(ToggleButton which) {
        which.setSelected(true);
        topics.setVisible(which == topicsShown);
        guide.setVisible(which == guideShown);
    }

    /** A link in the help to the User Guide's chapter. */
    void follow(String link) {
        if (link.startsWith(Help.GUIDE_LINK)) {
            show(guideShown);
            guide.focusContents();   // the link had it, and is hidden now
            // Once it's laid out, so that it knows how far down the heading is.
            Platform.runLater(() -> guide.goTo(link.substring(Help.GUIDE_LINK.length())));
        }
    }
}
