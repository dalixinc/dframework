package com.dframework.office.swing;

import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.GridLayout;
import java.awt.Insets;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.AbstractButton;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JColorChooser;
import javax.swing.JComponent;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;

/** What the bars of buttons are made of, in DVerba and DNumeri. */
final class Bars {

    private Bars() {
    }

    static Component gap() {
        return Box.createHorizontalStrut(8);
    }

    static <T extends AbstractButton> T compact(T button) {
        button.setFocusable(false);   // so that the page keeps the cursor
        button.setMargin(new Insets(2, 4, 2, 4));
        return button;
    }

    static JMenuItem item(String words, Runnable run) {
        JMenuItem item = new JMenuItem(words);
        item.addActionListener(e -> run.run());
        return item;
    }

    static void below(JComponent button, List<JMenuItem> items) {
        JPopupMenu menu = new JPopupMenu();
        items.forEach(menu::add);
        menu.show(button, 0, button.getHeight());
    }

    /** A square of a colour. */
    private record Swatch(Color colour) implements Icon {

        @Override
        public void paintIcon(Component on, Graphics g, int x, int y) {
            g.setColor(colour);
            g.fillRect(x, y, 18, 18);
            g.setColor(Color.GRAY);
            g.drawRect(x, y, 17, 17);
        }

        @Override
        public int getIconWidth() {
            return 18;
        }

        @Override
        public int getIconHeight() {
            return 18;
        }
    }

    /** @param none what no colour is called. It's chosen as null */
    static JButton colours(String glyph, String name, String none, List<Integer> colours, Consumer<Integer> chosen) {
        JButton button = compact(new JButton(new GlyphIcon(glyph)));
        button.setMargin(new Insets(1, 2, 1, 2));
        button.setToolTipText(name);
        button.getAccessibleContext().setAccessibleName(name);
        button.addActionListener(e -> {
            JPopupMenu menu = new JPopupMenu();
            Consumer<Integer> choose = colour -> {
                menu.setVisible(false);
                chosen.accept(colour);
            };
            JPanel grid = new JPanel(new GridLayout(0, 6, 2, 2));
            for (int colour : colours) {
                JButton swatch = compact(new JButton(new Swatch(new Color(colour))));
                swatch.setMargin(new Insets(1, 1, 1, 1));
                swatch.setToolTipText(String.format("#%06X", colour));
                swatch.addActionListener(pressed -> choose.accept(colour));
                grid.add(swatch);
            }
            menu.add(grid);
            menu.add(item(none, () -> choose.accept(null)));
            menu.add(item("Other\u2026", () -> {
                Color other = JColorChooser.showDialog(button, name, Color.BLUE, false);
                if (other != null) {
                    choose.accept(other.getRGB() & 0xFFFFFF);
                }
            }));
            menu.show(button, 0, button.getHeight());
        });
        return button;
    }

    /** A bar that goes onto a second line when the window is narrow. */
    static final class Wrapping extends JPanel {
        private static final long serialVersionUID = 1L;
        private static final int USUAL = 800;

        Wrapping() {
            super(new FlowLayout(FlowLayout.LEADING, 1, 2));
            setBorder(BorderFactory.createEmptyBorder(0, 4, 0, 4));
        }

        @Override
        public Dimension getPreferredSize() {
            int wide = getParent() == null || getParent().getWidth() == 0 ? USUAL : getParent().getWidth();
            int x = 5;
            int y = 2;
            int high = 0;
            for (Component each : getComponents()) {
                if (!each.isVisible()) {
                    continue;
                }
                Dimension size = each.getPreferredSize();
                if (x + size.width + 5 > wide && x > 5) {
                    x = 5;
                    y += high + 2;
                    high = 0;
                }
                x += size.width + 1;
                high = Math.max(high, size.height);
            }
            return new Dimension(wide, y + high + 2);
        }
    }
}
