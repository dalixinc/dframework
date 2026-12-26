package com.dframework.relativity.fx;

import javafx.scene.canvas.Canvas;
import javafx.scene.control.Label;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.paint.Paint;

import com.dframework.fx.theme.FxTheme;
import com.dframework.fx.theme.FxThemeManager;
import com.dframework.relativity.Pen;

/**
 * One of a tutorial's pictures or graphs, drawn with the shared {@code Pen} on a canvas the size of the
 * region. Its colours and font are a hidden label's, so they follow the theme, and it draws again when they change.
 */
public final class FxDrawing extends Region {

    /** The accent when there's no theme yet. */
    private static final Color ACCENT = Color.web("#3B82F6");

    /** What draws it, given a pen and the size. */
    @FunctionalInterface
    public interface Painter {
        void paint(Pen pen, double width, double height);
    }

    private final Painter painter;
    private final Canvas canvas = new Canvas();
    // Never shown: CSS gives it the theme's text colour and font, which the drawing uses.
    private final Label style = new Label();

    public FxDrawing(Painter painter) {
        this.painter = painter;
        style.setManaged(false);
        style.setVisible(false);
        getChildren().addAll(canvas, style);
        setMinSize(200, 150);
        setPrefSize(360, 190);
        style.textFillProperty().addListener((o, was, now) -> draw());
        style.fontProperty().addListener((o, was, now) -> draw());
    }

    @Override
    protected void layoutChildren() {
        double width = snapSizeX(getWidth());
        double height = snapSizeY(getHeight());
        if (canvas.getWidth() != width || canvas.getHeight() != height) {
            canvas.setWidth(width);
            canvas.setHeight(height);
        }
        draw();
    }

    /** Draws it again, at its size, in the theme's colours. */
    public void draw() {
        double width = canvas.getWidth();
        double height = canvas.getHeight();
        canvas.getGraphicsContext2D().clearRect(0, 0, width, height);
        if (width <= 0 || height <= 0) {
            return;
        }
        Paint fill = style.getTextFill();
        Color text = fill instanceof Color colour ? colour : Color.BLACK;
        Color accent = FxThemeManager.current().map(FxTheme::accent).orElse(ACCENT);
        painter.paint(new FxPen(canvas.getGraphicsContext2D(), style.getFont(), text, accent), width, height);
    }
}
