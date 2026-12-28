package com.dframework.dpaint.swing;

import com.dframework.dpaint.Colours;
import com.dframework.dpaint.Gradient;
import com.dframework.dpaint.Gradient.Where;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.IntFunction;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;

/** A gradient's two colours, which way they blend, and what they fill. */
final class GradientForm extends JPanel {

    private static final long serialVersionUID = 1L;

    private int first;
    private int second;
    private final transient IntFunction<Integer> chooser;
    final JButton from = new JButton("From\u2026");
    final JButton to = new JButton("To\u2026");
    final JRadioButton across = new JRadioButton("Across, from left to right");
    final JRadioButton down = new JRadioButton("Down, from top to bottom");
    final transient Map<Where, JRadioButton> wheres = new EnumMap<>(Where.class);
    private final JComponent sample = new Sample();

    GradientForm(Gradient last, boolean part, IntFunction<Integer> chooser) {
        super(new GridBagLayout());
        this.chooser = chooser;
        first = last.from();
        second = last.to();
        from.addActionListener(e -> {
            first = chosen(first);
            coloured();
        });
        to.addActionListener(e -> {
            second = chosen(second);
            coloured();
        });
        ButtonGroup ways = new ButtonGroup();
        ways.add(across);
        ways.add(down);
        (last.down() ? down : across).setSelected(true);
        down.addItemListener(e -> sample.repaint());
        int row = 0;
        place(from, 0, row, 1);
        place(to, 1, row++, 1);
        place(sample, 0, row++, 2);
        place(across, 0, row++, 2);
        place(down, 0, row++, 2);
        place(new JLabel("Fill"), 0, row++, 2);
        ButtonGroup group = new ButtonGroup();
        for (Where where : Where.values()) {
            JRadioButton button = new JRadioButton(where.label(), where == last.where());
            button.setEnabled(where != Where.PART || part);
            group.add(button);
            wheres.put(where, button);
            place(button, 0, row++, 2);
        }
        coloured();
    }

    private void place(JComponent part, int column, int row, int across) {
        add(part, new GridBagConstraints(column, row, across, 1, 1, 0, GridBagConstraints.LINE_START,
                part instanceof JButton || part == sample ? GridBagConstraints.HORIZONTAL : GridBagConstraints.NONE,
                new Insets(3, 4, 3, 4), 0, 0));
    }

    private int chosen(int now) {
        Integer chosen = chooser.apply(now);
        return chosen == null ? now : chosen;
    }

    private void coloured() {
        from.setToolTipText("The first colour: " + Colours.hex(first));
        to.setToolTipText("The second colour: " + Colours.hex(second));
        sample.repaint();
    }

    Gradient gradient() {
        Where where = wheres.entrySet().stream().filter(each -> each.getValue().isSelected()).findFirst().orElseThrow().getKey();
        return new Gradient(first, second, down.isSelected(), where);
    }

    /** How it will look. */
    private final class Sample extends JComponent {

        private static final long serialVersionUID = 1L;

        Sample() {
            setPreferredSize(new Dimension(240, 60));
            setBorder(BorderFactory.createLineBorder(Color.GRAY));
        }

        @Override
        protected void paintComponent(Graphics graphics) {
            Graphics2D g = (Graphics2D) graphics;
            g.setPaint(new GradientPaint(0, 0, new Color(first), down.isSelected() ? 0 : getWidth(),
                    down.isSelected() ? getHeight() : 0, new Color(second)));
            g.fillRect(0, 0, getWidth(), getHeight());
        }
    }
}
