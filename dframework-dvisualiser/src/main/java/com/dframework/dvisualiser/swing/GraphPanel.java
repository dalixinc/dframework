package com.dframework.dvisualiser.swing;

import com.dframework.dvisualiser.Graph;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import javax.swing.JPanel;
import javax.swing.UIManager;

/** A graph, at whatever size it's given, in the theme's colours. */
final class GraphPanel extends JPanel {

    private static final long serialVersionUID = 1L;

    private transient Graph graph;

    GraphPanel() {
        setMinimumSize(new Dimension(200, 100));
        getAccessibleContext().setAccessibleName("Graph");
    }

    void show(Graph shown) {
        graph = shown;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            Color paper = or(UIManager.getColor("TextArea.background"), Color.WHITE);
            g.setColor(paper);
            g.fillRect(0, 0, getWidth(), getHeight());
            if (graph == null) {
                return;
            }
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            graph.draw(new SwingGraphPen(g, or(UIManager.getFont("Label.font"), g.getFont()),
                    or(UIManager.getColor("TextArea.foreground"), Color.BLACK), paper), getWidth(), getHeight());
        } finally {
            g.dispose();
        }
    }

    private static <T> T or(T value, T otherwise) {
        return value != null ? value : otherwise;
    }
}
