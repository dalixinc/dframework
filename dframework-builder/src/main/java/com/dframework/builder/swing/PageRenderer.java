package com.dframework.builder.swing;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Font;
import java.util.HashMap;
import java.util.Map;

import javax.swing.BorderFactory;
import javax.swing.CellRendererPane;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.ListCellRenderer;
import javax.swing.UIManager;

import com.dframework.builder.Widget;
import com.dframework.builder.WidgetKind;
import com.dframework.swing.panel.DCollapsiblePane;

/**
 * Draws each widget on the builder's page as it will look, with its kind and name above it, and an outline round
 * the one that's selected. Tables and outputs are drawn short, so the page fits.
 */
final class PageRenderer implements ListCellRenderer<Widget> {

    private static final int SHORT = 84;

    private final Map<Widget, JPanel> drawn = new HashMap<>();
    /**
     * Where a cell is measured the first time, inside the page. Wrapped text that isn't inside anything on screen
     * measures as if it had fewer lines, and the page would keep that height.
     */
    private final CellRendererPane measuring = new CellRendererPane();
    private int labelWidth = 60;

    /** Forgets what's drawn, since the labels' width has changed. */
    void labelWidth(int width) {
        if (width != labelWidth) {
            labelWidth = width;
            drawn.clear();
        }
    }

    @Override
    public Component getListCellRendererComponent(JList<? extends Widget> list, Widget w, int index,
            boolean selected, boolean focused) {
        if (drawn.size() > 300) {
            drawn.clear();
        }
        JPanel cell = drawn.computeIfAbsent(w, this::draw);
        cell.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createEmptyBorder(3, 4, 3, 4),
                BorderFactory.createCompoundBorder(
                        selected ? BorderFactory.createLineBorder(UIManager.getColor("Component.focusColor") == null
                                ? list.getSelectionBackground() : UIManager.getColor("Component.focusColor"), 2)
                                : BorderFactory.createDashedBorder(list.getForeground().darker(), 1, 3, 3, true),
                        BorderFactory.createEmptyBorder(4, 8, 6, 8))));
        cell.setBackground(list.getBackground());
        int width = list.getFixedCellWidth();
        if (cell.getParent() == null) {
            if (measuring.getParent() != list) {
                list.add(measuring);
            }
            measuring.add(cell);
        }
        if (width > 0) {
            // Laid out at the page's width first, so wrapped text knows how many lines it needs. A cell drawn
            // before at another width remembers the sizes it had then, so they're forgotten first.
            forget(cell);
            cell.setSize(width, Short.MAX_VALUE);
            cell.validate();
            forget(cell);
            cell.setSize(width, cell.getPreferredSize().height);
            cell.validate();
        }
        return cell;
    }

    private static void forget(Container c) {
        c.invalidate();
        for (Component child : c.getComponents()) {
            if (child instanceof Container inner) {
                forget(inner);
            } else {
                child.invalidate();
            }
        }
    }

    private JPanel draw(Widget w) {
        JPanel cell = new JPanel(new BorderLayout(0, 3));
        JLabel tag = new JLabel(w.kind().label() + " · " + w.id());
        tag.setFont(tag.getFont().deriveFont(Font.PLAIN, tag.getFont().getSize2D() - 1f));
        tag.setEnabled(false);
        cell.add(tag, BorderLayout.NORTH);
        JComponent row = Parts.build(w, labelWidth, () -> new DCollapsiblePane("Under the hood",
                new JLabel("What the buttons ran, and this session's history."), false)).row();
        if (w.kind() == WidgetKind.TABLE || w.kind() == WidgetKind.OUTPUT) {
            row.setPreferredSize(new Dimension(row.getPreferredSize().width, SHORT));
        }
        cell.add(row, BorderLayout.CENTER);
        return cell;
    }
}
