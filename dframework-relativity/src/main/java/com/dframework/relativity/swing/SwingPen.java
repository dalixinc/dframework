package com.dframework.relativity.swing;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;

import javax.swing.UIManager;

import com.dframework.relativity.Pen;

/** A {@link Pen} over Swing's Graphics2D, with the look and feel's colours and the component's font. */
final class SwingPen implements Pen {

    /** The accent when a look and feel has none of its own. */
    private static final Color ACCENT = new Color(0x3B82F6);

    private final Graphics2D g;
    private final Font plain;
    private final Font bold;
    private final FontMetrics plainMetrics;
    private final FontMetrics boldMetrics;

    SwingPen(Graphics2D g, Font font) {
        this.g = g;
        this.plain = font;
        this.bold = font.deriveFont(Font.BOLD);
        this.plainMetrics = g.getFontMetrics(plain);
        this.boldMetrics = g.getFontMetrics(bold);
    }

    static Color colour(Ink ink) {
        Color text = or(UIManager.getColor("Label.foreground"), Color.BLACK);
        Color muted = or(UIManager.getColor("Label.disabledForeground"), Color.GRAY);
        Color accent = or(UIManager.getColor("Component.accentColor"), ACCENT);
        return switch (ink) {
            case TEXT -> text;
            case MUTED -> muted;
            case GRID -> new Color(muted.getRed(), muted.getGreen(), muted.getBlue(), 80);
            case ACCENT -> accent;
            case ACCENT_FILL -> new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), 60);
        };
    }

    private static Color or(Color colour, Color otherwise) {
        return colour != null ? colour : otherwise;
    }

    @Override
    public void ink(Ink ink) {
        g.setColor(colour(ink));
    }

    @Override
    public void line(double x1, double y1, double x2, double y2, double width, boolean dashed) {
        g.setStroke(dashed
                ? new BasicStroke((float) width, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 10, new float[] {4, 4}, 0)
                : new BasicStroke((float) width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Line2D.Double(x1, y1, x2, y2));
    }

    @Override
    public void polyline(double[] xs, double[] ys, double width) {
        g.setStroke(new BasicStroke((float) width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(path(xs, ys, false));
    }

    @Override
    public void polygon(double[] xs, double[] ys, boolean fill) {
        g.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        Path2D shape = path(xs, ys, true);
        if (fill) {
            g.fill(shape);
        } else {
            g.draw(shape);
        }
    }

    private static Path2D path(double[] xs, double[] ys, boolean closed) {
        Path2D.Double path = new Path2D.Double();
        path.moveTo(xs[0], ys[0]);
        for (int i = 1; i < xs.length; i++) {
            path.lineTo(xs[i], ys[i]);
        }
        if (closed) {
            path.closePath();
        }
        return path;
    }

    @Override
    public void oval(double x, double y, double width, double height, boolean fill) {
        Ellipse2D.Double oval = new Ellipse2D.Double(x, y, width, height);
        if (fill) {
            g.fill(oval);
        } else {
            g.setStroke(new BasicStroke(1.5f));
            g.draw(oval);
        }
    }

    @Override
    public void text(String text, double x, double y, boolean isBold) {
        g.setFont(isBold ? bold : plain);
        g.drawString(text, (float) x, (float) y);
    }

    @Override
    public double textWidth(String text, boolean isBold) {
        return (isBold ? boldMetrics : plainMetrics).stringWidth(text);
    }

    @Override
    public double lineHeight() {
        return plainMetrics.getHeight();
    }

    @Override
    public double ascent() {
        return plainMetrics.getAscent();
    }
}
