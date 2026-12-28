package com.dframework.dpaint.swing;

import com.dframework.dpaint.Area;
import com.dframework.dpaint.Studio;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.TexturePaint;
import java.awt.geom.Path2D;
import java.awt.image.BufferedImage;
import javax.swing.JPanel;
import javax.swing.UIManager;

/** The picture, at whatever zoom, with the part that's marked to keep. */
final class Canvas extends JPanel {

    private static final long serialVersionUID = 1L;

    private static final int CHECK = 8;
    /** Shows through where the picture is see-through. */
    private static final TexturePaint CHECKS = checks();

    private final transient Studio studio;
    private int zoom = 100;

    Canvas(Studio studio) {
        this.studio = studio;
        setOpaque(false);
        setFocusable(true);
        getAccessibleContext().setAccessibleName("Picture");
    }

    private static TexturePaint checks() {
        BufferedImage tile = new BufferedImage(2 * CHECK, 2 * CHECK, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = tile.createGraphics();
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, 2 * CHECK, 2 * CHECK);
        g.setColor(new Color(0xD5D5D5));
        g.fillRect(0, 0, CHECK, CHECK);
        g.fillRect(CHECK, CHECK, CHECK, CHECK);
        g.dispose();
        return new TexturePaint(tile, new Rectangle(2 * CHECK, 2 * CHECK));
    }

    int zoom() {
        return zoom;
    }

    void setZoom(int percent) {
        zoom = percent;
        resized();
    }

    /** The picture or the zoom is a different size. */
    void resized() {
        revalidate();
        repaint();
    }

    private double scale() {
        return zoom / 100.0;
    }

    private int shown(int side) {
        return (int) Math.max(1, Math.round(side * scale()));
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(shown(studio.width()) + 2, shown(studio.height()) + 2);
    }

    /** Where the picture's top left corner is: in the middle, when there's room to spare. */
    private Point corner() {
        return new Point(Math.max(1, (getWidth() - shown(studio.width())) / 2),
                Math.max(1, (getHeight() - shown(studio.height())) / 2));
    }

    /** A place on this component, in the picture's pixels. */
    double[] inPicture(Point place) {
        Point corner = corner();
        return new double[] {(place.x + 0.5 - corner.x) / scale(), (place.y + 0.5 - corner.y) / scale()};
    }

    /** A place in the picture, on this component. */
    Point onScreen(double x, double y) {
        Point corner = corner();
        return new Point((int) Math.round(corner.x + x * scale()), (int) Math.round(corner.y + y * scale()));
    }

    void show(Area area) {
        if (!area.isEmpty()) {
            Point from = onScreen(area.x(), area.y());
            Point to = onScreen(area.x() + area.width(), area.y() + area.height());
            repaint(from.x - 2, from.y - 2, to.x - from.x + 4, to.y - from.y + 4);
        }
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            Point corner = corner();
            Rectangle whole = new Rectangle(corner.x, corner.y, shown(studio.width()), shown(studio.height()));
            g.setColor(line());
            g.drawRect(whole.x - 1, whole.y - 1, whole.width + 1, whole.height + 1);
            Rectangle clip = g.getClipBounds();
            Rectangle seen = clip == null ? whole : whole.intersection(clip);
            if (!seen.isEmpty()) {
                Graphics2D inside = (Graphics2D) g.create();
                inside.clip(whole);
                inside.setPaint(CHECKS);
                inside.fill(seen);
                draw(inside, seen);
                inside.dispose();
            }
            mark(g, whole);
        } finally {
            g.dispose();
        }
    }

    /** Draws only the pixels that are seen, so that a large picture is as quick as a small one. */
    private void draw(Graphics2D g, Rectangle seen) {
        double[] from = inPicture(seen.getLocation());
        double[] to = inPicture(new Point(seen.x + seen.width, seen.y + seen.height));
        int x1 = Math.max(0, (int) Math.floor(from[0]) - 2);
        int y1 = Math.max(0, (int) Math.floor(from[1]) - 2);
        int x2 = Math.min(studio.width(), (int) Math.ceil(to[0]) + 2);
        int y2 = Math.min(studio.height(), (int) Math.ceil(to[1]) + 2);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, zoom >= 100
                ? RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR : RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        Point corner = corner();
        g.translate(corner.x, corner.y);
        g.scale(scale(), scale());
        g.drawImage(studio.image(), x1, y1, x2, y2, x1, y1, x2, y2, null);
    }

    /** Draws a line round what's marked. For a crop, it darkens what would be taken away. */
    private void mark(Graphics2D g, Rectangle whole) {
        Area marked = studio.marked();
        if (!marked.isEmpty() && !studio.isSelection()) {
            darken(g, whole, marked);
        }
        Path2D lines = new Path2D.Double();
        for (double[] line : studio.outlines()) {
            for (int i = 0; i < line.length; i += 2) {
                Point at = onScreen(line[i], line[i + 1]);
                if (i == 0) {
                    lines.moveTo(at.x, at.y);
                } else {
                    lines.lineTo(at.x, at.y);
                }
            }
            lines.closePath();
        }
        g.setColor(Color.WHITE);
        g.draw(lines);
        g.setColor(Color.BLACK);
        g.setStroke(new BasicStroke(1, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 1, new float[] {4, 4}, 0));
        g.draw(lines);
    }

    private void darken(Graphics2D g, Rectangle whole, Area marked) {
        Point from = onScreen(marked.x(), marked.y());
        Point to = onScreen(marked.x() + marked.width(), marked.y() + marked.height());
        Rectangle keep = new Rectangle(from.x, from.y, to.x - from.x, to.y - from.y);
        java.awt.geom.Area rest = new java.awt.geom.Area(whole);
        rest.subtract(new java.awt.geom.Area(keep));
        g.setColor(new Color(0, 0, 0, 90));
        g.fill(rest);
    }

    private static Color line() {
        Color line = UIManager.getColor("controlShadow");
        return line == null ? Color.GRAY : line;
    }
}
