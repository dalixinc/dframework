package com.dframework.dvisualiser.fx;

import com.dframework.dvisualiser.Graph;
import java.util.function.Consumer;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.Label;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;

/** A graph, on a canvas the size of the space it's given, in the theme's colours. */
final class FxGraphPane extends Region {

    private final Canvas canvas = new Canvas();
    // Never shown: CSS gives it the theme's text colour and font, which the drawing uses.
    private final Label style = new Label();
    private final Consumer<Boolean> onDark;
    private Graph graph;

    /** @param onDark told whether the theme is dark each time it's drawn */
    FxGraphPane(Consumer<Boolean> onDark) {
        this.onDark = onDark;
        style.setManaged(false);
        style.setVisible(false);
        getChildren().addAll(canvas, style);
        setMinSize(200, 100);
        setAccessibleText("Graph");
        style.textFillProperty().addListener((o, was, now) -> draw());
        style.fontProperty().addListener((o, was, now) -> draw());
    }

    void show(Graph shown) {
        graph = shown;
        draw();
    }

    @Override
    protected void layoutChildren() {
        canvas.setWidth(snapSizeX(getWidth()));
        canvas.setHeight(snapSizeY(getHeight()));
        draw();
    }

    private void draw() {
        Color ink = style.getTextFill() instanceof Color colour ? colour : Color.BLACK;
        onDark.accept(FxGraphPen.isDark(ink));
        canvas.getGraphicsContext2D().clearRect(0, 0, canvas.getWidth(), canvas.getHeight());
        if (graph != null && canvas.getWidth() > 0 && canvas.getHeight() > 0) {
            graph.draw(new FxGraphPen(canvas.getGraphicsContext2D(), style.getFont(), ink), canvas.getWidth(),
                    canvas.getHeight());
        }
    }
}
