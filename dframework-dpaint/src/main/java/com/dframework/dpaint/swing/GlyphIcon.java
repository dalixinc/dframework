package com.dframework.dpaint.swing;

import java.awt.BasicStroke;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import javax.swing.Icon;

/** A tool's picture, such as {@link com.dframework.dpaint.Tool#glyph}, in the colour of the words beside it. */
final class GlyphIcon implements Icon {

    private static final int SIZE = 20;

    private final Path2D path = new Path2D.Double();

    GlyphIcon(String glyph) {
        String[] parts = glyph.split(" ");
        for (int i = 0; i < parts.length;) {
            char what = parts[i].charAt(0);
            if (what == 'Z') {
                path.closePath();
                i++;
                continue;
            }
            double[] n = new double[what == 'C' ? 6 : 2];
            for (int k = 0; k < n.length; k++) {
                n[k] = Double.parseDouble(k == 0 ? parts[i].substring(1) : parts[i + k]);
            }
            i += n.length;
            switch (what) {
                case 'M' -> path.moveTo(n[0], n[1]);
                case 'L' -> path.lineTo(n[0], n[1]);
                case 'C' -> path.curveTo(n[0], n[1], n[2], n[3], n[4], n[5]);
                default -> throw new IllegalArgumentException(glyph + ": " + what);
            }
        }
    }

    @Override
    public void paintIcon(Component on, Graphics graphics, int x, int y) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        g.setColor(on.getForeground());
        g.setStroke(new BasicStroke(1.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.translate(x, y);
        g.draw(path);
        g.dispose();
    }

    @Override
    public int getIconWidth() {
        return SIZE;
    }

    @Override
    public int getIconHeight() {
        return SIZE;
    }
}
