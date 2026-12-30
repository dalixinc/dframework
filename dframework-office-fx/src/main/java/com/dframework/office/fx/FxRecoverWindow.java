package com.dframework.office.fx;

import com.dframework.fx.applet.FxApplet;
import com.dframework.office.OfficeInfo;
import com.dframework.office.Recovering;
import com.dframework.office.recovery.Found;
import com.dframework.office.recovery.Recovery;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.Window;

/** The Recover Documents window: what a crash left, and whether copies are kept at all. */
final class FxRecoverWindow extends Stage {

    private final Recovering recovering;
    final VBox list = new VBox(12);
    final Label intro = new Label();
    final CheckBox keep = new CheckBox(Recovering.KEEP);
    final Button deleteAll = new Button("Delete All\u2026");
    final Button later = new Button();

    FxRecoverWindow(Window owner, Recovery recovery, Recovering.Screen screen) {
        this.recovering = new Recovering(recovery, screen);
        initOwner(owner);
        initModality(Modality.WINDOW_MODAL);
        setTitle(Recovering.TITLE);
        intro.setWrapText(true);
        intro.setMinHeight(Region.USE_PREF_SIZE);
        list.setPadding(new Insets(4, 8, 4, 0));
        ScrollPane scroll = new ScrollPane(list);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.setStyle("-fx-background-color: transparent;");
        VBox.setVgrow(scroll, Priority.ALWAYS);
        keep.setOnAction(e -> {
            recovering.on(keep.isSelected());
            fill();
        });
        deleteAll.setOnAction(e -> {
            recovering.deleteAll();
            fill();
        });
        later.setDefaultButton(true);
        later.setOnAction(e -> close());
        HBox buttons = new HBox(8, deleteAll, later);
        buttons.setAlignment(Pos.CENTER_RIGHT);
        VBox root = new VBox(10, intro, scroll, keep, new Label(Recovering.ABOUT), buttons);
        root.setPadding(new Insets(14));
        Scene scene = new Scene(root, 680, 420);
        scene.addEventHandler(KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() == KeyCode.ESCAPE) {
                close();
            }
        });
        setScene(scene);
        fill();
    }

    /** Lists what there is now. */
    private void fill() {
        list.getChildren().setAll(recovering.found().stream().map(this::row).toList());
        intro.setText(recovering.intro());
        keep.setSelected(recovering.on());
        deleteAll.setDisable(recovering.found().isEmpty());
        later.setText(recovering.found().isEmpty() ? "Close" : Recovering.LATER);
    }

    private Node row(Found found) {
        Label name = new Label(Recovering.name(found));
        name.setStyle("-fx-font-weight: bold;");
        Label where = new Label(Recovering.where(found));
        where.setTooltip(new Tooltip(Recovering.where(found)));
        VBox words = new VBox(2, name, new Label(Recovering.when(found)), where);
        words.setMinWidth(0);
        HBox.setHgrow(words, Priority.ALWAYS);
        Button open = new Button("Open");
        open.setAccessibleText("Open " + Recovering.name(found));
        open.setDisable(!Recovering.opens(found));
        open.setMinWidth(Region.USE_PREF_SIZE);
        open.setOnAction(e -> {
            boolean opened = recovering.open(found);
            fill();
            if (opened && recovering.found().isEmpty()) {
                close();
            }
        });
        Button delete = new Button("Delete\u2026");
        delete.setAccessibleText("Delete " + Recovering.name(found));
        delete.setMinWidth(Region.USE_PREF_SIZE);
        delete.setOnAction(e -> {
            recovering.delete(found);
            fill();
        });
        HBox row = new HBox(8, words, open, delete);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    /** Opens the window over an App Deck. */
    static void show(FxApplet applet) {
        FxRecoverWindow[] window = new FxRecoverWindow[1];
        FxAsks asks = new FxAsks(() -> window[0] != null && window[0].isShowing() ? window[0] : applet.stage());
        window[0] = new FxRecoverWindow(applet.stage(), OfficeInfo.recovery(), new Recovering.Screen() {
            @Override
            public boolean verba(Found found) {
                return applet.goTo(FxVerbaView.class).map(view -> view.desk().recover(found)).orElse(false);
            }

            @Override
            public boolean numeri(Found found) {
                return applet.goTo(FxNumeriView.class).map(view -> view.recover(found)).orElse(false);
            }

            @Override
            public int choose(String title, String words, String... choices) {
                return asks.choose(title, words, choices);
            }

            @Override
            public void problem(String title, String words) {
                asks.problem(title, words);
            }
        });
        window[0].showAndWait();
    }

    /** Looks again. */
    void again() {
        recovering.look();
        fill();
    }

    /** Opens it only if there's something to recover, now or soon after. If it's open already, it lists that too. */
    static void offer(FxApplet applet) {
        OfficeInfo.recovery().offer(() -> Platform.runLater(() -> {
            FxRecoverWindow open = Window.getWindows().stream().filter(FxRecoverWindow.class::isInstance).map(FxRecoverWindow.class::cast).findFirst().orElse(null);
            if (open != null) {
                open.again();
            } else if (applet.stage().isShowing() && !OfficeInfo.recovery().found().isEmpty()) {
                show(applet);
            }
        }));
    }
}
