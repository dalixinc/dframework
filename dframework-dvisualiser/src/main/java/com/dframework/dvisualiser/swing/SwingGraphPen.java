package com.dframework.dvisualiser.swing;

import com.dframework.dvisualiser.GraphPen;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;

/** Draws a graph with Java 2D, in the colours of the component it's on. */
final class SwingGraphPen implements GraphPen {

    private final Graphics2D g;
    private final FontMetrics metrics;
    private final Color text;
    private final boolean dark;
    private Shape unclipped;

    SwingGraphPen(Graphics2D g, Font font, Color text, Color background) {
        this.g = g;
        this.text = text;
        this.dark = brightness(background) < 128;
        g.setFont(font);
        this.metrics = g.getFontMetrics(font);
    }

    private static double brightness(Color colour) {
        return 0.299 * colour.getRed() + 0.587 * colour.getGreen() + 0.114 * colour.getBlue();
    }

    @Override
    public void ink(Ink ink) {
        int alpha = switch (ink) {
            case TEXT -> 255;
            case MUTED -> 180;
            case GRID -> 40;
        };
        g.setColor(new Color(text.getRed(), text.getGreen(), text.getBlue(), alpha));
    }

    @Override
    public void colour(int rgb) {
        g.setColor(new Color(rgb));
    }

    @Override
    public boolean dark() {
        return dark;
    }

    @Override
    public void line(double x1, double y1, double x2, double y2, double width) {
        g.setStroke(new BasicStroke((float) width));
        g.draw(new Line2D.Double(x1, y1, x2, y2));
    }

    @Override
    public void polyline(double[] xs, double[] ys, double width) {
        g.setStroke(new BasicStroke((float) width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        Path2D.Double path = new Path2D.Double(Path2D.WIND_NON_ZERO, xs.length);
        path.moveTo(xs[0], ys[0]);
        for (int i = 1; i < xs.length; i++) {
            path.lineTo(xs[i], ys[i]);
        }
        g.draw(path);
    }

    @Override
    public void clip(double x, double y, double width, double height) {
        unclipped = g.getClip();
        g.clip(new Rectangle2D.Double(x, y, width, height));
    }

    @Override
    public void unclip() {
        g.setClip(unclipped);
    }

    @Override
    public void text(String words, double x, double y) {
        g.drawString(words, (float) x, (float) y);
    }

    @Override
    public double textWidth(String words) {
        return metrics.stringWidth(words);
    }

    @Override
    public double lineHeight() {
        return metrics.getHeight();
    }

    @Override
    public double ascent() {
        return metrics.getAscent();
    }
}
