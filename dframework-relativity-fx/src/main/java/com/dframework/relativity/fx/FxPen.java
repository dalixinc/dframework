package com.dframework.relativity.fx;

import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.shape.StrokeLineCap;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;

import com.dframework.relativity.Pen;

/** A {@link Pen} over a JavaFX Canvas, with the theme's text colour, accent and font. */
final class FxPen implements Pen {

    private final GraphicsContext g;
    private final Font plain;
    private final Font bold;
    private final Color text;
    private final Color accent;
    private final double lineHeight;
    private final double ascent;

    FxPen(GraphicsContext g, Font font, Color text, Color accent) {
        this.g = g;
        this.plain = font;
        this.bold = Font.font(font.getFamily(), FontWeight.BOLD, font.getSize());
        this.text = text;
        this.accent = accent;
        Text probe = new Text("Ag");
        probe.setFont(plain);
        this.lineHeight = Math.ceil(probe.getLayoutBounds().getHeight());
        this.ascent = probe.getBaselineOffset();
    }

    static Color colour(Ink ink, Color text, Color accent) {
        return switch (ink) {
            case TEXT -> text;
            case MUTED -> text.deriveColor(0, 1, 1, 0.62);
            case GRID -> text.deriveColor(0, 1, 1, 0.18);
            case ACCENT -> accent;
            case ACCENT_FILL -> accent.deriveColor(0, 1, 1, 0.24);
        };
    }

    @Override
    public void ink(Ink ink) {
        Color colour = colour(ink, text, accent);
        g.setStroke(colour);
        g.setFill(colour);
    }

    @Override
    public void line(double x1, double y1, double x2, double y2, double width, boolean dashed) {
        g.setLineWidth(width);
        g.setLineCap(dashed ? StrokeLineCap.BUTT : StrokeLineCap.ROUND);
        g.setLineDashes(dashed ? new double[] {4, 4} : null);
        g.strokeLine(x1, y1, x2, y2);
        g.setLineDashes((double[]) null);
    }

    @Override
    public void polyline(double[] xs, double[] ys, double width) {
        g.setLineWidth(width);
        g.setLineCap(StrokeLineCap.ROUND);
        g.strokePolyline(xs, ys, xs.length);
    }

    @Override
    public void polygon(double[] xs, double[] ys, boolean fill) {
        g.setLineWidth(1.5);
        if (fill) {
            g.fillPolygon(xs, ys, xs.length);
        } else {
            g.strokePolygon(xs, ys, xs.length);
        }
    }

    @Override
    public void oval(double x, double y, double width, double height, boolean fill) {
        g.setLineWidth(1.5);
        if (fill) {
            g.fillOval(x, y, width, height);
        } else {
            g.strokeOval(x, y, width, height);
        }
    }

    @Override
    public void text(String words, double x, double y, boolean isBold) {
        g.setFont(isBold ? bold : plain);
        g.fillText(words, x, y);
    }

    @Override
    public double textWidth(String words, boolean isBold) {
        Text probe = new Text(words);
        probe.setFont(isBold ? bold : plain);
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
