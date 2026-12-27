package com.dframework.dvisualiser.fx;

import com.dframework.dvisualiser.GraphPen;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.shape.StrokeLineJoin;
import javafx.scene.text.Font;
import javafx.scene.text.Text;

/** Draws a graph on a JavaFX canvas, in the theme's text colour. */
final class FxGraphPen implements GraphPen {

    private final GraphicsContext g;
    private final Color text;
    private final Text probe = new Text("Ag");
    private final double lineHeight;
    private final double ascent;

    FxGraphPen(GraphicsContext g, Font font, Color text) {
        this.g = g;
        this.text = text;
        g.setFont(font);
        g.setLineCap(StrokeLineCap.ROUND);
        g.setLineJoin(StrokeLineJoin.ROUND);
        probe.setFont(font);
        lineHeight = Math.ceil(probe.getLayoutBounds().getHeight());
        ascent = probe.getBaselineOffset();
    }

    @Override
    public void ink(Ink ink) {
        paint(text.deriveColor(0, 1, 1, switch (ink) {
            case TEXT -> 1;
            case MUTED -> 0.7;
            case GRID -> 0.16;
        }));
    }

    @Override
    public void colour(int rgb) {
        paint(Color.rgb(rgb >> 16 & 0xFF, rgb >> 8 & 0xFF, rgb & 0xFF));
    }

    private void paint(Color colour) {
        g.setStroke(colour);
        g.setFill(colour);
    }

    /** Light words mean a dark theme. */
    @Override
    public boolean dark() {
        return isDark(text);
    }

    static boolean isDark(Color text) {
        return text.getBrightness() > 0.5;
    }

    @Override
    public void line(double x1, double y1, double x2, double y2, double width) {
        g.setLineWidth(width);
        g.strokeLine(x1, y1, x2, y2);
    }

    @Override
    public void polyline(double[] xs, double[] ys, double width) {
        g.setLineWidth(width);
        g.strokePolyline(xs, ys, xs.length);
    }

    @Override
    public void clip(double x, double y, double width, double height) {
        g.save();
        g.beginPath();
        g.rect(x, y, width, height);
        g.clip();
    }

    @Override
    public void unclip() {
        g.restore();
    }

    @Override
    public void text(String words, double x, double y) {
        g.fillText(words, x, y);
    }

    @Override
    public double textWidth(String words) {
        probe.setText(words);
        return probe.getLayoutBounds().getWidth();
    }

    @Override
    public double lineHeight() {
        return lineHeight;
    }

    @Override
    public double ascent() {
        return ascent;
    }
}
