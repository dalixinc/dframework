package com.dframework.office.fx;

import java.util.List;
import java.util.function.Consumer;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.geometry.Side;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ColorPicker;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.CustomMenuItem;
import javafx.scene.control.Label;
import javafx.scene.control.Labeled;
import javafx.scene.control.MenuItem;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.TilePane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.SVGPath;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;

/** What the bars of buttons are made of, in DVerba and DNumeri. */
final class FxBars {

    static final String TIGHT = "-fx-padding: 3 5 3 5;";

    private FxBars() {
    }

    static FlowPane bar() {
        FlowPane bar = new FlowPane(2, 3);
        bar.setPadding(new Insets(2, 6, 2, 6));
        bar.setAlignment(Pos.CENTER_LEFT);
        return bar;
    }

    static Region gap() {
        Region gap = new Region();
        gap.setPrefWidth(6);
        return gap;
    }

    static <T extends Labeled> T compact(T button, String tip) {
        button.setFocusTraversable(false);   // so that the page keeps the cursor
        button.setStyle(TIGHT);
        button.setMinWidth(Region.USE_PREF_SIZE);
        button.setTooltip(new Tooltip(tip));
        return button;
    }

    static Node glyph(String shape, Labeled on) {
        SVGPath path = new SVGPath();
        path.setContent(shape);
        path.setFill(null);
        path.strokeProperty().bind(on.textFillProperty());
        path.setStrokeWidth(1.5);
        path.setStrokeLineCap(StrokeLineCap.ROUND);
        path.setStrokeLineJoin(StrokeLineJoin.ROUND);
        // Each is drawn on a square of 20, and keeps its place on it.
        Rectangle square = new Rectangle(20, 20, Color.TRANSPARENT);
        Pane pane = new Pane(square, path);
        pane.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        return pane;
    }

    /** @param none what no colour is called. It's chosen as null */
    static Button colours(String shape, String name, String none, List<Integer> colours, Consumer<Integer> chosen) {
        Button button = compact(new Button(), name);
        button.setGraphic(glyph(shape, button));
        button.setStyle("-fx-padding: 1 3 1 3;");
        button.setAccessibleText(name);
        button.setOnAction(e -> {
            ContextMenu menu = new ContextMenu();
            Consumer<Integer> choose = colour -> {
                menu.hide();
                chosen.accept(colour);
            };
            TilePane grid = new TilePane(3, 3);
            grid.setPrefColumns(6);
            for (int colour : colours) {
                Button swatch = compact(new Button(), String.format("#%06X", colour));
                swatch.setGraphic(new Rectangle(18, 18, CanvasPen.colour(colour)));
                swatch.setStyle("-fx-padding: 2;");
                swatch.setOnAction(pressed -> choose.accept(colour));
                grid.getChildren().add(swatch);
            }
            ColorPicker other = new ColorPicker(Color.BLUE);
            other.setOnAction(picked -> {
                Color now = other.getValue();
                choose.accept((int) Math.round(now.getRed() * 255) << 16 | (int) Math.round(now.getGreen() * 255) << 8 | (int) Math.round(now.getBlue() * 255));
            });
            menu.getItems().addAll(new CustomMenuItem(grid, false), item(none, () -> choose.accept(null)),
                    new CustomMenuItem(new HBox(6, new Label("Other"), other), false));
            menu.show(button, Side.BOTTOM, 0, 0);
        });
        return button;
    }

    static MenuItem item(String words, Runnable run) {
        MenuItem item = new MenuItem(words);
        item.setMnemonicParsing(false);
        item.setOnAction(e -> run.run());
        return item;
    }

    static void below(Node button, List<MenuItem> items) {
        ContextMenu menu = new ContextMenu();
        menu.getItems().setAll(items);
        menu.show(button, Side.BOTTOM, 0, 0);
    }

    static Button small(String words, Runnable run) {
        Button button = new Button(words);
        button.setFocusTraversable(false);
        button.setStyle(TIGHT);
        button.setMinWidth(Region.USE_PREF_SIZE);
        button.setOnAction(e -> run.run());
        return button;
    }
}
