package com.dframework.relativity.swing;

import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

import javax.swing.JComponent;

import com.dframework.relativity.Pen;

/** One of a tutorial's pictures or graphs, drawn with the shared {@link Pen} at whatever size it's given. */
public final class Drawing extends JComponent {

    private static final long serialVersionUID = 1L;

    /** What draws it, given a pen and the size. */
    @FunctionalInterface
    public interface Painter {
        void paint(Pen pen, double width, double height);
    }

    private final transient Painter painter;

    public Drawing(Painter painter) {
        this.painter = painter;
        // Small enough that four fit at 1000 × 640, with everything above them.
        setPreferredSize(new Dimension(360, 190));
        setMinimumSize(new Dimension(200, 150));
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            java.awt.Font font = getFont() != null ? getFont() : javax.swing.UIManager.getFont("Label.font");
            painter.paint(new SwingPen(g, font), getWidth(), getHeight());
        } finally {
            g.dispose();
        }
    }
}
