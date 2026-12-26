package com.dframework.relativity.swing;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.awt.Component;
import java.awt.Container;
import java.util.List;

import javax.accessibility.AccessibleContext;
import javax.accessibility.AccessibleRole;
import javax.swing.JComponent;
import javax.swing.UIManager;

import com.dframework.relativity.Drawings;
import com.dframework.relativity.Pen;

/**
 * A sentence that wraps to the width it's given, and asks for the height that takes, so it's never cut short. Its
 * lines are broken where {@code Drawings} breaks the pictures' captions.
 */
public final class WrappedText extends JComponent {

    private static final long serialVersionUID = 1L;

    private String text;
    private final Pen.Ink ink;
    /** A colour of its own, such as for an error, or null for the ink's. */
    private transient Color colour;
    private int lines = 1;

    public WrappedText(String text, Pen.Ink ink) {
        this.text = text;
        this.ink = ink;
    }

    public String text() {
        return text;
    }

    /** Shows {@code newText}, in {@code newColour}, or in the ink's colour if that's null. */
    public void show(String newText, Color newColour) {
        text = newText;
        colour = newColour;
        lines = lines(getWidth());
        invalidateUpwards();
        revalidate();
        repaint();
    }

    @Override
    public AccessibleContext getAccessibleContext() {
        if (accessibleContext == null) {
            accessibleContext = new AccessibleText();
        }
        return accessibleContext;
    }

    /** Read out as a label, with its sentence as its name. */
    private final class AccessibleText extends AccessibleJComponent {

        private static final long serialVersionUID = 1L;

        @Override
        public AccessibleRole getAccessibleRole() {
            return AccessibleRole.LABEL;
        }

        @Override
        public String getAccessibleName() {
            return text;
        }
    }

    private Font font() {
        return getFont() != null ? getFont() : UIManager.getFont("Label.font");
    }

    private Pen measuring() {
        Graphics2D g = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB).createGraphics();
        return new SwingPen(g, font());
    }

    private List<String> wrapped(int width) {
        return Drawings.wrap(measuring(), text, Math.max(50, width));
    }

    private int lines(int width) {
        return width <= 0 ? lines : wrapped(width).size();
    }

    /**
     * A new width can wrap the sentence onto more lines, or fewer. Then its parents' sizes are out of date at once,
     * not at the next layout, so the layout under way can give it the height it now needs.
     */
    @Override
    @SuppressWarnings("deprecation")
    public void reshape(int x, int y, int width, int height) {
        boolean newWidth = width != getWidth();
        super.reshape(x, y, width, height);
        if (newWidth && width > 0) {
            int now = lines(width);
            if (now != lines) {
                lines = now;
                invalidateUpwards();
            }
        }
    }

    /**
     * Marks it and every parent out of date, as far as the window. Swing's own invalidate() stops at a parent
     * that is already out of date, which can leave a layout's remembered sizes, such as BoxLayout's, in place.
     */
    public void invalidateUpwards() {
        for (java.awt.Container c = this; c != null; c = c.getParent()) {
            c.invalidate();
            if (c instanceof java.awt.Window) {
                break;
            }
        }
    }

    /** Whether it has less height than its sentence takes at its width. */
    public boolean cutShort() {
        return getWidth() > 0 && getHeight() < heightAt(getWidth());
    }

    /** The height the sentence takes at {@code width}. */
    public int heightAt(int width) {
        return (int) Math.ceil(lines(width) * measuring().lineHeight());
    }

    @Override
    public Dimension getPreferredSize() {
        Pen pen = measuring();
        int width = getWidth() > 0 ? getWidth() : (int) pen.textWidth(text, false);
        return new Dimension(Math.min(width, 600), (int) Math.ceil(lines(width) * pen.lineHeight()));
    }

    @Override
    public Dimension getMinimumSize() {
        return new Dimension(50, getPreferredSize().height);
    }

    @Override
    public Dimension getMaximumSize() {
        return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            SwingPen pen = new SwingPen(g, font());
            pen.ink(ink);
            if (colour != null) {
                g.setColor(colour);
            }
            List<String> wrapped = wrapped(getWidth());
            for (int i = 0; i < wrapped.size(); i++) {
                pen.text(wrapped.get(i), 0, i * pen.lineHeight() + pen.ascent(), false);
            }
        } finally {
            g.dispose();
        }
    }

    /**
     * Lays {@code screen} out with {@code layout}, its own {@code super.doLayout()}, then again if a wrapped sentence's
     * new width gave it more lines than its height holds, so no sentence is ever cut short, whatever the font: the
     * heights depend on the widths the first pass gave. A screen with wrapped sentences calls it from its
     * {@code doLayout()}.
     */
    public static void layOut(Container screen, Runnable layout) {
        for (int pass = 0; pass < 3; pass++) {
            layout.run();
            for (Component child : screen.getComponents()) {
                layOutAll(child);
            }
            List<WrappedText> cut = all(screen).stream().filter(WrappedText::cutShort).toList();
            if (cut.isEmpty()) {
                return;
            }
            cut.forEach(WrappedText::invalidateUpwards);
        }
    }

    private static void layOutAll(Component c) {
        if (c instanceof Container container) {
            container.doLayout();
            for (Component child : container.getComponents()) {
                layOutAll(child);
            }
        }
    }

    private static List<WrappedText> all(Component c) {
        List<WrappedText> found = new java.util.ArrayList<>();
        if (c instanceof WrappedText text) {
            found.add(text);
        } else if (c instanceof Container container) {
            for (Component child : container.getComponents()) {
                found.addAll(all(child));
            }
        }
        return found;
    }
}
