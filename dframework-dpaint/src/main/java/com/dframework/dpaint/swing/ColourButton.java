package com.dframework.dpaint.swing;

import com.dframework.dpaint.Colours;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.util.function.IntFunction;
import javax.swing.Icon;
import javax.swing.JButton;

/** Shows a colour, and asks for another when it's pressed. */
final class ColourButton extends JButton {

    private static final long serialVersionUID = 1L;

    private int colour;

    /** @param chooser asks for a colour, starting with this one, and answers {@code null} to leave it */
    ColourButton(String name, int colour, IntFunction<Integer> chooser, Runnable changed) {
        super("Colour\u2026", new Swatch());
        this.colour = colour;
        getAccessibleContext().setAccessibleName(name);
        setToolTipText(name + ": " + Colours.hex(colour));
        addActionListener(e -> {
            Integer chosen = chooser.apply(this.colour);
            if (chosen != null) {
                this.colour = chosen;
                setToolTipText(name + ": " + Colours.hex(chosen));
                repaint();
                changed.run();
            }
        });
    }

    int colour() {
        return colour;
    }

    private static final class Swatch implements Icon {
        @Override
        public void paintIcon(Component on, Graphics g, int x, int y) {
            g.setColor(new Color(((ColourButton) on).colour()));
            g.fillRect(x, y, getIconWidth(), getIconHeight());
            g.setColor(Color.GRAY);
            g.drawRect(x, y, getIconWidth() - 1, getIconHeight() - 1);
        }

        @Override
        public int getIconWidth() {
            return 16;
        }

        @Override
        public int getIconHeight() {
            return 16;
        }
    }
}
