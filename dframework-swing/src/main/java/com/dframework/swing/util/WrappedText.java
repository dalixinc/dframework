package com.dframework.swing.util;

import java.awt.Dimension;
import java.io.Serial;

import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.text.DefaultCaret;

/** A label that wraps onto as many lines as it needs, and whose words can be selected and copied. */
public final class WrappedText extends JTextArea {

    @Serial
    private static final long serialVersionUID = 1L;

    public WrappedText(String text) {
        super(text);
        // Otherwise new words scroll whatever this is in to the end of them.
        ((DefaultCaret) getCaret()).setUpdatePolicy(DefaultCaret.NEVER_UPDATE);
        setLineWrap(true);
        setWrapStyleWord(true);
        setEditable(false);
        setFocusable(false);
        setOpaque(false);
        setBorder(null);
        setFont(UIManager.getFont("Label.font"));
    }

    @Override
    public void updateUI() {
        super.updateUI();
        setFont(UIManager.getFont("Label.font"));   // a text area's own can be a different size
        setBorder(null);
    }

    /** As tall as the text is at the width it has now; the layout decides the width. */
    @Override
    public Dimension getPreferredSize() {
        return new Dimension(50, super.getPreferredSize().height);
    }

    @Override
    public Dimension getMinimumSize() {
        return getPreferredSize();
    }

    @Override
    public void setBounds(int x, int y, int width, int height) {
        boolean resized = width != getWidth();
        super.setBounds(x, y, width, height);
        if (resized) {
            SwingUtilities.invokeLater(this::revalidate);   // a new width can need a new height
        }
    }
}
